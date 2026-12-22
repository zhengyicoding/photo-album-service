plugins {
  id("album.java-conventions")
  alias(libs.plugins.spring.boot)
}

dependencies {
  implementation(platform(libs.spring.boot.bom))
  implementation(platform(libs.awssdk.bom))
  implementation(project(":common"))
  implementation(libs.spring.boot.starter.webmvc)
  implementation(libs.spring.boot.starter.actuator)
  implementation(libs.spring.boot.starter.validation)
  implementation(libs.spring.boot.starter.jdbc)
  implementation(libs.spring.boot.starter.flyway)
  runtimeOnly(libs.flyway.database.postgresql)
  implementation(libs.awssdk.s3)
  implementation(libs.awssdk.sqs)
  implementation(libs.awssdk.apache5.client)
  runtimeOnly(libs.postgresql)
  // Counts statement executions (round trips) for the album.db.statements metric (SPEC §4.3).
  implementation(libs.datasource.proxy)

  testImplementation(platform(libs.testcontainers.bom))
  testImplementation(libs.spring.boot.starter.test)
  testImplementation(libs.spring.boot.starter.webmvc.test)
  testImplementation(libs.spring.boot.testcontainers)
  testImplementation(libs.testcontainers.junit.jupiter)
  testImplementation(libs.testcontainers.postgresql)
  testImplementation(libs.testcontainers.localstack)
}

// `./gradlew :api:bootRun` uses the `local` profile (docker compose deps) unless one is set explicitly.
tasks.bootRun {
  if (System.getenv("SPRING_PROFILES_ACTIVE") == null) {
    systemProperty("spring.profiles.active", System.getProperty("spring.profiles.active") ?: "local")
  }
}

tasks.bootJar { archiveFileName = "app.jar" }
