package com.shedplanner.planner.service;

import java.util.Locale;

/** Pure geometry helper computing wall slope coordinates and opening positions for SVG views. */
enum ElevationSlope {
  LEVEL(58, 58, 0),
  PENT(36, 58, 22),
  LEAN_TO(58, 36, 22),
  FLAT(50, 58, 8);

  private static final java.util.List<java.util.Map.Entry<String, String>> ROOF_COLORS =
      java.util.List.of(
          java.util.Map.entry("bitumen", "#2c3539"),
          java.util.Map.entry("polycarbonate", "#a3c9e2"),
          java.util.Map.entry("fibre", "#7f8c8d"),
          java.util.Map.entry("fiber", "#7f8c8d"),
          java.util.Map.entry("cement", "#7f8c8d"),
          java.util.Map.entry("epdm", "#2d3748"),
          java.util.Map.entry("metal", "#4a5568"),
          java.util.Map.entry("shingle", "#744210"),
          java.util.Map.entry("liquid", "#2c5282"));
  static final int WALL_LEFT = 65;
  static final int WALL_WIDTH = 150;
  static final int WALL_RIGHT = WALL_LEFT + WALL_WIDTH;
  static final int WALL_TOP = 58;
  static final int WALL_BOTTOM = 112;
  static final int WALL_HEIGHT = WALL_BOTTOM - WALL_TOP;

  final int leftTop;
  final int rightTop;
  private final int risePx;

  ElevationSlope(int leftTop, int rightTop, int risePx) {
    this.leftTop = leftTop;
    this.rightTop = rightTop;
    this.risePx = risePx;
  }

  static ElevationSlope forFrontView(ShedParameters params) {
    if (params.isFrontOnLengthWall()) {
      return params.isFlatRoofAlongLength() ? FLAT : LEVEL;
    }
    return widthAxisSlope(params, true);
  }

  static ElevationSlope forSideView(ShedParameters params) {
    if (params.isFrontOnLengthWall()) {
      return widthAxisSlope(params, false);
    }
    return params.isFlatRoofAlongLength() ? FLAT : LEVEL;
  }

  private static ElevationSlope widthAxisSlope(ShedParameters params, boolean frontView) {
    if (params.isFlatRoofAlongLength()) {
      return LEVEL;
    }
    if (params.isFlatRoof()) {
      return FLAT;
    }
    if (params.isLeanToRoof()) {
      return frontView ? PENT : LEAN_TO;
    }
    return UkPlanningInputs.normalizeAsciiLower(params.roofType()).contains("pent") ? PENT : LEVEL;
  }

  boolean isSloped() {
    return risePx > 0;
  }

  int startY() {
    return isSloped() ? Math.min(leftTop, rightTop) + 4 : WALL_TOP + 9;
  }

  int verticalLineTopY(int x) {
    if (!isSloped()) {
      return WALL_TOP;
    }
    int delta = (x - WALL_LEFT) * risePx / WALL_WIDTH;
    return this == LEAN_TO ? WALL_TOP - delta : leftTop + delta;
  }

  int[] horizontalBounds(int y) {
    if (!isSloped() || y >= WALL_TOP) {
      return new int[] {WALL_LEFT, WALL_RIGHT};
    }
    int topY = Math.min(leftTop, rightTop);
    int span = (y - topY) * WALL_WIDTH / risePx;
    return new int[] {
      this == LEAN_TO ? WALL_RIGHT - span : WALL_LEFT,
      this == LEAN_TO ? WALL_RIGHT : WALL_LEFT + span
    };
  }

  static OpeningPositions resolveOpenings(ShedParameters params, boolean frontView) {
    return frontView ? resolveFrontOpenings(params) : resolveSideOpenings(params);
  }

  private static OpeningPositions resolveFrontOpenings(ShedParameters params) {
    boolean hasWin = WallFrameSpec.windowCountForFace(params, WallFace.FRONT) > 0;
    if (!params.isDoorOnFront()) {
      return new OpeningPositions(-1, hasWin ? 120 : -1, false);
    }
    boolean dbl = params.parsedDoorType().isWideOpening();
    if (params.isDoorFrontLeft()) {
      return opening(dbl, 72, 162, 78, 148, hasWin);
    }
    if (params.isDoorFrontRight()) {
      return opening(dbl, 148, 74, 164, 86, hasWin);
    }
    return dbl
        ? new OpeningPositions(hasWin ? 122 : 110, hasWin ? 72 : -1, true)
        : new OpeningPositions(121, hasWin ? 74 : -1, false);
  }

  private static OpeningPositions resolveSideOpenings(ShedParameters params) {
    WallFace sideFace = visibleSideFace(params);
    boolean hasWin = WallFrameSpec.windowCountForFace(params, sideFace) > 0;
    boolean hasDoor =
        sideFace == WallFace.LEFT_SIDE ? params.isDoorOnLeftSide() : params.isDoorOnRightSide();
    if (!hasDoor) {
      return new OpeningPositions(-1, hasWin ? 120 : -1, false);
    }
    boolean dbl = params.parsedDoorType().isWideOpening();
    int doorX = dbl ? (hasWin ? 74 : 110) : hasWin ? 84 : 121;
    int winX = hasWin ? (dbl ? 154 : 146) : -1;
    return new OpeningPositions(doorX, winX, dbl);
  }

  private static OpeningPositions opening(
      boolean dbl, int dblDoorX, int dblWinX, int singleDoorX, int singleWinX, boolean hasWin) {
    int winX = hasWin ? (dbl ? dblWinX : singleWinX) : -1;
    return new OpeningPositions(dbl ? dblDoorX : singleDoorX, winX, dbl);
  }

  private static WallFace visibleSideFace(ShedParameters params) {
    if (params.isDoorOnLeftSide() && !params.isWallBlockedForOpenings(WallFace.LEFT_SIDE)) {
      return WallFace.LEFT_SIDE;
    }
    if (params.isDoorOnRightSide()) {
      return WallFace.RIGHT_SIDE;
    }
    boolean leftOnlyWin =
        !params.isWallBlockedForOpenings(WallFace.LEFT_SIDE)
            && WallFrameSpec.windowCountForFace(params, WallFace.LEFT_SIDE) > 0
            && WallFrameSpec.windowCountForFace(params, WallFace.RIGHT_SIDE) == 0;
    return leftOnlyWin ? WallFace.LEFT_SIDE : WallFace.RIGHT_SIDE;
  }

  record OpeningPositions(int doorX, int winX, boolean doubleDoor) {}

  static String claddingFill(String cladding) {
    String lower = cladding.toLowerCase(Locale.ROOT);
    if (lower.contains("metal")) {
      return "#a0aec0";
    }
    if (lower.contains("log")) {
      return "#b87a4b";
    }
    if (lower.contains("shiplap")) {
      return "#d2a270";
    }
    return lower.contains("feather") ? "#c89666" : "#d6ab7c";
  }

  static String roofFill(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    for (var entry : ROOF_COLORS) {
      if (lower.contains(entry.getKey())) {
        return entry.getValue();
      }
    }
    return "#3f4a56";
  }
}
