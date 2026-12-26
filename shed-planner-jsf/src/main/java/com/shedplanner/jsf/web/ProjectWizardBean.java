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

  public void goToStep(int step) {
    activeStep = Math.max(MIN_STEP, Math.min(MAX_STEP, step));
  }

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

  public void applyQuickSize(String widthMeters, String lengthMeters) {
    createProjectBean.setWidthMeters(widthMeters);
    createProjectBean.setLengthMeters(lengthMeters);
    selectedPresetId = "";
    dimensionBean.syncFromCanonical();
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  public void stepDimension(String axis, int direction) {
    dimensionBean.stepAxis(axis, direction);
    selectedPresetId = "";
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  public void onDesignChanged() {
    openingsAndRoofForm.sanitizeForRoofType(createProjectBean.getRoofType());
    suggestions.detectManualEdit(createProjectBean);
    suggestions.refreshIfUncustomized(createProjectBean);
    dimensionBean.syncFromCanonical();
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  public void onTemplateProjectSelected() {
    projectTemplateBean.loadFromExistingProject();
    openingsAndRoofForm.sanitizeForRoofType(createProjectBean.getRoofType());
    selectedPresetId = "";
    dimensionBean.syncFromCanonical();
    suggestions.refreshIfUncustomized(createProjectBean);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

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

  public void addManualWindow() {
    openingsAndRoofForm.addManualWindow(createProjectBean.getRoofType());
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  public void removeManualWindow(String id) {
    openingsAndRoofForm.removeManualWindow(id);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  public void selectFinishColour(String colour) {
    materialsFinishForm.selectFinishColour(colour);
    previewBean.refreshPreview(createProjectBean.buildParameters());
  }

  public List<UseCasePreset> getUseCasePresets() {
    return ShedWizardPresets.useCasePresets();
  }

  public List<QuickSizePreset> getQuickSizePresets() {
    return ShedWizardPresets.quickSizePresets();
  }
}
