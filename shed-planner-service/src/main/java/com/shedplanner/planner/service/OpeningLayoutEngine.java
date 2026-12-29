package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.OpeningValidationIssueDto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Single source of truth for both automatic opening placement and manual opening validation.
 *
 * <p>Guarantees that auto-generated layouts always satisfy the exact clearance, head-height,
 * dimension-bound, and overlap rules enforced by {@link OpeningValidator}.
 */
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods"})
final class OpeningLayoutEngine {

  static final int MIN_CORNER_CLEARANCE_MM = 150;
  static final int MIN_OPENING_GAP_MM = 150;
  static final int MIN_HEAD_CLEARANCE_MM = 120;

  static final int MIN_DOOR_WIDTH_MM = 600;
  static final int MAX_DOOR_WIDTH_MM = 3600;
  static final int MIN_DOOR_HEIGHT_MM = 1600;
  static final int MAX_DOOR_HEIGHT_MM = 2200;

  static final int MIN_WINDOW_WIDTH_MM = 300;
  static final int MAX_WINDOW_WIDTH_MM = 1800;
  static final int MIN_WINDOW_HEIGHT_MM = 300;
  static final int MAX_WINDOW_HEIGHT_MM = 1200;
  static final int MIN_WINDOW_SILL_MM = 400;

  static final int DEFAULT_WINDOW_WIDTH_MM = 600;
  static final int DEFAULT_WINDOW_HEIGHT_MM = 600;
  static final int DEFAULT_WINDOW_SILL_MM = 1050;

  private static final List<WallFace> SPILLOVER_ORDER =
      List.of(WallFace.RIGHT_SIDE, WallFace.LEFT_SIDE, WallFace.FRONT, WallFace.BACK);

  private static final Map<String, List<WallFace>> PLACEMENT_PREFERENCES =
      Map.of(
          "both sides", List.of(WallFace.LEFT_SIDE, WallFace.RIGHT_SIDE),
          "front & left side", List.of(WallFace.FRONT, WallFace.LEFT_SIDE),
          "front & right side", List.of(WallFace.FRONT, WallFace.RIGHT_SIDE),
          "left side", List.of(WallFace.LEFT_SIDE),
          "right side", List.of(WallFace.RIGHT_SIDE),
          "back", List.of(WallFace.BACK),
          "front", List.of(WallFace.FRONT));

  private OpeningLayoutEngine() {}

  /**
   * Resolves the effective list of doors and windows for a shed configuration.
   *
   * <p>Returns the user's explicit {@code manualOpenings} verbatim when {@link
   * ShedOpeningsConfig#hasActiveManualOpenings()} is {@code true}; otherwise delegates to {@link
   * #generateAutoOpenings(ShedParameters, ShedCalculationResult)} to compute a rule-compliant
   * layout automatically.
   *
   * @param params shed parameters containing opening preferences and manual overrides
   * @param calc structural calculation results providing wall dimensions and heights
   * @return immutable or configured list of {@link ShedOpening} instances
   */
  static List<ShedOpening> resolveOpenings(ShedParameters params, ShedCalculationResult calc) {
    if (params.openingsConfig().hasActiveManualOpenings()) {
      return params.openingsConfig().manualOpenings();
    }
    return generateAutoOpenings(params, calc);
  }

  /**
   * Automatically places a door and the target number of windows onto valid wall spans.
   *
   * <p>Builds per-wall {@link WallFrameSpec} geometry via {@link #wallSpecsByFace(ShedParameters,
   * ShedCalculationResult)}, places the primary door via {@link #buildAutoDoor(ShedParameters,
   * Map)}, checks {@link #targetWindowCount(ShedParameters)}, and distributes remaining windows
   * across preferred and spillover walls via {@link #placeAutoWindows(List, ShedParameters, Map,
   * ShedOpening, int)}.
   *
   * @param params shed parameters specifying door, window count, and placement preferences
   * @param calc structural calculation result supplying wall framing geometry
   * @return unmodifiable list of automatically placed {@link ShedOpening} objects
   */
  static List<ShedOpening> generateAutoOpenings(ShedParameters params, ShedCalculationResult calc) {
    Map<WallFace, WallFrameSpec> walls = wallSpecsByFace(params, calc);
    List<ShedOpening> placed = new ArrayList<>();
    ShedOpening door = buildAutoDoor(params, walls);
    placed.add(door);

    int targetWindows = targetWindowCount(params);
    if (targetWindows <= 0) {
      return List.copyOf(placed);
    }
    placeAutoWindows(placed, params, walls, door, targetWindows);
    return List.copyOf(placed);
  }

