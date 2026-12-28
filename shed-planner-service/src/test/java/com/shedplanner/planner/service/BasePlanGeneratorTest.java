package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.domain.Supplier;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class BasePlanGeneratorTest {

  @Test
  void populatesFiveStagesMaterialsAndDynamicSvgDiagramsUsingFallbacks() {
    CatalogMaterialRepository repo = mock(CatalogMaterialRepository.class);
    when(repo.findAll()).thenReturn(List.of());
    BasePlanGenerator generator = new BasePlanGenerator(repo);

    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Shed", "Test shed", now, now);
    project.addParameter(new ProjectParameter("width", "3.0", "m"));
    project.addParameter(new ProjectParameter("length", "4.0", "m"));
    project.addParameter(new ProjectParameter("base_material", "Ground Screws", ""));
    project.addParameter(new ProjectParameter("roof_type", "Apex Roof", ""));
    project.addParameter(new ProjectParameter("cladding", "Feather Board", ""));
    project.addParameter(new ProjectParameter("roofing_material", "EPDM", ""));
    project.addParameter(new ProjectParameter("floor_decking", "22mm Flooring Boards", ""));

    generator.populateStarterPlan(project);

    assertMaterial(project, "Galvanised Ground Screw (750mm)", "8", "208.00", "GroundScrew UK");
    assertThat(project.getMaterials())
        .anySatisfy(
            m -> {
              assertThat(m.getName())
                  .startsWith("100x100mm Treated Timber Bearer Beam (")
                  .endsWith(" lengths)");
              assertThat(m.getUnit()).isEqualTo("lengths");
              assertThat(m.getSuggestedSupplier()).isEqualTo("Travis Perkins");
            });
    assertThat(project.getMaterials())
        .anySatisfy(
            m -> {
              assertThat(m.getName()).contains("C24 Treated Timber (").endsWith(" lengths)");
              assertThat(m.getUnit()).isEqualTo("lengths");
            });
    assertMaterial(project, "22mm P5 T&G Flooring Board (2400x600mm)", "10", "155.00", "Jewson");
    assertMaterial(
        project, "18mm OSB3 Structural Sheet (2440x1220mm)", "7", "199.50", "Travis Perkins");
    assertMaterial(
        project, "9mm OSB3 Wall Sheathing Sheet (2440x1220mm)", "12", "210.00", "Travis Perkins");
    assertMaterial(project, "Feather Edge Timber Cladding (125x22mm)", "36", "792.00", "Jewson");
    assertMaterial(project, "1.2mm EPDM Rubber Roof Membrane", "21", "346.50", "Jewson");
    assertMaterial(
        project, "Exterior Structural Wood Screws (Box of 100)", "3", "43.50", "Screwfix");

    assertThat(project.getMaterials())
        .allSatisfy(
            material -> {
              assertThat(material.getName()).isNotBlank();
              assertThat(material.getEstimatedCost()).isPositive();
              assertThat(material.getSuggestedSupplier()).isNotBlank();
              assertThat(material.getProject()).isSameAs(project);
            });

    assertThat(project.getFrontViewSvg()).startsWith("<svg").endsWith("</svg>");
    assertThat(project.getSideViewSvg()).startsWith("<svg").endsWith("</svg>");
    assertThat(project.getStages()).hasSize(5);
    assertThat(project.getStages()).extracting("stageOrder").containsExactly(1, 2, 3, 4, 5);
    assertThat(project.getStages().get(0).getInstructions())
        .contains("ground screws", "8 total", "Alternative: More Ground Supports uses 12 supports");
    assertThat(project.getStages().get(1).getInstructions())
        .contains("18mm OSB3", "22mm flooring boards");
    assertThat(project.getStages())
        .allSatisfy(
            stage -> {
              assertThat(stage.getTitle()).isNotBlank();
              assertThat(stage.getInstructions().length()).isLessThanOrEqualTo(32_000);
              assertThat(stage.getMaterials()).isNotEmpty();
              if (stage.getStageOrder() == 3) {
                assertThat(stage.getDiagrams())
                    .extracting("title")
                    .containsExactly(
                        "Front Wall Frame",
                        "Back Wall Frame",
                        "Left Side Wall Frame",
                        "Right Side Wall Frame",
                        "Door Opening & Ledged Door Construction",
                        "Window Opening & Timber Frame Detail");
              } else if (stage.getStageOrder() == 4) {
                assertThat(stage.getDiagrams())
                    .extracting("title")
                    .containsExactly(
                        "Roof Profile & Framing",
                        "Apex Truss Assembly & Gusset Detail",
                        "Birdsmouth Notch & Eaves Seat Detail",
                        "Roof Truss Spacing & Bracing Plan");
              } else {
                assertThat(stage.getDiagrams()).hasSize(1);
              }
              assertThat(stage.getDiagrams())
                  .allSatisfy(
                      diagram -> {
                        assertThat(diagram.getFormat()).isEqualTo("SVG");
                        assertThat(diagram.getContentRef()).contains("<svg");
                      });
            });
  }

  @Test
  void usesAdminCatalogPricingAndSuppliersWhenPresent() {
    Supplier customSupplier =
        new Supplier("Custom Timber Co", "BUILDING_MATERIAL", "https://example.com", "");
    CatalogMaterial customOsb =
        new CatalogMaterial(
            "osb3_18mm",
            "Premium 18mm OSB3",
            "BUILDING_MATERIAL",
            "sheets",
            new BigDecimal("40.00"),
            customSupplier);
    CatalogMaterialRepository repo = mock(CatalogMaterialRepository.class);
    when(repo.findAll()).thenReturn(List.of(customOsb));
    BasePlanGenerator generator = new BasePlanGenerator(repo);

    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Shed", "Test", now, now);
    project.addParameter(new ProjectParameter("width", "2.4", "m"));
    project.addParameter(new ProjectParameter("length", "3.0", "m"));
    project.addParameter(new ProjectParameter("base_material", "Plastic Grids", ""));
    project.addParameter(new ProjectParameter("cladding", "Log", ""));
    project.addParameter(new ProjectParameter("floor_decking", "18mm OSB", ""));

    generator.populateStarterPlan(project);

    assertMaterial(project, "Premium 18mm OSB3", "8", "320.00", "Custom Timber Co");
    assertMaterial(
        project, "500x500mm Interlocking Plastic Base Grids", "29", "217.50", "Travis Perkins");
    assertMaterial(project, "Loglap Interlocking Cladding (125x22mm)", "26", "832.00", "Jewson");
    assertMaterial(project, "MOT Type 1 Compacted Sub-Base", "1.50", "102.00", "Travis Perkins");
  }

  @Test
  void supportsConcreteGravelAndElevatedPillarBases() {
    CatalogMaterialRepository repo = mock(CatalogMaterialRepository.class);
    when(repo.findAll()).thenReturn(List.of());
    BasePlanGenerator generator = new BasePlanGenerator(repo);

    Instant now = Instant.now();
    ShedProject concrete = new ShedProject("u1", "Concrete", "Test", now, now);
    concrete.addParameter(new ProjectParameter("width", "2.4", "m"));
    concrete.addParameter(new ProjectParameter("length", "3.0", "m"));
    concrete.addParameter(new ProjectParameter("base_material", "Poured Concrete", ""));
    concrete.addParameter(new ProjectParameter("cladding", "Metal", ""));
    generator.populateStarterPlan(concrete);
    assertMaterial(concrete, "Ready-Mix Concrete (C25)", "0.75", "108.75", "Travis Perkins");
    assertMaterial(concrete, "Box Profile Metal Cladding Sheet", "26", "624.00", "Jewson");

    ShedProject gravel = new ShedProject("u1", "Gravel", "Test", now, now);
    gravel.addParameter(new ProjectParameter("width", "2.4", "m"));
    gravel.addParameter(new ProjectParameter("length", "3.0", "m"));
    gravel.addParameter(new ProjectParameter("base_material", "Gravel Base", ""));
    generator.populateStarterPlan(gravel);
    assertMaterial(gravel, "20mm Drainage Pea Gravel", "1.00", "72.00", "Travis Perkins");

    ShedProject pillars = new ShedProject("u1", "Pillars", "Test", now, now);
    pillars.addParameter(new ProjectParameter("width", "5.5", "m"));
    pillars.addParameter(new ProjectParameter("length", "3.0", "m"));
    pillars.addParameter(new ProjectParameter("base_material", "Elevated Timber Frame", ""));
    pillars.addParameter(new ProjectParameter("roof_type", "Pent Roof", ""));
    pillars.addParameter(
        new ProjectParameter("floor_support_strategy", "More Ground Supports", ""));
    generator.populateStarterPlan(pillars);
    assertMaterial(
        pillars, "Concrete Pier Block / Support Pillar", "12", "174.00", "Travis Perkins");
    assertThat(pillars.getStages().get(3).getInstructions()).contains("intermediate purlin");

    ShedProject flatWin = new ShedProject("u1", "Flat Win", "Test", now, now);
    flatWin.addParameter(new ProjectParameter("width", "2.4", "m"));
    flatWin.addParameter(new ProjectParameter("length", "3.6", "m"));
    flatWin.addParameter(new ProjectParameter("roof_type", "Flat Roof", ""));
    flatWin.addParameter(new ProjectParameter("flat_roof_fall_direction", "Length", ""));
    flatWin.addParameter(new ProjectParameter("door_placement", "Front Left", ""));
    flatWin.addParameter(new ProjectParameter("include_windows", "Yes", ""));
    flatWin.addParameter(new ProjectParameter("front_wall", "Length", ""));
    flatWin.addParameter(new ProjectParameter("window_placement", "Front & Right Side", ""));
    generator.populateStarterPlan(flatWin);
    assertMaterial(flatWin, "600x600mm Glazed Shed Window Unit", "2", "90.00", "Jewson");
    assertThat(flatWin.getStages().get(2).getDiagrams()).hasSize(6);
    assertThat(flatWin.getStages().get(2).getInstructions())
        .contains("Front elevation is the 3.6m length wall", "Front & Right Side");
    assertThat(flatWin.getFrontViewSvg()).contains("3.6m L");
    assertThat(flatWin.getSideViewSvg()).contains("2.4m W");
    assertThat(flatWin.getStages().get(3).getInstructions()).contains("flat roof joists");
    assertThat(flatWin.getStages().get(3).getDiagrams())
        .extracting("title")
        .containsExactly("Roof Profile & Framing", "Birdsmouth Notch & Eaves Seat Detail");

    ShedProject barn = new ShedProject("u1", "Barn Shed", "Test", now, now);
    barn.addParameter(new ProjectParameter("width", "3.6", "m"));
    barn.addParameter(new ProjectParameter("length", "4.8", "m"));
    barn.addParameter(new ProjectParameter("roof_type", "Barn (Gambrel)", ""));
    generator.populateStarterPlan(barn);
    assertThat(barn.getStages().get(3).getDiagrams())
        .extracting("title")
        .containsExactly(
            "Roof Profile & Framing",
            "Barn (Gambrel) Truss Jig & Assembly",
            "Gambrel Knuckle & Peak Gusset Joint Detail",
            "Roof Truss Spacing & Bracing Plan");

    ShedProject quickJack = new ShedProject("u1", "QuickJack Shed", "Test", now, now);
    quickJack.addParameter(new ProjectParameter("width", "3.0", "m"));
    quickJack.addParameter(new ProjectParameter("length", "4.5", "m"));
    quickJack.addParameter(
        new ProjectParameter("base_material", "QuickJack Pro (Soft Surfaces)", ""));
    quickJack.addParameter(
        new ProjectParameter("floor_support_strategy", "More Ground Supports", ""));
    generator.populateStarterPlan(quickJack);
    assertMaterial(
        quickJack, "QuickJack Pro Soft-Surface Screw Pile", "12", "72.00", "Shed Base Kits");
    assertMaterial(quickJack, "QuickJack Pro 90° Corner Bracket", "4", "24.00", "Shed Base Kits");
    assertMaterial(
        quickJack, "QuickJack Pro T-Bracket (Perimeter)", "6", "36.00", "Shed Base Kits");
    assertMaterial(
        quickJack, "QuickJack Pro Cross Plate Bracket (Internal)", "2", "12.00", "Shed Base Kits");
    assertMaterial(
        quickJack,
        "QuickJack Pro 8\" (200mm) Base Plate (500kg)",
        "12",
        "109.80",
        "Shed Base Kits");
    assertThat(quickJack.getMaterials())
        .noneMatch(m -> m.getName().contains("100x100mm Treated Timber Bearer Beam"));

    ShedProject doubleDoor = new ShedProject("u1", "Double Door Shed", "Test", now, now);
    doubleDoor.addParameter(new ProjectParameter("width", "2.4", "m"));
    doubleDoor.addParameter(new ProjectParameter("length", "3.0", "m"));
    doubleDoor.addParameter(new ProjectParameter("door_placement", "Front Center", ""));
    doubleDoor.addParameter(new ProjectParameter("door_type", "Double", ""));
    doubleDoor.addParameter(new ProjectParameter("include_windows", "Yes", ""));
    generator.populateStarterPlan(doubleDoor);
    assertThat(doubleDoor.getStages().get(2).getInstructions())
        .contains("double doorway (1500x1900mm)", "2x 1594mm lintel on edge", "shoot bolts");
    assertThat(doubleDoor.getStages().get(2).getDiagrams().get(4).getContentRef())
        .contains("Twin Double Door Leaves", "1500mm");
    assertThat(doubleDoor.getFrontViewSvg()).contains("width='60'");
  }

  @Test
  void supportsShiplapVerticalRoofTrimGutteringSheetRoofsAndUpvcDoors() {
    CatalogMaterialRepository repo = mock(CatalogMaterialRepository.class);
    when(repo.findAll()).thenReturn(List.of());
    BasePlanGenerator generator = new BasePlanGenerator(repo);

    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Garden Room", "Upgraded spec", now, now);
    project.addParameter(new ProjectParameter("width", "4.0", "m"));
    project.addParameter(new ProjectParameter("length", "3.0", "m"));
    project.addParameter(new ProjectParameter("roof_type", "Apex Roof", ""));
    project.addParameter(new ProjectParameter("cladding", "Shiplap", ""));
    project.addParameter(new ProjectParameter("cladding_orientation", "Vertical", ""));
    project.addParameter(
        new ProjectParameter("roofing_material", "Fibre Cement Corrugated Roofing Sheets", ""));
    project.addParameter(new ProjectParameter("include_roof_trim", "true", ""));
    project.addParameter(new ProjectParameter("include_guttering", "true", ""));
    project.addParameter(
        new ProjectParameter("door_type", "uPVC Bi-Fold Doors (3.0m Wide Full Opening)", ""));
    project.addParameter(new ProjectParameter("include_windows", "Yes", ""));
    project.addParameter(new ProjectParameter("window_type", "uPVC Opening", ""));

    generator.populateStarterPlan(project);

    assertThat(project.getMaterials())
        .anyMatch(m -> m.getName().contains("Shiplap Weatherboard Cladding"))
        .anyMatch(m -> m.getName().contains("Fibre Cement Corrugated Roofing Sheet"))
        .anyMatch(m -> m.getName().contains("Fascia & Bargeboard"))
        .anyMatch(m -> m.getName().contains("Roof Drip & Verge Edge Trim"))
        .anyMatch(m -> m.getName().contains("Half-Round uPVC Shed Guttering"))
        .anyMatch(m -> m.getName().contains("uPVC Bi-Fold"))
        .anyMatch(m -> m.getName().contains("uPVC Opening Casement Window"))
        .anyMatch(m -> m.getName().contains("uPVC Frame Fixings"));
    assertThat(project.getStages().get(2).getInstructions())
        .contains("4 jack studs", "low-expansion foam", "toe-and-heel");
    assertThat(project.getStages().get(3).getInstructions())
        .contains("FFP3", "crawling boards", "Roof trim:", "Guttering:");
    assertThat(project.getStages().get(4).getInstructions())
        .contains("Counter-batten", "vertically onto horizontal counter-battens");
    assertThat(project.getStages().get(2).getDiagrams())
        .extracting("title")
        .contains(
            "Door Opening & Pre-Hung uPVC Door Installation",
            "Window Opening & Pre-Hung uPVC Window Installation");
    assertThat(project.getStages().get(2).getDiagrams().get(4).getContentRef())
        .contains("2. Pre-Hung uPVC Bi-Fold Install", "4-panel pre-hung track")
        .doesNotContain("Ledged", "Z-braces");
    assertThat(project.getStages().get(2).getDiagrams().get(5).getContentRef())
        .contains("2. Pre-Hung uPVC Window Install", "Opening sash + DGU")
        .doesNotContain("15 deg drip sill", "Inner/outer beads");
  }

  private void assertMaterial(
      ShedProject project, String name, String expectedQty, String expectedCost, String supplier) {
    MaterialItem item =
        project.getMaterials().stream()
            .filter(m -> m.getName().equals(name))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Missing material: " + name));
    assertThat(item.getQuantity()).isEqualByComparingTo(expectedQty);
    assertThat(item.getEstimatedCost()).isEqualByComparingTo(expectedCost);
    assertThat(item.getSuggestedSupplier()).isEqualTo(supplier);
  }
}
