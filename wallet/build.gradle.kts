plugins {
    `java-library`
}

// wallet 모듈: 충전, 잔액, 구매, 환불, 열람 권한
// 테이블: wallet, cash_ledger, cash_charge, purchase, owned_episode
// 다른 도메인 모듈 의존은 실제로 필요한 코드가 생길 때 추가한다 (docs/modules.md 의존 방향)
dependencies {
    implementation(project(":common"))
}
