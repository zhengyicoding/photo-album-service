package com.example.album.chaos.infra;

import com.google.errorprone.annotations.FormatMethod;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Harness progress output. Plain stdout instead of SLF4J: embedded Gatling stops the Logback
 * context when a run ends, which would silently drop every later log line.
 */
public final class Out {

  private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss'Z'");

  private Out() {}

  @FormatMethod
  public static void info(String format, Object... args) {
    System.out.println(
        LocalTime.now(ZoneOffset.UTC).format(TIME)
            + " "
            + String.format(java.util.Locale.ROOT, format, args));
  }
}
