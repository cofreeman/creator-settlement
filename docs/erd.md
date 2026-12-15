# 데이터 모델 (ERD)

- 기준: v0.1 설계 단계 (2026-12-15 갱신: 테이블 이름 정리, sales_record 추가)
- 규칙의 근거는 [요구사항과 정산 규칙](requirements.md), 원장 모델은 [ADR-0001](adr/0001-cash-ledger-model.md)

## ERD

```mermaid
erDiagram
    MEMBER ||--o| CONTRACT : "작가 계약"
    MEMBER ||--o{ SERIES : "작가"
    SERIES ||--o{ EPISODE : "회차"
    MEMBER ||--|| WALLET : "독자 지갑"
    WALLET ||--o{ CASH_LEDGER : "내역"
    MEMBER ||--o{ CASH_CHARGE : "충전"
    CASH_CHARGE ||--o{ CASH_LEDGER : "충전·취소"
    MEMBER ||--o{ PURCHASE : "구매"
    EPISODE ||--o{ PURCHASE : "구매됨"
    PURCHASE ||--o{ CASH_LEDGER : "구매·환불"
    PURCHASE ||--o| OWNED_EPISODE : "소장"
    MEMBER ||--o{ OWNED_EPISODE : "소장"
    EPISODE ||--o{ OWNED_EPISODE : "소장됨"
    MEMBER ||--o{ SALES_RECORD : "매출 기록"
    PURCHASE ||..o{ SALES_RECORD : "이벤트로 전달"
    MEMBER ||--o{ DAILY_SETTLEMENT : "일 정산"
    MEMBER ||--o{ MONTHLY_SETTLEMENT : "월 정산"

    MEMBER {
        bigint id PK
        string email UK
        string password_hash
        string name
        string role "READER, AUTHOR, ADMIN"
        datetime created_at
    }
    CONTRACT {
        bigint id PK
        bigint author_id FK,UK
        decimal commission_rate
        decimal advance_amount
        decimal advance_balance
        datetime created_at
    }
    SERIES {
        bigint id PK
        bigint author_id FK
        string title
        decimal base_price
        datetime created_at
    }
    EPISODE {
        bigint id PK
        bigint series_id FK
        int episode_no
        string title
        decimal price
        datetime created_at
    }
    WALLET {
        bigint id PK
        bigint member_id FK,UK
        decimal balance
        datetime updated_at
    }
    CASH_LEDGER {
        bigint id PK
        bigint wallet_id FK
        string type "CHARGE, PURCHASE, REFUND, CHARGE_CANCEL"
        decimal amount "+/-"
        decimal balance_after
        bigint cash_charge_id FK
        bigint purchase_id FK
        datetime created_at
    }
    CASH_CHARGE {
        bigint id PK
        bigint member_id FK
        string idempotency_key "UK(member_id, idempotency_key)"
        string request_hash "요청 지문"
        string pg_payment_key
        decimal amount
        string status "READY, APPROVED, CANCELED, FAILED"
        datetime approved_at
        datetime created_at
    }
    PURCHASE {
        bigint id PK
        bigint member_id FK
        bigint episode_id FK
        decimal price "구매 시 가격"
        datetime purchased_at
        datetime viewed_at
        datetime refunded_at
    }
    OWNED_EPISODE {
        bigint id PK
        bigint member_id FK
        bigint episode_id FK
        bigint purchase_id FK
        datetime created_at
    }
    SALES_RECORD {
        bigint id PK
        bigint purchase_id "이벤트의 구매 ID"
        bigint author_id FK
        bigint series_id
        bigint episode_id
        string type "SALE, REFUND"
        decimal amount "+/-"
        datetime occurred_at
        datetime created_at
    }
    DAILY_SETTLEMENT {
        bigint id PK
        bigint author_id FK
        date settlement_date
        decimal sales_amount
        decimal refund_amount
        decimal net_sales_amount
        datetime created_at
    }
    MONTHLY_SETTLEMENT {
        bigint id PK
        bigint author_id FK
        string settlement_month
        decimal net_sales_amount
        decimal commission_rate "적용 수수료율"
        decimal commission_amount
        decimal author_share
        decimal advance_deducted
        decimal payout_amount
        decimal advance_balance_after
        string status "PLANNED, CONFIRMED, PAID"
        datetime confirmed_at
        datetime paid_at
    }
```

