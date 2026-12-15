# API 목록 (초안)

- 기준: v0.1 설계 단계 (2026-12-15)
- 주소는 동사가 아니라 명사(자원)로 정한다. 상태를 바꾸는 동작(confirm, refund)은 하위 동작으로 둔다.
- 요청한 사람은 JWT에서 꺼낸다. 요청 본문의 회원 ID는 쓰지 않는다.
- 에러 응답은 RFC 9457 Problem Details + `code` 확장 필드, 목록 조회는 `?page=0&size=20` 오프셋 페이징 ([ADR-0003](adr/0003-error-response-and-paging.md))

| 모듈 | 메서드 | 주소 | 하는 일 | 비고 |
|---|---|---|---|---|
| auth | POST | `/api/auth/signup` | 회원 가입 | |
| auth | POST | `/api/auth/login` | 로그인, JWT 발급 | |
| content | GET | `/api/series` | 작품 목록 | |
| content | GET | `/api/series/{id}/episodes` | 작품의 회차 목록 | |
| wallet | POST | `/api/cash/charges` | 충전 요청 (PG 결제 준비) | `Idempotency-Key` 헤더 필수 ([ADR-0002](adr/0002-idempotency.md)) |
| wallet | POST | `/api/cash/charges/{id}/confirm` | PG 결제 승인 후 캐시 적립 | 금액은 PG 승인 금액과 대조 |
| wallet | GET | `/api/wallet` | 내 잔액 | |
| wallet | GET | `/api/wallet/ledger` | 내 캐시 내역 | |
| wallet | POST | `/api/purchases` | 회차 구매 | 본문은 `episodeId`만. 가격은 서버가 content에서 조회 |
| wallet | POST | `/api/purchases/{id}/refund` | 환불 | 미열람, 구매 7일 이내 |
| wallet | GET | `/api/episodes/{id}/content` | 회차 열람 | 소장 회차 확인 |
| settlement | GET | `/api/settlements/monthly` | 작가: 내 월 정산 목록 | |
| settlement | POST | `/api/admin/settlements/monthly/{id}/confirm` | 관리자: 월 정산 확정 | PLANNED → CONFIRMED |

- 관리자용 작품·회차·계약 등록 API도 같은 규칙으로 추가한다.
- 목록 API(작품 목록, 회차 목록, 캐시 내역, 월 정산 목록)는 ADR-0003의 페이징 규칙을 따른다.
- 에러 코드 목록은 ADR-0003에 있다. 기능을 만들며 더한다.