  /**
   * Validates candidate openings against wall geometry, clearances, and lean-to restrictions.
   *
   * <p>Builds wall specs via {@link #wallSpecsByFace(ShedParameters, ShedCalculationResult)} and
   * delegates all geometric and rule checks to {@link OpeningValidator#validate(List, Map,
   * WallFace)}.
   *
   * @param openings list of doors and windows to validate
   * @param params shed parameters providing wall dimensions and lean-to blocked wall
   * @param calc structural calculation results used to derive wall heights and lengths
   * @return list of validation issues (empty when all openings are valid)
   */
  static List<OpeningValidationIssueDto> validate(
      List<ShedOpening> openings, ShedParameters params, ShedCalculationResult calc) {
    return OpeningValidator.validate(
        openings, wallSpecsByFace(params, calc), params.leanToBlockedWall());
  }

  /**
   * Computes the linear-interpolated wall framing height at horizontal offset {@code xMm}.
   *
   * <p>Returns {@code wall.leftHeightMm()} immediately for zero-length or level-top walls;
   * otherwise clamps {@code xMm} to {@code [0, wallLengthMm(wall)]} and linearly interpolates
   * between {@code leftHeightMm()} and {@code rightHeightMm()} rounded to the nearest millimetre.
   *
   * @param wall wall frame specification defining length and left/right heights
   * @param xMm horizontal distance from the wall's left edge in millimetres
   * @return interpolated wall height in millimetres at {@code xMm}
   */
  static int wallHeightAtMm(WallFrameSpec wall, int xMm) {
    int wallLenMm = wallLengthMm(wall);
    if (wallLenMm <= 0 || wall.leftHeightMm() == wall.rightHeightMm()) {
      return wall.leftHeightMm();
    }
    int clampedX = Math.max(0, Math.min(wallLenMm, xMm));
    double ratio = clampedX / (double) wallLenMm;
    return (int)
        Math.round(wall.leftHeightMm() + ratio * (wall.rightHeightMm() - wall.leftHeightMm()));
  }

  /**
   * Finds the minimum wall height across an opening's horizontal span.
   *
   * <p>Evaluates {@link #wallHeightAtMm(WallFrameSpec, int)} at {@code startXMm} and at {@code
   * startXMm + Math.max(0, widthMm)} and returns the lesser height, leveraging the linearity of
   * sloped top plates.
   *
   * @param wall wall frame specification
   * @param startXMm left offset of the span in millimetres
   * @param widthMm span width in millimetres
   * @return minimum wall height in millimetres across the span
   */
  static int minWallHeightAcrossSpanMm(WallFrameSpec wall, int startXMm, int widthMm) {
    return Math.min(
        wallHeightAtMm(wall, startXMm), wallHeightAtMm(wall, startXMm + Math.max(0, widthMm)));
  }

  /**
   * Converts a wall's length from metres to rounded millimetres.
   *
   * @param wall wall frame specification whose {@code wallLengthMeters()} is converted
   * @return wall length in millimetres
   */
  static int wallLengthMm(WallFrameSpec wall) {
    return (int) Math.round(wall.wallLengthMeters() * 1000.0);
  }

  /**
   * Places up to {@code targetWindows} windows round-robin across preferred and spillover walls.
   *
   * <p>Initializes a per-wall occupancy map seeded with {@code door}, orders candidate walls via
   * {@link #buildPreferredWallOrder(ShedParameters)}, and iterates rounds calling {@link
   * #tryPlaceWindowOnWall(String, ShedWindowType, WallFrameSpec, List)} until {@code targetWindows}
   * are placed or an entire round makes no progress.
   *
   * @param placed mutable output list receiving each placed window
   * @param params shed parameters providing window type and placement preference
   * @param walls map of wall geometry keyed by {@link WallFace}
   * @param door already-placed primary door to avoid overlapping
   * @param targetWindows desired total number of windows to place
   */
  private static void placeAutoWindows(
      List<ShedOpening> placed,
      ShedParameters params,
      Map<WallFace, WallFrameSpec> walls,
      ShedOpening door,
      int targetWindows) {
    List<WallFace> preferredOrder = buildPreferredWallOrder(params);
    Map<WallFace, List<ShedOpening>> byWall = initWallMap();
    byWall.get(door.wall()).add(door);
    ShedWindowType windowType = params.openingsConfig().windowType();

    int windowIndex = 1;
    boolean progress = true;
    while (windowIndex <= targetWindows && progress) {
      progress = false;
      for (WallFace face : preferredOrder) {
        if (windowIndex > targetWindows) {
          break;
        }
        ShedOpening candidate =
            tryPlaceWindowOnWall("W" + windowIndex, windowType, walls.get(face), byWall.get(face));
        if (candidate != null) {
          byWall.get(face).add(candidate);
          placed.add(candidate);
          windowIndex++;
          progress = true;
        }
      }
    }
  }

