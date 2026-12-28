package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DoorOptionSupportTest {

  @Test
  void resolvesEligibilityAndWallLengthAcrossFrontOrientationsAndPlacements() {
    // 8x6 ft (1.83 x 2.44m), default front = Width
    assertThat(DoorOptionSupport.resolveDoorWallMeters("1.83", "2.44", "", "Front Center"))
        .isEqualTo(1.83);
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("1.83", "2.44", "", "Front Center")).isFalse();
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("1.83", "2.44", "Width", "Back Center"))
        .isFalse();
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("1.83", "2.44", "Width", "Left Side"))
        .isTrue();
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("1.83", "2.44", "Width", "Right Side"))
        .isTrue();

    // Flipping frontWall to Length makes Front/Back 2.44m (allowed) and Sides 1.83m (disallowed)
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("1.83", "2.44", "Length", "Front Center"))
        .isTrue();
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("1.83", "2.44", "Length", "Left Side"))
        .isFalse();

    // Exact boundary at 2.10m
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("2.09", "3.0", "Width", "Front Center"))
        .isFalse();
    assertThat(DoorOptionSupport.isDoubleDoorAllowed("2.10", "3.0", "Width", "Front Center"))
        .isTrue();
  }

  @Test
  void formatsHelpfulHintsAndNormalizesDoorTypes() {
    assertThat(DoorOptionSupport.formatDoorWallHint("2.44", "3.0", "Width", "Front Center"))
        .contains("2.44m", "Single Door", "Stable Door", "Double Doors (1.5m)", "French");
    assertThat(DoorOptionSupport.formatDoorWallHint("1.83", "2.44", "Width", "Front Center"))
        .contains("Single or Stable door (0.85m) only", ">= 2.1m", "1.83m");
    assertThat(DoorOptionSupport.formatDoorWallHint("3.0", "3.0", "Width", "Front Center"))
        .contains("2.4m uPVC Bi-Fold");
    assertThat(DoorOptionSupport.formatDoorWallHint("3.6", "3.0", "Width", "Front Center"))
        .contains("3.0m full-opening uPVC Bi-Fold");

    assertThat(DoorOptionSupport.availableDoorTypes("1.2", "2.0", "Width", "Front Center"))
        .containsExactly("Single Door", "Stable Door");
    assertThat(DoorOptionSupport.availableDoorTypes("1.83", "2.44", "Width", "Front Center"))
        .containsExactly("Single Door", "Stable Door", "uPVC Single Door");
    assertThat(DoorOptionSupport.availableDoorTypes("2.44", "3.0", "Width", "Front Center"))
        .containsExactly(
            "Single Door",
            "Double Doors",
            "Stable Door",
            "uPVC Single Door",
            "Double French Doors (Timber)",
            "uPVC Double French Doors");
    assertThat(DoorOptionSupport.availableDoorTypes("3.0", "3.0", "Width", "Front Center"))
        .contains("uPVC Bi-Fold Doors (2.4m Full Opening)")
        .doesNotContain("uPVC Bi-Fold Doors (3.0m Wide Full Opening)");
    assertThat(DoorOptionSupport.availableDoorTypes("3.6", "3.0", "Width", "Front Center"))
        .contains(
            "uPVC Bi-Fold Doors (2.4m Full Opening)",
            "uPVC Bi-Fold Doors (3.0m Wide Full Opening)");

    assertThat(DoorOptionSupport.normalizeDoorType("Double")).isEqualTo("Double Doors");
    assertThat(DoorOptionSupport.normalizeDoorType("  double doors ")).isEqualTo("Double Doors");
    assertThat(DoorOptionSupport.normalizeDoorType("Stable")).isEqualTo("Stable Door");
    assertThat(DoorOptionSupport.normalizeDoorType("SINGLE")).isEqualTo("Single Door");
    assertThat(DoorOptionSupport.normalizeDoorType("uPVC Single Door"))
        .isEqualTo("uPVC Single Door");
    assertThat(DoorOptionSupport.normalizeDoorType("Double French Doors (Timber)"))
        .isEqualTo("Double French Doors (Timber)");
    assertThat(DoorOptionSupport.normalizeDoorType("uPVC Double French Doors"))
        .isEqualTo("uPVC Double French Doors");
    assertThat(DoorOptionSupport.normalizeDoorType("uPVC Bi-Fold Doors (2.4m Full Opening)"))
        .isEqualTo("uPVC Bi-Fold Doors (2.4m Full Opening)");
    assertThat(DoorOptionSupport.normalizeDoorType("uPVC Bi-Fold Doors (3.0m Wide Full Opening)"))
        .isEqualTo("uPVC Bi-Fold Doors (3.0m Wide Full Opening)");
    assertThat(DoorOptionSupport.normalizeDoorType("")).isEmpty();
    assertThat(DoorOptionSupport.normalizeDoorType(null)).isEmpty();
    assertThat(DoorOptionSupport.normalizeDoorType("sliding")).isEmpty();

    assertThat(
            DoorOptionSupport.degradeDoorTypeIfNeeded(
                DoorOptionSupport.BIFOLD_3000, "3.0", "3.0", "Width", "Front Center"))
        .isEqualTo(DoorOptionSupport.BIFOLD_2400);
    assertThat(
            DoorOptionSupport.degradeDoorTypeIfNeeded(
                DoorOptionSupport.BIFOLD_2400, "2.4", "3.0", "Width", "Front Center"))
        .isEqualTo(DoorOptionSupport.FRENCH_UPVC);
    assertThat(
            DoorOptionSupport.degradeDoorTypeIfNeeded(
                DoorOptionSupport.FRENCH_UPVC, "1.8", "3.0", "Width", "Front Center"))
        .isEqualTo(DoorOptionSupport.UPVC_SINGLE);
    assertThat(
            DoorOptionSupport.degradeDoorTypeIfNeeded(
                DoorOptionSupport.UPVC_SINGLE, "1.2", "3.0", "Width", "Front Center"))
        .isEqualTo(DoorOptionSupport.SINGLE_DOOR);
  }
}
