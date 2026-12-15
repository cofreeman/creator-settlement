-- V1 초기 스키마 (docs/erd.md 기준, 테이블 12개)
--
-- 규칙
-- - 금액: DECIMAL(15, 0). 원 단위 정수 (docs/requirements.md 3-5)
-- - 수수료율: DECIMAL(5, 4). 30% = 0.3000
-- - 시각: DATETIME(6)
-- - 외래키는 같은 모듈 안에서만 건다. 다른 모듈의 테이블은 ID만 들고 인덱스를 둔다.
--   2차에서 모듈마다 DB를 나누면 모듈을 넘는 외래키는 걸 수 없기 때문이다 (docs/erd.md 설계 포인트)

-- =====================================================================
-- auth
-- =====================================================================

CREATE TABLE member (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    role          VARCHAR(20)  NOT NULL COMMENT 'READER, AUTHOR, ADMIN',
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_email UNIQUE (email)
);

-- =====================================================================
-- content
-- =====================================================================

CREATE TABLE series (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    author_id  BIGINT        NOT NULL COMMENT 'auth.member.id',
    title      VARCHAR(200)  NOT NULL,
    base_price DECIMAL(15, 0) NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_series_author (author_id),
    CONSTRAINT ck_series_base_price CHECK (base_price >= 0)
);

CREATE TABLE episode (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    series_id  BIGINT        NOT NULL,
    episode_no INT           NOT NULL,
    title      VARCHAR(200)  NOT NULL,
    price      DECIMAL(15, 0) NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_episode_series_no UNIQUE (series_id, episode_no),
    CONSTRAINT fk_episode_series FOREIGN KEY (series_id) REFERENCES series (id),
    CONSTRAINT ck_episode_price CHECK (price >= 0)
);

-- =====================================================================
-- wallet
-- =====================================================================

CREATE TABLE wallet (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    member_id  BIGINT        NOT NULL COMMENT 'auth.member.id',
    balance    DECIMAL(15, 0) NOT NULL,
    updated_at DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_wallet_member UNIQUE (member_id),
    CONSTRAINT ck_wallet_balance CHECK (balance >= 0)
);

CREATE TABLE cash_charge (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    member_id       BIGINT        NOT NULL COMMENT 'auth.member.id',
    idempotency_key VARCHAR(64)   NOT NULL COMMENT '클라이언트가 만든 Idempotency-Key (ADR-0002)',
    request_hash    CHAR(64)      NOT NULL COMMENT '요청 지문. 같은 키에 다른 요청이 오면 거절',
    pg_payment_key  VARCHAR(200)  NULL     COMMENT 'PG 승인 후 채워진다',
    amount          DECIMAL(15, 0) NOT NULL,
    status          VARCHAR(20)   NOT NULL COMMENT 'READY, APPROVED, CANCELED, FAILED',
    approved_at     DATETIME(6)   NULL,
    created_at      DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_cash_charge_member_key UNIQUE (member_id, idempotency_key),
    CONSTRAINT ck_cash_charge_amount CHECK (amount > 0)
);

CREATE TABLE purchase (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    member_id    BIGINT        NOT NULL COMMENT 'auth.member.id',
    episode_id   BIGINT        NOT NULL COMMENT 'content.episode.id',
    price        DECIMAL(15, 0) NOT NULL COMMENT '구매 시 가격. 회차 가격이 바뀌어도 그대로',
    purchased_at DATETIME(6)   NOT NULL,
    viewed_at    DATETIME(6)   NULL,
    refunded_at  DATETIME(6)   NULL,
    PRIMARY KEY (id),
    INDEX idx_purchase_member (member_id, purchased_at),
    INDEX idx_purchase_episode (episode_id),
    CONSTRAINT ck_purchase_price CHECK (price >= 0)
);

