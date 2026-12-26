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

  public boolean isDoor() {
    return kind == OpeningKind.DOOR;
  }

  public boolean isWindow() {
    return kind == OpeningKind.WINDOW;
  }

  public double areaM2() {
    return widthMm / 1000.0 * heightMm / 1000.0;
  }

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

  private static boolean isBlank(String raw) {
    return raw == null || raw.isBlank();
  }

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
