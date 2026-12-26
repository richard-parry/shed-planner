package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.StageMaterial;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class MaterialCategoryClassifierTest {

  @Test
  void classifiesExplicitKeywordsAcrossAllSevenCategories() {
    assertThat(
            MaterialCategoryClassifier.classify(
                "Exterior Structural Wood Screws (Box of 100)", List.of()))
        .isEqualTo("Fixings & Hardware");
    assertThat(MaterialCategoryClassifier.classify("Galvanised Timber Joist Hangers", List.of()))
        .isEqualTo("Fixings & Hardware");
    assertThat(
            MaterialCategoryClassifier.classify(
                "Stainless Annular Ring Cladding Nails (1kg)", List.of()))
        .isEqualTo("Fixings & Hardware");
    assertThat(
            MaterialCategoryClassifier.classify(
                "Roofing Adhesive, Clout Nails & Sealant Kit", List.of()))
        .isEqualTo("Fixings & Hardware");

    assertThat(MaterialCategoryClassifier.classify("600x600mm Glazed Shed Window Unit", List.of()))
        .isEqualTo("Openings");
    assertThat(MaterialCategoryClassifier.classify("Ledged Timber Door Set", List.of()))
        .isEqualTo("Openings");

    assertThat(
            MaterialCategoryClassifier.classify(
                "Heavy-Duty Bitumen Roofing Felt (10m x 1m)", List.of()))
        .isEqualTo("Roofing");
    assertThat(MaterialCategoryClassifier.classify("1.2mm EPDM Rubber Roof Membrane", List.of()))
        .isEqualTo("Roofing");
    assertThat(MaterialCategoryClassifier.classify("Box Profile Metal Roof Sheet", List.of()))
        .isEqualTo("Roofing");
    assertThat(
            MaterialCategoryClassifier.classify("Bitumen Felt Roof Shingles (3m2 pack)", List.of()))
        .isEqualTo("Roofing");
    assertThat(
            MaterialCategoryClassifier.classify(
                "Liquid Waterproof Roof Coating (5L tin)", List.of()))
        .isEqualTo("Roofing");

    assertThat(
            MaterialCategoryClassifier.classify(
                "Tongue & Groove Shiplap Cladding (120x19mm)", List.of()))
        .isEqualTo("Cladding");
    assertThat(
            MaterialCategoryClassifier.classify("Breathable Wall Membrane (1.5m x 25m)", List.of()))
        .isEqualTo("Cladding");
    assertThat(
            MaterialCategoryClassifier.classify(
                "Feather Edge Timber Cladding (125x22mm)", List.of()))
        .isEqualTo("Cladding");

    assertThat(MaterialCategoryClassifier.classify("Galvanised Ground Screw (750mm)", List.of()))
        .isEqualTo("Base & Floor");
    assertThat(
            MaterialCategoryClassifier.classify("QuickJack Pro Soft-Surface Screw Pile", List.of()))
        .isEqualTo("Base & Floor");
    assertThat(MaterialCategoryClassifier.classify("Ready-Mix Concrete (C25)", List.of()))
        .isEqualTo("Base & Floor");
    assertThat(
            MaterialCategoryClassifier.classify("Damp Proof Course (DPC) 150mm x 30m", List.of()))
        .isEqualTo("Base & Floor");
    assertThat(
            MaterialCategoryClassifier.classify(
                "22mm P5 T&G Flooring Board (2400x600mm)", List.of()))
        .isEqualTo("Base & Floor");

    assertThat(
            MaterialCategoryClassifier.classify(
                "9mm OSB3 Wall Sheathing Sheet (2440x1220mm)", List.of()))
        .isEqualTo("Wall Framing");
  }

  @Test
  void resolvesDualUseMaterialsUsingEarliestBuildStageAndFallbacks() {
    BuildStage foundation = new BuildStage(1, "Foundation", "");
    BuildStage floor = new BuildStage(2, "Floor", "");
    floor.addMaterial(
        new StageMaterial("18mm OSB3 Structural Sheet (2440x1220mm)", BigDecimal.ONE, "sheets"));
    BuildStage walls = new BuildStage(3, "Walls", "");
    walls.addMaterial(new StageMaterial("47x75mm (2x3) C24 Treated Timber", BigDecimal.TEN, "m"));
    BuildStage roof = new BuildStage(4, "Roof", "");
    roof.addMaterial(new StageMaterial("47x125mm (2x5) C24 Treated Timber", BigDecimal.TEN, "m"));
    roof.addMaterial(
        new StageMaterial("18mm OSB3 Structural Sheet (2440x1220mm)", BigDecimal.ONE, "sheets"));
    BuildStage cladding = new BuildStage(5, "Cladding", "");
    cladding.addMaterial(new StageMaterial("Custom Exterior Trim", BigDecimal.ONE, "m"));
    BuildStage extra = new BuildStage(6, "Extra", "");
    extra.addMaterial(new StageMaterial("Misc Item", BigDecimal.ONE, "units"));
    BuildStage unknown = new BuildStage(7, "Unknown", "");
    unknown.addMaterial(new StageMaterial("Other Misc", BigDecimal.ONE, "units"));

    List<BuildStage> stages = List.of(roof, walls, foundation, floor, cladding, extra, unknown);

    assertThat(
            MaterialCategoryClassifier.classify("18mm OSB3 Structural Sheet (2440x1220mm)", stages))
        .isEqualTo("Base & Floor");
    assertThat(MaterialCategoryClassifier.classify("47x75mm (2x3) C24 Treated Timber", stages))
        .isEqualTo("Wall Framing");
    assertThat(MaterialCategoryClassifier.classify("47x125mm (2x5) C24 Treated Timber", stages))
        .isEqualTo("Roof Structure");
    assertThat(MaterialCategoryClassifier.classify("Custom Exterior Trim", stages))
        .isEqualTo("Cladding");
    assertThat(MaterialCategoryClassifier.classify("Misc Item", stages))
        .isEqualTo("Insulation & Lining");
    assertThat(MaterialCategoryClassifier.classify("Other Misc", stages)).isEqualTo("Base & Floor");

    // Fallbacks without matching stage materials
    assertThat(MaterialCategoryClassifier.classify("Intermediate Roof Purlin", List.of()))
        .isEqualTo("Roof Structure");
    assertThat(MaterialCategoryClassifier.classify("Pressure-Treated Timber Frame", List.of()))
        .isEqualTo("Wall Framing");
    assertThat(MaterialCategoryClassifier.classify("Starter Pack", List.of()))
        .isEqualTo("Fixings & Hardware");
    assertThat(MaterialCategoryClassifier.classify("Unknown Aggregate", List.of()))
        .isEqualTo("Base & Floor");
    assertThat(MaterialCategoryClassifier.classify("   ", List.of())).isEqualTo("Base & Floor");
    assertThat(MaterialCategoryClassifier.classify(null, null)).isEqualTo("Base & Floor");
  }
}
