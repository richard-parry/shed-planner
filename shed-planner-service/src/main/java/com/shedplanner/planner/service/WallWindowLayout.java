package com.shedplanner.planner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Declarative window placement rules across the four shed walls. */
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods"})
final class WallWindowLayout {

  private static final double TWO_WINDOW_SPAN_THRESHOLD_M = 3.0;
  private static final Map<String, Set<WallFace>> TWO_WALL_PLACEMENTS =
      Map.of(
          "both sides", Set.of(WallFace.LEFT_SIDE, WallFace.RIGHT_SIDE),
          "front & left side", Set.of(WallFace.FRONT, WallFace.LEFT_SIDE),
          "front & right side", Set.of(WallFace.FRONT, WallFace.RIGHT_SIDE));
  private static final Map<String, WallFace> SINGLE_WALL_PLACEMENTS =
      Map.of(
          "left side", WallFace.LEFT_SIDE,
          "right side", WallFace.RIGHT_SIDE,
          "back", WallFace.BACK,
          "front", WallFace.FRONT);
  private static final Map<String, String> PLACEMENT_LABELS =
      Map.of(
          "both sides", "Both Sides",
          "front & left side", "Front & Left Side",
          "front & right side", "Front & Right Side",
          "left side", "Left Side",
          "right side", "Right Side",
          "back", "Back",
          "front", "Front");

  private WallWindowLayout() {}

  /**
   * Calculates the total number of windows across all four shed walls. Used by wall framing,
   * opening area deductions, glazing bills of materials, and instruction builders.
   *
   * <p>Internally counts active manual window openings if manual openings are enabled, otherwise
   * returns {@code config.explicitWindowCount()} when explicitly specified, or sums {@link
   * #legacyWindowCountForFace(ShedParameters, WallFace)} across all {@link WallFace} values.
   *
   * @param params shed configuration parameters containing window flags, placement, and openings
   *     config
   * @return total number of windows in the shed design
   */
  static int totalWindowCount(ShedParameters params) {
    ShedOpeningsConfig config = params.openingsConfig();
    if (config.hasActiveManualOpenings()) {
      return (int) config.manualOpenings().stream().filter(ShedOpening::isWindow).count();
    }
    if (config.explicitWindowCount() != null) {
      return config.explicitWindowCount();
    }
    int total = 0;
    for (WallFace face : WallFace.values()) {
      total += legacyWindowCountForFace(params, face);
    }
    return total;
  }

  /**
   * Determines how many windows are placed on a specific wall face. Used by elevation rendering,
   * wall frame specifications, and placement summaries.
   *
   * <p>Internally counts matching manual window openings on {@code face} when manual openings are
   * active, delegates to {@link #distributedCountForFace(ShedParameters, WallFace, int)} when an
   * explicit window count is provided, or falls back to {@link
   * #legacyWindowCountForFace(ShedParameters, WallFace)}.
   *
   * @param params shed configuration parameters
   * @param face target wall face to query
   * @return number of windows assigned to {@code face}
   */
  static int windowCountForFace(ShedParameters params, WallFace face) {
    ShedOpeningsConfig config = params.openingsConfig();
    if (config.hasActiveManualOpenings()) {
      return (int)
          config.manualOpenings().stream().filter(op -> op.isWindow() && op.wall() == face).count();
    }
    if (config.explicitWindowCount() != null) {
      return distributedCountForFace(params, face, config.explicitWindowCount());
    }
    return legacyWindowCountForFace(params, face);
  }

  /**
   * Resolves the legacy placement-driven window count for a single wall face when neither manual
   * openings nor an explicit window count are configured. Used by {@link #totalWindowCount} and
   * {@link #windowCountForFace}.
   *
   * <p>Internally returns {@code 0} if windows are disabled or {@code face} is blocked for
   * openings; otherwise normalizes {@code params.windowPlacement()}, checks {@code
   * TWO_WALL_PLACEMENTS} (assigning 1 window per matching wall) and {@code SINGLE_WALL_PLACEMENTS}
   * (delegating to {@link #singleWallWindowCount}), and falls back to {@link #autoWindowFaces} with
   * 1 window per selected face.
   *
   * @param params shed configuration parameters
   * @param face target wall face to evaluate
   * @return legacy window count ({@code 0}, {@code 1}, or {@code 2}) for {@code face}
   */
  static int legacyWindowCountForFace(ShedParameters params, WallFace face) {
    if (!params.includeWindows() || params.isWallBlockedForOpenings(face)) {
      return 0;
    }
    String wp = UkPlanningInputs.normalizeAsciiLower(params.windowPlacement());
    Set<WallFace> twoWalls = TWO_WALL_PLACEMENTS.get(wp);
    if (twoWalls != null) {
      return twoWalls.contains(face) ? 1 : 0;
    }
    WallFace singleWall = SINGLE_WALL_PLACEMENTS.get(wp);
    if (singleWall != null) {
      return face == singleWall ? singleWallWindowCount(params, singleWall) : 0;
    }
    return autoWindowFaces(params).contains(face) ? 1 : 0;
  }

