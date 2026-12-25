package com.shedplanner.planner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Declarative window placement rules across the four shed walls. */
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
    int total = 0;
    for (WallFace face : WallFace.values()) {
      total += windowCountForFace(params, face);
    }
    return total;
  }

  static int windowCountForFace(ShedParameters params, WallFace face) {
    if (!params.includeWindows()) {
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

  static String describeWindowPlacement(ShedParameters params) {
    if (!params.includeWindows()) {
      return "None";
    }
    String label =
        PLACEMENT_LABELS.get(UkPlanningInputs.normalizeAsciiLower(params.windowPlacement()));
    if (label != null) {
      return label;
    }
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
    if (!twoWindows) {
      return Set.of(frontCenterDoor ? WallFace.RIGHT_SIDE : WallFace.FRONT);
    }
    if (frontCenterDoor) {
      return Set.of(WallFace.LEFT_SIDE, WallFace.RIGHT_SIDE);
    }
    return params.isDoorOnLeftSide()
        ? Set.of(WallFace.FRONT, WallFace.LEFT_SIDE)
        : Set.of(WallFace.FRONT, WallFace.RIGHT_SIDE);
  }
}
