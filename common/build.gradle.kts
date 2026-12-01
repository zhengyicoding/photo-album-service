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
}