  /**
   * Distributes an explicit total window count round-robin across eligible preferred wall faces and
   * returns the share assigned to {@code face}. Used when {@code explicitWindowCount} is set
   * without manual openings.
   *
   * <p>Internally returns {@code 0} when {@code targetCount <= 0}; otherwise resolves the ordered
   * list of unblocked faces via {@link #resolvePreferredFaces(ShedParameters, String)} and iterates
   * {@code targetCount} times using modulo indexing {@code i % preferred.size()}, incrementing the
   * count whenever the selected face equals {@code face}.
   *
   * @param params shed configuration parameters
   * @param face wall face whose assigned window count is being counted
   * @param targetCount total explicit window count to distribute
   * @return number of windows allocated to {@code face}
   */
  private static int distributedCountForFace(
      ShedParameters params, WallFace face, int targetCount) {
    if (targetCount <= 0) {
      return 0;
    }
    String wp = UkPlanningInputs.normalizeAsciiLower(params.windowPlacement());
    List<WallFace> preferred = resolvePreferredFaces(params, wp);
    int assigned = 0;
    for (int i = 0; i < targetCount; i++) {
      WallFace target = preferred.get(i % preferred.size());
      if (target == face) {
        assigned++;
      }
    }
    return assigned;
  }

  /**
   * Resolves the ordered, unblocked list of preferred wall faces for distributing an explicit
   * window count. Used by {@link #distributedCountForFace(ShedParameters, WallFace, int)}.
   *
   * <p>Internally gathers candidate faces via {@link #collectPreferredCandidates(ShedParameters,
   * String)}, strips any wall blocked for openings, and inserts {@link
   * #firstUnblockedFallback(ShedParameters)} if every preferred candidate was blocked.
   *
   * @param params shed configuration parameters
   * @param wp normalized lowercase window placement string
   * @return non-empty list of unblocked {@link WallFace} targets in priority order
   */
  private static List<WallFace> resolvePreferredFaces(ShedParameters params, String wp) {
    List<WallFace> ordered = collectPreferredCandidates(params, wp);
    ordered.removeIf(params::isWallBlockedForOpenings);
    if (ordered.isEmpty()) {
      ordered.add(firstUnblockedFallback(params));
    }
    return ordered;
  }

  /**
   * Collects initial candidate wall faces matching a normalized window placement preference before
   * blocked-wall filtering. Used by {@link #resolvePreferredFaces(ShedParameters, String)}.
   *
   * <p>Internally matches {@code wp} against {@code TWO_WALL_PLACEMENTS} (preserving {@link
   * WallFace#values()} enum order) or {@code SINGLE_WALL_PLACEMENTS}; for automatic or unrecognized
   * values it starts from {@link #autoWindowFaces(ShedParameters)} and appends {@link
   * WallFace#LEFT_SIDE} when only one non-left face was selected so multi-window counts can spread
   * across walls.
   *
   * @param params shed configuration parameters
   * @param wp normalized lowercase window placement string
   * @return mutable list of candidate {@link WallFace} entries
   */
  private static List<WallFace> collectPreferredCandidates(ShedParameters params, String wp) {
    Set<WallFace> twoWalls = TWO_WALL_PLACEMENTS.get(wp);
    if (twoWalls != null) {
      return new ArrayList<>(
          java.util.Arrays.stream(WallFace.values()).filter(twoWalls::contains).toList());
    }
    WallFace single = SINGLE_WALL_PLACEMENTS.get(wp);
    if (single != null) {
      return new ArrayList<>(List.of(single));
    }
    List<WallFace> auto = new ArrayList<>(autoWindowFaces(params));
    if (auto.size() == 1 && !auto.contains(WallFace.LEFT_SIDE)) {
      auto.add(WallFace.LEFT_SIDE);
    }
    return auto;
  }

  /**
   * Selects a fallback wall face for window placement when all preferred candidate walls are
   * blocked. Used by {@link #resolvePreferredFaces(ShedParameters, String)}.
   *
   * <p>Internally scans {@code RIGHT_SIDE}, {@code FRONT}, {@code LEFT_SIDE}, and {@code BACK} in
   * order and returns the first wall not blocked for openings, defaulting to {@link
   * WallFace#RIGHT_SIDE} if all walls are blocked.
   *
   * @param params shed configuration parameters
   * @return first unblocked {@link WallFace}, or {@link WallFace#RIGHT_SIDE} as a final default
   */
  private static WallFace firstUnblockedFallback(ShedParameters params) {
    for (WallFace fallback :
        List.of(WallFace.RIGHT_SIDE, WallFace.FRONT, WallFace.LEFT_SIDE, WallFace.BACK)) {
      if (!params.isWallBlockedForOpenings(fallback)) {
        return fallback;
      }
    }
    return WallFace.RIGHT_SIDE;
  }

