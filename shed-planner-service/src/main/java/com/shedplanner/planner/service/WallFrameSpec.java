package com.shedplanner.planner.service;

import java.util.List;

/**
 * Pure geometry and opening layout helper computing per-wall dimensions, slope heights, stud
 * counts, door slots, and window positions for each of the four shed walls.
 */
record WallFrameSpec(
    WallFace face,
    double wallLengthMeters,
    int leftHeightMm,
    int rightHeightMm,
    int studCount,
    DoorSlot doorSlot,
    boolean doubleDoor,
    int windowCount,
    int leftTopY,
    int rightTopY) {

  static final int FRAME_LEFT_X = 46;
  static final int FRAME_RIGHT_X = 234;
  static final int FRAME_WIDTH_PX = FRAME_RIGHT_X - FRAME_LEFT_X;
  static final int FRAME_BOTTOM_Y = 102;
  private static final int HIGH_TOP_Y = 28;
  private static final int FLAT_LOW_TOP_Y = 34;
  private static final int PITCH_LOW_TOP_Y = 40;
  private static final int SINGLE_WINDOW = 1;
  private static final int MULTI_WINDOW_MIN = 2;

  enum DoorSlot {
    NONE,
    LEFT,
    CENTER,
    RIGHT
  }

  private record WallHeights(int leftMm, int rightMm, int leftTopY, int rightTopY) {}

  private record MonoPitchProfile(
      WallHeights front, WallHeights back, WallHeights left, WallHeights right) {
    /**
     * Looks up the precomputed {@code WallHeights} entry corresponding to the specified wall face.
     *
     * <p>Used by {@link #computeHeights} to map a mono-pitch shed's four wall height profiles
     * without duplicating switch logic.
     *
     * @param face target exterior wall face
     * @return {@code WallHeights} defining left/right millimetre heights and SVG top Y coordinates
     */
    WallHeights forFace(WallFace face) {
      return switch (face) {
        case FRONT -> front;
        case BACK -> back;
        case LEFT_SIDE -> left;
        case RIGHT_SIDE -> right;
      };
    }
  }

  /**
   * Computes the complete {@code WallFrameSpec} for a single wall face of a shed.
   *
   * <p>Used by wall-framing SVG renderers and BOM calculators. Resolves wall length from front vs.
   * side dimensions, calculates stud count as {@code ceil(wallLength / (studSpacingMm / 1000.0)) +
   * 1}, computes left/right heights via {@link #computeHeights}, resolves door slot via {@link
   * #doorSlotForFace}, detects wide double-door openings, and queries window count via {@link
   * #windowCountForFace}.
   *
   * @param params validated shed parameters
   * @param calc calculated shed dimensions including {@code wallHeightSpec}
   * @param face target wall face to build the spec for
   * @return populated {@code WallFrameSpec} for {@code face}
   */
  static WallFrameSpec forFace(ShedParameters params, ShedCalculationResult calc, WallFace face) {
    boolean frontOrBack = face == WallFace.FRONT || face == WallFace.BACK;
    double wallLength =
        frontOrBack ? params.frontWallLengthMeters() : params.sideWallLengthMeters();
    int studCount = (int) Math.ceil(wallLength / (params.studSpacingMm() / 1000.0)) + 1;
    WallHeights heights = computeHeights(params, calc, face);
    DoorSlot doorSlot = doorSlotForFace(params, face);
    boolean hasDoubleDoor = doorSlot != DoorSlot.NONE && params.isWideDoor();
    int windows = windowCountForFace(params, face);
    return new WallFrameSpec(
        face,
        wallLength,
        heights.leftMm(),
        heights.rightMm(),
        studCount,
        doorSlot,
        hasDoubleDoor,
        windows,
        heights.leftTopY(),
        heights.rightTopY());
  }

  /**
   * Returns the total number of windows configured across all four shed walls.
   *
   * <p>Delegates to {@code WallWindowLayout.totalWindowCount(params)}, accounting for manual
   * openings, explicit window counts, or legacy placement rules.
   *
   * @param params validated shed parameters
   * @return total window count across the shed
   */
  static int totalWindowCount(ShedParameters params) {
    return WallWindowLayout.totalWindowCount(params);
  }

  /**
   * Returns the number of windows assigned to a specific wall face.
   *
   * <p>Delegates to {@code WallWindowLayout.windowCountForFace(params, face)}.
   *
   * @param params validated shed parameters
   * @param face exterior wall face to query
   * @return number of windows on {@code face}
   */
  static int windowCountForFace(ShedParameters params, WallFace face) {
    return WallWindowLayout.windowCountForFace(params, face);
  }

  /**
   * Returns a human-readable summary of which walls contain windows.
   *
   * <p>Delegates to {@code WallWindowLayout.describeWindowPlacement(params)} for build notes and
   * material summaries.
   *
   * @param params validated shed parameters
   * @return placement description (e.g., {@code "Both Sides"}, {@code "Front & Left Side"}, or
   *     {@code "None"})
   */
  static String describeWindowPlacement(ShedParameters params) {
    return WallWindowLayout.describeWindowPlacement(params);
  }

  /**
   * Indicates whether this wall's top plate slopes from one end to the other.
   *
   * <p>Returns {@code true} when {@code leftHeightMm != rightHeightMm}, which occurs on gable/eaves
   * end walls or mono-pitch side walls running parallel to the roof slope.
   *
   * @return {@code true} if the wall height tapers across its length
   */
  boolean isTapered() {
    return leftHeightMm != rightHeightMm;
  }

  /**
   * Computes the interpolated SVG Y-coordinate of the wall top plate at horizontal pixel {@code x}.
   *
   * <p>Used when drawing studs and top plates on tapered walls. Returns {@code leftTopY} directly
   * for level walls, or linearly interpolates between {@code leftTopY} and {@code rightTopY} across
   * {@link #FRAME_WIDTH_PX} starting at {@link #FRAME_LEFT_X}.
   *
   * @param x horizontal SVG coordinate along the wall elevation
   * @return top-plate SVG Y-coordinate at {@code x}
   */
  int studTopY(int x) {
    if (leftTopY == rightTopY) {
      return leftTopY;
    }
    return leftTopY + (x - FRAME_LEFT_X) * (rightTopY - leftTopY) / FRAME_WIDTH_PX;
  }

  /**
   * Computes the horizontal SVG X-coordinates for rendering window openings along this wall face.
   *
   * <p>Returns an empty list when {@code windowCount <= 0}, delegates single-window placement to
   * {@link #singleWindowX()}, places a pair at {@code (68, 176)} or {@code (60, 184)} depending on
   * door presence for two windows, and evenly spaces 3–4 windows across {@code FRAME_WIDTH_PX - 36}
   * when {@code windowCount > 2}.
   *
   * @return immutable list of window center/anchor X-coordinates in SVG pixels
   */
  List<Integer> windowXs() {
    if (windowCount <= 0) {
      return List.of();
    }
    if (windowCount == SINGLE_WINDOW) {
      return List.of(singleWindowX());
    }
    if (windowCount == MULTI_WINDOW_MIN) {
      return doorSlot == DoorSlot.NONE ? List.of(68, 176) : List.of(60, 184);
    }
    int count = Math.min(4, windowCount);
    int span = FRAME_WIDTH_PX - 36;
    List<Integer> xs = new java.util.ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      xs.add(FRAME_LEFT_X + 6 + i * (span - 12) / (count - 1));
    }
    return List.copyOf(xs);
  }

  /**
   * Chooses the SVG X-coordinate for a single window on this wall so it avoids overlapping the
   * door.
   *
   * <p>Shifts the window to the right half when the door is {@code LEFT}, to the left half when the
   * door is {@code RIGHT} or {@code CENTER} (accounting for extra width when {@code doubleDoor} is
   * {@code true}), or centers it at {@code 122} when no door is present.
   *
   * @return SVG X-coordinate for the single window opening
   */
  private int singleWindowX() {
    return switch (doorSlot) {
      case LEFT -> doubleDoor ? 180 : 174;
      case RIGHT -> doubleDoor ? 60 : 64;
      case CENTER -> doubleDoor ? 56 : 62;
      case NONE -> 122;
    };
  }

  /**
   * Formats a compact label summarizing the door and window openings on this wall for diagram
   * subtitles.
   *
   * <p>Combines {@code "Door"} or {@code "Double Door"} with {@code "<N> Win"} when both exist,
   * returns either label alone when only one is present, or returns {@code "Solid"} for blank
   * walls.
   *
   * @return short summary string (e.g., {@code "Double Door & 2 Win"} or {@code "Solid"})
   */
  String openingsSummary() {
    boolean hasDoor = doorSlot != DoorSlot.NONE;
    String doorLabel = doubleDoor ? "Double Door" : "Door";
    if (hasDoor && windowCount > 0) {
      return doorLabel + " & " + windowCount + " Win";
    }
    if (hasDoor) {
      return doorLabel;
    }
    return windowCount > 0 ? windowCount + " Win" : "Solid";
  }

  /**
   * Determines which horizontal slot (if any) holds the shed's door on the specified wall face.
   *
   * <p>Returns {@code DoorSlot.NONE} if the wall is blocked by lean-to configuration. For {@code
   * WallFace.FRONT}, falls back to {@code DoorSlot.CENTER} if the configured non-front door wall is
   * blocked, otherwise delegating to {@link #frontDoorSlot}. For non-front walls, places the door
   * at {@code DoorSlot.CENTER} when {@link #isSideOrBackDoor} matches.
   *
   * @param params validated shed parameters
   * @param face wall face being evaluated
   * @return resolved {@code DoorSlot} for {@code face}
   */
  private static DoorSlot doorSlotForFace(ShedParameters params, WallFace face) {
    if (params.isWallBlockedForOpenings(face)) {
      return DoorSlot.NONE;
    }
    if (face == WallFace.FRONT) {
      return isConfiguredDoorWallBlocked(params) ? DoorSlot.CENTER : frontDoorSlot(params);
    }
    return isSideOrBackDoor(params, face) ? DoorSlot.CENTER : DoorSlot.NONE;
  }

  /**
   * Checks whether the shed's door is configured on the given side or back wall face.
   *
   * <p>Switches on {@code face} to inspect {@code isDoorOnBack}, {@code isDoorOnLeftSide}, or
   * {@code isDoorOnRightSide}, returning {@code false} for {@code FRONT}.
   *
   * @param params validated shed parameters
   * @param face wall face to test
   * @return {@code true} if the door is placed on {@code face} (excluding front)
   */
  private static boolean isSideOrBackDoor(ShedParameters params, WallFace face) {
    return switch (face) {
      case BACK -> params.isDoorOnBack();
      case LEFT_SIDE -> params.isDoorOnLeftSide();
      case RIGHT_SIDE -> params.isDoorOnRightSide();
      default -> false;
    };
  }

  /**
   * Checks whether a door configured on the left side or back wall is blocked by a lean-to roof
   * attachment.
   *
   * <p>Used by {@link #doorSlotForFace} to relocate a blocked side/back door onto the front wall.
   * Compares {@code params.leanToBlockedWall()} with {@code isDoorOnLeftSide()} and {@code
   * isDoorOnBack()}.
   *
   * @param params validated shed parameters
   * @return {@code true} if the user's configured door wall is blocked by a lean-to wall
   */
  private static boolean isConfiguredDoorWallBlocked(ShedParameters params) {
    WallFace blocked = params.leanToBlockedWall();
    if (blocked == WallFace.LEFT_SIDE) {
      return params.isDoorOnLeftSide();
    }
    return blocked == WallFace.BACK && params.isDoorOnBack();
  }

  /**
   * Resolves the horizontal door slot on the front wall from the configured door placement.
   *
   * <p>Returns {@code LEFT} or {@code RIGHT} for offset front placements, {@code CENTER} for
   * standard front placement, or {@code NONE} if the door is not on the front wall.
   *
   * @param params validated shed parameters
   * @return front-wall {@code DoorSlot}
   */
  private static DoorSlot frontDoorSlot(ShedParameters params) {
    if (params.isDoorFrontLeft()) {
      return DoorSlot.LEFT;
    }
    if (params.isDoorFrontRight()) {
      return DoorSlot.RIGHT;
    }
    return params.isDoorOnFront() ? DoorSlot.CENTER : DoorSlot.NONE;
  }

  /**
   * Computes left/right wall heights in millimetres and corresponding SVG top Y-coordinates for the
   * specified wall face.
   *
   * <p>For dual-pitched roofs ({@code !monoPitch}), returns uniform {@code lowWallHeightMm} at
   * {@link #HIGH_TOP_Y}. For mono-pitch roofs (Pent, Flat, Lean-to), selects the low-end SVG Y
   * ({@link #FLAT_LOW_TOP_Y} vs. {@link #PITCH_LOW_TOP_Y}), constructs the four canonical {@code
   * WallHeights} shapes ({@code high}, {@code low}, {@code highLow}, {@code lowHigh}), and maps the
   * wall via {@link #selectProfile}.
   *
   * @param params validated shed parameters
   * @param calc calculated shed plan providing {@code wallHeightSpec}
   * @param face wall face whose end heights are needed
   * @return {@code WallHeights} record for {@code face}
   */
  private static WallHeights computeHeights(
      ShedParameters params, ShedCalculationResult calc, WallFace face) {
    int lowMm = calc.wallHeightSpec().lowWallHeightMm();
    int highMm = calc.wallHeightSpec().highWallHeightMm();
    if (!calc.wallHeightSpec().monoPitch()) {
      return new WallHeights(lowMm, lowMm, HIGH_TOP_Y, HIGH_TOP_Y);
    }
    int lowY = params.isFlatRoof() ? FLAT_LOW_TOP_Y : PITCH_LOW_TOP_Y;
    WallHeights high = new WallHeights(highMm, highMm, HIGH_TOP_Y, HIGH_TOP_Y);
    WallHeights low = new WallHeights(lowMm, lowMm, lowY, lowY);
    WallHeights highLow = new WallHeights(highMm, lowMm, HIGH_TOP_Y, lowY);
    WallHeights lowHigh = new WallHeights(lowMm, highMm, lowY, HIGH_TOP_Y);
    MonoPitchProfile profile = selectProfile(params, high, low, highLow, lowHigh);
    return profile.forFace(face);
  }

  /**
   * Maps front/back/left/right wall height profiles according to front-wall orientation and
   * mono-pitch roof direction.
   *
   * <p>Accounts for whether the front elevation lies along the length wall vs. width wall, whether
   * a flat roof slopes along the length, and whether a lean-to roof rises toward the back wall (low
   * front, high back) vs. pent roof slope (high front, low back).
   *
   * @param params validated shed parameters
   * @param high uniform high-wall heights
   * @param low uniform low-wall heights
   * @param highLow wall tapering from high (left) to low (right)
   * @param lowHigh wall tapering from low (left) to high (right)
   * @return {@code MonoPitchProfile} assigning the four {@code WallHeights} to the four faces
   */
  private static MonoPitchProfile selectProfile(
      ShedParameters params,
      WallHeights high,
      WallHeights low,
      WallHeights highLow,
      WallHeights lowHigh) {
    boolean isLeanTo = params.isLeanToRoof();
    if (params.isFrontOnLengthWall()) {
      if (params.isFlatRoofAlongLength()) {
        return new MonoPitchProfile(highLow, lowHigh, high, low);
      }
      return isLeanTo
          ? new MonoPitchProfile(low, high, highLow, lowHigh)
          : new MonoPitchProfile(high, low, lowHigh, highLow);
    }
    if (params.isFlatRoofAlongLength()) {
      return new MonoPitchProfile(high, low, lowHigh, highLow);
    }
    return new MonoPitchProfile(highLow, lowHigh, high, low);
  }
}
