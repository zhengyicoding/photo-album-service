import net.ltgt.gradle.errorprone.errorprone

// Shared conventions for every Java module: Java 21, Spotless, Error Prone, JUnit 5.
plugins {
  java
  id("com.diffplug.spotless")
  id("net.ltgt.errorprone")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

dependencies {
  errorprone(libs.findLibrary("errorprone-core").get())
  testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<JavaCompile>().configureEach {
  options.encoding = "UTF-8"
  options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all", "-Xlint:-processing", "-Werror"))
  options.errorprone {
    disableWarningsInGeneratedCode = true
    // Tests often use patterns Error Prone flags (e.g. ignored return values in assertThrows).
    if (name.contains("Test", ignoreCase = true)) {
      disable("CheckReturnValue")
    }
  }
}

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
  testLogging { events("failed", "skipped") }
}

spotless {
  java {
    target("src/**/*.java")
    googleJavaFormat(libs.findVersion("google-java-format").get().requiredVersion)
    removeUnusedImports()
    trimTrailingWhitespace()
    endWithNewline()
  }
}
