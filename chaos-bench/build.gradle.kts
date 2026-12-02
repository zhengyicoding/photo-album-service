// Chaos benchmark harness (SPEC §6): embedded Gatling load driver, fault injectors, auditor,
// scorer, reports.  ./gradlew :chaos-bench:run --args="--target=local --all [--quick]"
//
// No Spring Boot BOM here: it would downgrade Gatling's jackson-databind (2.23 -> 2.21).
plugins {
  id("album.java-conventions")
  application
}

application { mainClass = "com.example.album.chaos.ChaosBench" }

dependencies {
  implementation(libs.gatling.app)
  implementation(libs.errorprone.annotations)
  implementation(libs.gatling.core.java)
  implementation(libs.gatling.http.java)
  implementation(libs.gatling.charts)
  implementation(libs.jackson2.databind)
  implementation(libs.snakeyaml)
  implementation(libs.toxiproxy.java)
  implementation(libs.postgresql.pinned)
  implementation(platform(libs.awssdk.bom))
  implementation(libs.awssdk.s3) {
    // We use the Apache 5 client; keep the SDK's netty client off Gatling's netty.
    exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
  }
  implementation(libs.awssdk.apache5.client)

  testImplementation(platform(libs.junit.bom))
  testImplementation(platform(libs.testcontainers.bom))
  testImplementation(libs.junit.jupiter)
  testImplementation(libs.assertj.core)
  testImplementation(libs.testcontainers.junit.jupiter)
  testImplementation(libs.testcontainers.postgresql)
  testImplementation(libs.testcontainers.localstack)
  testImplementation(libs.testcontainers.toxiproxy)
  testImplementation(libs.flyway.core.pinned)
  testImplementation(libs.flyway.postgresql.pinned)
}

// Run from the repo root so compose files, the rubric and reports resolve the same way everywhere.
// Gatling needs java.lang opened to reflection (its Gradle plugin normally adds this).
val gatlingJvmArgs = listOf("--add-opens=java.base/java.lang=ALL-UNNAMED")

tasks.named<JavaExec>("run") {
  workingDir = rootDir
  jvmArgs(gatlingJvmArgs + "-Xmx2g")
}

tasks.withType<Test>().configureEach {
  // Tests read chaos-bench/rubric.yaml relative to the module directory; declare it as an input so
  // any rubric edit re-runs them (otherwise Gradle would consider the tests up to date).
  workingDir = projectDir
  inputs.file("rubric.yaml")
  jvmArgs(gatlingJvmArgs)
}
