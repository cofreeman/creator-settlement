plugins {
    id("org.springframework.boot")
}

dependencies {
    implementation(project(":common"))
    implementation(project(":auth"))
    implementation(project(":content"))
    implementation(project(":wallet"))
    implementation(project(":settlement"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // 요청 값 검증(@Valid). 실패하면 GlobalExceptionHandler가 400 COMMON_INVALID_REQUEST로 응답한다
    implementation("org.springframework.boot:spring-boot-starter-validation")
    // 인증: 요청의 JWT를 검증한다 (SecurityConfig). 발급은 auth 모듈
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")

    // DB: 스키마는 Flyway가 만든다 (src/main/resources/db/migration)
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    // 테스트용 MySQL을 Docker로 띄운다 (TestcontainersConfiguration)
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-mysql")
    // 모듈 경계 검사 (ArchitectureTest). Spring Boot BOM에 없어서 버전을 직접 적는다
    testImplementation("com.tngtech.archunit:archunit-junit5:1.4.1")
}
