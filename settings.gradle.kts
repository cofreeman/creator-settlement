plugins {
    // 로컬에 JDK 25가 없으면 Gradle이 자동으로 내려받는다
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// 라이브러리를 내려받을 저장소를 한곳에서만 관리한다
dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "creator-settlement"

include("common")
include("app")

// 도메인 모듈 (책임과 테이블은 docs/modules.md)
include("auth")
include("content")
include("wallet")
include("settlement")
