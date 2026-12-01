plugins {
  id("album.java-conventions")
  alias(libs.plugins.spring.boot)
}

dependencies {
  implementation(platform(libs.spring.boot.bom))
  implementation(project(":common"))
  implementation(libs.spring.boot.starter.webmvc)
  implementation(libs.spring.boot.starter.actuator)
  implementation(libs.spring.boot.starter.validation)

  testImplementation(libs.spring.boot.starter.test)
  testImplementation(libs.spring.boot.starter.webmvc.test)
}
