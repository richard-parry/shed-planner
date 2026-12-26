package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShedInsulationSpecTest {

  @Test
  void computesAreasBoardsVclTapeAndLiningCountsAcrossAllScopesAndLinings() {
    ShedInsulationSpec none = ShedInsulationSpec.NONE;
    assertThat(none.isInsulated()).isFalse();
    assertThat(none.hasLining()).isFalse();
    assertThat(none.hasInsulationOrLining()).isFalse();
    assertThat(none.liningMaterialKey()).isNull();
    assertThat(none.insulatedAreaM2(20, 10, 7)).isZero();
    assertThat(none.liningAreaM2(20, 10)).isZero();
    assertThat(none.pirBoardCount(0)).isZero();
    assertThat(none.vclRollCount(0)).isZero();
    assertThat(none.foilTapeRolls(0)).isZero();
    assertThat(none.liningSheetCount(0)).isZero();
    assertThat(none.interiorPromptDescription()).isEmpty();

    ShedInsulationSpec walls = ShedInsulationSpec.fromValues("Walls", "25mm", "11mm OSB");
    assertThat(walls.isInsulated()).isTrue();
    assertThat(walls.insulatesRoof()).isFalse();
    assertThat(walls.insulatesFloor()).isFalse();
    assertThat(walls.thicknessMm()).isEqualTo(25);
    assertThat(walls.pirMaterialKey()).isEqualTo("pir_insulation_25mm");
    assertThat(walls.liningMaterialKey()).isEqualTo("lining_osb_11mm");
    assertThat(walls.insulatedAreaM2(20, 10, 7)).isEqualTo(20.0);
    assertThat(walls.liningAreaM2(20, 10)).isEqualTo(20.0);
    assertThat(walls.pirBoardCount(20)).isEqualTo(8);
    assertThat(walls.vclRollCount(20)).isEqualTo(1);
    assertThat(walls.foilTapeRolls(8)).isEqualTo(2);
    assertThat(walls.liningSheetCount(20)).isEqualTo(8);
    assertThat(walls.interiorPromptDescription()).contains("11mm OSB", "25mm PIR");

    ShedInsulationSpec wallsRoof =
        ShedInsulationSpec.fromValues("Walls & Roof", "75", "12mm Plywood");
    assertThat(wallsRoof.insulatesRoof()).isTrue();
    assertThat(wallsRoof.insulatesFloor()).isFalse();
    assertThat(wallsRoof.thicknessMm()).isEqualTo(75);
    assertThat(wallsRoof.pirMaterialKey()).isEqualTo("pir_insulation_75mm");
    assertThat(wallsRoof.liningMaterialKey()).isEqualTo("lining_plywood_12mm");
    assertThat(wallsRoof.insulatedAreaM2(20, 10, 7)).isEqualTo(30.0);
    assertThat(wallsRoof.liningAreaM2(20, 10)).isEqualTo(30.0);

    ShedInsulationSpec all =
        ShedInsulationSpec.fromValues("Walls, Roof & Floor", "100mm", "18mm T&G OSB");
    assertThat(all.insulatesFloor()).isTrue();
    assertThat(all.thicknessMm()).isEqualTo(100);
    assertThat(all.pirMaterialKey()).isEqualTo("pir_insulation_100mm");
    assertThat(all.liningMaterialKey()).isEqualTo("lining_tg_osb_18mm");
    assertThat(all.insulatedAreaM2(20, 10, 7)).isEqualTo(37.0);
    assertThat(all.liningSheetCount(20)).isGreaterThan(10);

    // Insulation only vs lining only
    ShedInsulationSpec insOnly = ShedInsulationSpec.fromValues("Walls", "invalid", "None");
    assertThat(insOnly.thicknessMm()).isEqualTo(50);
    assertThat(insOnly.interiorPromptDescription()).contains("50mm PIR rigid insulation");
    ShedInsulationSpec liningOnly = ShedInsulationSpec.fromValues("None", "50mm", "12mm Plywood");
    assertThat(liningOnly.hasInsulationOrLining()).isTrue();
    assertThat(liningOnly.interiorPromptDescription()).contains("12mm Plywood");
  }

  @Test
  void generatesStageSixMaterialsCutListAndSvgOnlyWhenConfigured() {
    CatalogMaterialRepository repo = mock(CatalogMaterialRepository.class);
    when(repo.findAll()).thenReturn(List.of());
    BasePlanGenerator generator = new BasePlanGenerator(repo);

    ShedProject insulated =
        new ShedProject("u1", "Office", "Insulated office", Instant.now(), Instant.now());
    insulated.addParameter(new ProjectParameter("width", "2.4", "m"));
    insulated.addParameter(new ProjectParameter("length", "3.0", "m"));
    insulated.addParameter(new ProjectParameter("insulation_scope", "Walls & Roof", ""));
    insulated.addParameter(new ProjectParameter("insulation_thickness_mm", "75mm", "mm"));
    insulated.addParameter(new ProjectParameter("internal_lining", "12mm Plywood", ""));
    insulated.addParameter(new ProjectParameter("exterior_finish", "Shed Paint", ""));
    insulated.addParameter(new ProjectParameter("finish_colour", "Forest Green", ""));
    generator.populateStarterPlan(insulated);

    assertThat(insulated.getStages()).hasSize(6);
    assertThat(insulated.getStages().get(5).getTitle())
        .isEqualTo("Insulation, Vapour Barrier & Internal Lining");
    assertThat(insulated.getStages().get(5).getDiagrams().get(0).getContentRef())
        .contains("<svg", "75mm PIR", "12mm Plywood", "#2f4f3e");
    assertThat(insulated.getMaterials())
        .anyMatch(m -> m.getName().contains("75mm PIR"))
        .anyMatch(m -> m.getName().contains("12mm Structural Plywood"))
        .anyMatch(m -> m.getName().contains("Shed & Fence Paint"));

    ShedParameters params = ShedParameters.fromProject(insulated);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    assertThat(CutListCalculator.buildCutList(params, calc))
        .anyMatch(c -> c.stage().startsWith("Stage 6:"))
        .anyMatch(c -> c.component().contains("Internal Lining"));
    assertThat(
            MaterialCategoryClassifier.classify(
                "75mm PIR Rigid Insulation Board (2400x1200mm)", insulated.getStages()))
        .isEqualTo("Insulation & Lining");
    assertThat(
            MaterialCategoryClassifier.classify(
                "12mm Structural Plywood Lining Sheet", insulated.getStages()))
        .isEqualTo("Insulation & Lining");
  }
}