  /**
   * Creates an {@link EnumMap} mapping every {@link WallFace} to an empty mutable list of openings.
   *
   * @return initialized per-wall opening map containing all four wall faces
   */
  private static Map<WallFace, List<ShedOpening>> initWallMap() {
    Map<WallFace, List<ShedOpening>> map = new EnumMap<>(WallFace.class);
    map.put(WallFace.FRONT, new ArrayList<>());
    map.put(WallFace.BACK, new ArrayList<>());
    map.put(WallFace.LEFT_SIDE, new ArrayList<>());
    map.put(WallFace.RIGHT_SIDE, new ArrayList<>());
    return map;
  }

  /**
   * Creates the automatically placed primary door {@link ShedOpening} ({@code D1}).
   *
   * <p>Resolves the target wall via {@link #resolveDoorWall(ShedParameters)}, clamps rough door
   * width to fit inside corner clearances, computes horizontal offset via {@link
   * #computeDoorOffset(ShedParameters, int, int, int)}, and clamps door height between {@link
   * #MIN_DOOR_HEIGHT_MM} and {@link #MAX_DOOR_HEIGHT_MM} while preserving {@link
   * #MIN_HEAD_CLEARANCE_MM} below the lowest wall point across the door span.
   *
   * @param params shed parameters specifying door type and placement
   * @param walls wall geometry map keyed by {@link WallFace}
   * @return placed door {@link ShedOpening} with ID {@code "D1"}
   */
  private static ShedOpening buildAutoDoor(
      ShedParameters params, Map<WallFace, WallFrameSpec> walls) {
    WallFace doorWall = resolveDoorWall(params);
    WallFrameSpec wall = walls.get(doorWall);
    int wallLenMm = wallLengthMm(wall);
    ShedDoorType dt = params.parsedDoorType();
    int widthMm =
        Math.min(
            dt.roughWidthMm(),
            Math.max(MIN_DOOR_WIDTH_MM, wallLenMm - 2 * MIN_CORNER_CLEARANCE_MM));
    int maxOffset =
        Math.max(MIN_CORNER_CLEARANCE_MM, wallLenMm - MIN_CORNER_CLEARANCE_MM - widthMm);
    int offsetMm = computeDoorOffset(params, wallLenMm, widthMm, maxOffset);
    int minTop = minWallHeightAcrossSpanMm(wall, offsetMm, widthMm);
    int heightMm =
        clamp(
            Math.min(dt.roughHeightMm(), minTop - MIN_HEAD_CLEARANCE_MM),
            MIN_DOOR_HEIGHT_MM,
            MAX_DOOR_HEIGHT_MM);
    return new ShedOpening(
        "D1", ShedOpening.OpeningKind.DOOR, doorWall, offsetMm, widthMm, heightMm, 0, dt.label());
  }

  /**
   * Calculates the horizontal left offset in millimetres for the auto-placed door.
   *
   * <p>Uses a 14% wall-length inset for left-biased doors, mirrors that inset from the right edge
   * for right-biased doors, or centers the door on the wall, clamping the result between {@link
   * #MIN_CORNER_CLEARANCE_MM} and {@code maxOffset}.
   *
   * @param params shed parameters indicating left, right, or centered door placement
   * @param wallLenMm total wall length in millimetres
   * @param widthMm door rough opening width in millimetres
   * @param maxOffset maximum valid left offset keeping right corner clearance
   * @return clamped door offset from the left edge of the wall in millimetres
   */
  private static int computeDoorOffset(
      ShedParameters params, int wallLenMm, int widthMm, int maxOffset) {
    int edgeInset = (int) Math.round(wallLenMm * 0.14);
    if (params.isDoorFrontLeft()) {
      return clamp(edgeInset, MIN_CORNER_CLEARANCE_MM, maxOffset);
    }
    if (params.isDoorFrontRight()) {
      return clamp(wallLenMm - widthMm - edgeInset, MIN_CORNER_CLEARANCE_MM, maxOffset);
    }
    return clamp((wallLenMm - widthMm) / 2, MIN_CORNER_CLEARANCE_MM, maxOffset);
  }

