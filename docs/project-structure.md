# 프로젝트 구조

- 기준: 1차 회원·JWT (2026-12-15)
- 모듈이 추가되거나 구조가 바뀌면 이 문서를 함께 갱신한다.

## 파일별 한 줄 요약

외우는 용도가 아니라 헷갈릴 때 찾아보는 참고용이다.

| 파일 | 한 줄 설명 |
|---|---|
| `settings.gradle.kts` | 이 프로젝트에 어떤 모듈이 있는지 알려 주는 목차 |
| `build.gradle.kts` (루트) | 모든 모듈에 공통으로 적용하는 공통 빌드 지시서 |
| `app/build.gradle.kts` | app 모듈만의 빌드 지시서 |
| `common/build.gradle.kts` | common 모듈만의 빌드 지시서 |
| `auth`·`content`·`wallet`·`settlement`의 `build.gradle.kts` | 도메인 모듈마다의 빌드 지시서 |
| `gradle.properties` | Gradle 자체의 동작 옵션 (병렬 빌드, 캐시) |
| `gradlew`, `gradlew.bat` | 정해진 버전의 Gradle을 불러오는 실행 스크립트 |
| `gradle-wrapper.jar` | 실제로 Gradle을 내려받고 실행하는 프로그램 |
| `gradle-wrapper.properties` | 사용할 Gradle 버전 지정 |
| `CreatorSettlementApplication.java` | 앱의 시작점 (`main` 메서드) |
| `GlobalExceptionHandler.java` | 모든 에러를 Problem Details + `code`로 바꾸는 전역 예외 처리기 (ADR-0003) |
| `ClockConfig.java` | 현재 시각을 주는 `Clock` 빈. 테스트에서 시각을 고정할 수 있게 한다 |
| `SecurityConfig.java` | 인증 규칙. 공개 주소, JWT 검증, 401·403 응답 |
| `Member`, `MemberRepository` | 회원 엔티티와 JPA 리포지토리 (auth) |
| `AuthService`, `AuthController` | 가입·로그인·내 정보 (auth) |
| `JwtConfig`, `JwtIssuer`, `JwtProperties` | JWT 발급·검증 키, 비밀번호 해싱 (auth) |
| `ErrorCode`, `BusinessException` | 에러 코드 인터페이스와 업무 예외 (common) |
| `Money` | 원 단위 금액 타입. 소수 거부, 원 미만 버림 (common) |
| `PageQuery`, `PageResponse` | 오프셋 페이징 요청·응답 (common) |
| `application.yml` | 앱이 실행될 때 읽는 설정 (DB 주소 등) |
| `V1__init_schema.sql` | Flyway 마이그레이션. 앱이 시작될 때 순서대로 실행해 스키마를 만든다 |
| `compose.yaml` | 로컬 개발용 MySQL·Redis (`docker compose up -d`) |
| `CreatorSettlementApplicationTests.java` | 앱이 정상적으로 뜨는지 확인하는 테스트 |
| `ArchitectureTest.java` | 모듈 경계 규칙(남의 internal 사용 금지, 순환 금지)을 검사하는 테스트 |
| `TestcontainersConfiguration.java` | 통합 테스트용 MySQL 컨테이너 설정 |
| `SchemaMigrationTest.java` | Flyway 스키마가 적용되고 제약 조건이 동작하는지 확인하는 통합 테스트 |
| `GlobalExceptionHandlerTest.java` | 에러 응답 모양(상태, `code`, `errors`, 500에서 내부 메시지 숨김)을 확인하는 테스트 |
| `AuthApiTest.java` | 가입·로그인·JWT 인증을 MySQL과 보안 필터까지 포함해 확인하는 통합 테스트 |
| `package-info.java` | 패키지에 대한 설명 |
| `README.md` | 프로젝트 소개서 |
| `docs/project-structure.md` | 프로젝트 구조 설명서 (이 문서) |
| `docs/adr/0000-template.md` | 설계 결정 기록의 양식 |
| `.gitignore` | Git에 올리지 않을 파일 목록 |
| `.gitattributes` | Git 저장 시 줄바꿈 규칙 |
| `.editorconfig` | 편집기의 코드 형식 규칙 |

## 문제가 생기면 볼 파일

