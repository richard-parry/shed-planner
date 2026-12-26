package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.domain.ShedProject;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ShedVisualPromptBuilderTest {

  @Test
  void buildsPromptWithCustomSettingAndDefaultSetting() {
    ShedProject project =
        new ShedProject(
            "owner-1", "Workshop Shed", "Compact timber workshop", Instant.now(), Instant.now());
    ShedParameters params =
        new ShedParameters(
            3.0,
            4.5,
            2.4,
            "Poured Concrete",
            "Apex Roof",
            "Feather Board",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");

    String customPrompt =
        ShedVisualPromptBuilder.buildPrompt(project, params, "Gravel courtyard beside brick wall");
    assertThat(customPrompt)
        .contains("Workshop Shed")
        .contains("3.0m wide by 4.5m deep by 2.4m high")
        .contains("Compact timber workshop")
        .contains("Apex Roof")
        .contains("Feather Board")
        .contains("EPDM")
        .contains("Poured Concrete")
        .contains("Gravel courtyard beside brick wall")
        .contains("no watermarks");

    String defaultPrompt = ShedVisualPromptBuilder.buildPrompt(project, params, "   ");
    assertThat(defaultPrompt)
        .contains("neat British back garden")
        .contains("entrance door positioned on the Front Center")
        .contains("windowless solid walls with no windows");
    assertThat(defaultPrompt.length()).isLessThan(2000);

    ShedParameters flatWin =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Flat Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "22mm Flooring Boards",
            "Deeper Timber Joists",
            "Length",
            "Front Left",
            true,
            "Length",
            "Front & Right Side");
    assertThat(ShedVisualPromptBuilder.geminiViews()).hasSize(4);
    for (ShedVisualPromptBuilder.VisualView view : ShedVisualPromptBuilder.geminiViews()) {
      String viewPrompt = ShedVisualPromptBuilder.buildViewPrompt(project, flatWin, "Garden", view);
      assertThat(viewPrompt)
          .contains("Flat Roof with subtle 2.4-degree drainage slope across the length")
          .contains("front entrance elevation along the 3.6m length side")
          .contains("Front Left")
          .contains("glazed timber-framed shed windows on the Front & Right Side")
          .contains("no watermarks");
      assertThat(viewPrompt.length()).isLessThan(2000);
    }
    String rearPrompt =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, flatWin, "Garden", ShedVisualPromptBuilder.geminiViews().get(1));
    assertThat(rearPrompt).contains("opposite rear three-quarter exterior angle");
    String interiorFromDoor =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, flatWin, "Garden", ShedVisualPromptBuilder.geminiViews().get(2));
    assertThat(interiorFromDoor)
        .contains("interior architectural photograph")
        .contains("22mm Flooring Boards")
        .contains("glazed windows and doorway");
    String interiorTowardDoor =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, flatWin, "Garden", ShedVisualPromptBuilder.geminiViews().get(3));
    assertThat(interiorTowardDoor).contains("looking back toward the open entrance doorway");

    ShedParameters doubleDoor =
        new ShedParameters(
            2.4,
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
            false,
            "Width",
            "",
            "Double");
    assertThat(ShedVisualPromptBuilder.buildPrompt(project, doubleDoor, "Garden"))
        .contains("double timber ledged-and-braced shed doors positioned on the Front Center");

    ShedParameters fullP4 =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "22mm Flooring Boards",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Width",
            "Both Sides",
            "Stable Door",
            new ShedOpeningsConfig(2, ShedWindowType.OPENING, false, java.util.List.of()),
            new ShedInsulationSpec("Walls & Roof", 50, "12mm Plywood"),
            new ShedFinishSpec("Shed Paint", "Forest Green"));
    String extFront =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, fullP4, "Garden", ShedVisualPromptBuilder.geminiViews().get(0));
    assertThat(extFront)
        .contains("stable (Dutch) shed door")
        .contains("2 opening casement glazed timber shed windows")
        .contains("forest green")
        .contains("exterior shed paint");
    String extRear =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, fullP4, "Garden", ShedVisualPromptBuilder.geminiViews().get(1));
    assertThat(extRear).contains("Forest Green shed paint finish");
    String intFromDoor =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, fullP4, "Garden", ShedVisualPromptBuilder.geminiViews().get(2));
    assertThat(intFromDoor).contains("12mm Plywood lined interior walls", "50mm PIR insulation");

    ShedParameters leanTo =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Lean-To",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    assertThat(ShedVisualPromptBuilder.buildPrompt(project, leanTo, "Garden"))
        .contains("no roof overhang")
        .contains("no doors or windows on the tall supporting wall");
  }
}