-- 추가만 하는 불변 기록 (ADR-0001)
CREATE TABLE cash_ledger (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    wallet_id      BIGINT        NOT NULL,
    type           VARCHAR(20)   NOT NULL COMMENT 'CHARGE, PURCHASE, REFUND, CHARGE_CANCEL',
    amount         DECIMAL(15, 0) NOT NULL COMMENT '+ 적립 / - 차감',
    balance_after  DECIMAL(15, 0) NOT NULL,
    cash_charge_id BIGINT        NULL,
    purchase_id    BIGINT        NULL,
    created_at     DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_cash_ledger_wallet (wallet_id, id),
    CONSTRAINT fk_cash_ledger_wallet FOREIGN KEY (wallet_id) REFERENCES wallet (id),
    CONSTRAINT fk_cash_ledger_cash_charge FOREIGN KEY (cash_charge_id) REFERENCES cash_charge (id),
    CONSTRAINT fk_cash_ledger_purchase FOREIGN KEY (purchase_id) REFERENCES purchase (id),
    CONSTRAINT ck_cash_ledger_balance_after CHECK (balance_after >= 0)
);

-- 지금 볼 권리. 환불하면 삭제한다 (purchase는 이력이라 지우지 않는다)
CREATE TABLE owned_episode (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL COMMENT 'auth.member.id',
    episode_id  BIGINT      NOT NULL COMMENT 'content.episode.id',
    purchase_id BIGINT      NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_owned_episode_member_episode UNIQUE (member_id, episode_id),
    CONSTRAINT fk_owned_episode_purchase FOREIGN KEY (purchase_id) REFERENCES purchase (id)
);

-- =====================================================================
-- settlement
-- =====================================================================

CREATE TABLE contract (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    author_id       BIGINT        NOT NULL COMMENT 'auth.member.id',
    commission_rate DECIMAL(5, 4) NOT NULL,
    advance_amount  DECIMAL(15, 0) NOT NULL,
    advance_balance DECIMAL(15, 0) NOT NULL,
    created_at      DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_contract_author UNIQUE (author_id),
    CONSTRAINT ck_contract_commission_rate CHECK (commission_rate BETWEEN 0 AND 1),
    CONSTRAINT ck_contract_advance CHECK (advance_balance BETWEEN 0 AND advance_amount)
);

-- wallet의 구매·환불 이벤트를 받아 쌓는 매출 장부 (docs/modules.md)
CREATE TABLE sales_record (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    purchase_id BIGINT        NOT NULL COMMENT '이벤트의 구매 ID (wallet.purchase.id)',
    author_id   BIGINT        NOT NULL COMMENT 'auth.member.id',
    series_id   BIGINT        NOT NULL COMMENT 'content.series.id',
    episode_id  BIGINT        NOT NULL COMMENT 'content.episode.id',
    type        VARCHAR(20)   NOT NULL COMMENT 'SALE, REFUND',
    amount      DECIMAL(15, 0) NOT NULL COMMENT '+ 판매 / - 환불',
    occurred_at DATETIME(6)   NOT NULL,
    created_at  DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_sales_record_purchase_type UNIQUE (purchase_id, type),
    INDEX idx_sales_record_author_occurred (author_id, occurred_at)
);

CREATE TABLE daily_settlement (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    author_id        BIGINT        NOT NULL COMMENT 'auth.member.id',
    settlement_date  DATE          NOT NULL,
    sales_amount     DECIMAL(15, 0) NOT NULL,
    refund_amount    DECIMAL(15, 0) NOT NULL,
    net_sales_amount DECIMAL(15, 0) NOT NULL,
    created_at       DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_daily_settlement_author_date UNIQUE (author_id, settlement_date)
);

CREATE TABLE monthly_settlement (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    author_id             BIGINT        NOT NULL COMMENT 'auth.member.id',
    settlement_month      CHAR(7)       NOT NULL COMMENT 'YYYY-MM',
    net_sales_amount      DECIMAL(15, 0) NOT NULL,
    commission_rate       DECIMAL(5, 4) NOT NULL COMMENT '적용 수수료율. 계약이 바뀌어도 재현되게 저장',
    commission_amount     DECIMAL(15, 0) NOT NULL,
    author_share          DECIMAL(15, 0) NOT NULL,
    advance_deducted      DECIMAL(15, 0) NOT NULL,
    payout_amount         DECIMAL(15, 0) NOT NULL,
    advance_balance_after DECIMAL(15, 0) NOT NULL,
    status                VARCHAR(20)   NOT NULL COMMENT 'PLANNED, CONFIRMED, PAID',
    confirmed_at          DATETIME(6)   NULL,
    paid_at               DATETIME(6)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_monthly_settlement_author_month UNIQUE (author_id, settlement_month)
);
