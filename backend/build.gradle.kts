plugins {
    java
    id("org.springframework.boot") version "3.5.16"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "6.25.0"
}

group = "com.cargem"
version = "0.1.0-SNAPSHOT"
description = "Cargem inventory management platform"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

extra["springModulithVersion"] = "1.4.14"
extra["springdocVersion"] = "2.8.17"
extra["archunitVersion"] = "1.3.0"

// Newer than Spring Boot 3.5.16 brings. It was the last free release of 3.5 (June 2026), and these
// libraries have had security fixes since (ADR-166). Leave a line out once Spring Boot brings that
// version, or a newer one, by itself.
extra["tomcat.version"] = "10.1.63"
extra["jackson-bom.version"] = "2.21.10"
extra["postgresql.version"] = "42.7.15"
extra["log4j2.version"] = "2.25.6"
extra["commons-lang3.version"] = "3.22.0"

dependencies {
    // Web, persistence, security
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")

    // Server-side sessions stored in PostgreSQL
    implementation("org.springframework.session:spring-session-jdbc")

    // Transactional email (password reset, invitations). Transport is configuration, not code.
    implementation("org.springframework.boot:spring-boot-starter-mail")

    // Module boundaries
    implementation("org.springframework.modulith:spring-modulith-starter-core")

    // Database
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    // Argon2 password hashing requires BouncyCastle
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")

    // Caching
    implementation("com.github.ben-manes.caffeine:caffeine")

    // API documentation
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:${property("springdocVersion")}")

    // Tests
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
    testImplementation("com.tngtech.archunit:archunit-junit5:${property("archunitVersion")}")

    // Real PostgreSQL for integration tests: partial indexes, CITEXT and row locking are part of
    // the behaviour under test, so H2 would pass tests that production fails (ADR-022).
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.testcontainers:testcontainers")

    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.modulith:spring-modulith-bom:${property("springModulithVersion")}")
    }
}

spotless {
    java {
        target("src/**/*.java")
        googleJavaFormat("1.22.0")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint("1.1.1")
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test> {
    useJUnitPlatform()
    systemProperty("spring.profiles.active", "test")
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// Integration tests that require Docker/Testcontainers are tagged "integration".
tasks.register<Test>("integrationTest") {
    description = "Runs integration tests against PostgreSQL (requires Docker)."
    group = "verification"
    useJUnitPlatform { includeTags("integration") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    shouldRunAfter(tasks.named("test"))
}

// Security suites: permission matrix, lifecycle, concurrency.
tasks.register<Test>("securityTest") {
    description = "Runs the permission matrix, lifecycle and concurrency suites."
    group = "verification"
    useJUnitPlatform { includeTags("security") }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    shouldRunAfter(tasks.named("test"))
}

tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("integration", "security") }
}
