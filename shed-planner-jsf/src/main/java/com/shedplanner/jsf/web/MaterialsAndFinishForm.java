package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

/** View-scoped form state for Step 4 insulation, internal lining, exterior finish, and colour. */
@Component("materialsFinishForm")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
@Getter
@Setter
public class MaterialsAndFinishForm {

  static final String KEY_INSULATION_SCOPE = "insulation_scope";
  static final String KEY_INSULATION_THICKNESS = "insulation_thickness_mm";
  static final String KEY_INTERNAL_LINING = "internal_lining";
  static final String KEY_EXTERIOR_FINISH = "exterior_finish";
  static final String KEY_FINISH_COLOUR = "finish_colour";
  static final String KEY_CLADDING_ORIENTATION = "cladding_orientation";
  static final String KEY_INCLUDE_ROOF_TRIM = "include_roof_trim";
  static final String KEY_INCLUDE_GUTTERING = "include_guttering";

  static final String SCOPE_NONE = "None";
  static final String DEFAULT_THICKNESS = "50mm";
  static final String LINING_NONE = "None";
  static final String FINISH_CLEAR = "Clear Preservative";
  static final String COLOUR_NATURAL = "Natural";
  static final String ORIENTATION_HORIZONTAL = "Horizontal";
  static final String ORIENTATION_VERTICAL = "Vertical";

  private String insulationScope = SCOPE_NONE;
  private String insulationThickness = DEFAULT_THICKNESS;
  private String internalLining = LINING_NONE;
  private String exteriorFinish = FINISH_CLEAR;
  private String finishColour = COLOUR_NATURAL;
  private String claddingOrientation = ORIENTATION_HORIZONTAL;
  private boolean includeRoofTrim;
  private boolean includeGuttering;

  public boolean isInsulationEnabled() {
    return insulationScope != null
        && !insulationScope.isBlank()
        && !SCOPE_NONE.equals(insulationScope);
  }

  public boolean isColourSwatchVisible() {
    return exteriorFinish != null
        && !exteriorFinish.isBlank()
        && !FINISH_CLEAR.equals(exteriorFinish);
  }

  public void selectFinishColour(String colour) {
    if (colour != null && !colour.isBlank()) {
      finishColour = colour.trim();
    }
  }

  public List<String> getInsulationScopeOptions() {
    return ShedFormOptions.options().insulationScopes();
  }

  public List<String> getInsulationThicknessOptions() {
    return ShedFormOptions.options().insulationThicknesses();
  }

  public List<String> getInternalLiningOptions() {
    return ShedFormOptions.options().internalLinings();
  }

  public List<String> getExteriorFinishOptions() {
    return ShedFormOptions.options().exteriorFinishes();
  }

  public List<FinishColourOption> getFinishColourOptions() {
    return ShedFormOptions.options().finishColours();
  }

  public List<String> getCladdingOrientationOptions() {
    return ShedFormOptions.options().claddingOrientations();
  }

  void appendTo(List<ProjectParameterDto> parameters) {
    appendTo(parameters, false);
  }

  void appendTo(List<ProjectParameterDto> parameters, boolean orientationApplicable) {
    appendInsulation(parameters);
    appendFinish(parameters);
    if (orientationApplicable
        && DoorOptionSupport.equalsAsciiIgnoreCase(ORIENTATION_VERTICAL, claddingOrientation)) {
      parameters.add(new ProjectParameterDto(KEY_CLADDING_ORIENTATION, ORIENTATION_VERTICAL, ""));
    }
    if (includeRoofTrim) {
      parameters.add(new ProjectParameterDto(KEY_INCLUDE_ROOF_TRIM, "true", ""));
    }
    if (includeGuttering) {
      parameters.add(new ProjectParameterDto(KEY_INCLUDE_GUTTERING, "true", ""));
    }
  }

  private void appendInsulation(List<ProjectParameterDto> parameters) {
    if (!isInsulationEnabled()) {
      return;
    }
    parameters.add(new ProjectParameterDto(KEY_INSULATION_SCOPE, insulationScope.trim(), ""));
    String thickness =
        insulationThickness == null || insulationThickness.isBlank()
            ? DEFAULT_THICKNESS
            : insulationThickness.trim();
    parameters.add(new ProjectParameterDto(KEY_INSULATION_THICKNESS, thickness, "mm"));
    if (internalLining != null
        && !internalLining.isBlank()
        && !LINING_NONE.equals(internalLining)) {
      parameters.add(new ProjectParameterDto(KEY_INTERNAL_LINING, internalLining.trim(), ""));
    }
  }

  private void appendFinish(List<ProjectParameterDto> parameters) {
    if (!isColourSwatchVisible()) {
      return;
    }
    parameters.add(new ProjectParameterDto(KEY_EXTERIOR_FINISH, exteriorFinish.trim(), ""));
    String colour =
        finishColour == null || finishColour.isBlank() ? COLOUR_NATURAL : finishColour.trim();
    parameters.add(new ProjectParameterDto(KEY_FINISH_COLOUR, colour, ""));
  }

  void apply(Map<String, String> values) {
    String scope = values.getOrDefault(KEY_INSULATION_SCOPE, "");
    insulationScope = scope.isBlank() ? SCOPE_NONE : scope;
    String thick = values.getOrDefault(KEY_INSULATION_THICKNESS, "");
    if (thick.isBlank()) {
      insulationThickness = DEFAULT_THICKNESS;
    } else {
      insulationThickness = thick.endsWith("mm") ? thick : thick + "mm";
    }
    String lining = values.getOrDefault(KEY_INTERNAL_LINING, "");
    internalLining = lining.isBlank() ? LINING_NONE : lining;
    String finish = values.getOrDefault(KEY_EXTERIOR_FINISH, "");
    exteriorFinish = finish.isBlank() ? FINISH_CLEAR : finish;
    String colour = values.getOrDefault(KEY_FINISH_COLOUR, "");
    finishColour = colour.isBlank() ? COLOUR_NATURAL : colour;
    String orientation = values.getOrDefault(KEY_CLADDING_ORIENTATION, "");
    claddingOrientation =
        DoorOptionSupport.equalsAsciiIgnoreCase(ORIENTATION_VERTICAL, orientation)
            ? ORIENTATION_VERTICAL
            : ORIENTATION_HORIZONTAL;
    includeRoofTrim = parseBool(values.get(KEY_INCLUDE_ROOF_TRIM));
    includeGuttering = parseBool(values.get(KEY_INCLUDE_GUTTERING));
  }

  private static boolean parseBool(String raw) {
    if (raw == null || raw.isBlank()) {
      return false;
    }
    String lower = DoorOptionSupport.toAsciiLower(raw);
    return "true".equals(lower) || "yes".equals(lower) || "1".equals(lower);
  }
}
