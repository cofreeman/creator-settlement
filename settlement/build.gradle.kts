plugins {
    `java-library`
}

// settlement 모듈: 계약, 매출 기록, 일 정산, 월 정산
// 테이블: contract, sales_record, daily_settlement, monthly_settlement
// 다른 도메인 모듈 의존은 실제로 필요한 코드가 생길 때 추가한다 (docs/modules.md 의존 방향)
dependencies {
    implementation(project(":common"))
}
