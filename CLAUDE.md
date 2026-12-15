# CLAUDE.md

이 파일은 Claude Code가 이 저장소에서 작업을 시작할 때 읽는 안내서다.

## 프로젝트

- **Creator Settlement**: 웹툰·웹소설 플랫폼을 단순화한 크리에이터 수익 정산 플랫폼
- 목적: 3년차 Spring 백엔드 개발자의 이직용 포트폴리오이자 계속 키워 갈 장기 프로젝트
- 실무에서 정산 기준정보(유료재화·환율)와 사용자 도메인을 맡았고 정산 배치는 직접 만들지 않았다. 그 데이터가 실제로 쓰이는 흐름을 끝까지 직접 설계·구현·운영하는 것이 이 프로젝트의 이야기다.
- 회사 코드·데이터·문서는 쓰지 않는다. 이 맥은 회사 노트북이라 `~/project` 아래 다른 폴더와 홈의 회사 저장소는 절대 건드리지 않는다.

## 작업 규칙 (반드시 지킬 것)

1. **파일을 만들거나 고치거나 지우는 작업, Git 명령은 먼저 무엇을 할지 설명하고 사용자가 "예"라고 하면 진행한다.** 여러 동작을 한 번에 승인받을 때는 번호를 매겨 보여 준다.
2. **개념을 설명할 때는 한 번에 하나씩 짧게** 설명하고, 이해했는지 확인 질문을 하나 던진다. 사용자는 말로 답하는 모의면접형 공부를 선호한다.
3. 평가를 요청받으면 냉정하되 비관적이지 않게, 점수·가장 큰 약점·대안을 준다. 맞장구만 치지 않는다.
4. 사용자가 질문만 한 경우에는 설명만 하고, 계획을 바꾸자는 제안을 먼저 하지 않는다.
5. 커밋 전에 `./gradlew build`가 통과하는지 확인한다.

## 기술 스택

- Java 25, Spring Boot 4.2, Gradle 9.9 (Kotlin DSL, 멀티모듈, Wrapper 사용)
- MySQL 9.7(LTS), Flyway, Redis 8. 로컬은 `docker compose up -d`(포트 13306, 16379)
- 데이터 접근: JPA(Hibernate) + Spring Data JPA (ADR-0004). 인증: Spring Security + JWT(HS256, 리소스 서버로 검증)
- 테스트: JUnit 5, ArchUnit, Testcontainers. **`./gradlew build`에 Docker가 필요하다**(통합 테스트가 MySQL 컨테이너를 띄움)
- 패키지 루트: `io.github.cofreeman.settlement`
- 저장소: https://github.com/cofreeman/creator-settlement (공개)

## Git 작업 방식

- **GitHub Flow**: main에서 기능 브랜치를 따고 PR로만 머지한다. main은 보호 규칙(`main-protection`)으로 직접 push 금지, CI(`build`) 통과 필수.
- 브랜치 이름: `feat/...`, `fix/...`, `docs/...`, `chore/...`
- 커밋 메시지: Conventional Commits (`feat:`, `fix:`, `docs:`, `chore:`, `ci:`, `test:`, `refactor:`)
- PR 본문: `.github/pull_request_template.md`의 4칸(문제 / 고른 방법 / 이유 / 결과)을 채운다.
- 서명: 커밋에는 Claude 공동 작성자(`Co-Authored-By`) 줄을 넣지 않는다. PR 본문 끝에는 `🤖 Generated with [Claude Code](https://claude.com/claude-code)`를 넣는다. squash 머지 메시지는 본문을 비워 공동 작성자 줄이 따라 들어가지 않게 한다.
- 머지: **Squash and merge** 후 브랜치 삭제. 로컬은 `git switch main && git pull && git branch -D <브랜치>`로 정리한다.
- 커밋 작성자는 이 저장소에만 개인 계정으로 설정돼 있다(`git config user.email`). `--global`은 건드리지 않는다.
- 단계가 끝나면 태그를 찍는다(v0.1, v1.0 …).

## 문서

| 문서 | 내용 |
|---|---|
| `docs/project-structure.md` | 폴더·파일 역할, 빌드와 JVM |
| `docs/requirements.md` | 범위, 유스케이스, 정산 규칙, 결정 기록 |
| `docs/erd.md` | 테이블 12개 ERD, 제약 조건, 설계 포인트 |
| `docs/modules.md` | 모듈 4개의 책임·테이블·의존 방향, 패키지 규칙 |
| `docs/api.md` | API 목록 초안 |
| `docs/adr/` | 설계 결정 기록. 0001 원장 모델, 0002 멱등성, 0003 에러 응답·페이징, 0004 JPA. 한 번 쓴 ADR은 고치지 않고 새 ADR로 대체한다 |

로컬 전용 참고 자료는 `private/`에 있다(.gitignore로 제외, GitHub에 없음). 세션 맥락·상세 로드맵·실행 계획·개념 노트. 배경이나 다음 단계 상세가 필요할 때 읽는다. 먼저 `private/session-context.md`.

