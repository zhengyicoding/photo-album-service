package com.example.album.chaos.load;

/** Endpoint classes of the standard mix (definitions.standard_mix.weights). */
public enum Op {
  ALBUM_GET("album_get"),
  ALBUM_LIST("album_list"),
  ALBUM_CREATE("album_create"),
  SMALL_UPLOAD("small_upload"),
  LARGE_UPLOAD("large_upload");

  private final String key;

  Op(String key) {
    this.key = key;
  }

  public String key() {
    return key;
  }

  public static Op of(String key) {
    for (Op op : values()) {
      if (op.key.equals(key)) {
        return op;
      }
    }
    throw new IllegalArgumentException(key);
  }
}
