package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StockCutSegmentDto;
import com.shedplanner.jsf.dto.StockCuttingBarDto;
import com.shedplanner.jsf.web.StockCuttingBarSupport.CuttingBarView;
import com.shedplanner.jsf.web.StockCuttingBarSupport.CuttingMaterialGroupView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StockCuttingBarSupportTest {

  @Test
  void returnsEmptyForNullOrEmptyBars() {
    assertThat(StockCuttingBarSupport.buildGroups(null)).isEmpty();
    assertThat(StockCuttingBarSupport.buildGroups(projectWith(List.of()))).isEmpty();
  }

  @Test
  void groupsBarsComputesWidthsLabelsAndClampsOverflow() {
    ProjectDetailDto project =
        projectWith(
            List.of(
                new StockCuttingBarDto(
                    "Stage 2: Floor",
                    "47x100mm (2x4) C24",
                    3600,
                    2,
                    List.of(
                        new StockCutSegmentDto("2400mm", 2400, false),
                        new StockCutSegmentDto("Noggin 353mm", 353, true)),
                    847,
                    23.5),
                new StockCuttingBarDto(
                    "Stage 2: Floor", "47x100mm (2x4) C24", 2400, 1, List.of(), 2400, 100.0)));

    List<CuttingMaterialGroupView> groups = StockCuttingBarSupport.buildGroups(project);
    assertThat(groups).hasSize(1);
    CuttingMaterialGroupView floor = groups.get(0);
    assertThat(floor.totalBars()).isEqualTo(3);
    assertThat(floor.totalStockMetersLabel()).isEqualTo("9.6m total");
    assertThat(floor.averageWastePercentLabel()).isEqualTo("42.6% avg offcut");

    CuttingBarView bar1 = floor.bars().get(0);
    assertThat(bar1.stockLengthLabel()).isEqualTo("3.6m stock");
    assertThat(bar1.segments().get(0).widthPercentCss()).isEqualTo("66.67%");
    assertThat(bar1.segments().get(0).showInlineLabel()).isTrue();
    assertThat(bar1.segments().get(0).tooltip()).isEqualTo("2400mm primary cut");
    assertThat(bar1.segments().get(1).showInlineLabel()).isFalse();
    assertThat(bar1.segments().get(1).tooltip()).isEqualTo("Noggin 353mm (harvested from offcut)");
    assertThat(bar1.showWasteInlineLabel()).isTrue();
    assertThat(bar1.cutsSummary())
        .contains("2400mm + Noggin 353mm (offcut)")
        .contains("847mm (23.5%)");

    CuttingBarView bar2 = floor.bars().get(1);
    assertThat(bar2.cutsSummary()).startsWith("Full bar offcut");
  }

  private static ProjectDetailDto projectWith(List<StockCuttingBarDto> bars) {
    return new ProjectDetailDto(
        UUID.randomUUID(),
        "u1",
        "Shed",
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
        List.of(),
        bars);
  }
}
