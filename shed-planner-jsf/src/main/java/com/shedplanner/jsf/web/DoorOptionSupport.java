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

  /**
   * Resolves the length in metres of the wall where the shed door will be placed.
   *
   * <p>Used to determine door-type eligibility, degradation rules, and wall-fit hints based on the
   * shed footprint and door orientation.
   *
   * <p>Implementation: parses {@code widthRaw} and {@code lengthRaw} via {@link
   * ShedFormOptions#parseDimension(String, double, double, double)} with their respective defaults
   * and bounds. Checks whether {@code frontWall} contains {@code "length"} and whether {@code
   * doorPlacement} targets a side wall via {@link #isDoorOnSide(String)}, returning {@code widthM}
   * or {@code lengthM} according to whether the door sits on the front/back wall or a side wall.
   *
   * @param widthRaw raw width dimension string
   * @param lengthRaw raw length dimension string
   * @param frontWall selected front-wall orientation (for example {@code "Width"} or {@code
   *     "Length"})
   * @param doorPlacement selected door placement description
   * @return resolved length in metres of the wall hosting the door
   */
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

  /**
   * Checks whether double-width timber or French doors fit on the selected door wall.
   *
   * <p>Used by form beans and UI components to gate double-door availability.
   *
   * <p>Implementation: computes the door wall length via {@link #resolveDoorWallMeters(String,
   * String, String, String)} and verifies it is at least {@link #MIN_DOUBLE_DOOR_WALL_M} (2.1m).
   *
   * @param widthRaw raw width dimension string
   * @param lengthRaw raw length dimension string
   * @param frontWall selected front-wall orientation
   * @param doorPlacement selected door placement description
   * @return {@code true} if the target wall is at least {@link #MIN_DOUBLE_DOOR_WALL_M} metres
   */
  static boolean isDoubleDoorAllowed(
      String widthRaw, String lengthRaw, String frontWall, String doorPlacement) {
    return resolveDoorWallMeters(widthRaw, lengthRaw, frontWall, doorPlacement)
        >= MIN_DOUBLE_DOOR_WALL_M;
  }

  /**
   * Returns the ordered, immutable list of door types that fit on the resolved door wall.
   *
   * <p>Used to populate door-type selector options dynamically as dimensions or placements change.
   *
   * <p>Implementation: resolves the door wall length via {@link #resolveDoorWallMeters(String,
   * String, String, String)}, always includes {@link #SINGLE_DOOR} and {@link #STABLE_DOOR}, and
   * conditionally appends {@link #DOUBLE_DOOR}, {@link #UPVC_SINGLE}, {@link #FRENCH_TIMBER},
   * {@link #FRENCH_UPVC}, {@link #BIFOLD_2400}, and {@link #BIFOLD_3000} as {@code wallM} meets
   * each minimum threshold ({@code 1.4m}, {@code 2.1m}, {@code 2.9m}, {@code 3.5m}).
   *
   * @param widthRaw raw width dimension string
   * @param lengthRaw raw length dimension string
   * @param frontWall selected front-wall orientation
   * @param doorPlacement selected door placement description
   * @return immutable list of eligible door-type labels
   */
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

  /**
   * Builds a user-facing explanatory hint describing which door types fit the selected wall.
   *
   * <p>Used to display contextual sizing guidance below the door-type selector in the JSF form.
   *
   * <p>Implementation: computes {@code wallM} via {@link #resolveDoorWallMeters(String, String,
   * String, String)} and formats one of four threshold-tiered messages using {@code Locale.ROOT}
   * depending on whether {@code wallM} reaches {@link #MIN_BIFOLD_3000_WALL_M}, {@link
   * #MIN_BIFOLD_2400_WALL_M}, {@link #MIN_DOUBLE_DOOR_WALL_M}, or falls below {@code 2.1m}.
   *
   * @param widthRaw raw width dimension string
   * @param lengthRaw raw length dimension string
   * @param frontWall selected front-wall orientation
   * @param doorPlacement selected door placement description
   * @return formatted hint sentence showing the resolved wall width and supported door options
   */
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

  /**
   * Normalizes arbitrary or legacy door-type labels to canonical {@code DoorOptionSupport}
   * constants.
   *
   * <p>Used when loading saved project parameters or setting door types from external inputs.
   *
   * <p>Implementation: converts {@code raw} to lowercase ASCII via {@link #toAsciiLower(String)},
   * checks bi-fold keywords via {@link #isBiFoldKeyword(String)} and {@link
   * #isWideBiFoldKeyword(String)}, detects {@code "upvc"}/{@code "pvc"} and {@code "french"}
   * modifiers to distinguish uPVC vs. timber French/single variants, and delegates remaining timber
   * names to {@link #normalizeTimberDoor(String)}.
   *
   * @param raw raw door-type label from form state or persisted parameters
   * @return canonical door-type constant, or an empty string if unrecognized
   */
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

  /**
   * Checks whether a lowercased door-type string refers to a bi-fold door.
   *
   * <p>Used by {@link #normalizeDoorType(String)} to route bi-fold labels before checking other
   * keywords.
   *
   * <p>Implementation: matches substrings {@code "bi-fold"}, {@code "bifold"}, or {@code "full
   * opening"}.
   *
   * @param lower lowercased, trimmed door-type text
   * @return {@code true} if any bi-fold keyword is present
   */
  private static boolean isBiFoldKeyword(String lower) {
    return lower.contains("bi-fold") || lower.contains("bifold") || lower.contains("full opening");
  }

  /**
   * Checks whether a lowercased bi-fold door string indicates the 3.0m wide 4-panel variant.
   *
   * <p>Used by {@link #normalizeDoorType(String)} to choose between {@link #BIFOLD_3000} and {@link
   * #BIFOLD_2400}.
   *
   * <p>Implementation: matches substrings {@code "3.0"}, {@code "3000"}, or {@code "4-panel"}.
   *
   * @param lower lowercased, trimmed door-type text
   * @return {@code true} if the wide 3.0m bi-fold variant is indicated
   */
  private static boolean isWideBiFoldKeyword(String lower) {
    return lower.contains("3.0") || lower.contains("3000") || lower.contains("4-panel");
  }

  /**
   * Normalizes non-uPVC, non-French timber door labels to canonical constants.
   *
   * <p>Used as the final fallback branch of {@link #normalizeDoorType(String)}.
   *
   * <p>Implementation: returns {@link #DOUBLE_DOOR} if {@code lower} contains {@code "double"},
   * {@link #STABLE_DOOR} if it contains {@code "stable"}, {@link #SINGLE_DOOR} if it contains
   * {@code "single"}, or an empty string otherwise.
   *
   * @param lower lowercased, trimmed door-type text
   * @return canonical timber door constant, or {@code ""} if none matches
   */
  private static String normalizeTimberDoor(String lower) {
    if (lower.contains("double")) {
      return DOUBLE_DOOR;
    }
    if (lower.contains("stable")) {
      return STABLE_DOOR;
    }
    return lower.contains("single") ? SINGLE_DOOR : "";
  }

  /**
   * Downgrades a selected door type to a narrower compatible option if the current wall is too
   * short.
   *
   * <p>Used when building project submission parameters after wall dimensions or door placement may
   * have shrunk.
   *
   * <p>Implementation: resolves {@code wallM} via {@link #resolveDoorWallMeters(String, String,
   * String, String)}. Keeps {@link #DOUBLE_DOOR} or {@link #FRENCH_TIMBER} when {@code wallM >=
   * 2.1m}, otherwise falls back to {@link #SINGLE_DOOR}. For uPVC/bi-fold types in {@link
   * #DEGRADE_ORDER}, looks up the current rule index via {@link #findDegradeIndex(String)} and, if
   * {@code wallM} is below its minimum, delegates to {@link #degradeFromWide(int, double)} starting
   * at the next narrower option.
   *
   * @param doorType currently selected canonical door type
   * @param widthRaw raw width dimension string
   * @param lengthRaw raw length dimension string
   * @param frontWall selected front-wall orientation
   * @param doorPlacement selected door placement description
   * @return {@code doorType} if it fits, or the widest compatible fallback door type
   */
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

  /**
   * Locates the index of a door type within {@link #DEGRADE_ORDER}.
   *
   * <p>Used by {@link #degradeDoorTypeIfNeeded(String, String, String, String, String)} to find the
   * starting position for progressive width degradation.
   *
   * <p>Implementation: performs a linear scan over {@link #DEGRADE_ORDER} comparing {@code
   * DoorRule.type()} with {@code doorType}.
   *
   * @param doorType canonical door-type label
   * @return zero-based index in {@link #DEGRADE_ORDER}, or {@code -1} if not present
   */
  private static int findDegradeIndex(String doorType) {
    for (int i = 0; i < DEGRADE_ORDER.size(); i++) {
      if (DEGRADE_ORDER.get(i).type().equals(doorType)) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Returns the default rough-opening width in millimetres for a canonical door type.
   *
   * <p>Used when initializing a manual {@link ManualOpeningEntry} door card from the current auto
   * door selection.
   *
   * <p>Implementation: maps {@link #BIFOLD_3000} to {@code 3020}, {@link #BIFOLD_2400} to {@code
   * 2420}, {@link #FRENCH_UPVC} to {@code 1520}, {@link #DOUBLE_DOOR} and {@link #FRENCH_TIMBER} to
   * {@code 1500}, {@link #UPVC_SINGLE} to {@code 920}, and all other types (single/stable) to
   * {@code 850}.
   *
   * @param doorType canonical door-type label
   * @return default rough-opening width in millimetres
   */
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

  /**
   * Returns the default rough-opening height in millimetres for a canonical door type.
   *
   * <p>Used alongside {@link #defaultRoughWidthMm(String)} when seeding a manual door opening.
   *
   * <p>Implementation: returns {@code 1950} for {@link #UPVC_SINGLE}, {@link #FRENCH_TIMBER},
   * {@link #FRENCH_UPVC}, {@link #BIFOLD_2400}, and {@link #BIFOLD_3000}, and {@code 1900} for
   * standard timber single or double doors.
   *
   * @param doorType canonical door-type label
   * @return default rough-opening height in millimetres
   */
  static int defaultRoughHeightMm(String doorType) {
    return UPVC_SINGLE.equals(doorType)
            || FRENCH_TIMBER.equals(doorType)
            || FRENCH_UPVC.equals(doorType)
            || BIFOLD_2400.equals(doorType)
            || BIFOLD_3000.equals(doorType)
        ? 1950
        : 1900;
  }

  /**
   * Walks down {@link #DEGRADE_ORDER} from {@code startIdx} to find the first door rule that fits
   * {@code wallM}.
   *
   * <p>Used by {@link #degradeDoorTypeIfNeeded(String, String, String, String, String)} when a wide
   * uPVC or bi-fold door exceeds the available wall width.
   *
   * <p>Implementation: iterates from {@code startIdx} to the end of {@link #DEGRADE_ORDER} and
   * returns the first rule whose {@code minWallM()} is less than or equal to {@code wallM}, falling
   * back to {@link #SINGLE_DOOR} if none fits.
   *
   * @param startIdx inclusive starting index in {@link #DEGRADE_ORDER}
   * @param wallM available wall length in metres
   * @return first fitting door type in the degradation chain, or {@link #SINGLE_DOOR}
   */
  private static String degradeFromWide(int startIdx, double wallM) {
    for (int i = startIdx; i < DEGRADE_ORDER.size(); i++) {
      if (wallM >= DEGRADE_ORDER.get(i).minWallM()) {
        return DEGRADE_ORDER.get(i).type();
      }
    }
    return SINGLE_DOOR;
  }

  /**
   * Determines whether a door placement label refers to either side wall rather than the front or
   * back wall.
   *
   * <p>Used by {@link #resolveDoorWallMeters(String, String, String, String)} to pick the
   * perpendicular shed dimension.
   *
   * <p>Implementation: lowercases {@code doorPlacement} via {@link #toAsciiLower(String)} and
   * checks whether it contains {@code "left side"} or {@code "right side"}.
   *
   * @param doorPlacement door placement label
   * @return {@code true} if the door is placed on the left or right side wall
   */
  private static boolean isDoorOnSide(String doorPlacement) {
    String lower = toAsciiLower(doorPlacement);
    return lower.contains("left side") || lower.contains("right side");
  }

  /**
   * Compares two strings for equality ignoring ASCII case and surrounding whitespace.
   *
   * <p>Used across JSF form helpers to compare option labels and wall/mode codes reliably without
   * locale-specific case conversion issues.
   *
   * <p>Implementation: normalizes both {@code left} and {@code right} with {@link
   * #toAsciiLower(String)} (which treats {@code null}/blank as {@code ""}) and compares the results
   * with {@link String#equals(Object)}.
   *
   * @param left first string to compare (may be {@code null})
   * @param right second string to compare (may be {@code null})
   * @return {@code true} if the trimmed ASCII-lowercased strings are equal
   */
  static boolean equalsAsciiIgnoreCase(String left, String right) {
    return toAsciiLower(left).equals(toAsciiLower(right));
  }

  /**
   * Trims a string and converts ASCII lowercase letters to uppercase in a locale-independent way.
   *
   * <p>Used when serializing wall codes and identifiers into canonical uppercase tokens.
   *
   * <p>Implementation: returns {@code ""} for {@code null} or blank input; otherwise trims
   * whitespace and subtracts {@link #ASCII_CASE_OFFSET} from characters in {@code 'a'..'z'}.
   *
   * @param raw input string (may be {@code null})
   * @return trimmed ASCII-uppercase string, or {@code ""} when {@code raw} is {@code null} or blank
   */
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

  /**
   * Trims a string and converts ASCII uppercase letters to lowercase in a locale-independent way.
   *
   * <p>Used throughout JSF form helpers for case-insensitive keyword matching and parameter-key
   * formatting.
   *
   * <p>Implementation: returns {@code ""} for {@code null} or blank input; otherwise trims
   * whitespace and adds {@link #ASCII_CASE_OFFSET} to characters in {@code 'A'..'Z'}.
   *
   * @param raw input string (may be {@code null})
   * @return trimmed ASCII-lowercase string, or {@code ""} when {@code raw} is {@code null} or blank
   */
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
