package com.example.album.photo;

import java.util.Arrays;
import java.util.Optional;

/**
 * Supported image formats, recognized by their leading "magic" bytes rather than the client's
 * declared Content-Type, so a text file labelled {@code image/png} is still rejected.
 */
public enum ImageType {
  JPEG("image/jpeg"),
  PNG("image/png"),
  GIF("image/gif"),
  WEBP("image/webp");

  /** Bytes needed to recognize every supported format. */
  public static final int HEADER_LENGTH = 12;

  private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
  private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
  private static final byte[] GIF87 = {'G', 'I', 'F', '8', '7', 'a'};
  private static final byte[] GIF89 = {'G', 'I', 'F', '8', '9', 'a'};
  private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
  private static final byte[] WEBP_TAG = {'W', 'E', 'B', 'P'};

  private final String mimeType;

  ImageType(String mimeType) {
    this.mimeType = mimeType;
  }

  public String mimeType() {
    return mimeType;
  }

  /** Detects the format from the first bytes of a file (fewer bytes than needed is fine). */
  public static Optional<ImageType> detect(byte[] header) {
    if (startsWith(header, 0, JPEG_MAGIC)) {
      return Optional.of(JPEG);
    }
    if (startsWith(header, 0, PNG_MAGIC)) {
      return Optional.of(PNG);
    }
    if (startsWith(header, 0, GIF87) || startsWith(header, 0, GIF89)) {
      return Optional.of(GIF);
    }
    if (startsWith(header, 0, RIFF) && startsWith(header, 8, WEBP_TAG)) {
      return Optional.of(WEBP);
    }
    return Optional.empty();
  }

  private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
    return data.length >= offset + prefix.length
        && Arrays.equals(data, offset, offset + prefix.length, prefix, 0, prefix.length);
  }
}
