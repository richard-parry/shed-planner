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
        .contains("2.44m", "Single Door", "Stable Door", "Double Doors (1.5m)");
    assertThat(DoorOptionSupport.formatDoorWallHint("1.83", "2.44", "Width", "Front Center"))
        .contains("Single or Stable door (0.85m) only", ">= 2.1m", "1.83m");
    assertThat(DoorOptionSupport.availableDoorTypes("1.83", "2.44", "Width", "Front Center"))
        .containsExactly("Single Door", "Stable Door");
    assertThat(DoorOptionSupport.availableDoorTypes("2.44", "3.0", "Width", "Front Center"))
        .containsExactly("Single Door", "Double Doors", "Stable Door");

    assertThat(DoorOptionSupport.normalizeDoorType("Double")).isEqualTo("Double Doors");
    assertThat(DoorOptionSupport.normalizeDoorType("  double doors ")).isEqualTo("Double Doors");
    assertThat(DoorOptionSupport.normalizeDoorType("Stable")).isEqualTo("Stable Door");
    assertThat(DoorOptionSupport.normalizeDoorType("SINGLE")).isEqualTo("Single Door");
    assertThat(DoorOptionSupport.normalizeDoorType("")).isEmpty();
    assertThat(DoorOptionSupport.normalizeDoorType(null)).isEmpty();
    assertThat(DoorOptionSupport.normalizeDoorType("sliding")).isEmpty();
  }
}
