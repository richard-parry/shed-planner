package com.shedplanner.jsf.web;

import java.util.List;
import java.util.Locale;

/** Pure helper determining double-door wall eligibility, normalization, and user-facing hints. */
final class DoorOptionSupport {

  static final double MIN_DOUBLE_DOOR_WALL_M = 2.1;
  static final String SINGLE_DOOR = "Single Door";
  static final String DOUBLE_DOOR = "Double Doors";
  static final String STABLE_DOOR = "Stable Door";
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';

  private DoorOptionSupport() {}

  static double resolveDoorWallMeters(
      String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    double widthM =
        ShedFormOptions.parseDimension(
            widthRaw,
            ShedFormOptions.DEFAULT_WIDTH_M,
            ShedFormOptions.MIN_DIMENSION_M,
            ShedFormOptions.MAX_WIDTH_M);
    double lengthM =
        ShedFormOptions.parseDimension(
            lengthRaw,
            ShedFormOptions.DEFAULT_LENGTH_M,
            ShedFormOptions.MIN_DIMENSION_M,
            ShedFormOptions.MAX_LENGTH_M);
    boolean frontOnLength = toAsciiLower(frontWall).contains("length");
    boolean doorOnSide = isDoorOnSide(doorPlacement);
    if (doorOnSide) {
      return frontOnLength ? widthM : lengthM;
    }
    return frontOnLength ? lengthM : widthM;
  }

  static boolean isDoubleDoorAllowed(
      String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    return resolveDoorWallMeters(widthRaw, lengthRaw, frontWall, doorPlacement)
        >= MIN_DOUBLE_DOOR_WALL_M;
  }

  static List<String> availableDoorTypes(
      String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    if (isDoubleDoorAllowed(widthRaw, lengthRaw, frontWall, doorPlacement)) {
      return List.of(SINGLE_DOOR, DOUBLE_DOOR, STABLE_DOOR);
    }
    return List.of(SINGLE_DOOR, STABLE_DOOR);
  }

  static String formatDoorWallHint(
      String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    double wallM = resolveDoorWallMeters(widthRaw, lengthRaw, frontWall, doorPlacement);
    if (wallM >= MIN_DOUBLE_DOOR_WALL_M) {
      return String.format(
          Locale.ROOT,
          "Selected wall (%.2fm) fits Single Door (0.85m), Stable Door (0.85m), or Double Doors"
              + " (1.5m).",
          wallM);
    }
    return String.format(
        Locale.ROOT,
        "Single or Stable door (0.85m) only — Double Doors require a >= 2.1m wall (selected wall is"
            + " %.2fm).",
        wallM);
  }

  static String normalizeDoorType(String raw) {
    String lower = toAsciiLower(raw);
    if (lower.contains("double")) {
      return DOUBLE_DOOR;
    }
    if (lower.contains("stable")) {
      return STABLE_DOOR;
    }
    return lower.contains("single") ? SINGLE_DOOR : "";
  }

  private static boolean isDoorOnSide(String doorPlacement) {
    String lower = toAsciiLower(doorPlacement);
    return lower.contains("left side") || lower.contains("right side");
  }

  static boolean equalsAsciiIgnoreCase(String left, String right) {
    return toAsciiLower(left).equals(toAsciiLower(right));
  }

  static String toAsciiUpper(String raw) {
    if (raw == null || raw.isBlank()) {
      return "";
    }
    String trimmed = raw.trim();
    StringBuilder sb = new StringBuilder(trimmed.length());
    for (int i = 0; i < trimmed.length(); i++) {
      char c = trimmed.charAt(i);
      sb.append(c >= 'a' && c <= 'z' ? (char) (c - ASCII_CASE_OFFSET) : c);
    }
    return sb.toString();
  }

  static String toAsciiLower(String raw) {
    if (raw == null || raw.isBlank()) {
      return "";
    }
    String trimmed = raw.trim();
    StringBuilder sb = new StringBuilder(trimmed.length());
    for (int i = 0; i < trimmed.length(); i++) {
      char c = trimmed.charAt(i);
      sb.append(c >= 'A' && c <= 'Z' ? (char) (c + ASCII_CASE_OFFSET) : c);
    }
    return sb.toString();
  }
}
