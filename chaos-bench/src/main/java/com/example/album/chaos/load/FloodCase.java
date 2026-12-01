package com.example.album.chaos.load;

/** F8 bad-input cases (scenarios.F8.fault.flood_cases), cycled in order. */
public enum FloodCase {
  MALFORMED_JSON("malformed_json"),
  MISSING_FIELDS("missing_fields"),
  WRONG_JSON_TYPES("wrong_json_types"),
  WRONG_CONTENT_TYPE("wrong_content_type"),
  EMPTY_IMAGE("empty_image"),
  NOT_AN_IMAGE("not_an_image"),
  MISSING_IMAGE_PART("missing_image_part"),
  UNKNOWN_ALBUM_IDS("unknown_album_ids"),
  UNKNOWN_PHOTO_IDS("unknown_photo_ids"),
  NON_NUMERIC_IDS("non_numeric_ids"),
  UNSUPPORTED_METHOD("unsupported_method"),
  // Sent by its own capped scenario (oversized_file is capped at 1 rps).
  OVERSIZED_FILE("oversized_file");

  /** Cases cycled by the main flood scenario (all but the capped one). */
  public static final java.util.List<FloodCase> CYCLED =
      java.util.List.of(
          MALFORMED_JSON,
          MISSING_FIELDS,
          WRONG_JSON_TYPES,
          WRONG_CONTENT_TYPE,
          EMPTY_IMAGE,
          NOT_AN_IMAGE,
          MISSING_IMAGE_PART,
          UNKNOWN_ALBUM_IDS,
          UNKNOWN_PHOTO_IDS,
          NON_NUMERIC_IDS,
          UNSUPPORTED_METHOD);

  /** An album id that never exists (ids are far below this). */
  public static final long UNKNOWN_ID = 9_000_000_000_000L;

  private final String key;

  FloodCase(String key) {
    this.key = key;
  }

  public String key() {
    return key;
  }
}
