plugins {
  id("album.java-conventions")
  `java-library`
}

dependencies {
  api(platform(libs.spring.boot.bom))
  testImplementation(libs.spring.boot.starter.test)
}
