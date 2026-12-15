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

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    // 모듈 경계 검사 (ArchitectureTest). Spring Boot BOM에 없어서 버전을 직접 적는다
    testImplementation("com.tngtech.archunit:archunit-junit5:1.4.1")
}