  /**
   * Produces a human-readable summary label describing where windows are located on the shed. Used
   * in calculation summaries, checklists, and UI displays.
   *
   * <p>Internally returns {@code "None"} when {@link #totalWindowCount(ShedParameters)} is zero or
   * less; for non-manual configurations it looks up the normalized placement key in {@code
   * PLACEMENT_LABELS}, and otherwise delegates to {@link #joinActiveFaces(ShedParameters)}.
   *
   * @param params shed configuration parameters
   * @return display label such as {@code "Both Sides"}, {@code "Front & Right Side"}, or {@code
   *     "None"}
   */
  static String describeWindowPlacement(ShedParameters params) {
    if (totalWindowCount(params) <= 0) {
      return "None";
    }
    if (!params.openingsConfig().hasActiveManualOpenings()) {
      String label =
          PLACEMENT_LABELS.get(UkPlanningInputs.normalizeAsciiLower(params.windowPlacement()));
      if (label != null) {
        return label;
      }
    }
    return joinActiveFaces(params);
  }

  /**
   * Formats a combined label of all wall faces that currently have at least one window. Used as a
   * fallback by {@link #describeWindowPlacement(ShedParameters)} for manual or automatic layouts.
   *
   * <p>Internally iterates {@link WallFace#values()} in declaration order, collects {@link
   * WallFace#shortLabel()} for every face where {@link #windowCountForFace} is positive, and joins
   * them with {@code " & "} (returning {@code "None"} if empty).
   *
   * @param params shed configuration parameters
   * @return joined short labels of active window faces, or {@code "None"}
   */
  private static String joinActiveFaces(ShedParameters params) {
    List<String> faces = new ArrayList<>();
    for (WallFace face : WallFace.values()) {
      if (windowCountForFace(params, face) > 0) {
        faces.add(face.shortLabel());
      }
    }
    return faces.isEmpty() ? "None" : String.join(" & ", faces);
  }

  /**
   * Computes how many windows fit on a single named wall under legacy placement rules. Used by
   * {@link #legacyWindowCountForFace(ShedParameters, WallFace)} for single-wall placements.
   *
   * <p>Internally selects front/back or side wall length based on {@code face}, checks whether the
   * door is located on that same wall, and returns {@code 2} only if the wall is at least {@code
   * 3.0} m long and has no door; otherwise returns {@code 1}.
   *
   * @param params shed configuration parameters
   * @param face target single wall face
   * @return {@code 2} for long door-free walls, or {@code 1} otherwise
   */
  private static int singleWallWindowCount(ShedParameters params, WallFace face) {
    boolean frontOrBack = face == WallFace.FRONT || face == WallFace.BACK;
    double wallLength =
        frontOrBack ? params.frontWallLengthMeters() : params.sideWallLengthMeters();
    boolean doorOnSameWall =
        switch (face) {
          case FRONT -> params.isDoorOnFront();
          case BACK -> params.isDoorOnBack();
          case LEFT_SIDE -> params.isDoorOnLeftSide();
          case RIGHT_SIDE -> params.isDoorOnRightSide();
        };
    return wallLength >= TWO_WINDOW_SPAN_THRESHOLD_M && !doorOnSameWall ? 2 : 1;
  }

  /**
   * Automatically selects unblocked wall faces for windows when no explicit placement preset is
   * specified. Used by {@link #legacyWindowCountForFace} and {@link #collectPreferredCandidates}.
   *
   * <p>Internally checks whether the shed is at least {@code 3.0} m long (two-window layout) and
   * whether the door is centered on the front wall; chooses {@code LEFT_SIDE} and {@code
   * RIGHT_SIDE} for two-window front-center-door sheds, {@code FRONT} plus an adjacent side
   * otherwise, or a single {@code RIGHT_SIDE}/{@code FRONT} face for shorter sheds, then removes
   * blocked walls and falls back to {@link WallFace#RIGHT_SIDE} if none remain.
   *
   * @param params shed configuration parameters
   * @return immutable set of automatically selected {@link WallFace} targets
   */
  private static Set<WallFace> autoWindowFaces(ShedParameters params) {
    boolean twoWindows = params.lengthMeters() >= TWO_WINDOW_SPAN_THRESHOLD_M;
    boolean frontCenterDoor =
        params.isDoorOnFront() && !params.isDoorFrontLeft() && !params.isDoorFrontRight();
    Set<WallFace> candidates = new java.util.LinkedHashSet<>();
    if (twoWindows) {
      if (frontCenterDoor) {
        candidates.add(WallFace.LEFT_SIDE);
        candidates.add(WallFace.RIGHT_SIDE);
      } else {
        candidates.add(WallFace.FRONT);
        candidates.add(params.isDoorOnLeftSide() ? WallFace.LEFT_SIDE : WallFace.RIGHT_SIDE);
      }
    } else {
      candidates.add(frontCenterDoor ? WallFace.RIGHT_SIDE : WallFace.FRONT);
    }
    candidates.removeIf(params::isWallBlockedForOpenings);
    if (candidates.isEmpty()) {
      candidates.add(WallFace.RIGHT_SIDE);
    }
    return Set.copyOf(candidates);
  }
}
