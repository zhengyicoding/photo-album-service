plugins {
  id("album.java-conventions")
  alias(libs.plugins.spring.boot)
}

dependencies {
  implementation(platform(libs.spring.boot.bom))
  implementation(project(":common"))
  implementation(libs.spring.boot.starter)

  testImplementation(libs.spring.boot.starter.test)
}

tasks.bootJar { archiveFileName = "app.jar" }
