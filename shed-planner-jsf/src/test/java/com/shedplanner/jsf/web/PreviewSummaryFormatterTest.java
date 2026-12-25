package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.PreviewPlanningStatusDto;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PreviewSummaryFormatterTest {

  @Test
  void formatsGbpCostAndDeltaBadges() {
    assertThat(PreviewSummaryFormatter.formatGbp(null)).isEqualTo("—");
    assertThat(PreviewSummaryFormatter.formatGbp(new BigDecimal("1245.5"))).isEqualTo("£1,245.50");

    assertThat(PreviewSummaryFormatter.formatCostDelta(null)).isEmpty();
    assertThat(PreviewSummaryFormatter.formatCostDelta(BigDecimal.ZERO)).isEmpty();
    assertThat(PreviewSummaryFormatter.formatCostDelta(new BigDecimal("42.50")))
        .isEqualTo("+£42.50 from last change");
    assertThat(PreviewSummaryFormatter.formatCostDelta(new BigDecimal("-15.25")))
        .isEqualTo("-£15.25 from last change");

    assertThat(PreviewSummaryFormatter.costDeltaCssClass(null)).isEmpty();
    assertThat(PreviewSummaryFormatter.costDeltaCssClass(BigDecimal.ZERO)).isEmpty();
    assertThat(PreviewSummaryFormatter.costDeltaCssClass(new BigDecimal("10")))
        .isEqualTo("cost-delta-badge cost-delta-up");
    assertThat(PreviewSummaryFormatter.costDeltaCssClass(new BigDecimal("-10")))
        .isEqualTo("cost-delta-badge cost-delta-down");
  }

  @Test
  void formatsPlanningPillLabelsAndClasses() {
    assertThat(PreviewSummaryFormatter.planningPillLabel(null)).isEqualTo("UK Planning: Off");
    assertThat(PreviewSummaryFormatter.planningPillCssClass(null))
        .isEqualTo("status-badge status-neutral");

    PreviewPlanningStatusDto disabled =
        new PreviewPlanningStatusDto(false, "DISABLED", "NOT_CHECKED", "Off");
    assertThat(PreviewSummaryFormatter.planningPillLabel(disabled)).isEqualTo("UK Planning: Off");
    assertThat(PreviewSummaryFormatter.planningPillCssClass(disabled))
        .isEqualTo("status-badge status-neutral");

    PreviewPlanningStatusDto pass =
        new PreviewPlanningStatusDto(true, "PASS", "LIKELY_PERMITTED_DEVELOPMENT", "Pass");
    assertThat(PreviewSummaryFormatter.planningPillLabel(pass))
        .isEqualTo("UK PD: Likely Permitted");
    assertThat(PreviewSummaryFormatter.planningPillCssClass(pass))
        .isEqualTo("status-badge status-pass");

    PreviewPlanningStatusDto advisory =
        new PreviewPlanningStatusDto(true, "ADVISORY", "LIKELY_PERMITTED_WITH_CHECKS", "Check");
    assertThat(PreviewSummaryFormatter.planningPillLabel(advisory))
        .isEqualTo("UK PD: Advisory Checks");
    assertThat(PreviewSummaryFormatter.planningPillCssClass(advisory))
        .isEqualTo("status-badge status-advisory");

    PreviewPlanningStatusDto fail =
        new PreviewPlanningStatusDto(true, "FAIL", "PLANNING_PERMISSION_LIKELY_REQUIRED", "Fail");
    assertThat(PreviewSummaryFormatter.planningPillLabel(fail))
        .isEqualTo("UK PD: Permission Needed");
    assertThat(PreviewSummaryFormatter.planningPillCssClass(fail))
        .isEqualTo("status-badge status-fail");
  }
}
