# 모듈 경계

- 기준: v0.1 설계 단계 (2026-12-15)
- 1차는 **모듈러 모놀리스**다. 실행되는 앱과 DB는 하나지만, 코드는 모듈별로 칸막이를 친다. 2차에서 이 칸막이를 따라 서비스로 잘라내면 MSA가 된다.

## 모듈별 책임과 테이블

| 모듈 | 책임 | 테이블 |
|---|---|---|
| auth | 회원 가입, 로그인, JWT | member |
| content | 작품·회차 등록과 조회, 가격 | series, episode |
| wallet | 충전, 잔액, 구매, 환불, 열람 권한 | wallet, cash_ledger, cash_charge, purchase, owned_episode |
| settlement | 계약, 매출 기록, 일 정산, 월 정산 | contract, sales_record, daily_settlement, monthly_settlement |

- **테이블의 주인 모듈만** 그 테이블을 읽고 쓴다. 다른 모듈은 ID만 들고 다닌다.
- **한 트랜잭션으로 묶여야 하는 테이블은 같은 모듈에 둔다.** 구매는 잔액 차감, 원장 기록, 구매 기록, 소장 추가가 한 트랜잭션이라 모두 wallet에 있다.
- 계약은 정산 계산의 기준값(수수료율, 선지급금)이라 settlement에 있다.

## 의존 방향

```mermaid
flowchart LR
    wallet -- "회차 가격 조회 (API)" --> content
    wallet -. "구매·환불 이벤트" .-> settlement
    auth --> common
    content --> common
    wallet --> common
    settlement --> common
```

- wallet → content: 구매할 때 회차 가격을 content의 공개 API로 묻는다. 클라이언트가 보낸 가격은 쓰지 않는다.
- wallet → settlement: **직접 호출하지 않는다.** 구매 완료·환불 이벤트를 발행하고 settlement가 받는다. 1차는 Spring 내부 이벤트, 2차는 Kafka로 바꾼다.
- 순환 의존 금지. 다른 모듈의 엔티티, 리포지토리, 내부 클래스를 직접 쓰지 않는다.

## settlement의 매출 기록 (sales_record)

모듈 경계를 정하다가 생긴 테이블이다.

- settlement가 wallet의 purchase를 직접 조회하면, 하나의 DB를 쓰는 1차에서는 동작한다. 하지만 2차에서 DB가 서비스마다 나뉘면 그 코드는 전부 다시 짜야 한다.
- 그래서 settlement는 자기 매출 장부 sales_record를 둔다. wallet의 구매·환불 이벤트를 받아 쌓고, 일 정산은 sales_record만 집계한다.
- 이벤트에 정산에 필요한 값(구매 ID, 작가 ID, 작품 ID, 회차 ID, 금액, 발생 시각)을 담아 보내서 settlement가 content도 몰라도 된다.
- (purchase_id, type) 유니크 제약으로 같은 이벤트가 두 번 와도 한 번만 쌓인다.

## 패키지 규칙

```
<모듈>/
├── api/        다른 모듈이 써도 되는 것 (공개 인터페이스, DTO, 이벤트)
└── internal/   모듈 안에서만 쓰는 것 (엔티티, 리포지토리, 서비스 구현)
```

- **모듈 사이 의존**은 Gradle이 막는다. `build.gradle.kts`에 선언하지 않은 모듈은 컴파일되지 않는다.
- **남의 internal 사용**은 Gradle이 못 막는다. ArchUnit 테스트로 검사하고, 어기면 테스트 실패 → CI 실패 → PR 머지 불가.

## 모듈러 모놀리스와 MSA

| | 1차 모듈러 모놀리스 | 2차 MSA |
|---|---|---|
| 실행되는 앱 | 하나 | 서비스마다 |
| DB | 하나 | 서비스마다 |
| 모듈 간 호출 | 같은 프로세스 안의 메서드 호출 | HTTP 또는 Kafka |
| 트랜잭션 | 하나로 묶을 수 있음 | 서비스를 넘으면 묶을 수 없음 |
| 배포 | 전체 한 번에 | 서비스별 |

- 모듈 경계와 배포 경계가 꼭 1:1은 아니다. 2차에서 content와 wallet은 하나의 store 서비스로 묶을 예정이다(구매와 가격 조회가 자주 함께 일어나기 때문). 결정은 2차 ADR로 남긴다.
