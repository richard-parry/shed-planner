package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UkSpanTablesTest {

  @Test
  void selectsFloorJoistsForStandardAndWideSpacing() {
    assertThat(UkSpanTables.selectFloorJoist(1.9, 400).imperialLabel()).isEqualTo("2x4");
    assertThat(UkSpanTables.selectFloorJoist(1.9, 600).imperialLabel()).isEqualTo("2x5");
    assertThat(UkSpanTables.selectFloorJoist(3.1, 400).imperialLabel()).isEqualTo("2x6");
    assertThat(UkSpanTables.selectFloorJoist(3.1, 600).imperialLabel()).isEqualTo("2x7");
    assertThat(UkSpanTables.selectFloorJoist(6.0, 400).imperialLabel()).isEqualTo("2x9");
    assertThat(UkSpanTables.selectFloorJoist(3.1, 400).displayLabel())
        .isEqualTo("47x150mm (2x6) C24");
  }

  @Test
  void selectsFlatAndPitchedRoofTimbersAndDetectsOverSpan() {
    assertThat(UkSpanTables.selectFlatRoofJoist(2.1, 400).imperialLabel()).isEqualTo("2x4");
    assertThat(UkSpanTables.selectFlatRoofJoist(2.1, 600).imperialLabel()).isEqualTo("2x5");
    assertThat(UkSpanTables.exceedsFlatRoofSingleSpan(4.85, 400)).isFalse();
    assertThat(UkSpanTables.exceedsFlatRoofSingleSpan(5.0, 400)).isTrue();
    assertThat(UkSpanTables.exceedsFlatRoofSingleSpan(4.3, 600)).isTrue();

    assertThat(UkSpanTables.selectPitchedRoofRafter(1.8, 400).imperialLabel()).isEqualTo("2x3");
    assertThat(UkSpanTables.selectPitchedRoofRafter(1.8, 600).imperialLabel()).isEqualTo("2x4");
    assertThat(UkSpanTables.selectPitchedRoofRafter(3.5, 400).imperialLabel()).isEqualTo("2x6");
    assertThat(UkSpanTables.exceedsPitchedRoofSingleSpan(5.1, 400)).isTrue();
    assertThat(UkSpanTables.exceedsPitchedRoofSingleSpan(4.4, 600)).isFalse();
  }

  @Test
  void selectsWallStudSizeBasedOnFootprintHeightAndSpacing() {
    assertThat(UkSpanTables.selectWallStud(1.8, 2.4, 2.1, 400).imperialLabel()).isEqualTo("2x2");
    assertThat(UkSpanTables.selectWallStud(1.8, 2.4, 2.1, 600).imperialLabel()).isEqualTo("2x3");
    assertThat(UkSpanTables.selectWallStud(3.0, 3.6, 2.4, 400).imperialLabel()).isEqualTo("2x3");
    assertThat(UkSpanTables.selectWallStud(3.0, 3.6, 2.4, 600).imperialLabel()).isEqualTo("2x4");
    assertThat(UkSpanTables.selectWallStud(2.4, 3.0, 2.6, 400).imperialLabel()).isEqualTo("2x4");
    assertThat(UkSpanTables.selectWallStud(4.5, 5.0, 2.3, 400).imperialLabel()).isEqualTo("2x4");
  }

  @Test
  void roundsToUkStockLengths() {
    assertThat(UkSpanTables.roundToStockLength(2.1)).isEqualTo(2.4);
    assertThat(UkSpanTables.roundToStockLength(2.4)).isEqualTo(2.4);
    assertThat(UkSpanTables.roundToStockLength(2.9)).isEqualTo(3.0);
    assertThat(UkSpanTables.roundToStockLength(3.5)).isEqualTo(3.6);
    assertThat(UkSpanTables.roundToStockLength(4.1)).isEqualTo(4.2);
    assertThat(UkSpanTables.roundToStockLength(4.7)).isEqualTo(4.8);
    assertThat(UkSpanTables.roundToStockLength(5.05)).isEqualTo(5.1);
  }

  @Test
  void providesWallStudHeightAndDoorHeaderSpanLimits() {
    assertThat(StructuralScreeningEvaluator.maxWallStudHeight(UkSpanTables.STUD_2X2, 400))
        .isEqualTo(2.2);
    assertThat(StructuralScreeningEvaluator.maxWallStudHeight(UkSpanTables.STUD_2X3, 400))
        .isEqualTo(2.5);
    assertThat(StructuralScreeningEvaluator.maxWallStudHeight(UkSpanTables.STUD_2X3, 600))
        .isEqualTo(2.3);
    assertThat(StructuralScreeningEvaluator.maxWallStudHeight(UkSpanTables.STUD_2X4, 600))
        .isEqualTo(3.0);

    assertThat(StructuralScreeningEvaluator.maxDoorHeaderSpan(UkSpanTables.STUD_2X2))
        .isEqualTo(1.00);
    assertThat(StructuralScreeningEvaluator.maxDoorHeaderSpan(UkSpanTables.STUD_2X3))
        .isEqualTo(1.35);
    assertThat(StructuralScreeningEvaluator.maxDoorHeaderSpan(UkSpanTables.STUD_2X4))
        .isEqualTo(1.80);
  }
}
