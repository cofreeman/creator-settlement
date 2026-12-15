# Creator Settlement

웹툰·웹소설 플랫폼을 단순화한 **크리에이터 수익 정산 플랫폼**입니다.
독자가 캐시를 충전해 회차를 구매하고, 작가 이벤트 티켓을 선착순으로 예매하면,
정산 배치가 작가별 수익(수수료·선지급금 차감)을 계산하고 월 지급을 확정합니다.

> 이 프로젝트는 모놀리스 → MSA → Kubernetes → AI → 대용량 데이터 순서로 **한 서비스를 단계적으로 발전**시킵니다.
> 각 단계의 결정과 근거는 [ADR](docs/adr)에 기록합니다.

## 핵심 문제

- **금액 정합성**: 같은 결제·정산이 두 번 처리되지 않게 (멱등성)
- **동시성**: 동시 구매 시 잔액, 동시 예매 시 좌석
- **메시지 처리 보장**: 서비스 사이 이벤트 유실·중복 처리
- **무중단 운영**: 배포·롤백·장애 대응

## 단계

| 버전 | 단계 | 상태 |
|---|---|---|
| v0.1 | 설계 (요구사항, ERD, 모듈 경계) | 완료 |
| v1.0 | 모듈러 모놀리스 + AWS 배포 | 예정 |
| v2.0 | MSA 분리 + 티켓 예매 | 예정 |
| v3.0 | Kubernetes + 운영 기반 | 예정 |
| v4.0 | LLM/RAG 문의 챗봇 | 예정 |
| v5.0 | 대용량 데이터·검색 | 예정 |

## 기술 스택 (현재)

- Java 25, Spring Boot 4.2, Gradle 9 (Kotlin DSL, 멀티모듈)
- MySQL 9.7, Flyway, Redis
- JUnit 5, ArchUnit, Testcontainers

## 실행

Docker가 필요합니다. 테스트도 MySQL 컨테이너를 띄웁니다.

```bash
./gradlew build                # 빌드 + 테스트 (Testcontainers)
docker compose up -d           # 로컬 MySQL(13306), Redis(16379)
./gradlew :app:bootRun         # 시작할 때 Flyway가 스키마를 만든다
# http://localhost:8080/actuator/health
docker compose down            # 데이터까지 지우려면 down -v
```

## 문서

- [프로젝트 구조](docs/project-structure.md)
- [요구사항과 정산 규칙](docs/requirements.md)
- [ERD](docs/erd.md)
- [모듈 경계](docs/modules.md)
- [API 목록 (초안)](docs/api.md)
- [ADR](docs/adr)
