plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.12.0"
}

group = "com.example"
version = "0.0.1-SNAPSHOT"
description = "Spring Boot + Next.js application template (backend)"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

// graphql-java 26.1 (Spring Boot 4.2.0's pick) bundles Guava 32.1.2 with CVE-2026-102554, which
// fails the Trivy image scan; 26.2 bundles Guava 33.8.0. Drop this once Spring Boot moves past it.
extra["graphql-java.version"] = "26.2"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.security:spring-security-webauthn") // passkeys
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client") // social login
    implementation("org.apache.commons:commons-csv:1.14.1") // product CSV import and export
    // commons-csv's classes carry SpotBugs annotations; without them javac warns (and -Werror fails).
    compileOnly("com.github.spotbugs:spotbugs-annotations:4.10.5")
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    implementation("org.mybatis.spring.boot:mybatis-spring-boot-starter:4.1.0")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Traces and metrics over OTLP to any OpenTelemetry collector (application.yaml: management.*).
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.thymeleaf:thymeleaf") // email templates
    implementation("org.springframework.boot:spring-boot-starter-graphql") // study sample (graphql/)
    // File storage over the S3 protocol: Amazon S3, or any S3-compatible store (SeaweedFS locally,
    // Cloudflare R2, Google Cloud Storage's XML API, ...). Blocking client only, no Netty.
    implementation(platform("software.amazon.awssdk:bom:2.60.4"))
    implementation("software.amazon.awssdk:s3") {
        exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
    }
    // Scheduled jobs run on one instance at a time (ShedLock); longer jobs run as Spring Batch
    // in their own ECS task (see the batch package).
    implementation("net.javacrumbs.shedlock:shedlock-spring:7.12.0")
    implementation("net.javacrumbs.shedlock:shedlock-provider-jdbc-template:7.12.0")
    implementation("org.springframework.boot:spring-boot-starter-batch-jdbc")
    // Calling other services: HTTP interface clients (@HttpExchange) on RestClient, configured
    // per group under spring.http.serviceclient.* (see the integration package).
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1")
    runtimeOnly("org.postgresql:postgresql")
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.mybatis.spring.boot:mybatis-spring-boot-starter-test:4.1.0")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-redis-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.springframework.batch:spring-batch-test")
    testImplementation("org.awaitility:awaitility")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all", "-Werror", "-Xlint:-processing", "-Xlint:-serial"))
}

tasks.withType<Test> {
    useJUnitPlatform()
}

spotless {
    java {
        googleJavaFormat("2.0.0")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

// Only the executable jar is needed.
tasks.named<Jar>("jar") {
    enabled = false
}