## 핵심 설계 결정 요약

- **원장 모델(ADR-0001)**: 캐시 잔액은 `cash_ledger`(추가만 하는 불변 기록) + `wallet.balance`(조회용)를 한 트랜잭션에서 갱신한다.
- **멱등성(ADR-0002)**: 구매·환불은 자연 키, 충전은 클라이언트가 만든 `Idempotency-Key`. 재요청에는 처음 결과를 그대로 돌려준다.
- **구매 / 소장 분리**: `purchase`는 이력(삭제 없음), `owned_episode`는 지금 볼 권리((member_id, episode_id) 유니크, 환불 시 삭제).
- **계산에 쓴 기준값은 결과와 함께 남긴다**: 구매 시 가격, 월 정산의 적용 수수료율.
- **금액**: `BigDecimal` 원 단위. 수수료는 월 정산에서 한 번만 계산(원 미만 버림), 작가 몫 = 순매출 − 수수료.
- **모듈 경계**: auth / content / wallet / settlement. 한 트랜잭션으로 묶일 테이블은 같은 모듈. settlement는 wallet의 구매·환불 이벤트를 받아 `sales_record`에 쌓는다(1차 Spring 내부 이벤트 → 2차 Kafka).
- **에러·페이징(ADR-0003)**: RFC 9457 Problem Details에 `code`(`{모듈}_{이유}`) 확장 필드. 남의 자원은 404. 1차는 오프셋 페이징, 5차에 측정 후 No-offset
- **JPA(ADR-0004)**: 다른 모듈 엔티티와 연관관계를 맺지 않고 ID만 든다. `ddl-auto: validate`(스키마는 Flyway), `open-in-view: false`. BaseEntity 없이 시각은 `Clock`에서 받아 엔티티 생성 시 넣는다
- **클라이언트 값은 믿지 않는다**: 신원은 JWT, 회차 가격은 서버(content), 충전 금액은 PG 승인 금액과 대조.

## 로드맵 (요약)

| 단계 | 기간 | 버전 | 핵심 |
|---|---|---|---|
| 0단계 설계 | 12/10~12/16 | v0.1 | 요구사항, ERD, 모듈 경계, API, CI |
| 1차 모듈러 모놀리스 | 12/17~1/13 | v1.0 | 충전·구매·환불·정산 배치, Docker, AWS 첫 배포, 읽기/쓰기 분리, 모니터링, k6 |
| 2차 MSA + 티켓 예매 | 1/14~2/17 | v2.0 | Gateway, Kafka + Outbox, Saga, Resilience4j, 분산 추적, 대기열·좌석 선점 |
| 3차 K8s + 운영 기반 | 2/18~3/17 | v3.0 | kind·EKS, Helm, Terraform, ArgoCD, Argo Rollouts, 알람 |
| 4차 LLM/RAG | 3/18~4/7 | v4.0 | Spring AI, pgvector, WebFlux vs 가상 스레드 비교 |
| 5차 대용량·검색 | 4/8~4/28 | v5.0 | 파티셔닝, No-offset 페이징, Elasticsearch, ClickHouse |
| 6차 운영 | 4/29~ | - | Chaos Mesh, 복구 훈련, 무중단 마이그레이션 |

원칙: 기술 하나 = 해결한 문제 하나. 앞 단계의 한계를 측정한 뒤 다음 기술로 바꾸고, 그 과정을 ADR로 남긴다.

## 현재 위치와 다음 할 일 (2026-12-15 기준)

완료: 0단계 설계 (`v0.1`). PR #1~#3(템플릿, 요구사항·ERD·ADR-0001, 모듈 경계), #4(이 파일·API 목록·ADR-0002), #5(도메인 모듈 4개·ArchUnit), #6(Flyway V1·compose·Testcontainers), #7(ADR-0003)

1차 1주차 진행 중
- 완료: 공통 모듈(#8). common에 `ErrorCode`·`BusinessException`·`Money`·`PageQuery`·`PageResponse`(순수 자바), app에 `GlobalExceptionHandler`·`ClockConfig`
- 완료: 회원·JWT. ADR-0004(JPA), auth 모듈(가입·로그인·내 정보, JWT 발급), app `SecurityConfig`(JWT 검증, 401·403도 Problem Details)
- 다음: 작품·회차 조회, 캐시 충전(PG 테스트 모드, 멱등키, 보상)
- 모듈에 클래스가 생기면 `ArchitectureTest`에서 그 모듈 규칙을 `internalOnlyUsedByItsModule(모듈, false)`로 바꾼다(auth는 바꿈)
- 보호 API를 만들면 `SecurityConfig`의 공개 주소 목록을 확인한다(기본은 모두 인증 필요). 회원 ID는 `@AuthenticationPrincipal Jwt`의 `sub`
- 새 에러는 모듈별 `ErrorCode` enum으로 만들고 `BusinessException`으로 던진다. 현재 시각은 주입받은 `Clock`에서 얻는다
