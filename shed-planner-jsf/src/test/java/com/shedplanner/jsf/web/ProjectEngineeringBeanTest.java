package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StockCutSegmentDto;
import com.shedplanner.jsf.dto.StockCuttingBarDto;
import com.shedplanner.jsf.dto.StructuralCheckDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectEngineeringBeanTest {

  @Test
  void delegatesGroupingNestingAndStructuralHelpers() {
    ProjectPlanBean planBean = mock(ProjectPlanBean.class);
    ProjectEngineeringBean bean = new ProjectEngineeringBean(planBean);

    assertThat(bean.getMaterialsByCategory()).isEmpty();
    assertThat(bean.getMaterialsBySupplier()).isEmpty();
    assertThat(bean.getStockCuttingGroups()).isEmpty();
    assertThat(bean.isHasStockCuttingBars()).isFalse();
    assertThat(bean.isHasStructuralChecks()).isFalse();
    assertThat(bean.getStructuralChecksSummaryLabel()).isEmpty();
    assertThat(bean.getStructuralChecksSummaryCssClass()).isEqualTo("status-badge");
    assertThat(bean.formatStructuralSpan(0.0)).isEqualTo("Continuous");
    assertThat(bean.formatStructuralSpan(1.45)).isEqualTo("1.45m");
    assertThat(bean.structuralUtilCssClass(60)).isEqualTo("util-low");
    assertThat(bean.structuralUtilCssClass(75)).isEqualTo("util-mid");
    assertThat(bean.structuralUtilCssClass(89)).isEqualTo("util-mid");
    assertThat(bean.structuralUtilCssClass(90)).isEqualTo("util-high");

    ProjectDetailDto rich =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Workshop",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(
                new MaterialItemDto(
                    "Slabs",
                    BigDecimal.TEN,
                    "slabs",
                    new BigDecimal("65.00"),
                    "TP",
                    "Base & Floor")),
            List.of(),
            List.of(),
            null,
            null,
            List.of(
                new StructuralCheckDto(
                    "Floor Joists", "47x100mm (2x4) C24", 400, 1.5, 2.04, 74, "PASS", "OK")),
            List.of(
                new StockCuttingBarDto(
                    "Stage 2: Floor",
                    "47x100mm (2x4) C24",
                    3600,
                    1,
                    List.of(new StockCutSegmentDto("2400mm", 2400, false)),
                    1200,
                    33.3)));
    when(planBean.getProject()).thenReturn(rich);

    assertThat(bean.getMaterialsByCategory()).hasSize(1);
    assertThat(bean.getMaterialsBySupplier()).hasSize(1);
    assertThat(bean.isHasStockCuttingBars()).isTrue();
    assertThat(bean.getStockCuttingGroups()).hasSize(1);
    assertThat(bean.isHasStructuralChecks()).isTrue();
    assertThat(bean.getStructuralChecksSummaryLabel()).isEqualTo("All 1 checks passed");
    assertThat(bean.getStructuralChecksSummaryCssClass()).isEqualTo("status-badge status-pass");

    ProjectDetailDto advisory =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Workshop",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(
                new StructuralCheckDto(
                    "Roof Rafters", "47x150mm", 600, 3.5, 3.33, 105, "ADVISORY", "Purlin"),
                new StructuralCheckDto(
                    "Door Header", "2x 47x75mm", 600, 1.5, 1.35, 111, "ADVISORY", "Upgrade")),
            List.of());
    when(planBean.getProject()).thenReturn(advisory);
    assertThat(bean.getStructuralChecksSummaryLabel()).isEqualTo("2 advisory checks");
    assertThat(bean.getStructuralChecksSummaryCssClass()).isEqualTo("status-badge status-advisory");

    ProjectDetailDto singleAdvisory =
        new ProjectDetailDto(
            UUID.randomUUID(),
            "u1",
            "Workshop",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(
                new StructuralCheckDto(
                    "Roof Rafters", "47x150mm", 600, 3.5, 3.33, 105, "ADVISORY", "Purlin")),
            List.of());
    when(planBean.getProject()).thenReturn(singleAdvisory);
    assertThat(bean.getStructuralChecksSummaryLabel()).isEqualTo("1 advisory check");
  }
}
