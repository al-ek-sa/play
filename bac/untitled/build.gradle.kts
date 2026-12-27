plugins {
    id("java")
    id("war")
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

val springFrameworkVersion = "7.0.11"
val thymeleafVersion = "3.1.7.RELEASE"
val flywayVersion = "13.14.0"
val jacksonVersion = "2.21.8"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

dependencies {
    implementation("org.springframework.security:spring-security-web:7.0.2")
    implementation("org.springframework.security:spring-security-config:7.0.2")
    implementation(platform("org.springframework.data:spring-data-bom:2025.1.9"))
    implementation("org.springframework.data:spring-data-jpa")
    compileOnly("jakarta.platform:jakarta.jakartaee-api:11.0.0")
    implementation(platform("org.springframework:spring-framework-bom:$springFrameworkVersion"))
    implementation("org.springframework:spring-webmvc")
    implementation("org.springframework:spring-orm")
    implementation("org.springframework:spring-jdbc")
    implementation("org.springframework:spring-tx")
    implementation("org.thymeleaf:thymeleaf-spring6:$thymeleafVersion")
    implementation("org.flywaydb:flyway-core:$flywayVersion")
    implementation("org.flywaydb:flyway-database-postgresql:$flywayVersion")
    implementation(platform("com.fasterxml.jackson:jackson-bom:$jacksonVersion"))
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")
    implementation("org.slf4j:slf4j-api:2.0.16")
    implementation("org.mindrot:jbcrypt:0.4")
    implementation("org.apache.commons:commons-csv:1.14.1")
    implementation("org.primefaces:primefaces:16.0.0")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.hibernate.validator:hibernate-validator:9.2.0.Final")
    testImplementation("org.glassfish.expressly:expressly:6.0.0")
    testImplementation("org.springframework:spring-test")
}

tasks.test {
    useJUnitPlatform()
}

tasks.war {
    archiveFileName = "lab3.war"
}