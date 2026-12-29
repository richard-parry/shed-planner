package com.shedplanner.planner.service;

import java.util.Optional;

/** Positioned wall opening (door or window) using millimetres measured from the left corner. */
public record ShedOpening(
    String id,
    OpeningKind kind,
    WallFace wall,
    int offsetFromLeftMm,
    int widthMm,
    int heightMm,
    int sillHeightMm,
    String style) {

  private static final int MIN_PARTS = 5;
  private static final int WINDOW_KEY_LENGTH = 10;

  public enum OpeningKind {
    DOOR,
    WINDOW
  }

  /**
   * Indicates whether this opening represents a door.
   *
   * <p>Compares {@code kind} against {@link OpeningKind#DOOR}.
   *
   * @return {@code true} when {@code kind} is {@link OpeningKind#DOOR}
   */
  public boolean isDoor() {
    return kind == OpeningKind.DOOR;
  }

  /**
   * Indicates whether this opening represents a window.
   *
   * <p>Compares {@code kind} against {@link OpeningKind#WINDOW}.
   *
   * @return {@code true} when {@code kind} is {@link OpeningKind#WINDOW}
   */
  public boolean isWindow() {
    return kind == OpeningKind.WINDOW;
  }

  /**
   * Computes the rectangular area of this opening in square metres.
   *
   * <p>Converts {@code widthMm} and {@code heightMm} from millimetres to metres by dividing each by
   * {@code 1000.0} and multiplying the results.
   *
   * @return opening area in square metres
   */
  public double areaM2() {
    return widthMm / 1000.0 * heightMm / 1000.0;
  }

  /**
   * Serializes this opening into the pipe-delimited parameter string stored in project parameters.
   *
   * <p>Formats {@code wall.name()|offsetFromLeftMm|widthMm|heightMm|sillHeightMm} matching the
   * format parsed by {@link #parseParameter(String, String, ShedDoorType, ShedWindowType)}.
   *
   * @return pipe-delimited parameter value string
   */
  public String toParameterValue() {
    return wall.name()
        + "|"
        + offsetFromLeftMm
        + "|"
        + widthMm
        + "|"
        + heightMm
        + "|"
        + sillHeightMm;
  }

  /**
   * Parses a persisted {@code opening_d1} or {@code opening_w<n>} parameter entry into a {@link
   * ShedOpening}.
   *
   * <p>Validates that {@code key} and {@code value} are non-blank, matches {@code "opening_d1"} or
   * a 10-character {@code "opening_w*"} key, splits {@code value} on {@code "|"} requiring at least
   * {@code MIN_PARTS} fields, parses the {@link WallFace} via {@code parseWallFace}, and delegates
   * integer field parsing to {@code buildOpening}.
   *
   * @param key parameter key (such as {@code "opening_d1"} or {@code "opening_w1"})
   * @param value pipe-delimited opening specification string
   * @param doorType door style used to populate {@code style} when the opening is a door
   * @param windowType window style used to populate {@code style} when the opening is a window
   * @return parsed {@link ShedOpening}, or {@link Optional#empty()} if invalid or unrecognized
   */
  public static Optional<ShedOpening> parseParameter(
      String key, String value, ShedDoorType doorType, ShedWindowType windowType) {
    if (isBlank(key) || isBlank(value)) {
      return Optional.empty();
    }
    String lowerKey = UkPlanningInputs.normalizeAsciiLower(key);
    boolean isDoor = "opening_d1".equals(lowerKey);
    boolean isWindow = lowerKey.startsWith("opening_w") && lowerKey.length() == WINDOW_KEY_LENGTH;
    if (!isDoor && !isWindow) {
      return Optional.empty();
    }
    String[] parts = value.trim().split("\\|");
    WallFace wall = parts.length >= MIN_PARTS ? parseWallFace(parts[0]) : null;
    if (wall == null) {
      return Optional.empty();
    }
    return buildOpening(lowerKey, isDoor, wall, parts, doorType, windowType);
  }

  /**
   * Parses the integer dimension fields from a split opening parameter string and builds a {@link
   * ShedOpening}.
   *
   * <p>Parses {@code parts[1..4]} as trimmed integers for offset, width, height, and sill height in
   * millimetres, derives the opening ID ({@code "D1"} or {@code "W" + lowerKey.charAt(9)}) and
   * style label from {@code doorType} or {@code windowType}, and returns {@link Optional#empty()}
   * if any numeric field fails {@link Integer#parseInt(String)}.
   *
   * @param lowerKey lower-cased opening parameter key
   * @param isDoor {@code true} for door opening {@code D1}, {@code false} for a window
   * @param wall parsed target {@link WallFace}
   * @param parts pipe-split parameter segments (at least 5 elements)
   * @param doorType door type providing the door style label
   * @param windowType window type providing the window style label
   * @return populated {@link ShedOpening}, or {@link Optional#empty()} on numeric parse error
   */
  private static Optional<ShedOpening> buildOpening(
      String lowerKey,
      boolean isDoor,
      WallFace wall,
      String[] parts,
      ShedDoorType doorType,
      ShedWindowType windowType) {
    try {
      int offsetMm = Integer.parseInt(parts[1].trim());
      int widthMm = Integer.parseInt(parts[2].trim());
      int heightMm = Integer.parseInt(parts[3].trim());
      int sillMm = Integer.parseInt(parts[4].trim());
      String id = isDoor ? "D1" : "W" + lowerKey.charAt(9);
      String style = isDoor ? doorType.label() : windowType.label();
      return Optional.of(
          new ShedOpening(
              id,
              isDoor ? OpeningKind.DOOR : OpeningKind.WINDOW,
              wall,
              offsetMm,
              widthMm,
              heightMm,
              sillMm,
              style));
    } catch (NumberFormatException ex) {
      return Optional.empty();
    }
  }

  /**
   * Checks whether a string is {@code null} or contains only whitespace.
   *
   * <p>Evaluates {@code raw == null || raw.isBlank()}.
   *
   * @param raw candidate string to check
   * @return {@code true} if {@code raw} is {@code null} or blank
   */
  private static boolean isBlank(String raw) {
    return raw == null || raw.isBlank();
  }

  /**
   * Parses a wall face identifier string into a {@link WallFace} enum constant.
   *
   * <p>Returns {@code null} when {@code raw} is {@code null} or blank; otherwise normalizes via
   * {@code UkPlanningInputs.normalizeAsciiLower} and maps {@code "front"}, {@code "back"}, {@code
   * "left_side"}/{@code "left"}, and {@code "right_side"}/{@code "right"}, returning {@code null}
   * for unknown tokens.
   *
   * @param raw raw wall face name
   * @return matching {@link WallFace}, or {@code null} if unrecognized
   */
  static WallFace parseWallFace(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return switch (lower) {
      case "front" -> WallFace.FRONT;
      case "back" -> WallFace.BACK;
      case "left_side", "left" -> WallFace.LEFT_SIDE;
      case "right_side", "right" -> WallFace.RIGHT_SIDE;
      default -> null;
    };
  }
}
