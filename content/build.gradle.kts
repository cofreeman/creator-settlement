plugins {
    `java-library`
}

// content 모듈: 작품·회차 등록과 조회, 가격
// 테이블: series, episode
// 다른 도메인 모듈 의존은 실제로 필요한 코드가 생길 때 추가한다 (docs/modules.md 의존 방향)
dependencies {
    implementation(project(":common"))
}
