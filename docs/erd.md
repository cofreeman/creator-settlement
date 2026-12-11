# 데이터 모델 (ERD)

- 기준: v0.1 설계 단계 (2026-12-11)
- 규칙의 근거는 [요구사항과 정산 규칙](requirements.md), 원장 모델은 [ADR-0001](adr/0001-cash-ledger-model.md)

## ERD

```mermaid
erDiagram
    MEMBER ||--o| CONTRACT : "작가 계약"
    MEMBER ||--o{ WORK : "작가"
    WORK ||--o{ EPISODE : "회차"
    MEMBER ||--|| WALLET : "독자 지갑"
    WALLET ||--o{ CASH_LEDGER : "내역"
    MEMBER ||--o{ CHARGE_PAYMENT : "충전"
    CHARGE_PAYMENT ||--o{ CASH_LEDGER : "충전·취소"
    MEMBER ||--o{ PURCHASE : "구매"
    EPISODE ||--o{ PURCHASE : "구매됨"
    PURCHASE ||--o{ CASH_LEDGER : "구매·환불"
    PURCHASE ||--o| EPISODE_OWNERSHIP : "보유"
    MEMBER ||--o{ EPISODE_OWNERSHIP : "보유"
    EPISODE ||--o{ EPISODE_OWNERSHIP : "보유됨"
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
    WORK {
        bigint id PK
        bigint author_id FK
        string title
        decimal base_price
        datetime created_at
    }
    EPISODE {
        bigint id PK
        bigint work_id FK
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
        bigint charge_payment_id FK
        bigint purchase_id FK
        datetime created_at
    }
    CHARGE_PAYMENT {
        bigint id PK
        bigint member_id FK
        string idempotency_key UK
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
    EPISODE_OWNERSHIP {
        bigint id PK
        bigint member_id FK
        bigint episode_id FK
        bigint purchase_id FK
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
| episode | (work_id, episode_no) | 같은 작품에 같은 회차 번호 중복 방지 |
| wallet | member_id | 독자당 지갑 하나 |
| charge_payment | idempotency_key | 같은 충전 요청이 두 번 처리되지 않게 (멱등) |
| episode_ownership | (member_id, episode_id) | 같은 회차 중복 구매 방지. 동시 요청도 DB가 마지막에 막는다 |
| daily_settlement | (author_id, settlement_date) | 배치를 다시 돌려도 두 번 쌓이지 않게 |
| monthly_settlement | (author_id, settlement_month) | 같은 이유 |

## 설계 포인트

### 구매와 회차 보유를 나눈 이유
- **구매** = 이력. 산 기록을 전부 남기고 지우지 않는다. 유니크 제약이 없어서 환불 후 재구매하면 새 줄이 생긴다.
- **회차 보유** = 지금 볼 권리. (독자, 회차) 유니크 제약이 있고, 환불하면 삭제한다.
- 구매를 지우지 않는 이유: 캐시 원장의 구매·환불 줄과 일 정산이 구매 기록을 근거로 쓴다.

### 구매와 캐시 원장을 나눈 이유
- 구매는 콘텐츠를 볼 권리를, 원장은 돈의 흐름을 기록한다.
- 구매는 열람·환불로 상태가 바뀌지만, 원장은 추가만 하는 불변 기록이다.

### 계산에 쓴 기준값은 결과와 함께 남긴다
- 구매에 구매 시 가격(`purchase.price`), 월 정산에 적용 수수료율(`monthly_settlement.commission_rate`)을 저장한다.
- 회차 가격이나 계약이 바뀌어도 과거 구매와 정산은 그대로 재현된다.
