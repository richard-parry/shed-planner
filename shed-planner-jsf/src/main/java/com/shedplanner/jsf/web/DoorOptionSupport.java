package com.shedplanner.jsf.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure helper determining door-type wall eligibility, normalization, and user-facing hints. */
@SuppressWarnings("PMD.TooManyMethods")
final class DoorOptionSupport {

  static final double MIN_UPVC_SINGLE_WALL_M = 1.4;
  static final double MIN_DOUBLE_DOOR_WALL_M = 2.1;
  static final double MIN_BIFOLD_2400_WALL_M = 2.9;
  static final double MIN_BIFOLD_3000_WALL_M = 3.5;

  static final String SINGLE_DOOR = "Single Door";
  static final String DOUBLE_DOOR = "Double Doors";
  static final String STABLE_DOOR = "Stable Door";
  static final String UPVC_SINGLE = "uPVC Single Door";
  static final String FRENCH_TIMBER = "Double French Doors (Timber)";
  static final String FRENCH_UPVC = "uPVC Double French Doors";
  static final String BIFOLD_2400 = "uPVC Bi-Fold Doors (2.4m Full Opening)";
  static final String BIFOLD_3000 = "uPVC Bi-Fold Doors (3.0m Wide Full Opening)";

  private static final int ASCII_CASE_OFFSET = 'a' - 'A';
  private static final List<DoorRule> DEGRADE_ORDER =
      List.of(
          new DoorRule(BIFOLD_3000, MIN_BIFOLD_3000_WALL_M),
          new DoorRule(BIFOLD_2400, MIN_BIFOLD_2400_WALL_M),
          new DoorRule(FRENCH_UPVC, MIN_DOUBLE_DOOR_WALL_M),
          new DoorRule(UPVC_SINGLE, MIN_UPVC_SINGLE_WALL_M));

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
    double wallM = resolveDoorWallMeters(widthRaw, lengthRaw, frontWall, doorPlacement);
    List<String> options = new ArrayList<>();
    options.add(SINGLE_DOOR);
    if (wallM >= MIN_DOUBLE_DOOR_WALL_M) {
      options.add(DOUBLE_DOOR);
    }
    options.add(STABLE_DOOR);
    if (wallM >= MIN_UPVC_SINGLE_WALL_M) {
      options.add(UPVC_SINGLE);
    }
    if (wallM >= MIN_DOUBLE_DOOR_WALL_M) {
      options.add(FRENCH_TIMBER);
      options.add(FRENCH_UPVC);
    }
    if (wallM >= MIN_BIFOLD_2400_WALL_M) {
      options.add(BIFOLD_2400);
    }
    if (wallM >= MIN_BIFOLD_3000_WALL_M) {
      options.add(BIFOLD_3000);
    }
    return List.copyOf(options);
  }

  static String formatDoorWallHint(
      String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    double wallM = resolveDoorWallMeters(widthRaw, lengthRaw, frontWall, doorPlacement);
    if (wallM >= MIN_BIFOLD_3000_WALL_M) {
      return String.format(
          Locale.ROOT,
          "Selected wall (%.2fm) fits all doors including 2.4m and 3.0m full-opening uPVC Bi-Fold"
              + " doors, French doors, uPVC Single, and timber doors.",
          wallM);
    }
    if (wallM >= MIN_BIFOLD_2400_WALL_M) {
      return String.format(
          Locale.ROOT,
          "Selected wall (%.2fm) fits Single, Stable, uPVC Single, Double/French (1.5m), and 2.4m"
              + " uPVC Bi-Fold doors (3.0m Bi-Fold requires >= 3.5m).",
          wallM);
    }
    if (wallM >= MIN_DOUBLE_DOOR_WALL_M) {
      return String.format(
          Locale.ROOT,
          "Selected wall (%.2fm) fits Single Door (0.85m), Stable Door (0.85m), uPVC Single"
              + " (0.92m), Double Doors (1.5m), or Double French Doors (1.5m).",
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
    if (isBiFoldKeyword(lower)) {
      return isWideBiFoldKeyword(lower) ? BIFOLD_3000 : BIFOLD_2400;
    }
    boolean mentionsUpvc = lower.contains("upvc") || lower.contains("pvc");
    if (lower.contains("french")) {
      return mentionsUpvc ? FRENCH_UPVC : FRENCH_TIMBER;
    }
    if (mentionsUpvc) {
      return lower.contains("double") ? FRENCH_UPVC : UPVC_SINGLE;
    }
    return normalizeTimberDoor(lower);
  }

  private static boolean isBiFoldKeyword(String lower) {
    return lower.contains("bi-fold") || lower.contains("bifold") || lower.contains("full opening");
  }

  private static boolean isWideBiFoldKeyword(String lower) {
    return lower.contains("3.0") || lower.contains("3000") || lower.contains("4-panel");
  }

  private static String normalizeTimberDoor(String lower) {
    if (lower.contains("double")) {
      return DOUBLE_DOOR;
    }
    if (lower.contains("stable")) {
      return STABLE_DOOR;
    }
    return lower.contains("single") ? SINGLE_DOOR : "";
  }

  static String degradeDoorTypeIfNeeded(
      String doorType, String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    double wallM = resolveDoorWallMeters(widthRaw, lengthRaw, frontWall, doorPlacement);
    if (DOUBLE_DOOR.equals(doorType) || FRENCH_TIMBER.equals(doorType)) {
      return wallM >= MIN_DOUBLE_DOOR_WALL_M ? doorType : SINGLE_DOOR;
    }
    int idx = findDegradeIndex(doorType);
    if (idx < 0 || wallM >= DEGRADE_ORDER.get(idx).minWallM()) {
      return doorType;
    }
    return degradeFromWide(idx + 1, wallM);
  }

  private static int findDegradeIndex(String doorType) {
    for (int i = 0; i < DEGRADE_ORDER.size(); i++) {
      if (DEGRADE_ORDER.get(i).type().equals(doorType)) {
        return i;
      }
    }
    return -1;
  }

  static int defaultRoughWidthMm(String doorType) {
    if (BIFOLD_3000.equals(doorType)) {
      return 3020;
    }
    if (BIFOLD_2400.equals(doorType)) {
      return 2420;
    }
    if (FRENCH_UPVC.equals(doorType)) {
      return 1520;
    }
    if (DOUBLE_DOOR.equals(doorType) || FRENCH_TIMBER.equals(doorType)) {
      return 1500;
    }
    return UPVC_SINGLE.equals(doorType) ? 920 : 850;
  }

  static int defaultRoughHeightMm(String doorType) {
    return UPVC_SINGLE.equals(doorType)
            || FRENCH_TIMBER.equals(doorType)
            || FRENCH_UPVC.equals(doorType)
            || BIFOLD_2400.equals(doorType)
            || BIFOLD_3000.equals(doorType)
        ? 1950
        : 1900;
  }

  private static String degradeFromWide(int startIdx, double wallM) {
    for (int i = startIdx; i < DEGRADE_ORDER.size(); i++) {
      if (wallM >= DEGRADE_ORDER.get(i).minWallM()) {
        return DEGRADE_ORDER.get(i).type();
      }
    }
    return SINGLE_DOOR;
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

  private record DoorRule(String type, double minWallM) {}
}
