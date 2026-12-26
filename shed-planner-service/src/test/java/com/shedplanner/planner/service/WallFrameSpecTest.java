package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WallFrameSpecTest {

  @Test
  void computesFourWallProfilesAcrossRoofsAndFrontOrientations() {
    ShedParameters apexWidth =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            false,
            "Width",
            "");
    ShedCalculationResult apexCalc = ShedPlanCalculator.calculate(apexWidth);
    assertThat(WallFrameSpec.forFace(apexWidth, apexCalc, WallFace.FRONT).wallLengthMeters())
        .isEqualTo(2.4);
    assertThat(WallFrameSpec.forFace(apexWidth, apexCalc, WallFace.LEFT_SIDE).wallLengthMeters())
        .isEqualTo(3.6);
    assertThat(WallFrameSpec.forFace(apexWidth, apexCalc, WallFace.FRONT).isTapered()).isFalse();
    assertThat(WallFrameSpec.forFace(apexWidth, apexCalc, WallFace.FRONT).studTopY(140))
        .isEqualTo(28);
    assertThat(WallFrameSpec.forFace(apexWidth, apexCalc, WallFace.FRONT).openingsSummary())
        .isEqualTo("Door");
    assertThat(WallFrameSpec.forFace(apexWidth, apexCalc, WallFace.BACK).openingsSummary())
        .isEqualTo("Solid");
    assertThat(WallFrameSpec.describeWindowPlacement(apexWidth)).isEqualTo("None");

    // Pent roof with front = Width
    ShedParameters pentWidth =
        new ShedParameters(
            2.4,
            3.0,
            2.1,
            "Paving Slabs",
            "Pent Roof",
            "Feather Board",
            "Felt",
            600,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult pwCalc = ShedPlanCalculator.calculate(pentWidth);
    WallFrameSpec pwFront = WallFrameSpec.forFace(pentWidth, pwCalc, WallFace.FRONT);
    WallFrameSpec pwBack = WallFrameSpec.forFace(pentWidth, pwCalc, WallFace.BACK);
    WallFrameSpec pwLeft = WallFrameSpec.forFace(pentWidth, pwCalc, WallFace.LEFT_SIDE);
    WallFrameSpec pwRight = WallFrameSpec.forFace(pentWidth, pwCalc, WallFace.RIGHT_SIDE);
    assertThat(pwFront.isTapered()).isTrue();
    assertThat(pwFront.leftHeightMm()).isGreaterThan(pwFront.rightHeightMm());
    assertThat(pwBack.leftHeightMm()).isLessThan(pwBack.rightHeightMm());
    assertThat(pwLeft.leftHeightMm()).isEqualTo(pwLeft.rightHeightMm()).isGreaterThan(2100);
    assertThat(pwRight.leftHeightMm()).isEqualTo(pwRight.rightHeightMm()).isEqualTo(2100);
    assertThat(pwFront.studTopY(46)).isEqualTo(28);
    assertThat(pwFront.studTopY(234)).isEqualTo(40);

    // Pent roof with front = Length
    ShedParameters pentLen = params("Pent Roof", "Width", "Front Center", false, "Length", "");
    ShedCalculationResult plCalc = ShedPlanCalculator.calculate(pentLen);
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.FRONT).wallLengthMeters())
        .isEqualTo(3.6);
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.LEFT_SIDE).wallLengthMeters())
        .isEqualTo(2.4);
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.FRONT).isTapered()).isFalse();
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.FRONT).leftHeightMm())
        .isGreaterThan(2200);
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.BACK).leftHeightMm())
        .isEqualTo(2200);
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.LEFT_SIDE).leftHeightMm())
        .isLessThan(WallFrameSpec.forFace(pentLen, plCalc, WallFace.LEFT_SIDE).rightHeightMm());
    assertThat(WallFrameSpec.forFace(pentLen, plCalc, WallFace.RIGHT_SIDE).leftHeightMm())
        .isGreaterThan(WallFrameSpec.forFace(pentLen, plCalc, WallFace.RIGHT_SIDE).rightHeightMm());

    // Lean-To with front = Width (standardised with Pent/Flat: LEFT_SIDE tall & blocked)
    ShedParameters leanWidth = params("Lean-To", "Width", "Back Center", false, "Width", "");
    ShedCalculationResult lwCalc = ShedPlanCalculator.calculate(leanWidth);
    assertThat(WallFrameSpec.forFace(leanWidth, lwCalc, WallFace.FRONT).leftHeightMm())
        .isGreaterThan(WallFrameSpec.forFace(leanWidth, lwCalc, WallFace.FRONT).rightHeightMm());
    assertThat(WallFrameSpec.forFace(leanWidth, lwCalc, WallFace.BACK).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.CENTER);
    assertThat(WallFrameSpec.forFace(leanWidth, lwCalc, WallFace.LEFT_SIDE).leftHeightMm())
        .isGreaterThan(2200);
    assertThat(WallFrameSpec.forFace(leanWidth, lwCalc, WallFace.RIGHT_SIDE).leftHeightMm())
        .isEqualTo(2200);
    ShedParameters leanWidthBlockedDoor =
        params("Lean-To", "Width", "Left Side", true, "Width", "Both Sides");
    ShedCalculationResult lwbCalc = ShedPlanCalculator.calculate(leanWidthBlockedDoor);
    assertThat(WallFrameSpec.forFace(leanWidthBlockedDoor, lwbCalc, WallFace.LEFT_SIDE).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.NONE);
    assertThat(WallFrameSpec.forFace(leanWidthBlockedDoor, lwbCalc, WallFace.FRONT).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.CENTER);
    assertThat(WallFrameSpec.windowCountForFace(leanWidthBlockedDoor, WallFace.LEFT_SIDE)).isZero();

    // Lean-To with front = Length (BACK tall & blocked)
    ShedParameters leanLen = params("Lean-To", "Width", "Left Side", false, "Length", "");
    ShedCalculationResult llCalc = ShedPlanCalculator.calculate(leanLen);
    assertThat(WallFrameSpec.forFace(leanLen, llCalc, WallFace.FRONT).leftHeightMm())
        .isEqualTo(2200);
    assertThat(WallFrameSpec.forFace(leanLen, llCalc, WallFace.BACK).leftHeightMm())
        .isGreaterThan(2200);
    assertThat(WallFrameSpec.forFace(leanLen, llCalc, WallFace.LEFT_SIDE).leftHeightMm())
        .isGreaterThan(WallFrameSpec.forFace(leanLen, llCalc, WallFace.LEFT_SIDE).rightHeightMm());
    assertThat(WallFrameSpec.forFace(leanLen, llCalc, WallFace.RIGHT_SIDE).leftHeightMm())
        .isLessThan(WallFrameSpec.forFace(leanLen, llCalc, WallFace.RIGHT_SIDE).rightHeightMm());
    assertThat(WallFrameSpec.forFace(leanLen, llCalc, WallFace.LEFT_SIDE).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.CENTER);
    ShedParameters leanLenBlockedDoor =
        params("Lean-To", "Width", "Back Center", true, "Length", "Back");
    ShedCalculationResult llbCalc = ShedPlanCalculator.calculate(leanLenBlockedDoor);
    assertThat(WallFrameSpec.forFace(leanLenBlockedDoor, llbCalc, WallFace.BACK).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.NONE);
    assertThat(WallFrameSpec.forFace(leanLenBlockedDoor, llbCalc, WallFace.FRONT).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.CENTER);
    assertThat(WallFrameSpec.windowCountForFace(leanLenBlockedDoor, WallFace.BACK)).isZero();

    // Flat Roof along Length with front = Width vs front = Length
    ShedParameters flatLenWidth = params("Flat Roof", "Length", "Right Side", false, "Width", "");
    ShedCalculationResult flwCalc = ShedPlanCalculator.calculate(flatLenWidth);
    assertThat(WallFrameSpec.forFace(flatLenWidth, flwCalc, WallFace.FRONT).isTapered()).isFalse();
    assertThat(WallFrameSpec.forFace(flatLenWidth, flwCalc, WallFace.LEFT_SIDE).leftTopY())
        .isEqualTo(34);
    assertThat(WallFrameSpec.forFace(flatLenWidth, flwCalc, WallFace.LEFT_SIDE).rightTopY())
        .isEqualTo(28);
    assertThat(WallFrameSpec.forFace(flatLenWidth, flwCalc, WallFace.RIGHT_SIDE).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.CENTER);

    ShedParameters flatLenFrontLen =
        params("Flat Roof", "Length", "Front Left", false, "Length", "");
    ShedCalculationResult fllCalc = ShedPlanCalculator.calculate(flatLenFrontLen);
    assertThat(WallFrameSpec.forFace(flatLenFrontLen, fllCalc, WallFace.FRONT).leftTopY())
        .isEqualTo(28);
    assertThat(WallFrameSpec.forFace(flatLenFrontLen, fllCalc, WallFace.FRONT).rightTopY())
        .isEqualTo(34);
    assertThat(WallFrameSpec.forFace(flatLenFrontLen, fllCalc, WallFace.FRONT).doorSlot())
        .isEqualTo(WallFrameSpec.DoorSlot.LEFT);
    assertThat(WallFrameSpec.forFace(flatLenFrontLen, fllCalc, WallFace.LEFT_SIDE).leftTopY())
        .isEqualTo(28);
    assertThat(WallFrameSpec.forFace(flatLenFrontLen, fllCalc, WallFace.RIGHT_SIDE).leftTopY())
        .isEqualTo(34);
  }

  @Test
  void resolvesExplicitAndAutoWindowPlacementAndNonOverlappingCoordinates() {
    ShedParameters bothSides =
        params("Apex Roof", "Width", "Front Center", true, "Width", "Both Sides");
    assertThat(WallFrameSpec.totalWindowCount(bothSides)).isEqualTo(2);
    assertThat(WallFrameSpec.windowCountForFace(bothSides, WallFace.LEFT_SIDE)).isEqualTo(1);
    assertThat(WallFrameSpec.windowCountForFace(bothSides, WallFace.RIGHT_SIDE)).isEqualTo(1);
    assertThat(WallFrameSpec.windowCountForFace(bothSides, WallFace.FRONT)).isZero();
    assertThat(WallFrameSpec.describeWindowPlacement(bothSides)).isEqualTo("Both Sides");

    ShedParameters frontLeft =
        params("Apex Roof", "Width", "Front Right", true, "Width", "Front & Left Side");
    assertThat(WallFrameSpec.windowCountForFace(frontLeft, WallFace.FRONT)).isEqualTo(1);
    assertThat(WallFrameSpec.windowCountForFace(frontLeft, WallFace.LEFT_SIDE)).isEqualTo(1);
    assertThat(WallFrameSpec.describeWindowPlacement(frontLeft)).isEqualTo("Front & Left Side");
    assertThat(
            WallFrameSpec.forFace(
                    frontLeft, ShedPlanCalculator.calculate(frontLeft), WallFace.FRONT)
                .windowXs())
        .isEqualTo(List.of(64));

    ShedParameters frontRight =
        params("Apex Roof", "Width", "Front Left", true, "Width", "Front & Right Side");
    assertThat(WallFrameSpec.windowCountForFace(frontRight, WallFace.FRONT)).isEqualTo(1);
    assertThat(WallFrameSpec.windowCountForFace(frontRight, WallFace.RIGHT_SIDE)).isEqualTo(1);
    assertThat(WallFrameSpec.describeWindowPlacement(frontRight)).isEqualTo("Front & Right Side");
    assertThat(
            WallFrameSpec.forFace(
                    frontRight, ShedPlanCalculator.calculate(frontRight), WallFace.FRONT)
                .windowXs())
        .isEqualTo(List.of(174));

    // Single-wall placement: 2 windows when wall >= 3.0m and no door on same wall
    ShedParameters backTwo = params("Apex Roof", "Width", "Front Center", true, "Length", "Back");
    assertThat(WallFrameSpec.windowCountForFace(backTwo, WallFace.BACK)).isEqualTo(2);
    assertThat(WallFrameSpec.describeWindowPlacement(backTwo)).isEqualTo("Back");
    WallFrameSpec backSpec =
        WallFrameSpec.forFace(backTwo, ShedPlanCalculator.calculate(backTwo), WallFace.BACK);
    assertThat(backSpec.windowXs()).isEqualTo(List.of(68, 176));
    assertThat(backSpec.openingsSummary()).isEqualTo("2 Win");

    ShedParameters frontTwo = params("Apex Roof", "Width", "Back Center", true, "Length", "Front");
    assertThat(WallFrameSpec.windowCountForFace(frontTwo, WallFace.FRONT)).isEqualTo(2);
    assertThat(WallFrameSpec.describeWindowPlacement(frontTwo)).isEqualTo("Front");

    ShedParameters leftOneDoor =
        params("Apex Roof", "Width", "Left Side", true, "Width", "Left Side");
    assertThat(WallFrameSpec.windowCountForFace(leftOneDoor, WallFace.LEFT_SIDE)).isEqualTo(1);
    assertThat(WallFrameSpec.describeWindowPlacement(leftOneDoor)).isEqualTo("Left Side");
    WallFrameSpec leftSpec =
        WallFrameSpec.forFace(
            leftOneDoor, ShedPlanCalculator.calculate(leftOneDoor), WallFace.LEFT_SIDE);
    assertThat(leftSpec.windowXs()).isEqualTo(List.of(62));
    assertThat(leftSpec.openingsSummary()).isEqualTo("Door & 1 Win");

    ShedParameters rightTwo =
        params("Apex Roof", "Width", "Front Center", true, "Width", "Right Side");
    assertThat(WallFrameSpec.windowCountForFace(rightTwo, WallFace.RIGHT_SIDE)).isEqualTo(2);
    assertThat(WallFrameSpec.describeWindowPlacement(rightTwo)).isEqualTo("Right Side");

    // Auto mode (blank window_placement): 1 window for < 3.0m, 2 windows for >= 3.0m
    ShedParameters smallCenter =
        new ShedParameters(
            2.4,
            2.4,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Width",
            "");
    assertThat(WallFrameSpec.totalWindowCount(smallCenter)).isEqualTo(1);
    assertThat(WallFrameSpec.windowCountForFace(smallCenter, WallFace.RIGHT_SIDE)).isEqualTo(1);
    assertThat(WallFrameSpec.describeWindowPlacement(smallCenter)).isEqualTo("Right Side");

    ShedParameters smallLeft =
        new ShedParameters(
            2.4,
            2.4,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Left",
            true,
            "Width",
            "");
    assertThat(WallFrameSpec.windowCountForFace(smallLeft, WallFace.FRONT)).isEqualTo(1);
    assertThat(WallFrameSpec.describeWindowPlacement(smallLeft)).isEqualTo("Front");

    ShedParameters bigCenter = params("Apex Roof", "Width", "Front Center", true, "Width", "");
    assertThat(WallFrameSpec.describeWindowPlacement(bigCenter))
        .isEqualTo("Left Side & Right Side");

    ShedParameters bigLeftSideDoor = params("Apex Roof", "Width", "Left Side", true, "Width", "");
    assertThat(WallFrameSpec.describeWindowPlacement(bigLeftSideDoor))
        .isEqualTo("Front & Left Side");

    ShedParameters unknownFallback =
        params("Apex Roof", "Width", "Front Left", true, "Width", "Unrecognised");
    assertThat(WallFrameSpec.totalWindowCount(unknownFallback)).isEqualTo(2);
    assertThat(WallFrameSpec.describeWindowPlacement(unknownFallback))
        .isEqualTo("Front & Right Side");
  }

  @Test
  void enforcesDoubleDoorWallLengthAndPreventsWindowOverlap() {
    // 8x6 ft (1.83 x 2.44m) with default front = Width
    ShedParameters narrowFront =
        new ShedParameters(
            1.83,
            2.44,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            false,
            "Width",
            "",
            "Double");
    assertThat(narrowFront.isDoubleDoorAllowed()).isFalse();
    assertThat(narrowFront.isDoubleDoor()).isFalse();

    // Same 8x6 ft shed, door moved to Left Side (2.44m >= 2.1m) -> allowed!
    ShedParameters wideSide =
        new ShedParameters(
            1.83,
            2.44,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Left Side",
            true,
            "Width",
            "Left Side",
            "Double");
    assertThat(wideSide.isDoubleDoorAllowed()).isTrue();
    assertThat(wideSide.isDoubleDoor()).isTrue();
    WallFrameSpec sideSpec =
        WallFrameSpec.forFace(wideSide, ShedPlanCalculator.calculate(wideSide), WallFace.LEFT_SIDE);
    assertThat(sideSpec.doubleDoor()).isTrue();
    assertThat(sideSpec.windowXs()).isEqualTo(List.of(56));
    assertThat(sideSpec.openingsSummary()).isEqualTo("Double Door & 1 Win");

    // Flipping frontWall to Length makes Front Center 2.44m (allowed)
    ShedParameters wideFrontLeft =
        new ShedParameters(
            1.83,
            2.44,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Left",
            true,
            "Length",
            "Front",
            "Double");
    assertThat(wideFrontLeft.isDoubleDoor()).isTrue();
    WallFrameSpec frontLeftSpec =
        WallFrameSpec.forFace(
            wideFrontLeft, ShedPlanCalculator.calculate(wideFrontLeft), WallFace.FRONT);
    assertThat(frontLeftSpec.windowXs()).isEqualTo(List.of(180));

    ShedParameters wideFrontRight =
        new ShedParameters(
            1.83,
            2.44,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Right",
            true,
            "Length",
            "Front",
            "Double");
    assertThat(
            WallFrameSpec.forFace(
                    wideFrontRight, ShedPlanCalculator.calculate(wideFrontRight), WallFace.FRONT)
                .windowXs())
        .isEqualTo(List.of(60));
    assertThat(
            WallFrameSpec.forFace(
                    wideFrontRight, ShedPlanCalculator.calculate(wideFrontRight), WallFace.BACK)
                .doubleDoor())
        .isFalse();
  }

  private static ShedParameters params(
      String roofType,
      String fallDir,
      String doorPlacement,
      boolean includeWindows,
      String frontWall,
      String windowPlacement) {
    return new ShedParameters(
        2.4,
        3.6,
        2.2,
        "Paving Slabs",
        roofType,
        "Tongue and Groove",
        "Felt",
        400,
        "18mm OSB",
        "Deeper Timber Joists",
        fallDir,
        doorPlacement,
        includeWindows,
        frontWall,
        windowPlacement);
  }
}
