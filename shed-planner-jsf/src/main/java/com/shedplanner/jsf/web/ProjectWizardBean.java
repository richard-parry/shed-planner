package com.shedplanner.jsf.web;

import com.shedplanner.jsf.web.ShedWizardPresets.QuickSizePreset;
import com.shedplanner.jsf.web.ShedWizardPresets.UseCasePreset;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

/** Coordinates the 4-step split-screen shed design wizard, presets, and live preview updates. */
@Component("projectWizardBean")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
@RequiredArgsConstructor
@SuppressWarnings("PMD.TooManyMethods")
public class ProjectWizardBean {

  private static final int MIN_STEP = 1;
  private static final int MAX_STEP = 4;
  private static final String DEFAULT_ROOF_TYPE = "Apex Roof";
  private static final String FIELD_ROOF_TYPE = "roofType";
  private static final String FIELD_BASE_MATERIAL = "baseMaterial";

  private final CreateProjectBean createProjectBean;
  private final ProjectTemplateBean projectTemplateBean;
  private final ProjectPreviewBean previewBean;
  private final WizardDimensionBean dimensionBean;
  private final OpeningsAndRoofForm openingsAndRoofForm;
  private final MaterialsAndFinishForm materialsFinishForm;

  @Getter private int activeStep = MIN_STEP;
  @Getter private String selectedPresetId = "";
  private final WizardNameState suggestions = new WizardNameState();

  /**
   * Initializes the 4-step wizard view, syncing dimensions, default roof/name state, and initial
   * preview.
   *
   * <p>Delegates first to {@code createProjectBean.init()} and returns immediately if a redirect
   * outcome (such as login) is produced. Otherwise syncs {@code dimensionBean}, marks name
   * suggestions as customized in edit mode or defaults blank roof types to {@code "Apex Roof"} and
   * refreshes suggested project names, then loads the initial preview via {@code
   * previewBean.loadInitialPreview}.
   *
   * @return navigation redirect outcome from {@code createProjectBean.init()}, or {@code null} to
   *     render the wizard
   */
  public String init() {
    String outcome = createProjectBean.init();
    if (outcome != null) {
      return outcome;
    }
    dimensionBean.syncFromCanonical();
    if (createProjectBean.isEditMode()) {
      suggestions.markCustomized();
    } else {
      String roof = createProjectBean.getRoofType();
      if (roof == null || roof.isBlank()) {
        createProjectBean.setRoofType(DEFAULT_ROOF_TYPE);
      }
      suggestions.refreshIfUncustomized(createProjectBean);
    }
    previewBean.loadInitialPreview(createProjectBean.buildParameters());
    return null;
  }

  /**
   * Navigates the wizard to the requested step index, clamped to the valid 1–4 range.
   *
   * <p>Bounds {@code step} between {@code MIN_STEP} (1) and {@code MAX_STEP} (4) using {@code
   * Math.max} and {@code Math.min}.
   *
   * @param step target 1-based wizard step number
   */
  public void goToStep(int step) {
    activeStep = Math.max(MIN_STEP, Math.min(MAX_STEP, step));
  }

