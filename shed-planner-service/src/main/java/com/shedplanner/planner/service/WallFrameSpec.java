package com.shedplanner.planner.service;

import java.util.List;
import java.util.Locale;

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
    WallHeights forFace(WallFace face) {
      return switch (face) {
        case FRONT -> front;
        case BACK -> back;
        case LEFT_SIDE -> left;
        case RIGHT_SIDE -> right;
      };
    }
  }

  static WallFrameSpec forFace(ShedParameters params, ShedCalculationResult calc, WallFace face) {
    boolean frontOrBack = face == WallFace.FRONT || face == WallFace.BACK;
    double wallLength =
        frontOrBack ? params.frontWallLengthMeters() : params.sideWallLengthMeters();
    int studCount = (int) Math.ceil(wallLength / (params.studSpacingMm() / 1000.0)) + 1;
    WallHeights heights = computeHeights(params, calc, face);
    DoorSlot doorSlot = doorSlotForFace(params, face);
    boolean hasDoubleDoor = doorSlot != DoorSlot.NONE && params.isDoubleDoor();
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

  static int totalWindowCount(ShedParameters params) {
    return WallWindowLayout.totalWindowCount(params);
  }

  static int windowCountForFace(ShedParameters params, WallFace face) {
    return WallWindowLayout.windowCountForFace(params, face);
  }

  static String describeWindowPlacement(ShedParameters params) {
    return WallWindowLayout.describeWindowPlacement(params);
  }

  boolean isTapered() {
    return leftHeightMm != rightHeightMm;
  }

  int studTopY(int x) {
    if (leftTopY == rightTopY) {
      return leftTopY;
    }
    return leftTopY + (x - FRAME_LEFT_X) * (rightTopY - leftTopY) / FRAME_WIDTH_PX;
  }

  List<Integer> windowXs() {
    if (windowCount <= 0) {
      return List.of();
    }
    if (windowCount >= MULTI_WINDOW_MIN) {
      return doorSlot == DoorSlot.NONE ? List.of(68, 176) : List.of(60, 184);
    }
    return List.of(singleWindowX());
  }

  private int singleWindowX() {
    return switch (doorSlot) {
      case LEFT -> doubleDoor ? 180 : 174;
      case RIGHT -> doubleDoor ? 60 : 64;
      case CENTER -> doubleDoor ? 56 : 62;
      case NONE -> 122;
    };
  }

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

  private static DoorSlot doorSlotForFace(ShedParameters params, WallFace face) {
    return switch (face) {
      case FRONT -> frontDoorSlot(params);
      case BACK -> params.isDoorOnBack() ? DoorSlot.CENTER : DoorSlot.NONE;
      case LEFT_SIDE -> params.isDoorOnLeftSide() ? DoorSlot.CENTER : DoorSlot.NONE;
      case RIGHT_SIDE -> params.isDoorOnRightSide() ? DoorSlot.CENTER : DoorSlot.NONE;
    };
  }

  private static DoorSlot frontDoorSlot(ShedParameters params) {
    if (params.isDoorFrontLeft()) {
      return DoorSlot.LEFT;
    }
    if (params.isDoorFrontRight()) {
      return DoorSlot.RIGHT;
    }
    return params.isDoorOnFront() ? DoorSlot.CENTER : DoorSlot.NONE;
  }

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

  private static MonoPitchProfile selectProfile(
      ShedParameters params,
      WallHeights high,
      WallHeights low,
      WallHeights highLow,
      WallHeights lowHigh) {
    boolean isLeanTo = params.roofType().toLowerCase(Locale.ROOT).contains("lean");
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
    return isLeanTo
        ? new MonoPitchProfile(lowHigh, highLow, low, high)
        : new MonoPitchProfile(highLow, lowHigh, high, low);
  }
}
