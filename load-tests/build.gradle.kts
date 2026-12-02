// Gatling simulations. M4: InsertHeavy (flags off vs. on); M7 adds ReadHeavy, WriteHeavy, MixedUploads, Soak.
//   ./gradlew :load-tests:gatlingRun --simulation com.example.album.load.InsertHeavy -Prate=50 -PdurationSeconds=120
plugins {
  id("album.java-conventions")
  alias(libs.plugins.gatling)
}

gatling {
  systemProperties =
    listOf("baseUrl", "rate", "durationSeconds", "seedAlbums", "rowsFile")
      .mapNotNull { k -> providers.gradleProperty(k).orNull?.let { k to it } }
      .toMap()
}
