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

  /**
   * Resolves the SVG wall slope profile for the front elevation view.
   *
   * <p>Used when drawing the front wall polygon, cladding lines, and roof overhang in 2D SVG
   * diagrams.
   *
   * <p>Internally, if the front sits on the length wall, it returns {@link #FLAT} when a flat roof
   * slopes along the length or {@link #LEVEL} otherwise; if the front sits on the width wall, it
   * delegates to {@link #widthAxisSlope} with {@code frontView = true}.
   *
   * @param params shed configuration parameters
   * @return the {@link ElevationSlope} describing the front wall's top-edge geometry
   */
  static ElevationSlope forFrontView(ShedParameters params) {
    if (params.isFrontOnLengthWall()) {
      return params.isFlatRoofAlongLength() ? FLAT : LEVEL;
    }
    return widthAxisSlope(params, true);
  }

  /**
   * Resolves the SVG wall slope profile for the side elevation view.
   *
   * <p>Used when drawing the side wall polygon, cladding lines, and roof overhang in 2D SVG
   * diagrams.
   *
   * <p>Internally, if the front sits on the length wall, the side view shows the width axis via
   * {@link #widthAxisSlope} with {@code frontView = false}; otherwise it shows the length axis as
   * {@link #FLAT} (when flat-roof slope is along length) or {@link #LEVEL}.
   *
   * @param params shed configuration parameters
   * @return the {@link ElevationSlope} describing the side wall's top-edge geometry
   */
  static ElevationSlope forSideView(ShedParameters params) {
    if (params.isFrontOnLengthWall()) {
      return widthAxisSlope(params, false);
    }
    return params.isFlatRoofAlongLength() ? FLAT : LEVEL;
  }

  /**
   * Determines the slope profile along the width axis for either front or side elevation.
   *
   * <p>Shared by {@link #forFrontView} and {@link #forSideView} whenever the viewed wall runs
   * across the shed's width dimension.
   *
   * <p>Internally, it returns {@link #LEVEL} if the flat roof slopes along length, {@link #FLAT}
   * for width-sloping flat roofs, {@link #PENT} or {@link #LEAN_TO} for lean-to roofs depending on
   * {@code frontView}, and {@link #PENT} if the normalized roof type contains {@code "pent"}
   * (otherwise {@link #LEVEL}).
   *
   * @param params shed configuration parameters
   * @param frontView {@code true} if resolving for the front view, {@code false} for the side view
   * @return the width-axis {@link ElevationSlope}
   */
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

  /**
   * Indicates whether this elevation profile has a non-zero vertical roof slope across the wall.
   *
   * <p>Used by SVG cladding and framing helpers to skip slope interpolation on level eaves.
   *
   * <p>Internally, it checks whether {@code risePx > 0}.
   *
   * @return {@code true} if the wall top edge slopes, {@code false} if level
   */
  boolean isSloped() {
    return risePx > 0;
  }

  /**
   * Returns the starting SVG y-coordinate for drawing horizontal cladding boards on the wall.
   *
   * <p>Used when iterating downward to render horizontal shiplap or feather-edge lines across the
   * wall polygon.
   *
   * <p>Internally, it starts {@code 4} pixels below the highest top corner on sloped walls, or
   * {@code WALL_TOP + 9} on level walls.
   *
   * @return starting SVG y-coordinate in pixels
   */
  int startY() {
    return isSloped() ? Math.min(leftTop, rightTop) + 4 : WALL_TOP + 9;
  }

  /**
   * Computes the top SVG y-coordinate of a vertical cladding board or stud line at x-position
   * {@code x}.
   *
   * <p>Used when rendering vertical cladding lines so each line clips cleanly to the sloped roof
   * line.
   *
   * <p>Internally, it returns {@code WALL_TOP} for level walls; otherwise it linearly interpolates
   * the vertical offset {@code (x - WALL_LEFT) * risePx / WALL_WIDTH} either upward from {@code
   * WALL_TOP} for {@link #LEAN_TO} or downward from {@code leftTop} for other slopes.
   *
   * @param x horizontal SVG x-coordinate within {@code [WALL_LEFT, WALL_RIGHT]}
   * @return clipped top SVG y-coordinate in pixels
   */
  int verticalLineTopY(int x) {
    if (!isSloped()) {
      return WALL_TOP;
    }
    int delta = (x - WALL_LEFT) * risePx / WALL_WIDTH;
    return this == LEAN_TO ? WALL_TOP - delta : leftTop + delta;
  }

  /**
   * Computes the left and right SVG x-bounds of a horizontal cladding line at y-position {@code y}.
   *
   * <p>Used when drawing horizontal cladding boards inside the triangular gable/taper zone above
   * {@code WALL_TOP}.
   *
   * <p>Internally, if the wall is level or {@code y >= WALL_TOP}, it returns the full wall span
   * {@code [WALL_LEFT, WALL_RIGHT]}; otherwise it scales the horizontal span proportionally to
   * {@code (y - min(leftTop, rightTop)) * WALL_WIDTH / risePx} anchored on the high side.
   *
   * @param y vertical SVG y-coordinate in pixels
   * @return two-element array {@code [leftX, rightX]} in SVG pixel coordinates
   */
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

  /**
   * Resolves schematic door and window x-coordinates for the front or side SVG elevation.
   *
   * <p>Used by {@link ElevationOpeningSvgRenderer#appendOpenings} as the standard-layout fallback
   * when manual opening offsets or multi-window configurations are not active.
   *
   * <p>Internally, it delegates to {@link #resolveFrontOpenings} when {@code frontView} is true, or
   * {@link #resolveSideOpenings} otherwise.
   *
   * @param params shed configuration parameters
   * @param frontView {@code true} for front elevation, {@code false} for side elevation
   * @return {@link OpeningPositions} holding door x, window x (or {@code -1} if absent), and wide
   *     door flag
   */
  static OpeningPositions resolveOpenings(ShedParameters params, boolean frontView) {
    return frontView ? resolveFrontOpenings(params) : resolveSideOpenings(params);
  }

  /**
   * Resolves schematic door and window x-coordinates for the front elevation.
   *
   * <p>Used by {@link #resolveOpenings} to place front doors (left, right, or centred) and an
   * accompanying front window without overlapping.
   *
   * <p>Internally, it checks front window presence and whether the door is on the front; if absent
   * it returns {@code doorX = -1} with optional centred window at {@code 120}, otherwise picks
   * left, right, or centred pixel coordinates tailored to single or wide/double doors via {@link
   * #opening}.
   *
   * @param params shed configuration parameters
   * @return front elevation {@link OpeningPositions}
   */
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

  /**
   * Resolves schematic door and window x-coordinates for the visible side elevation.
   *
   * <p>Used by {@link #resolveOpenings} to position any side door and side window on the selected
   * side wall.
   *
   * <p>Internally, it determines the visible side face via {@link #visibleSideFace}, checks window
   * and door presence on that face, and returns either a window-only centred position or
   * non-overlapping side-by-side coordinates for single or wide doors.
   *
   * @param params shed configuration parameters
   * @return side elevation {@link OpeningPositions}
   */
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

  /**
   * Selects double-door or single-door schematic x-coordinates and masks the window x when absent.
   *
   * <p>Used by {@link #resolveFrontOpenings} to avoid duplicating wide-vs-single door coordinate
   * selection across left and right front placements.
   *
   * <p>Internally, it picks {@code dblDoorX}/{@code dblWinX} when {@code dbl} is true or {@code
   * singleDoorX}/{@code singleWinX} otherwise, returning {@code -1} for {@code winX} when {@code
   * hasWin} is false.
   *
   * @param dbl whether the configured door is a wide/double opening
   * @param dblDoorX door x-coordinate for wide/double doors
   * @param dblWinX window x-coordinate paired with wide/double doors
   * @param singleDoorX door x-coordinate for single doors
   * @param singleWinX window x-coordinate paired with single doors
   * @param hasWin whether a window is present on the wall face
   * @return constructed {@link OpeningPositions}
   */
  private static OpeningPositions opening(
      boolean dbl, int dblDoorX, int dblWinX, int singleDoorX, int singleWinX, boolean hasWin) {
    int winX = hasWin ? (dbl ? dblWinX : singleWinX) : -1;
    return new OpeningPositions(dbl ? dblDoorX : singleDoorX, winX, dbl);
  }

  /**
   * Selects which side wall ({@link WallFace#LEFT_SIDE} or {@link WallFace#RIGHT_SIDE}) is shown in
   * the schematic side elevation.
   *
   * <p>Used by {@link #resolveSideOpenings} so the side diagram prioritizes whichever unblocked
   * side wall contains a door or windows.
   *
   * <p>Internally, it returns {@code LEFT_SIDE} if the door is on the left and that wall is not
   * blocked, {@code RIGHT_SIDE} if the door is on the right, {@code LEFT_SIDE} if only the
   * unblocked left wall has windows, and {@code RIGHT_SIDE} by default.
   *
   * @param params shed configuration parameters
   * @return the chosen side {@link WallFace}
   */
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

  /**
   * Maps a cladding material name to its SVG fill hex colour.
   *
   * <p>Used by elevation diagram builders to visually distinguish metal, loglap, shiplap,
   * feather-edge, and default tongue-and-groove timber cladding.
   *
   * <p>Internally, it lowercases {@code cladding} and matches {@code "metal"}, {@code "log"},
   * {@code "shiplap"}, and {@code "feather"} in order, returning a warm timber hex colour as the
   * default.
   *
   * @param cladding configured cladding material name
   * @return SVG hex colour string (for example {@code "#d2a270"})
   */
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

  /**
   * Maps a roofing material name to its SVG fill hex colour.
   *
   * <p>Used by elevation diagram builders to colour the roof profile according to the chosen
   * covering.
   *
   * <p>Internally, it lowercases {@code roofingMaterial}, scans the ordered {@code ROOF_COLORS}
   * keyword-to-hex lookup list for the first substring match, and falls back to {@code "#3f4a56"}
   * (felt/slate grey) if none match.
   *
   * @param roofingMaterial configured roofing material name
   * @return SVG hex colour string for the roof shape
   */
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
