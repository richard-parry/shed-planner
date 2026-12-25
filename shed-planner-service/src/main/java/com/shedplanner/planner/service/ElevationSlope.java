package com.shedplanner.planner.service;

import java.util.Locale;

/** Pure geometry helper computing wall slope coordinates and opening positions for SVG views. */
enum ElevationSlope {
  LEVEL(58, 58, 0),
  PENT(36, 58, 22),
  LEAN_TO(58, 36, 22),
  FLAT(50, 58, 8);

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
    return widthAxisSlope(params);
  }

  static ElevationSlope forSideView(ShedParameters params) {
    if (params.isFrontOnLengthWall()) {
      return widthAxisSlope(params);
    }
    return params.isFlatRoofAlongLength() ? FLAT : LEVEL;
  }

  private static ElevationSlope widthAxisSlope(ShedParameters params) {
    if (params.isFlatRoofAlongLength()) {
      return LEVEL;
    }
    if (params.isFlatRoof()) {
      return FLAT;
    }
    String lower = params.roofType().toLowerCase(Locale.ROOT);
    if (lower.contains("pent")) {
      return PENT;
    }
    return lower.contains("lean") ? LEAN_TO : LEVEL;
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
    if (params.isDoorFrontLeft()) {
      return new OpeningPositions(78, hasWin ? 148 : -1);
    }
    if (params.isDoorFrontRight()) {
      return new OpeningPositions(164, hasWin ? 86 : -1);
    }
    if (params.isDoorOnFront()) {
      return new OpeningPositions(121, hasWin ? 74 : -1);
    }
    return new OpeningPositions(-1, hasWin ? 120 : -1);
  }

  private static OpeningPositions resolveSideOpenings(ShedParameters params) {
    WallFace sideFace = visibleSideFace(params);
    boolean hasWin = WallFrameSpec.windowCountForFace(params, sideFace) > 0;
    boolean hasDoor =
        sideFace == WallFace.LEFT_SIDE ? params.isDoorOnLeftSide() : params.isDoorOnRightSide();
    if (hasDoor) {
      return new OpeningPositions(hasWin ? 84 : 121, hasWin ? 146 : -1);
    }
    return new OpeningPositions(-1, hasWin ? 120 : -1);
  }

  private static WallFace visibleSideFace(ShedParameters params) {
    if (params.isDoorOnLeftSide()) {
      return WallFace.LEFT_SIDE;
    }
    if (params.isDoorOnRightSide()) {
      return WallFace.RIGHT_SIDE;
    }
    boolean leftOnlyWin =
        WallFrameSpec.windowCountForFace(params, WallFace.LEFT_SIDE) > 0
            && WallFrameSpec.windowCountForFace(params, WallFace.RIGHT_SIDE) == 0;
    return leftOnlyWin ? WallFace.LEFT_SIDE : WallFace.RIGHT_SIDE;
  }

  record OpeningPositions(int doorX, int winX) {}

  static String claddingFill(String cladding) {
    String lower = cladding.toLowerCase(Locale.ROOT);
    if (lower.contains("metal")) {
      return "#a0aec0";
    }
    if (lower.contains("log")) {
      return "#b87a4b";
    }
    return lower.contains("feather") ? "#c89666" : "#d6ab7c";
  }

  static String roofFill(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("epdm")) {
      return "#2d3748";
    }
    if (lower.contains("metal")) {
      return "#4a5568";
    }
    if (lower.contains("shingle")) {
      return "#744210";
    }
    return lower.contains("liquid") ? "#2c5282" : "#3f4a56";
  }
}
