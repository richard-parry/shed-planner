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

  /**
   * Checks whether insulation has been enabled in Step 4.
   *
   * <p>Used by JSF conditional rendering (to show thickness and internal-lining controls) and by
   * parameter serialization.
   *
   * <p>Implementation: returns {@code true} only when {@code insulationScope} is non-null,
   * non-blank, and not equal to {@link #SCOPE_NONE}.
   *
   * @return {@code true} if an active insulation scope other than {@code "None"} is selected
   */
  public boolean isInsulationEnabled() {
    return insulationScope != null
        && !insulationScope.isBlank()
        && !SCOPE_NONE.equals(insulationScope);
  }

  /**
   * Checks whether the exterior finish colour-swatch picker should be displayed and persisted.
   *
   * <p>Used by JSF rendering and {@link #appendFinish(List)} so colour choices only apply to stains
   * or paints rather than clear preservative.
   *
   * <p>Implementation: returns {@code true} when {@code exteriorFinish} is non-null, non-blank, and
   * not equal to {@link #FINISH_CLEAR}.
   *
   * @return {@code true} if a pigmented exterior finish is selected
   */
  public boolean isColourSwatchVisible() {
    return exteriorFinish != null
        && !exteriorFinish.isBlank()
        && !FINISH_CLEAR.equals(exteriorFinish);
  }

  /**
   * Updates the selected exterior finish colour from a swatch button click.
   *
   * <p>Used as a JSF command action when the user clicks a colour swatch card.
   *
   * <p>Implementation: ignores {@code null} or blank arguments; otherwise trims {@code colour} and
   * assigns it to {@code finishColour}.
   *
   * @param colour selected colour label
   */
  public void selectFinishColour(String colour) {
    if (colour != null && !colour.isBlank()) {
      finishColour = colour.trim();
    }
  }

  /**
   * Returns the available insulation-scope options for Step 4.
   *
   * <p>Used to populate the JSF insulation-scope selector.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * insulationScopes()}.
   *
   * @return immutable list of insulation-scope labels
   */
  public List<String> getInsulationScopeOptions() {
    return ShedFormOptions.options().insulationScopes();
  }

  /**
   * Returns the available insulation-thickness options for Step 4.
   *
   * <p>Used to populate the JSF insulation-thickness selector when insulation is enabled.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * insulationThicknesses()}.
   *
   * @return immutable list of insulation-thickness labels
   */
  public List<String> getInsulationThicknessOptions() {
    return ShedFormOptions.options().insulationThicknesses();
  }

  /**
   * Returns the available internal wall/roof lining options for Step 4.
   *
   * <p>Used to populate the JSF internal-lining selector when insulation is enabled.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * internalLinings()}.
   *
   * @return immutable list of internal-lining labels
   */
  public List<String> getInternalLiningOptions() {
    return ShedFormOptions.options().internalLinings();
  }

  /**
   * Returns the available exterior timber finish options for Step 4.
   *
   * <p>Used to populate the JSF exterior-finish selector.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * exteriorFinishes()}.
   *
   * @return immutable list of exterior-finish labels
   */
  public List<String> getExteriorFinishOptions() {
    return ShedFormOptions.options().exteriorFinishes();
  }

  /**
   * Returns the available colour swatch options for pigmented exterior finishes.
   *
   * <p>Used to render the colour swatch grid in Step 4.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * finishColours()}.
   *
   * @return immutable list of {@link FinishColourOption} entries
   */
  public List<FinishColourOption> getFinishColourOptions() {
    return ShedFormOptions.options().finishColours();
  }

  /**
   * Returns the available cladding orientation options (such as Horizontal or Vertical).
   *
   * <p>Used to populate the cladding-orientation selector when the chosen cladding supports
   * orientation switching.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * claddingOrientations()}.
   *
   * @return immutable list of cladding-orientation labels
   */
  public List<String> getCladdingOrientationOptions() {
    return ShedFormOptions.options().claddingOrientations();
  }

  /**
   * Appends selected materials-and-finish parameters to {@code parameters}, omitting cladding
   * orientation.
   *
   * <p>Used as a convenience overload when cladding orientation is not applicable to the current
   * cladding type.
   *
   * <p>Implementation: delegates to {@link #appendTo(List, boolean)} with {@code
   * orientationApplicable = false}.
   *
   * @param parameters mutable list of project parameters to append to
   */
  void appendTo(List<ProjectParameterDto> parameters) {
    appendTo(parameters, false);
  }

  /**
   * Appends active insulation, finish, cladding-orientation, and trim/guttering parameters to
   * {@code parameters}.
   *
   * <p>Used when building the project save/preview payload from Step 4 form state.
   *
   * <p>Implementation: emits insulation parameters via {@link #appendInsulation(List)} and exterior
   * finish/colour via {@link #appendFinish(List)}. Appends {@link #KEY_CLADDING_ORIENTATION} set to
   * {@link #ORIENTATION_VERTICAL} only when {@code orientationApplicable} is {@code true} and
   * {@code claddingOrientation} matches {@code "Vertical"} (case-insensitive ASCII), and appends
   * boolean {@code "true"} entries for {@link #KEY_INCLUDE_ROOF_TRIM} and {@link
   * #KEY_INCLUDE_GUTTERING} when their flags are enabled.
   *
   * @param parameters mutable list of project parameters to append to
   * @param orientationApplicable {@code true} if the selected cladding supports vertical
   *     orientation
   */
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

  /**
   * Appends insulation scope, thickness, and optional internal lining parameters when insulation is
   * enabled.
   *
   * <p>Used by {@link #appendTo(List, boolean)} to omit redundant insulation parameters when {@code
   * insulationScope} is {@code "None"}.
   *
   * <p>Implementation: returns immediately if {@link #isInsulationEnabled()} is {@code false}.
   * Otherwise appends {@link #KEY_INSULATION_SCOPE}, {@link #KEY_INSULATION_THICKNESS} (defaulting
   * blank values to {@link #DEFAULT_THICKNESS} with unit {@code "mm"}), and appends {@link
   * #KEY_INTERNAL_LINING} only when {@code internalLining} is non-blank and not {@link
   * #LINING_NONE}.
   *
   * @param parameters mutable list of project parameters to append to
   */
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

  /**
   * Appends exterior finish and colour parameters when a pigmented finish is selected.
   *
   * <p>Used by {@link #appendTo(List, boolean)} to omit finish/colour parameters when the default
   * clear preservative is active.
   *
   * <p>Implementation: returns early if {@link #isColourSwatchVisible()} is {@code false};
   * otherwise appends trimmed {@link #KEY_EXTERIOR_FINISH} and {@link #KEY_FINISH_COLOUR}
   * (defaulting blank colour to {@link #COLOUR_NATURAL}).
   *
   * @param parameters mutable list of project parameters to append to
   */
  private void appendFinish(List<ProjectParameterDto> parameters) {
    if (!isColourSwatchVisible()) {
      return;
    }
    parameters.add(new ProjectParameterDto(KEY_EXTERIOR_FINISH, exteriorFinish.trim(), ""));
    String colour =
        finishColour == null || finishColour.isBlank() ? COLOUR_NATURAL : finishColour.trim();
    parameters.add(new ProjectParameterDto(KEY_FINISH_COLOUR, colour, ""));
  }

  /**
   * Populates this form's fields from a loaded project-parameter key/value map.
   *
   * <p>Used when opening an existing project or reloading persisted parameter state into Step 4.
   *
   * <p>Implementation: reads each {@code KEY_*} entry from {@code values} with blank fallbacks
   * ({@link #SCOPE_NONE}, {@link #DEFAULT_THICKNESS}, {@link #LINING_NONE}, {@link #FINISH_CLEAR},
   * {@link #COLOUR_NATURAL}); appends {@code "mm"} to numeric thickness values lacking the suffix;
   * normalizes {@code claddingOrientation} to {@link #ORIENTATION_VERTICAL} or {@link
   * #ORIENTATION_HORIZONTAL}; and parses boolean flags via {@link #parseBool(String)}.
   *
   * @param values map of persisted project parameter keys to string values
   */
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

  /**
   * Parses a flexible string representation of a boolean flag.
   *
   * <p>Used by {@link #apply(Map)} for {@code include_roof_trim} and {@code include_guttering}.
   *
   * <p>Implementation: returns {@code false} for {@code null} or blank strings; otherwise
   * lowercases {@code raw} with {@link DoorOptionSupport#toAsciiLower(String)} and returns {@code
   * true} for {@code "true"}, {@code "yes"}, or {@code "1"}.
   *
   * @param raw parameter value string (may be {@code null})
   * @return {@code true} if {@code raw} represents an affirmative boolean value
   */
  private static boolean parseBool(String raw) {
    if (raw == null || raw.isBlank()) {
      return false;
    }
    String lower = DoorOptionSupport.toAsciiLower(raw);
    return "true".equals(lower) || "yes".equals(lower) || "1".equals(lower);
  }
}