| 상황 | 볼 파일 |
|---|---|
| 라이브러리가 안 받아지거나 클래스를 못 찾음 | 해당 모듈의 `build.gradle.kts` |
| 새 모듈이 인식되지 않음 | `settings.gradle.kts` |
| 다른 모듈의 클래스를 import하면 컴파일 에러 | 내 모듈의 `build.gradle.kts` (의존 선언 여부, `docs/modules.md` 의존 방향) |
| `ArchitectureTest` 실패 | 다른 모듈의 `internal`을 쓰고 있지 않은지, 모듈 사이에 순환이 없는지 |
| 빌드 결과물이나 IDE 설정이 Git에 올라감 | `.gitignore` |
| Gradle 버전을 바꾸고 싶음 | `./gradlew wrapper --gradle-version <버전>` |
| 앱 설정(포트, DB 주소 등)을 바꾸고 싶음 | `app/src/main/resources/application.yml` |
| 테이블을 바꾸고 싶음 | 새 마이그레이션 `V2__...sql`을 추가한다. 이미 적용된 V1은 고치지 않는다 (Flyway 체크섬 오류) |
| 테스트가 Docker 연결 오류로 실패 | Docker Desktop이 켜져 있는지 |
| `bootRun`이 DB에 연결하지 못함 | `docker compose up -d`를 했는지, 13306 포트 |
| 에러 응답 모양이 이상함 (`code` 없음, 내부 메시지 노출) | `GlobalExceptionHandler.java`, ADR-0003 |
| API가 401로 막힘 | `SecurityConfig`의 공개 주소 목록, 요청의 `Authorization: Bearer` 헤더, 토큰 만료 |
| 앱 시작 시 `Schema-validation` 오류 | 엔티티와 테이블이 다르다. 엔티티를 고치거나 새 마이그레이션을 추가한다 (`ddl-auto: validate`, ADR-0004) |
| 새 에러 코드가 필요함 | 모듈의 `ErrorCode` enum에 추가하고 ADR-0003 목록을 갱신한다. 공개한 코드의 이름·뜻은 바꾸지 않는다 |

## 폴더와 파일

```
creator-settlement/
├── settings.gradle.kts          # 프로젝트 이름, 모듈 목록, JDK 자동 설치 설정
├── build.gradle.kts             # 모든 모듈 공통 설정 (Java 25, Spring Boot BOM, 테스트)
├── gradle.properties            # Gradle 옵션 (병렬 빌드, 빌드 캐시)
├── gradlew, gradlew.bat         # Gradle Wrapper 실행 스크립트 (맥·리눅스 / 윈도우)
├── gradle/wrapper/              # Wrapper 프로그램과 사용할 Gradle 버전(9.9.3)
├── compose.yaml                 # 로컬 MySQL(13306)·Redis(16379)
├── app/                         # 실행되는 Spring Boot 애플리케이션
│   ├── build.gradle.kts         # 웹(webmvc), 검증(validation), Security(JWT 검증), actuator, JDBC·Flyway·MySQL, 모듈 의존, 테스트(ArchUnit, Testcontainers)
│   └── src/
│       ├── main/java/.../CreatorSettlementApplication.java   # 앱 시작점(main)
│       ├── main/java/.../web/GlobalExceptionHandler.java     # 전역 예외 처리 (Problem Details + code)
│       ├── main/java/.../config/ClockConfig.java             # Clock 빈 (UTC)
│       ├── main/java/.../config/SecurityConfig.java          # 인증 규칙, JWT 검증
│       ├── main/resources/application.yml                    # 앱 설정 (가상 스레드, DB 주소)
│       ├── main/resources/db/migration/V1__init_schema.sql   # 초기 스키마 (테이블 12개)
│       ├── test/java/.../CreatorSettlementApplicationTests.java
│       ├── test/java/.../ArchitectureTest.java               # 모듈 경계 규칙 검사
│       ├── test/java/.../TestcontainersConfiguration.java    # 테스트용 MySQL 컨테이너
│       ├── test/java/.../SchemaMigrationTest.java            # 스키마·제약 조건 통합 테스트
│       ├── test/java/.../web/GlobalExceptionHandlerTest.java # 에러 응답 모양 테스트
│       └── test/java/.../auth/AuthApiTest.java               # 가입·로그인·JWT 통합 테스트
├── common/                      # 여러 모듈이 함께 쓰는 공통 코드 (Spring 의존 없는 순수 자바)
│   ├── build.gradle.kts         # java-library 모듈, 외부 의존 없음
│   └── src/main/java/.../common/
│       ├── error/               # ErrorCode, CommonErrorCode, BusinessException
│       ├── money/               # Money
│       └── paging/              # PageQuery, PageResponse
├── auth/                        # 회원 가입, 로그인, JWT
│   ├── build.gradle.kts         # java-library 모듈. common, webmvc, validation, JPA, Security(JWT)
│   └── src/main/java/.../auth/
│       ├── api/                 # 다른 모듈이 써도 되는 것 (공개 인터페이스, DTO, 이벤트)
│       └── internal/            # 모듈 안에서만 쓰는 것: Member, AuthService, AuthController, JwtIssuer 등
├── content/                     # 작품·회차, 가격 (구조는 auth와 같음)
├── wallet/                      # 충전, 잔액, 구매, 환불, 열람 권한 (구조는 auth와 같음)
├── settlement/                  # 계약, 매출 기록, 일·월 정산 (구조는 auth와 같음)
├── docs/                        # 설계 문서, ADR(결정 기록)
├── README.md
├── .gitignore                   # 빌드 결과, IDE 설정, 비밀값 제외
├── .gitattributes               # 줄바꿈 방식 통일
└── .editorconfig                # 편집기 규칙 통일
```

