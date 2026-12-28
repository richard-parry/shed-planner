package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UpvcOpeningInstructionSupportTest {

  @Test
  void generatesFramingAndInstallationInstructionsForUpvcFrenchAndBiFoldDoors() {
    ShedParameters bifold =
        new ShedParameters(
            3.6,
            3.0,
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
            "Front",
            "uPVC Bi-Fold Doors (3.0m Wide Full Opening)",
            new ShedOpeningsConfig(1, ShedWindowType.UPVC_OPENING, false, null),
            ShedInsulationSpec.NONE,
            ShedFinishSpec.DEFAULT,
            ShedEnvelopeSpec.DEFAULT);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(bifold);

    assertThat(
            UpvcOpeningInstructionSupport.buildDoorNote(
                bifold, ShedDoorType.BIFOLD_3000, 3020, 3114))
        .contains("3020x1950mm", "4 jack studs", "roller-track deflection");
    assertThat(UpvcOpeningInstructionSupport.buildDoorInstallStep(ShedDoorType.BIFOLD_3000))
        .contains("toe-and-heel", "low-expansion foam", "bridge/glazing packers");
    assertThat(UpvcOpeningInstructionSupport.buildDoorInstallStep(ShedDoorType.FRENCH_UPVC))
        .contains("neutral-cure silicone", "toe-and-heel");
    assertThat(UpvcOpeningInstructionSupport.buildDoorInstallStep(ShedDoorType.FRENCH_TIMBER))
        .contains("glazed timber Double French Doors", "equal diagonals");
    assertThat(UpvcOpeningInstructionSupport.buildDoorInstallStep(ShedDoorType.UPVC_SINGLE))
        .contains("De-glaze glass panel", "low-expansion foam ONLY");
    assertThat(UpvcOpeningInstructionSupport.buildWindowStepNote(bifold, calc))
        .contains("620x620mm", "uPVC window opening", "toe-and-heel");
    assertThat(UpvcOpeningInstructionSupport.buildWindowSummaryNote(bifold, calc))
        .contains("uPVC Opening", "620x620mm");
  }
}