  /**
   * Updates a card-selected wizard option ({@code roofType} or {@code baseMaterial}) and refreshes
   * state.
   *
   * <p>Trims {@code value} (defaulting {@code null} to {@code ""}); when {@code field} is {@code
   * "roofType"}, updates {@code createProjectBean}, sanitizes roof-dependent openings/roof inputs,
   * and clears {@code selectedPresetId}; when {@code "baseMaterial"}, updates the base material and
   * clears {@code selectedPresetId}. Afterward refreshes uncustomized name suggestions and live
   * preview.
   *
   * @param field option field key ({@code "roofType"} or {@code "baseMaterial"})
   * @param value newly selected option value; may be {@code null}
   */
  public void selectOption(String field, String value) {
    String normalized = value == null ? "" : value.trim();
    if (FIELD_ROOF_TYPE.equals(field)) {
      createProjectBean.setRoofType(normalized);
      openingsAndRoofForm.sanitizeForRoofType(normalized);
      selectedPresetId = "";
    } else if (FIELD_BASE_MATERIAL.equals(field)) {
      createProjectBean.setBaseMaterial(normalized);
      selectedPresetId = "";
    }
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Applies a named use-case preset's parameters to the wizard and refreshes all derived state.
   *
   * <p>Looks up {@code presetId} via {@code ShedWizardPresets.findUseCasePreset} and returns early
   * if not found. Applies the preset parameters to {@code createProjectBean}, sanitizes
   * openings/roof fields for the resulting roof type, records {@code selectedPresetId}, syncs
   * {@code dimensionBean}, refreshes uncustomized name suggestions, and refreshes the live preview.
   *
   * @param presetId identifier of the use-case preset to apply
   */
  public void applyUseCasePreset(String presetId) {
    UseCasePreset preset = ShedWizardPresets.findUseCasePreset(presetId);
    if (preset == null) {
      return;
    }
    createProjectBean.applyParameters(preset.parameters());
    openingsAndRoofForm.sanitizeForRoofType(createProjectBean.getRoofType());
    selectedPresetId = preset.id();
    dimensionBean.syncFromCanonical();
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Applies a quick-size footprint preset to width and length and refreshes the live preview.
   *
   * <p>Sets width and length on {@code createProjectBean}, clears {@code selectedPresetId}, syncs
   * {@code dimensionBean}, refreshes uncustomized name suggestions, and refreshes the preview.
   *
   * @param widthMeters preset width in meters as a string
   * @param lengthMeters preset length in meters as a string
   */
  public void applyQuickSize(String widthMeters, String lengthMeters) {
    createProjectBean.setWidthMeters(widthMeters);
    createProjectBean.setLengthMeters(lengthMeters);
    selectedPresetId = "";
    dimensionBean.syncFromCanonical();
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Increments or decrements a dimension axis via {@code WizardDimensionBean} and refreshes the
   * preview.
   *
   * <p>Delegates stepping to {@code dimensionBean.stepAxis(axis, direction)}, clears {@code
   * selectedPresetId}, updates uncustomized name suggestions, and refreshes the live preview.
   *
   * @param axis dimension axis identifier to step
   * @param direction step direction (positive to increase, negative to decrease)
   */
  public void stepDimension(String axis, int direction) {
    dimensionBean.stepAxis(axis, direction);
    selectedPresetId = "";
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Handles arbitrary form input changes across wizard steps by sanitizing and refreshing the
   * preview.
   *
   * <p>Sanitizes openings/roof fields for the current roof type, detects whether the user manually
   * edited the project name, refreshes uncustomized name suggestions, syncs {@code dimensionBean},
   * and triggers {@code previewBean.refreshPreview}.
   */
  public void onDesignChanged() {
    openingsAndRoofForm.sanitizeForRoofType(createProjectBean.getRoofType());
    suggestions.detectManualEdit(createProjectBean);
    suggestions.refreshIfUncustomized(createProjectBean);
    dimensionBean.syncFromCanonical();
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Loads parameters from a selected template project and updates wizard dimensions and preview.
   *
   * <p>Calls {@code projectTemplateBean.loadFromExistingProject()}, sanitizes openings/roof inputs
   * for the loaded roof type, clears {@code selectedPresetId}, syncs {@code dimensionBean},
   * refreshes uncustomized name suggestions, and refreshes the live preview.
   */
  public void onTemplateProjectSelected() {
    projectTemplateBean.loadFromExistingProject();
    openingsAndRoofForm.sanitizeForRoofType(createProjectBean.getRoofType());
    selectedPresetId = "";
    dimensionBean.syncFromCanonical();
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Switches the openings configuration between automatic placement and manual door/window editing.
   *
   * <p>When {@code mode} matches {@code OpeningsAndRoofForm.MODE_MANUAL} (ASCII case-insensitive),
   * switches {@code openingsAndRoofForm} to manual mode using the current preview's {@code
   * geometry3d} (if loaded); otherwise switches back to auto mode. Refreshes the live preview
   * afterward.
   *
   * @param mode target openings mode string
   */
  public void toggleOpeningsMode(String mode) {
    if (DoorOptionSupport.equalsAsciiIgnoreCase(OpeningsAndRoofForm.MODE_MANUAL, mode)) {
      var geometry =
          previewBean.getPreview() == null ? null : previewBean.getPreview().geometry3d();
      openingsAndRoofForm.switchToManualMode(geometry);
    } else {
      openingsAndRoofForm.switchToAutoMode();
    }
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Appends a new manual window entry compatible with the current roof type and refreshes the
   * preview.
   *
   * <p>Delegates to {@code openingsAndRoofForm.addManualWindow(createProjectBean.getRoofType())}
   * and calls {@code previewBean.refreshPreview}.
   */
  public void addManualWindow() {
    openingsAndRoofForm.addManualWindow(createProjectBean.getRoofType());
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Removes a manual window entry by its identifier and refreshes the live preview.
   *
   * <p>Delegates to {@code openingsAndRoofForm.removeManualWindow(id)} and calls {@code
   * previewBean.refreshPreview}.
   *
   * @param id identifier of the manual window to remove
   */
  public void removeManualWindow(String id) {
    openingsAndRoofForm.removeManualWindow(id);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Selects a finish colour in {@code MaterialsAndFinishForm} and updates the live preview.
   *
   * <p>Delegates to {@code materialsFinishForm.selectFinishColour(colour)} and refreshes the
   * preview with the updated parameter list.
   *
   * @param colour selected exterior finish colour value
   */
  public void selectFinishColour(String colour) {
    materialsFinishForm.selectFinishColour(colour);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  /**
   * Returns the catalog of curated shed use-case presets displayed in Step 1 of the wizard.
   *
   * <p>Delegates to {@code ShedWizardPresets.useCasePresets()}.
   *
   * @return list of available use-case presets
   */
  public List<UseCasePreset> getUseCasePresets() {
    return ShedWizardPresets.useCasePresets();
  }

  /**
   * Returns the catalog of quick-size footprint presets displayed in Step 2 of the wizard.
   *
   * <p>Delegates to {@code ShedWizardPresets.quickSizePresets()}.
   *
   * @return list of available quick-size presets
   */
  public List<QuickSizePreset> getQuickSizePresets() {
    return ShedWizardPresets.quickSizePresets();
  }
}
