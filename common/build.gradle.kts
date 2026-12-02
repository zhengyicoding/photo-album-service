plugins {
  id("album.java-conventions")
  `java-library`
}

dependencies {
  api(platform(libs.spring.boot.bom))
  api(libs.spring.jdbc)
  api(libs.spring.tx)
  // Reads the violated constraint name from PSQLException (see ConstraintViolations).
  implementation(libs.postgresql)
  api(libs.spring.context)
  testImplementation(libs.spring.boot.starter.test)
  testImplementation(platform(libs.testcontainers.bom))
  testImplementation(libs.testcontainers.junit.jupiter)
  testImplementation(libs.testcontainers.postgresql)
  testImplementation(libs.hikaricp)
}

tasks.test {
  // HiLoIdAllocatorConcurrencyTest repetitions: 20 in `check`; more with -Philo.repetitions=200.
  systemProperty(
    "hilo.repetitions",
    providers.gradleProperty("hilo.repetitions").getOrElse("20"),
  )
}
