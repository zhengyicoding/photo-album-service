// Chaos benchmark (SPEC §6). For now only the rubric and its consistency test; the harness
// (load driver, fault injectors, auditor, scorer) lands in the next M7b PR.
plugins { id("album.java-conventions") }

dependencies {
  testImplementation(platform(libs.spring.boot.bom))
  testImplementation(libs.spring.boot.starter.test)
  testImplementation(libs.snakeyaml)
}
