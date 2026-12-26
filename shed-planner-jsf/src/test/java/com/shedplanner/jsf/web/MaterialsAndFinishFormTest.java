package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MaterialsAndFinishFormTest {

  @Test
  void togglesConditionalSectionsAndMapsParametersCleanly() {
    MaterialsAndFinishForm form = new MaterialsAndFinishForm();
    assertThat(form.isInsulationEnabled()).isFalse();
    assertThat(form.isColourSwatchVisible()).isFalse();
    assertThat(form.getFinishColourOptions()).hasSize(8);

    List<ProjectParameterDto> defaults = new ArrayList<>();
    form.appendTo(defaults);
    assertThat(defaults).isEmpty();

    form.setInsulationScope("Walls & Roof");
    form.setInsulationThickness("75mm");
    form.setInternalLining("12mm Plywood");
    form.setExteriorFinish("Shed Paint");
    form.selectFinishColour(" Forest Green ");

    assertThat(form.isInsulationEnabled()).isTrue();
    assertThat(form.isColourSwatchVisible()).isTrue();
    assertThat(form.getFinishColour()).isEqualTo("Forest Green");

    List<ProjectParameterDto> configured = new ArrayList<>();
    form.appendTo(configured);
    assertThat(configured)
        .containsExactly(
            new ProjectParameterDto("insulation_scope", "Walls & Roof", ""),
            new ProjectParameterDto("insulation_thickness_mm", "75mm", "mm"),
            new ProjectParameterDto("internal_lining", "12mm Plywood", ""),
            new ProjectParameterDto("exterior_finish", "Shed Paint", ""),
            new ProjectParameterDto("finish_colour", "Forest Green", ""));

    form.apply(
        Map.of(
            "insulation_scope", "Walls",
            "insulation_thickness_mm", "100",
            "internal_lining", "18mm T&G OSB",
            "exterior_finish", "Wood Stain",
            "finish_colour", "Sage"));
    assertThat(form.getInsulationThickness()).isEqualTo("100mm");
    assertThat(form.getInternalLining()).isEqualTo("18mm T&G OSB");
    assertThat(form.getExteriorFinish()).isEqualTo("Wood Stain");
    assertThat(form.getFinishColour()).isEqualTo("Sage");

    form.apply(Map.of());
    assertThat(form.isInsulationEnabled()).isFalse();
    assertThat(form.isColourSwatchVisible()).isFalse();
  }
}