  /**
   * Attempts to place a single window into the widest free horizontal interval on {@code wall}.
   *
   * <p>Computes free intervals via {@link #computeFreeIntervals(int, List)}, picks the longest
   * interval at least {@link #MIN_WINDOW_WIDTH_MM} wide, centers the window (or offsets at a third
   * margin when the wall has no windows yet and can fit two side-by-side windows), and resolves
   * height and sill height within head-clearance and {@link #MIN_WINDOW_SILL_MM} bounds. Returns
   * {@code null} if no horizontal or vertical fit meets minimum dimensions.
   *
   * @param id opening identifier (e.g., {@code "W1"})
   * @param windowType selected window style supplying nominal opening dimensions and label
   * @param wall target wall geometry
   * @param existing openings already placed on {@code wall}
   * @return placed window {@link ShedOpening}, or {@code null} if the wall cannot accommodate it
   */
  private static ShedOpening tryPlaceWindowOnWall(
      String id, ShedWindowType windowType, WallFrameSpec wall, List<ShedOpening> existing) {
    Interval best =
        computeFreeIntervals(wallLengthMm(wall), existing).stream()
            .filter(iv -> iv.length() >= MIN_WINDOW_WIDTH_MM)
            .max(Comparator.comparingInt(Interval::length))
            .orElse(null);
    if (best == null) {
      return null;
    }
    int defaultSizeMm = windowType.roughOpeningSizeMm();
    int widthMm = Math.min(defaultSizeMm, best.length());
    int offsetMm = best.start() + (best.length() - widthMm) / 2;
    if (existing.stream().noneMatch(ShedOpening::isWindow)
        && best.length() >= 2 * defaultSizeMm + MIN_OPENING_GAP_MM) {
      int pairMargin = Math.max(0, (best.length() - (2 * widthMm + MIN_OPENING_GAP_MM)) / 3);
      offsetMm = best.start() + pairMargin;
    }
    int maxWinTop = minWallHeightAcrossSpanMm(wall, offsetMm, widthMm) - MIN_HEAD_CLEARANCE_MM;
    int heightMm = defaultSizeMm;
    int sillMm = Math.min(DEFAULT_WINDOW_SILL_MM, maxWinTop - heightMm);
    if (sillMm < MIN_WINDOW_SILL_MM) {
      heightMm = Math.min(defaultSizeMm, maxWinTop - MIN_WINDOW_SILL_MM);
      sillMm = MIN_WINDOW_SILL_MM;
    }
    if (heightMm < MIN_WINDOW_HEIGHT_MM) {
      return null;
    }
    return new ShedOpening(
        id,
        ShedOpening.OpeningKind.WINDOW,
        wall.face(),
        offsetMm,
        widthMm,
        heightMm,
        sillMm,
        windowType.label());
  }

  /**
   * Computes available horizontal placement intervals on a wall after subtracting clearances.
   *
   * <p>Starts with {@code [MIN_CORNER_CLEARANCE_MM, wallLenMm - MIN_CORNER_CLEARANCE_MM]}, sorts
   * {@code existing} openings from left to right, and carves out each opening's span padded on both
   * sides by {@link #MIN_OPENING_GAP_MM}, returning all remaining positive-length intervals.
   *
   * @param wallLenMm total wall length in millimetres
   * @param existing openings already occupying the wall
   * @return ordered list of free horizontal intervals eligible for new windows
   */
  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  private static List<Interval> computeFreeIntervals(int wallLenMm, List<ShedOpening> existing) {
    int lo = MIN_CORNER_CLEARANCE_MM;
    int hi = wallLenMm - MIN_CORNER_CLEARANCE_MM;
    if (hi <= lo) {
      return List.of();
    }
    List<ShedOpening> sorted =
        existing.stream().sorted(Comparator.comparingInt(ShedOpening::offsetFromLeftMm)).toList();
    List<Interval> result = new ArrayList<>();
    int cursor = lo;
    for (ShedOpening op : sorted) {
      int blockedStart = op.offsetFromLeftMm() - MIN_OPENING_GAP_MM;
      if (blockedStart > cursor) {
        result.add(new Interval(cursor, Math.min(hi, blockedStart)));
      }
      cursor = Math.max(cursor, op.offsetFromLeftMm() + op.widthMm() + MIN_OPENING_GAP_MM);
    }
    if (cursor < hi) {
      result.add(new Interval(cursor, hi));
    }
    return result;
  }