## 제약 조건

| 테이블 | 유니크 제약 | 이유 |
|---|---|---|
| member | email | 같은 이메일로 중복 가입 방지 |
| contract | author_id | 1차는 작가당 계약 하나 |
| episode | (series_id, episode_no) | 같은 작품에 같은 회차 번호 중복 방지 |
| wallet | member_id | 독자당 지갑 하나 |
| cash_charge | (member_id, idempotency_key) | 같은 충전 요청이 두 번 처리되지 않게 (멱등). 회원별로 키를 구분해 남의 키로는 조회되지 않게 |
| owned_episode | (member_id, episode_id) | 같은 회차 중복 구매 방지. 동시 요청도 DB가 마지막에 막는다 |
| sales_record | (purchase_id, type) | 같은 구매·환불 이벤트가 두 번 와도 한 번만 쌓이게 (멱등 소비) |
| daily_settlement | (author_id, settlement_date) | 배치를 다시 돌려도 두 번 쌓이지 않게 |
| monthly_settlement | (author_id, settlement_month) | 같은 이유 |

## 설계 포인트

### 구매와 소장 회차를 나눈 이유
- **구매(purchase)** = 이력. 산 기록을 전부 남기고 지우지 않는다. 유니크 제약이 없어서 환불 후 재구매하면 새 줄이 생긴다.
- **소장 회차(owned_episode)** = 지금 볼 권리. (독자, 회차) 유니크 제약이 있고, 환불하면 삭제한다.
- 구매를 지우지 않는 이유: 캐시 원장의 구매·환불 줄과 일 정산이 구매 기록을 근거로 쓴다.

### 구매와 캐시 원장을 나눈 이유
- 구매는 콘텐츠를 볼 권리를, 원장은 돈의 흐름을 기록한다.
- 구매는 열람·환불로 상태가 바뀌지만, 원장은 추가만 하는 불변 기록이다.

### settlement의 매출 기록(sales_record)
- settlement는 wallet의 purchase를 직접 읽지 않는다. wallet이 구매·환불 이벤트를 발행하면 settlement가 받아 sales_record에 쌓고, 일 정산은 sales_record만 집계한다.
- 이벤트에 작가·작품·회차 ID와 금액을 담아 보내서 settlement가 content도 몰라도 된다.
- ERD의 점선(PURCHASE → SALES_RECORD)은 외래키가 아니라 이벤트로 전달된다는 뜻이다. 자세한 내용은 [모듈 경계](modules.md)

### 외래키는 같은 모듈 안에서만 건다
- 위 ERD의 FK 표시는 관계를 나타낸 것이다. 실제 스키마(Flyway V1)에서 외래키 제약은 **같은 모듈의 테이블끼리만** 건다.
  - 건다: episode → series, cash_ledger → wallet·cash_charge·purchase, owned_episode → purchase
  - 안 건다: 다른 모듈을 가리키는 컬럼(`member_id`, `author_id`, `episode_id` 등). ID만 저장하고 조회용 인덱스를 둔다.
- 이유: 2차에서 모듈마다 DB를 나누면 모듈을 넘는 외래키는 걸 수 없다. 처음부터 걸지 않아야 2차 분리 때 스키마를 고치지 않는다. 대신 존재 확인은 애플리케이션(해당 모듈의 API)이 한다.
- `SchemaMigrationTest`가 이 규칙을 검사한다.

### 컬럼 타입
- 금액: `DECIMAL(15, 0)` (원 단위 정수). 수수료율: `DECIMAL(5, 4)` (30% = 0.3000). 시각: `DATETIME(6)`
- 상태·유형 값: `VARCHAR(20)`. MySQL `ENUM`은 값을 추가할 때 테이블을 바꿔야 해서 쓰지 않는다.
- 음수가 되면 안 되는 값(잔액, 가격, 충전 금액, 수수료율 범위)은 `CHECK` 제약으로 막는다.

### 계산에 쓴 기준값은 결과와 함께 남긴다
- 구매에 구매 시 가격(`purchase.price`), 월 정산에 적용 수수료율(`monthly_settlement.commission_rate`)을 저장한다.
- 회차 가격이나 계약이 바뀌어도 과거 구매와 정산은 그대로 재현된다.
