# ADR-0003: 에러 응답은 RFC 9457 Problem Details + 문자열 에러 코드, 페이징은 오프셋 방식으로 시작한다

- 날짜: 2026-12-15
- 상태: 채택

## 배경

1차 1주차부터 API를 만든다. 에러 응답 모양과 페이징 방식을 먼저 정하지 않으면 모듈마다 다르게 만들게 되고, 클라이언트는 API마다 다른 형식을 처리해야 한다. 특히 돈이 걸린 API(충전·구매·환불)는 클라이언트가 "다시 보내도 되는 에러인지"를 구분할 수 있어야 한다.

## 선택지

### 에러 응답 형식
1. **직접 만든 형식** (`{ success, code, message, data }`) — 장점: 자유롭다 / 단점: 표준이 아니라 문서로만 설명된다. 성공 응답까지 감싸면 HTTP 상태 코드와 내용이 중복된다.
2. **RFC 9457 Problem Details** (`application/problem+json`) — 장점: HTTP 표준이고 Spring 6부터 `ProblemDetail`로 기본 지원한다. 필요한 필드는 확장 필드로 더할 수 있다 / 단점: 필드 이름(`type`, `title`, `detail`)이 처음엔 낯설다.

### 에러 코드
1. **숫자 코드** (`W001`) — 장점: 짧다 / 단점: 표를 봐야 뜻을 안다.
2. **문자열 코드** (`WALLET_INSUFFICIENT_BALANCE`) — 장점: 로그와 응답만 봐도 뜻을 안다. 모듈 접두어로 주인이 보인다 / 단점: 길다.

### 페이징
1. **오프셋** (`page`, `size`) — 장점: 구현이 단순하고 페이지 번호로 이동할 수 있다 / 단점: 뒤 페이지로 갈수록 느려진다(앞 행을 다 읽고 버림).
2. **커서(No-offset)** (`cursor`, `size`) — 장점: 깊은 페이지도 빠르다 / 단점: 페이지 번호 이동이 안 되고 정렬 키 설계가 필요하다.

## 결정

### 에러 응답
- 모든 에러는 HTTP 상태 코드 + `application/problem+json` 본문으로 응답한다. 성공 응답은 감싸지 않는다.
- 필드