  /**
   * Determines the target number of windows for automatic layout.
   *
   * <p>Uses {@link ShedOpeningsConfig#explicitWindowCount()} when non-null; otherwise falls back to
   * {@link WallWindowLayout#totalWindowCount(ShedParameters)}.
   *
   * @param params shed parameters containing openings configuration
   * @return target window count to place
   */
  private static int targetWindowCount(ShedParameters params) {
    Integer explicit = params.openingsConfig().explicitWindowCount();
    return explicit != null ? explicit : WallWindowLayout.totalWindowCount(params);
  }

  /**
   * Builds the prioritized order of {@link WallFace} targets for automatic window placement.
   *
   * <p>Looks up normalized {@code windowPlacement} in {@code PLACEMENT_PREFERENCES} (falling back
   * to legacy per-face counts from {@link WallWindowLayout#legacyWindowCountForFace(ShedParameters,
   * WallFace)}), appends any missing walls from {@code SPILLOVER_ORDER}, and removes walls blocked
   * for openings (such as lean-to host walls).
   *
   * @param params shed parameters specifying window placement preference and lean-to constraints
   * @return ordered list of unblocked wall faces to try when placing windows
   */
  private static List<WallFace> buildPreferredWallOrder(ShedParameters params) {
    List<WallFace> ordered = new ArrayList<>();
    List<WallFace> explicit =
        PLACEMENT_PREFERENCES.get(UkPlanningInputs.normalizeAsciiLower(params.windowPlacement()));
    if (explicit != null) {
      ordered.addAll(explicit);
    } else {
      for (WallFace face : WallFace.values()) {
        if (WallWindowLayout.legacyWindowCountForFace(params, face) > 0) {
          ordered.add(face);
        }
      }
    }
    for (WallFace fallback : SPILLOVER_ORDER) {
      if (!ordered.contains(fallback)) {
        ordered.add(fallback);
      }
    }
    ordered.removeIf(params::isWallBlockedForOpenings);
    return ordered;
  }

  /**
   * Resolves which {@link WallFace} receives the auto-placed door, respecting blocked walls.
   *
   * <p>Inspects the door placement flags on {@code params} ({@code back}, {@code left side}, {@code
   * right side}, defaulting to {@code FRONT}) and falls back to {@link WallFace#FRONT} if the
   * chosen wall is blocked for openings.
   *
   * @param params shed parameters specifying door placement and blocked wall state
   * @return target {@link WallFace} for the primary door
   */
  private static WallFace resolveDoorWall(ShedParameters params) {
    WallFace candidate;
    if (params.isDoorOnBack()) {
      candidate = WallFace.BACK;
    } else if (params.isDoorOnLeftSide()) {
      candidate = WallFace.LEFT_SIDE;
    } else {
      candidate = params.isDoorOnRightSide() ? WallFace.RIGHT_SIDE : WallFace.FRONT;
    }
    return params.isWallBlockedForOpenings(candidate) ? WallFace.FRONT : candidate;
  }

  /**
   * Builds a map of {@link WallFrameSpec} geometry for all four shed wall faces.
   *
   * @param params shed parameters defining dimensions, roof style, and cladding
   * @param calc calculation results supplying stud heights and framing specs
   * @return {@link EnumMap} mapping each {@link WallFace} to its {@link WallFrameSpec}
   */
  private static Map<WallFace, WallFrameSpec> wallSpecsByFace(
      ShedParameters params, ShedCalculationResult calc) {
    Map<WallFace, WallFrameSpec> map = new EnumMap<>(WallFace.class);
    for (WallFace face : WallFace.values()) {
      map.put(face, WallFrameSpec.forFace(params, calc, face));
    }
    return map;
  }

  /**
   * Clamps an integer value inclusively between {@code min} and {@code max}.
   *
   * @param val candidate integer value
   * @param min inclusive lower bound
   * @param max inclusive upper bound
   * @return clamped value in {@code [min, max]}
   */
  private static int clamp(int val, int min, int max) {
    return Math.max(min, Math.min(max, val));
  }

  private record Interval(int start, int end) {
    /**
     * Returns the span length of this horizontal wall interval in millimetres.
     *
     * @return interval length {@code end - start}
     */
    int length() {
      return end - start;
    }
  }
}
