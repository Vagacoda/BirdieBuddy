plugins {
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    id("org.springframework.boot") version "4.1.1"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("plugin.jpa") version "2.3.21"
}

group = "com.birdiebuddy"
version = "0.0.1-SNAPSHOT"
description = "birdiebuddy"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    // 2026/10/06 - JWT라이브러리 추가
    implementation("io.jsonwebtoken:jjwt-api:0.13.0") // JWT 생성·검증 기능을 사용하기 위한 API
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0") // JWT를 실제로 서명하고 검증하는 내부 구현체
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0") // ID, 발급-만료시각 같은 데이터를 JSON형태로 처리하는 Jackson 연동 모듈
    //-------------------------------------------------------
    runtimeOnly("com.mysql:mysql-connector-j")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-mail-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // AWS SDK 모듈들의 버전을 통일
    implementation(platform("software.amazon.awssdk:bom:2.48.0"))

// 모니터링 지표와 EC2 상태 조회
    implementation("software.amazon.awssdk:cloudwatch")
    implementation("software.amazon.awssdk:ec2")

// AWS 요청에 사용할 HTTP 클라이언트
    implementation("software.amazon.awssdk:url-connection-client")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