| 필드 | 뜻 | 예 |
|---|---|---|
| `type` | 문제 종류 URI. 지금은 `about:blank` | |
| `title` | 상태 코드의 짧은 이름 | `Conflict` |
| `status` | HTTP 상태 코드 | `409` |
| `detail` | 사람이 읽는 설명 | `잔액이 부족합니다.` |
| `instance` | 요청 경로 | `/api/purchases` |
| `code` | (확장) 우리 에러 코드. **클라이언트는 이 값으로 분기한다** | `WALLET_INSUFFICIENT_BALANCE` |
| `errors` | (확장) 입력값 검증 실패 목록. 검증 에러일 때만 | `[{"field": "episodeId", "reason": "필수입니다."}]` |

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "잔액이 부족합니다.",
  "instance": "/api/purchases",
  "code": "WALLET_INSUFFICIENT_BALANCE"
}
```

- 5xx는 내부 정보(예외 메시지, SQL)를 `detail`에 넣지 않는다. 로그에만 남긴다.
- 추적 ID(`traceId`)는 1차 1주차 Scoped Values 작업(12/22) 때 확장 필드로 더한다.

### 에러 코드
- 형식: `{모듈}_{이유}` 대문자 스네이크. 모듈: `COMMON`, `AUTH`, `CONTENT`, `WALLET`, `SETTLEMENT`
- 코드 하나가 HTTP 상태 하나를 정한다. 모듈마다 enum으로 두고, common의 `ErrorCode` 인터페이스(코드, 상태, 기본 메시지)를 구현한다.
- **한 번 공개한 코드의 이름과 뜻은 바꾸지 않는다.** 클라이언트가 분기 기준으로 쓰기 때문이다.
- 상태 코드 기준

| 상태 | 언제 |
|---|---|
| 400 | 요청 형식·값이 틀림 (검증 실패, 멱등키 헤더 없음) |
| 401 | 인증 없음·실패 |
| 403 | 인증은 됐지만 권한 없음 (독자가 관리자 API 호출) |
| 404 | 대상이 없음. **남의 자원도 404**로 응답해 존재 여부를 숨긴다 |
| 409 | 지금 상태와 충돌 (잔액 부족, 이미 소장, 처리 중, 환불 불가) |
| 422 | 같은 멱등키에 다른 요청 |
| 500 | 서버 오류 |
| 502 | PG 등 외부 시스템 오류 |

- 1차 첫 목록 (기능을 만들며 더한다)

| 코드 | 상태 | 뜻 |
|---|---|---|
| `COMMON_INVALID_REQUEST` | 400 | 입력값 검증 실패 (`errors`에 필드별 이유) |
| `COMMON_UNAUTHORIZED` | 401 | 인증 필요 |
| `COMMON_FORBIDDEN` | 403 | 권한 없음 |
| `COMMON_NOT_FOUND` | 404 | 없는 주소 |
| `COMMON_INTERNAL_ERROR` | 500 | 서버 오류 |
| `AUTH_EMAIL_DUPLICATED` | 409 | 이미 가입된 이메일 |
| `AUTH_INVALID_CREDENTIALS` | 401 | 이메일 또는 비밀번호가 틀림 (어느 쪽인지 알려 주지 않는다) |
| `CONTENT_SERIES_NOT_FOUND` | 404 | 작품 없음 |
| `CONTENT_EPISODE_NOT_FOUND` | 404 | 회차 없음 |
| `WALLET_IDEMPOTENCY_KEY_MISSING` | 400 | 충전 요청에 `Idempotency-Key` 헤더 없음 |
| `WALLET_IDEMPOTENCY_KEY_REUSED` | 422 | 같은 키에 다른 요청 (ADR-0002) |
| `WALLET_CHARGE_IN_PROGRESS` | 409 | 같은 키의 충전이 처리 중 (ADR-0002) |
| `WALLET_PAYMENT_AMOUNT_MISMATCH` | 409 | 요청 금액과 PG 승인 금액이 다름 |
| `WALLET_PAYMENT_FAILED` | 502 | PG 결제 실패·응답 없음 |
| `WALLET_INSUFFICIENT_BALANCE` | 409 | 잔액 부족 |
| `WALLET_ALREADY_OWNED` | 409 | 이미 소장한 회차 |
| `WALLET_PURCHASE_NOT_FOUND` | 404 | 구매 없음 (남의 구매 포함) |
| `WALLET_REFUND_NOT_ALLOWED` | 409 | 열람했거나 7일이 지났거나 이미 환불됨 |
| `WALLET_EPISODE_NOT_OWNED` | 403 | 소장하지 않은 회차 열람 |
| `SETTLEMENT_NOT_FOUND` | 404 | 월 정산 없음 |
| `SETTLEMENT_ALREADY_CONFIRMED` | 409 | 이미 확정된 월 정산 |

- DB 제약 위반의 변환: 유니크 위반(`DuplicateKeyException`)은 서비스가 잡아 업무 코드(예: `WALLET_ALREADY_OWNED`)로 바꾼다. 잡지 못한 제약 위반은 500으로 응답하고 로그를 남긴다. MySQL CHECK 위반(에러 3819)은 Spring이 `DataIntegrityViolationException`으로 분류하지 않는다(PR #6에서 확인). CHECK는 마지막 안전망이고, 정상 흐름에서는 서비스가 먼저 검사한다.

### 페이징
- 1차는 **오프셋 방식**. 요청: `?page=0&size=20` (`page`는 0부터, `size` 기본 20·최대 100. 넘으면 100으로 맞춘다)
- 정렬은 API마다 서버가 정한다. 클라이언트의 `sort` 파라미터는 받지 않는다(인덱스 없는 정렬을 막는다).
- 응답

```json
{
  "content": [ ... ],
  "page": 0,
  "size": 20,
  "totalElements": 135,
  "totalPages": 7,
  "hasNext": true
}
```

- Spring Data의 `Page`를 그대로 직렬화하지 않고 우리 응답 타입(`PageResponse`)으로 바꿔서 내보낸다. `Page` 내부 구조가 바뀌어도 API 모양은 그대로다.

## 이유

- Problem Details는 표준이라 문서 없이도 형식을 설명할 수 있고, Spring이 기본 지원해서 만들 코드가 적다. 직접 만든 형식은 성공 응답까지 감싸야 일관되는데, 그러면 HTTP 상태 코드가 하는 일을 본문이 반복한다.
- 클라이언트 분기는 `detail`(문장)이 아니라 `code`로 한다. 문장은 고칠 수 있어야 하기 때문이다. 숫자 코드보다 문자열 코드가 로그·응답·코드 리뷰에서 바로 읽힌다.
- 남의 자원에 403이 아니라 404를 주는 이유: 403은 "그 ID가 존재한다"는 정보를 흘린다.
- 같은 멱등키에 다른 요청은 422: 요청 형식(400)은 맞고 지금 상태와의 충돌(409)과도 성격이 다르다. "이 키로는 이 요청을 처리할 수 없다"는 뜻으로 구분해 둔다.
- 페이징을 오프셋으로 시작하는 이유: 1차 데이터는 작아서 오프셋의 단점이 드러나지 않는다. 로드맵 원칙대로 5차에서 대용량 데이터로 느려지는 것을 측정한 뒤 No-offset으로 바꾸고, 그 결정을 새 ADR로 남긴다. 캐시 내역(`cash_ledger`)처럼 계속 쌓이는 목록이 먼저 대상이 된다.

## 결과

- `docs/api.md`의 "정할 것"을 이 ADR로 대체한다.
- 1차 1주차 공통 모듈(12/17)에서 `ErrorCode` 인터페이스, `BusinessException`, 전역 예외 처리(`@RestControllerAdvice` + `ProblemDetail`), `PageResponse`를 만든다.
- 다시 볼 점: 5차에서 No-offset으로 바꿀 때 `PageResponse`와 다른 커서 응답 타입이 필요하다. 그때 두 방식을 같이 둘지 정한다.
