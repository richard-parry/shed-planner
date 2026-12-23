package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.service.domain.CatalogMaterial;
import com.shedplanner.service.domain.MaterialItem;
import com.shedplanner.service.domain.ProjectParameter;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.domain.Supplier;
import com.shedplanner.service.repository.CatalogMaterialRepository;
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
    assertMaterial(project, "100x100mm Treated Timber Bearer Beam", "9", "70.20", "Travis Perkins");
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
              assertThat(stage.getInstructions().length()).isLessThanOrEqualTo(4000);
              assertThat(stage.getMaterials()).isNotEmpty();
              assertThat(stage.getDiagrams()).hasSize(1);
              assertThat(stage.getDiagrams().get(0).getFormat()).isEqualTo("SVG");
              assertThat(stage.getDiagrams().get(0).getContentRef()).contains("<svg");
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
