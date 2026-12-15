plugins {
    `java-library`
}

// auth 모듈: 회원 가입, 로그인, JWT
// 테이블: member
// 다른 도메인 모듈 의존은 실제로 필요한 코드가 생길 때 추가한다 (docs/modules.md 의존 방향)
dependencies {
    implementation(project(":common"))
}
