package com.example.album.chaos.infra;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs {@code docker compose} against the chaos stack (compose.yaml + the chaos override). */
public final class Compose {

  /** Output and exit code of one command. */
  public record Result(int exitCode, String output) {}

  private final Path repoRoot;
  private final List<String> files;

  public Compose(Path repoRoot, List<String> files) {
    this.repoRoot = repoRoot;
    this.files = List.copyOf(files);
  }

  public static Compose chaosStack(Path repoRoot) {
    return new Compose(repoRoot, List.of("compose.yaml", "docker/docker-compose.chaos.yml"));
  }

  public Result run(Duration timeout, String... args) {
    List<String> cmd = new ArrayList<>(List.of("docker", "compose"));
    for (String f : files) {
      cmd.add("-f");
      cmd.add(f);
    }
    cmd.addAll(List.of("--profile", "app"));
    cmd.addAll(List.of(args));
    return exec(repoRoot, timeout, cmd);
  }

  public static Result exec(Path dir, Duration timeout, List<String> cmd) {
    try {
      Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
      if (!p.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
        p.destroyForcibly();
        return new Result(-1, "timed out: " + String.join(" ", cmd));
      }
      return new Result(
          p.exitValue(), new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return new Result(-1, "interrupted");
    }
  }

  public Path repoRoot() {
    return repoRoot;
  }
}
