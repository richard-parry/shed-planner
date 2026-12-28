package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.dto.CutListItemDto;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoofFinishPlanSupportTest {

  @Test
  void calculatesRoofTrimAndGutteringForApexAndLeanToRoofs() {
    ShedParameters apex =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Shiplap",
            "Bitumen Sheets",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            false,
            "Width",
            "",
            "Single",
            ShedOpeningsConfig.DEFAULT,
            ShedInsulationSpec.NONE,
            ShedFinishSpec.DEFAULT,
            new ShedEnvelopeSpec("Vertical", true, true));

    ShedCalculationResult calc = ShedPlanCalculator.calculate(apex);
    assertThat(calc.roofFinishCalc().fasciaLengths2400()).isPositive();
    assertThat(calc.roofFinishCalc().dripTrimLengths2500()).isPositive();
    assertThat(calc.roofFinishCalc().gutterRuns()).isEqualTo(2);
    assertThat(calc.roofFinishCalc().gutterLengths2000()).isGreaterThanOrEqualTo(4);
    assertThat(calc.roofFinishCalc().downpipeKits()).isEqualTo(2);
    assertThat(calc.roofCoveringKey()).isEqualTo("roofing_bitumen_sheets");

    List<CutListItemDto> cutList = new ArrayList<>();
    RoofFinishPlanSupport.addCutListItems(cutList, apex, calc);
    assertThat(cutList)
        .extracting(CutListItemDto::component)
        .contains("Fascia & Bargeboard Trim", "Roof Drip & Verge Edge Trim")
        .anyMatch(c -> c.startsWith("Eaves Guttering"));

    assertThat(RoofFinishPlanSupport.buildTrimAndGutteringStep(apex, calc))
        .contains("fascia/bargeboard", "1:350 downward fall");
    assertThat(RoofFinishPlanSupport.buildTrimAndGutteringNotes(apex, calc))
        .contains("Roof trim:", "Guttering:");
  }

  @Test
  void generatesSpecificGuidanceAndPitchWarningForNewRoofingSheets() {
    assertThat(RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance("Bitumen Sheets", 3.5))
        .contains("50–70mm", "CRESTS", "PITCH WARNING");
    assertThat(
            RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance(
                "Polycarbonate Roofing Sheets", 10.0))
        .contains("UV-PROTECTED face UP", "3–4mm OVERSIZED", "NEVER acetic silicone");
    assertThat(
            RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance(
                "Fibre Cement Corrugated Roofing Sheets", 12.0))
        .contains("FFP3", "45 deg", "2nd & 5th corrugations", "crawling boards");
    assertThat(RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance("EPDM", 2.0)).isEmpty();
  }
}
