package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.dto.Shed3dGeometryDto;
import java.util.List;
import org.junit.jupiter.api.Test;

class Shed3dGeometryBuilderTest {

  @Test
  void emitsStructuredPayloadWhoseColoursMatchSvgElevations() {
    ShedFinishSpec finish = new ShedFinishSpec("Shed Paint", "Sage");
    ShedInsulationSpec ins = new ShedInsulationSpec("Walls & Roof", 50, "12mm Plywood");
    ShedOpeningsConfig openings =
        new ShedOpeningsConfig(2, ShedWindowType.OPENING, false, List.of());
    ShedParameters params =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "QuickJack Pro (Soft Surfaces)",
            "Barn (Gambrel)",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Width",
            "Both Sides",
            "Stable Door",
            openings,
            ins,
            finish);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    Shed3dGeometryDto geom = Shed3dGeometryBuilder.build(params, calc);
    String frontSvg = ShedElevationSvgBuilder.buildFrontViewSvg(params, calc);

    assertThat(geom.dimensions().widthMeters()).isEqualTo(2.4);
    assertThat(geom.dimensions().lengthMeters()).isEqualTo(3.6);
    assertThat(geom.roof().gambrel()).isTrue();
    assertThat(geom.base().quickJack()).isTrue();
    assertThat(geom.framing().insulated()).isTrue();
    assertThat(geom.framing().internalLining()).isEqualTo("12mm Plywood");
    assertThat(geom.appearance().claddingHex()).isEqualTo("#7d947b");
    assertThat(geom.appearance().roofHex()).isEqualTo("#2d3748");
    assertThat(geom.appearance().trimHex()).isEqualTo("#5c6f5a");
    // Exact single-source-of-truth colour sync with 2D SVG!
    assertThat(frontSvg).contains(geom.appearance().claddingHex());
    assertThat(geom.openings()).hasSize(3);
    assertThat(geom.openings().get(0).style()).isEqualTo("Stable Door");
  }
}
