package com.example.album.photo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ImageTypeTest {

  static byte[] bytes(int... values) {
    byte[] out = new byte[values.length];
    for (int i = 0; i < values.length; i++) {
      out[i] = (byte) values[i];
    }
    return out;
  }

  @Test
  void detectsSupportedFormatsByMagicBytes() {
    assertThat(ImageType.detect(bytes(0xFF, 0xD8, 0xFF, 0xE0))).contains(ImageType.JPEG);
    assertThat(ImageType.detect(bytes(0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0)))
        .contains(ImageType.PNG);
    assertThat(ImageType.detect("GIF89a...".getBytes(StandardCharsets.US_ASCII)))
        .contains(ImageType.GIF);
    assertThat(ImageType.detect("GIF87a".getBytes(StandardCharsets.US_ASCII)))
        .contains(ImageType.GIF);
    assertThat(ImageType.detect("RIFF\0\0\0\0WEBP".getBytes(StandardCharsets.US_ASCII)))
        .contains(ImageType.WEBP);
  }

  @Test
  void rejectsOtherContent() {
    assertThat(ImageType.detect("hello world!".getBytes(StandardCharsets.US_ASCII))).isEmpty();
    assertThat(ImageType.detect("RIFF\0\0\0\0WAVE".getBytes(StandardCharsets.US_ASCII))).isEmpty();
    assertThat(ImageType.detect(new byte[0])).isEmpty();
    assertThat(ImageType.detect(bytes(0xFF, 0xD8))).isEmpty();
  }
}
