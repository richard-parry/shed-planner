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

  private static List<WallFace> resolvePreferredFaces(ShedParameters params, String wp) {
    List<WallFace> ordered = collectPreferredCandidates(params, wp);
    ordered.removeIf(params::isWallBlockedForOpenings);
    if (ordered.isEmpty()) {
      ordered.add(firstUnblockedFallback(params));
    }
    return ordered;
  }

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

  private static WallFace firstUnblockedFallback(ShedParameters params) {
    for (WallFace fallback :
        List.of(WallFace.RIGHT_SIDE, WallFace.FRONT, WallFace.LEFT_SIDE, WallFace.BACK)) {
      if (!params.isWallBlockedForOpenings(fallback)) {
        return fallback;
      }
    }
    return WallFace.RIGHT_SIDE;
  }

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

  private static String joinActiveFaces(ShedParameters params) {
    List<String> faces = new ArrayList<>();
    for (WallFace face : WallFace.values()) {
      if (windowCountForFace(params, face) > 0) {
        faces.add(face.shortLabel());
      }
    }
    return faces.isEmpty() ? "None" : String.join(" & ", faces);
  }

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
