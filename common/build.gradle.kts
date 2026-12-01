plugins {
  id("album.java-conventions")
  `java-library`
}

dependencies {
  api(platform(libs.spring.boot.bom))
  api(libs.spring.jdbc)
  api(libs.spring.tx)
  api(libs.spring.context)
  testImplementation(libs.spring.boot.starter.test)
}