## 모듈과 의존 방향

```
app ──▶ auth, content, wallet, settlement ──▶ common
app ──▶ common
```

- `app`은 모든 모듈을 사용한다. 실행 jar 하나에 모두 들어간다.
- 도메인 모듈 4개는 지금 `common`만 의존한다. 모듈 사이 의존(wallet → content 등)은 그 코드가 실제로 생길 때 `docs/modules.md`의 의존 방향대로 추가한다.
- 모듈 안은 `api`(공개)와 `internal`(내부) 패키지로 나눈다. 남의 `internal` 사용은 Gradle이 못 막으므로 `ArchitectureTest`가 검사한다.
- 스키마(Flyway 마이그레이션)는 1차에는 DB가 하나라서 `app`에 모아 둔다. 테이블마다 주인 모듈을 주석으로 적었다. 2차에서 DB를 나눌 때 서비스별로 옮긴다.
- settlement 모듈의 패키지는 `io.github.cofreeman.settlement.settlement`다. 루트 패키지와 이름이 겹치지만 문서·2차 서비스 이름과 맞추려고 그대로 둔다.
- `common`은 `app`을 모른다. `common`에서 `app`의 클래스를 import하면 컴파일 에러가 난다.
- `common`은 Spring에도 의존하지 않는다. 그래서 `ErrorCode`의 HTTP 상태는 `int`이고, 이것을 HTTP 응답으로 바꾸는 `GlobalExceptionHandler`는 웹 의존이 있는 `app`에 둔다.
- 두 모듈이 서로를 의존하게 설정하면 Gradle이 순환 의존(Circular dependency)으로 빌드를 거부한다.
- `common`이 `app`의 기능을 써야 할 때는 `common`에 인터페이스를 두고 `app`에서 구현한다(의존성 역전). 실행 시 Spring이 구현체 빈을 주입한다.
- 모든 모듈의 패키지는 `io.github.cofreeman.settlement` 아래에 둔다. 실행 클래스가 이 패키지에 있어서 컴포넌트 스캔이 모든 모듈의 빈을 찾는다.

## 빌드와 실행

### 빌드 (`./gradlew build`)

1. `gradlew`가 `gradle-wrapper.properties`에 적힌 Gradle 9.9.3을 준비한다(없으면 내려받음).
2. Gradle이 `common`을 먼저 컴파일하고, 이어서 도메인 모듈 4개를 각각 jar로 만든다.
3. `app`을 컴파일하고, Spring Boot 플러그인이 모듈 jar를 모두 포함한 실행 jar를 만든다.
4. 결과물: `app/build/libs/app-0.1.0-SNAPSHOT.jar` 하나

- 테스트 중 `SchemaMigrationTest` 등은 Testcontainers로 MySQL 컨테이너를 띄운다. 그래서 빌드에 Docker가 필요하다. CI(GitHub Actions ubuntu)에는 Docker가 있다.

### 실행 (`java -jar app-0.1.0-SNAPSHOT.jar`)

- JDK 25 JVM 하나로 실행된다. Gradle은 필요 없다.
- MySQL이 필요하다. 로컬은 `docker compose up -d`, 다른 환경은 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` 환경 변수로 넣는다.
- 시작할 때 Flyway가 아직 적용되지 않은 마이그레이션을 실행한다.

### JVM 정리

| 시점 | JVM | 역할 |
|---|---|---|
| 빌드 | Gradle JVM (17 이상) | Gradle 자체 실행 |
| 빌드 | 툴체인 JDK 25 | 컴파일, 테스트 실행 |
| 실행 | JDK 25 | 애플리케이션 실행 |

- 운영 환경(Docker 이미지 등)에는 실행용 JRE와 jar만 둔다.
- 개발 중 `./gradlew :app:bootRun`이나 IDE 실행은 빌드용 JVM과 앱 JVM이 함께 떠 있다.

## 앞으로 추가될 모듈 (예정)

| 시점 | 모듈 |
|---|---|
| 2차 (MSA) | 모듈을 서비스로 분리, event(티켓 예매) 추가 |
