package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.StructuralCheckDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import com.shedplanner.jsf.web.ProjectComparisonSupport.ComparedProject;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectComparisonSupportTest {

  @Test
  void buildsComparisonHighlightingLowestCostAndStatuses() {
    assertThat(ProjectComparisonSupport.buildComparison(null)).isEmpty();
    assertThat(ProjectComparisonSupport.buildComparison(List.of())).isEmpty();

    ProjectDetailDto p1 =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Budget Shed",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.0", "m"),
                new ProjectParameterDto("roof_type", "Pent Roof", ""),
                new ProjectParameterDto("base_material", "Paving Slabs", ""),
                new ProjectParameterDto("cladding", "Feather Board", ""),
                new ProjectParameterDto("roofing_material", "Felt", "")),
            List.of(
                new MaterialItemDto(
                    "Timber", BigDecimal.TEN, "m", new BigDecimal("850.00"), "TP", "Wall Framing")),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                true,
                "LIKELY_PERMITTED_DEVELOPMENT",
                "OK",
                "OK",
                2.4,
                2.2,
                7.2,
                List.of(),
                List.of()),
            null,
            List.of(
                new StructuralCheckDto(
                    "Floor Joists", "47x100mm", 400, 0.0, 2.04, 0, "PASS", "OK")),
            List.of());

    ProjectDetailDto p2 =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Large Workshop",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "bad", "m"),
                new ProjectParameterDto("length", "4.0", "m")),
            List.of(
                new MaterialItemDto(
                    "Timber",
                    BigDecimal.TEN,
                    "m",
                    new BigDecimal("1400.00"),
                    "TP",
                    "Wall Framing")),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                false, "NOT_CHECKED", "Off", "Off", 2.6, 2.2, 12.0, List.of(), List.of()),
            null,
            List.of(
                new StructuralCheckDto(
                    "Roof Rafters", "47x150mm", 600, 3.5, 3.33, 105, "ADVISORY", "Purlin")),
            List.of());

    List<ComparedProject> compared = ProjectComparisonSupport.buildComparison(List.of(p1, p2));
    assertThat(compared).hasSize(2);
    assertThat(compared.get(0).lowestCost()).isTrue();
    assertThat(compared.get(0).footprintArea()).isEqualTo("7.2 m²");
    assertThat(compared.get(0).planningStatusLabel()).isEqualTo("UK PD: Likely Permitted");
    assertThat(compared.get(0).structuralSummary()).isEqualTo("All 1 passed");

    assertThat(compared.get(1).lowestCost()).isFalse();
    assertThat(compared.get(1).footprintArea()).isEqualTo("12.0 m²");
    assertThat(compared.get(1).planningStatusLabel()).isEqualTo("Not Checked");
    assertThat(compared.get(1).planningStatusCssClass()).isEqualTo("status-badge status-neutral");
    assertThat(compared.get(1).roofType()).isEqualTo("—");
    assertThat(compared.get(1).structuralSummary()).isEqualTo("1 advisory");
  }

  @Test
  void parsesSelectedIdsAndBuildsSafeDuplicateNames() {
    UUID id1 = UUID.randomUUID();
    UUID id2 = UUID.randomUUID();

    assertThat(ProjectComparisonSupport.parseSelectedIds(null)).isEmpty();
    assertThat(ProjectComparisonSupport.parseSelectedIds("  ")).isEmpty();
    assertThat(ProjectComparisonSupport.parseSelectedIds(id1 + ", bad-id, ," + id2 + "," + id1))
        .containsExactly(id1, id2);

    assertThat(ProjectComparisonSupport.buildDuplicateName(null)).isEqualTo("Shed Project (Copy)");
    assertThat(ProjectComparisonSupport.buildDuplicateName("  Garden Shed  "))
        .isEqualTo("Garden Shed (Copy)");
    String longName = "X".repeat(140);
    String duplicated = ProjectComparisonSupport.buildDuplicateName(longName);
    assertThat(duplicated).hasSize(120).endsWith(" (Copy)");
  }
}
