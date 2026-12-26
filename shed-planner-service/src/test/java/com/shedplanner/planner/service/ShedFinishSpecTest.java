package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ShedFinishSpecTest {

  @Test
  void resolvesAllEightSwatchesAcrossClearStainAndPaint() {
    assertThat(ShedFinishSpec.swatches()).hasSize(8);

    // Clear / Natural preserves exact legacy cladding hexes
    ShedFinishSpec clear = ShedFinishSpec.DEFAULT;
    assertThat(clear.isDefaultAppearance()).isTrue();
    assertThat(clear.requiresCoatingTins()).isFalse();
    assertThat(clear.coatingMaterialKey()).isNull();
    assertThat(clear.coatingTinCount(25.0)).isZero();
    assertThat(clear.resolveCladdingHex("Tongue and Groove")).isEqualTo("#d6ab7c");
    assertThat(clear.resolveCladdingHex("Feather Board")).isEqualTo("#c89666");
    assertThat(clear.resolveCladdingHex("Log")).isEqualTo("#b87a4b");
    assertThat(clear.resolveCladdingHex("Metal")).isEqualTo("#a0aec0");
    assertThat(clear.resolveTrimHex()).isEqualTo("#8d5b34");
    assertThat(clear.promptDescription("Tongue and Groove")).contains("natural clear preservative");

    // Paint resolves swatch paintHex and exterior_shed_paint tins
    ShedFinishSpec paint = new ShedFinishSpec("Shed Paint", "Forest Green");
    assertThat(paint.isDefaultAppearance()).isFalse();
    assertThat(paint.isPaint()).isTrue();
    assertThat(paint.isStain()).isFalse();
    assertThat(paint.requiresCoatingTins()).isTrue();
    assertThat(paint.coatingMaterialKey()).isEqualTo("exterior_shed_paint");
    assertThat(paint.coatingTinCount(0.0)).isEqualTo(1);
    assertThat(paint.coatingTinCount(12.5)).isEqualTo(1);
    assertThat(paint.coatingTinCount(13.0)).isEqualTo(2);
    assertThat(paint.resolveCladdingHex("Tongue and Groove")).isEqualTo("#2f4f3e");
    assertThat(paint.resolveTrimHex()).isEqualTo("#243b2f");
    assertThat(paint.promptDescription("Tongue and Groove"))
        .contains("forest green", "exterior shed paint");

    // Stain resolves swatch stainHex and exterior_wood_stain tins
    ShedFinishSpec stain = new ShedFinishSpec("Wood Stain", "Rustic Brown");
    assertThat(stain.isStain()).isTrue();
    assertThat(stain.requiresCoatingTins()).isTrue();
    assertThat(stain.coatingMaterialKey()).isEqualTo("exterior_wood_stain");
    assertThat(stain.resolveCladdingHex("Metal")).isEqualTo("#7f5236");
    assertThat(stain.resolveTrimHex()).isEqualTo("#4a2e1e");
    assertThat(stain.promptDescription("Log")).contains("rustic dark brown", "exterior wood stain");

    // Paint with Natural colour stays default appearance hex
    ShedFinishSpec paintNatural = new ShedFinishSpec("Shed Paint", "Natural");
    assertThat(paintNatural.isDefaultAppearance()).isTrue();
    assertThat(paintNatural.requiresCoatingTins()).isTrue();
    assertThat(paintNatural.resolveCladdingHex("Log")).isEqualTo("#b87a4b");

    // Unknown inputs safely fall back
    ShedFinishSpec unknown = new ShedFinishSpec("unknown", "neon pink");
    assertThat(unknown.finishType()).isEqualTo(ShedFinishSpec.FINISH_CLEAR);
    assertThat(unknown.finishColour()).isEqualTo(ShedFinishSpec.COLOUR_NATURAL);
    assertThat(ShedFinishSpec.resolveSwatch(null)).isEqualTo(ShedFinishSpec.FinishSwatch.NATURAL);
  }
}
