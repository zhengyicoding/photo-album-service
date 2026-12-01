package com.example.album.chaos.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.chaos.rubric.Rubric;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Every prose-only parameter the harness uses appears verbatim in the frozen rubric. */
class ScenarioCatalogTest {

  @Test
  void everyParameterIsStatedInTheRubric() {
    Rubric rubric = Rubric.load(Path.of("rubric.yaml"));
    for (ScenarioCatalog.Param p : ScenarioCatalog.ALL) {
      Object node = rubric.at(p.rubricPath().split("\\."));
      String text = String.valueOf(node).replaceAll("\\s+", " ");
      if (p.rubricPath().equals("definitions.standard_mix.weights")) {
        // Size ranges are YAML comments next to the weights; check the raw file instead.
        text = readRaw();
      }
      assertThat(text).as(p.rubricPath()).contains(p.prose());
    }
  }

  @Test
  void loadFractionsMatchEveryScenarioThatUsesThem() {
    Rubric rubric = Rubric.load(Path.of("rubric.yaml"));
    ScenarioCatalog.LOAD.forEach(
        (id, p) ->
            assertThat(
                    String.valueOf(rubric.scenario(id).raw().get("load")).replaceAll("\\s+", " "))
                .as(id)
                .contains(p.prose()));
  }

  private static String readRaw() {
    try {
      return java.nio.file.Files.readString(Path.of("rubric.yaml")).replaceAll("\\s+", " ");
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }
}
