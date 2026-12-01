package com.example.album.chaos.load;

import java.util.Arrays;
import java.util.SplittableRandom;

/** Upload bodies: a PNG signature followed by bytes from one shared seeded buffer. */
public final class Images {

  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
  private static final byte[] BUFFER = new byte[(int) (10L * 1024 * 1024 + 1024)];

  static {
    new SplittableRandom(20261201).nextBytes(BUFFER);
    System.arraycopy(PNG, 0, BUFFER, 0, PNG.length);
  }

  private Images() {}

  /** A valid-looking PNG of exactly {@code size} bytes (size ≥ 8). */
  public static byte[] png(long size) {
    return Arrays.copyOf(BUFFER, (int) size);
  }
}
