package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlanInstructionParserTest {

  @Test
  void parsesInstructionLineTypesAndIgnoresBlanks() {
    assertThat(PlanInstructionParser.parse(null)).isEmpty();
    assertThat(PlanInstructionParser.parse("   \n\t  ")).isEmpty();

    String text =
        """
        Overview:
        Prepare a level base.

        Steps:
        1. Mark out corners.
        12. Check diagonals.
        - Use treated timber.
        This is a very long sentence ending with a colon over forty characters:
        """;

    assertThat(PlanInstructionParser.parse(text))
        .containsExactly(
            new ProjectPlanBean.InstructionLine("HEADING", "Overview:"),
            new ProjectPlanBean.InstructionLine("PARAGRAPH", "Prepare a level base."),
            new ProjectPlanBean.InstructionLine("HEADING", "Steps:"),
            new ProjectPlanBean.InstructionLine("STEP", "1. Mark out corners."),
            new ProjectPlanBean.InstructionLine("STEP", "12. Check diagonals."),
            new ProjectPlanBean.InstructionLine("BULLET", "Use treated timber."),
            new ProjectPlanBean.InstructionLine(
                "PARAGRAPH",
                "This is a very long sentence ending with a colon over forty characters:"));
  }

  @Test
  void computesTotalEstimatedCostIgnoringNulls() {
    assertThat(PlanInstructionParser.totalEstimatedCost(null))
        .isEqualByComparingTo(BigDecimal.ZERO);

    ProjectDetailDto project =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Shed",
            "Desc",
            Instant.now(),
            null,
            null,
            List.of(),
            List.of(
                new MaterialItemDto(
                    "A", BigDecimal.ONE, "ea", new BigDecimal("10.25"), "S1", "Base & Floor"),
                new MaterialItemDto("B", BigDecimal.ONE, "ea", null, "S2", "Wall Framing"),
                new MaterialItemDto(
                    "C", BigDecimal.TEN, "m", new BigDecimal("5.75"), "S3", "Roof Structure")),
            List.of(),
            List.of(),
            null,
            null,
            List.of(),
            List.of());

    assertThat(PlanInstructionParser.totalEstimatedCost(project))
        .isEqualByComparingTo(new BigDecimal("16.00"));
  }

  @Test
  void evaluatesChecklistAvailabilityAndProgressSummary() {
    assertThat(PlanInstructionParser.isDiyChecklistAvailable(null)).isFalse();
    assertThat(PlanInstructionParser.checklistProgressSummary(null)).isEmpty();

    DiyChecklistDto empty = new DiyChecklistDto(List.of(), List.of(), List.of(), List.of());
    assertThat(PlanInstructionParser.isDiyChecklistAvailable(empty)).isFalse();
    assertThat(PlanInstructionParser.checklistProgressSummary(empty)).isEmpty();

    DiyChecklistDto populated =
        new DiyChecklistDto(
            List.of(new ChecklistItemDto("k1", "PPE", "Gloves", "Wear gloves", true, true)),
            List.of(new ChecklistItemDto("k2", "Base", "Level", "Check level", true, false)),
            List.of(new ChecklistItemDto("k3", "Roof", "Felt", "Overlap felt", false, true)),
            List.of(new ChecklistItemDto("k4", "Cost", "Bulk", "Buy bulk", false, false)));

    assertThat(PlanInstructionParser.isDiyChecklistAvailable(populated)).isTrue();
    assertThat(PlanInstructionParser.checklistProgressSummary(populated))
        .isEqualTo("2 / 4 completed");
  }
}
