package io.github.cofreeman.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Flyway V1 스키마가 실제 MySQL에 적용되고, ERD의 제약 조건이 DB에서 동작하는지 확인한다.
 * 각 테스트는 트랜잭션 안에서 실행되고 끝나면 롤백된다.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class SchemaMigrationTest {

    /** 테이블 → 주인 모듈 (docs/modules.md) */
    private static final Map<String, String> TABLE_OWNER = Map.ofEntries(
            Map.entry("member", "auth"),
            Map.entry("series", "content"),
            Map.entry("episode", "content"),
            Map.entry("wallet", "wallet"),
            Map.entry("cash_ledger", "wallet"),
            Map.entry("cash_charge", "wallet"),
            Map.entry("purchase", "wallet"),
            Map.entry("owned_episode", "wallet"),
            Map.entry("contract", "settlement"),
            Map.entry("sales_record", "settlement"),
            Map.entry("daily_settlement", "settlement"),
            Map.entry("monthly_settlement", "settlement"));

    private static final String NOW = "2026-12-16 00:00:00";

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void V1_마이그레이션이_성공한다() {
        List<String> versions = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = 1 AND version IS NOT NULL ORDER BY installed_rank",
                String.class);

        assertThat(versions).containsExactly("1");
    }

    @Test
    void ERD의_테이블_12개가_만들어진다() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'",
                String.class);

        assertThat(tables).containsExactlyInAnyOrderElementsOf(TABLE_OWNER.keySet());
    }

    @Test
    void 외래키는_같은_모듈_안에서만_건다() {
        List<Map<String, Object>> foreignKeys = jdbc.queryForList(
                "SELECT table_name AS from_table, referenced_table_name AS to_table "
                        + "FROM information_schema.referential_constraints WHERE constraint_schema = DATABASE()");

        assertThat(foreignKeys).isNotEmpty().allSatisfy(fk -> {
            String from = (String) fk.get("from_table");
            String to = (String) fk.get("to_table");
            assertThat(TABLE_OWNER.get(from))
                    .as("%s → %s 외래키가 모듈 경계를 넘는다", from, to)
                    .isEqualTo(TABLE_OWNER.get(to));
        });
    }

    @Test
    void 같은_회차를_두_번_소장할_수_없다() {
        long purchaseId = insertPurchase(1L, 10L);
        insertOwnedEpisode(1L, 10L, purchaseId);

        long secondPurchaseId = insertPurchase(1L, 10L);

        assertThatThrownBy(() -> insertOwnedEpisode(1L, 10L, secondPurchaseId))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void 같은_멱등키로_충전을_두_번_만들_수_없다() {
        insertCashCharge(1L, "key-1");

        assertThatThrownBy(() -> insertCashCharge(1L, "key-1"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void 다른_회원은_같은_멱등키를_쓸_수_있다() {
        insertCashCharge(1L, "key-1");
        insertCashCharge(2L, "key-1");

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cash_charge", Integer.class)).isEqualTo(2);
    }

    @Test
    void 같은_구매_이벤트는_매출_기록에_한_번만_쌓인다() {
        insertSalesRecord(100L, "SALE");
        insertSalesRecord(100L, "REFUND");

        assertThatThrownBy(() -> insertSalesRecord(100L, "SALE"))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void 지갑_잔액은_음수가_될_수_없다() {
        // MySQL의 CHECK 위반(에러 3819)은 Spring이 DataIntegrityViolationException으로 분류하지 않는다.
        // 그래서 예외 종류 대신 어떤 제약에 걸렸는지로 확인한다
        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO wallet (member_id, balance, updated_at) VALUES (?, ?, ?)", 1L, -1, NOW))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause().hasMessageContaining("ck_wallet_balance");
    }

    private long insertPurchase(long memberId, long episodeId) {
        jdbc.update(
                "INSERT INTO purchase (member_id, episode_id, price, purchased_at) VALUES (?, ?, ?, ?)",
                memberId, episodeId, 100, NOW);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void insertOwnedEpisode(long memberId, long episodeId, long purchaseId) {
        jdbc.update(
                "INSERT INTO owned_episode (member_id, episode_id, purchase_id, created_at) VALUES (?, ?, ?, ?)",
                memberId, episodeId, purchaseId, NOW);
    }

    private void insertCashCharge(long memberId, String idempotencyKey) {
        jdbc.update(
                "INSERT INTO cash_charge (member_id, idempotency_key, request_hash, amount, status, created_at) "
                        + "VALUES (?, ?, ?, ?, 'READY', ?)",
                memberId, idempotencyKey, "0".repeat(64), 10_000, NOW);
    }

    private void insertSalesRecord(long purchaseId, String type) {
        int amount = type.equals("SALE") ? 100 : -100;
        jdbc.update(
                "INSERT INTO sales_record (purchase_id, author_id, series_id, episode_id, type, amount, occurred_at, created_at) "
                        + "VALUES (?, 1, 1, 1, ?, ?, ?, ?)",
                purchaseId, type, amount, NOW, NOW);
    }
}
