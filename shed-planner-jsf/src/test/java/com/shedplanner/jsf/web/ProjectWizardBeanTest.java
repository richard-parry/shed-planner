package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.PreviewPlanningStatusDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectWizardBeanTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private PlannerServiceClient client;
  private UserSessionBean session;
  private CreateProjectBean createProjectBean;
  private ProjectTemplateBean templateBean;
  private ProjectPreviewBean previewBean;
  private WizardDimensionBean dimensionBean;
  private OpeningsAndRoofForm openingsAndRoofForm;
  private MaterialsAndFinishForm materialsFinishForm;
  private ProjectWizardBean wizard;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    FacesNotifier notifier = mock(FacesNotifier.class);
    openingsAndRoofForm = new OpeningsAndRoofForm();
    materialsFinishForm = new MaterialsAndFinishForm();
    createProjectBean =
        new CreateProjectBean(client, session, notifier, openingsAndRoofForm, materialsFinishForm);
    templateBean = new ProjectTemplateBean(client, session, notifier, createProjectBean);
    previewBean = new ProjectPreviewBean(client, session);
    dimensionBean = new WizardDimensionBean(createProjectBean, previewBean);
    wizard =
        new ProjectWizardBean(
            createProjectBean,
            templateBean,
            previewBean,
            dimensionBean,
            openingsAndRoofForm,
            materialsFinishForm);

    when(client.previewProject(eq("tok"), any(ProjectPreviewRequest.class)))
        .thenReturn(
            new ProjectPreviewDto(
                "<svg/>",
                "<svg/>",
                "<svg/>",
                2.4,
                3.0,
                7.2,
                2.2,
                2.69,
                22.0,
                "Apex Roof · 22.0° dual pitch",
                new BigDecimal("1000.00"),
                List.of(),
                new PreviewPlanningStatusDto(false, "DISABLED", "NOT_CHECKED", "Off")));
  }

  @Test
  void initRedirectsWhenLoggedOutAndSeedsDefaultsInCreateMode() {
    assertThat(wizard.init()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(wizard.init()).isNull();
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("2.4");
    assertThat(createProjectBean.getLengthMeters()).isEqualTo("3.0");
    assertThat(createProjectBean.getHeightMeters()).isEqualTo("2.2");
    assertThat(createProjectBean.getRoofType()).isEqualTo("Apex Roof");
    assertThat(createProjectBean.getName()).isEqualTo("Apex Shed 2.4 × 3.0m");
    assertThat(createProjectBean.getDescription())
        .isEqualTo("2.4m × 3.0m Apex Roof shed on Paving Slabs");
    assertThat(dimensionBean.getDisplayWidth()).isEqualTo("2.4");
    assertThat(dimensionBean.getDisplayLength()).isEqualTo("3.0");
    assertThat(dimensionBean.getDisplayHeight()).isEqualTo("2.2");
    assertThat(previewBean.getPreview()).isNotNull();
  }

  @Test
  void initPreservesExistingNameAndDescriptionInEditMode() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    createProjectBean.setEditId(PROJECT_ID.toString());
    when(client.getProject("tok", PROJECT_ID))
        .thenReturn(
            new ProjectDetailDto(
                PROJECT_ID,
                "u1",
                "Custom Shed",
                "Custom description",
                Instant.now(),
                "<svg/>",
                "<svg/>",
                List.of(
                    new ProjectParameterDto("width", "3.0", "m"),
                    new ProjectParameterDto("length", "4.0", "m")),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                List.of(),
                List.of()));

    assertThat(wizard.init()).isNull();
    assertThat(createProjectBean.getName()).isEqualTo("Custom Shed");
    assertThat(createProjectBean.getDescription()).isEqualTo("Custom description");

    wizard.applyQuickSize("2.44", "3.66");
    assertThat(createProjectBean.getName()).isEqualTo("Custom Shed");
    assertThat(createProjectBean.getDescription()).isEqualTo("Custom description");
  }

  @Test
  void supportsStepNavigationOptionsPresetsUnitsSteppersTemplatesAndSuggestions() {
    assertThat(dimensionBean.getSummaryDimensions()).isEqualTo("Apex Roof");
    assertThat(dimensionBean.getSummaryArea()).isEqualTo("—");
    assertThat(dimensionBean.getSummaryEaves()).isEqualTo("—");
    assertThat(dimensionBean.getSummaryRidge()).isEqualTo("—");

    session.login(new AuthResponse("tok", "u1", "alice"));
    wizard.init();

    wizard.goToStep(0);
    assertThat(wizard.getActiveStep()).isEqualTo(1);
    wizard.goToStep(9);
    assertThat(wizard.getActiveStep()).isEqualTo(4);
    wizard.goToStep(2);
    assertThat(wizard.getActiveStep()).isEqualTo(2);

    wizard.applyUseCasePreset("workshop");
    assertThat(wizard.getSelectedPresetId()).isEqualTo("workshop");
    assertThat(createProjectBean.getBaseMaterial()).isEqualTo("Poured Concrete");
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("2.44");
    assertThat(createProjectBean.getName()).isEqualTo("Apex Shed 2.44 × 3.66m");
    wizard.applyUseCasePreset("missing");
    assertThat(wizard.getSelectedPresetId()).isEqualTo("workshop");

    wizard.selectOption("roofType", "Pent Roof");
    assertThat(createProjectBean.getRoofType()).isEqualTo("Pent Roof");
    assertThat(wizard.getSelectedPresetId()).isEmpty();
    assertThat(createProjectBean.getName()).isEqualTo("Pent Shed 2.44 × 3.66m");

    wizard.selectOption("baseMaterial", "Ground Screws");
    assertThat(createProjectBean.getBaseMaterial()).isEqualTo("Ground Screws");

    dimensionBean.selectDisplayUnit("MILLIMETRES");
    assertThat(dimensionBean.getUnitSuffix()).isEqualTo("mm");
    assertThat(dimensionBean.getDisplayWidth()).isEqualTo("2440");
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("2.44");

    // Unchanged display text does not overwrite canonical metres
    dimensionBean.setDisplayWidth("2440");
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("2.44");

    dimensionBean.setDisplayWidth("3000");
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("3.0");
    dimensionBean.setDisplayLength("4000");
    assertThat(createProjectBean.getLengthMeters()).isEqualTo("4.0");
    dimensionBean.setDisplayHeight("2300");
    assertThat(createProjectBean.getHeightMeters()).isEqualTo("2.3");

    dimensionBean.selectDisplayUnit("FEET_INCHES");
    assertThat(dimensionBean.getUnitSuffix()).isEqualTo("ft/in");
    assertThat(dimensionBean.getWidthRangeHint()).contains("3' 3\"");
    assertThat(dimensionBean.getLengthRangeHint()).contains("65' 7\"");
    assertThat(dimensionBean.getHeightRangeHint()).contains("5' 11\"");

    wizard.stepDimension("width", 1);
    wizard.stepDimension("length", -1);
    wizard.stepDimension("height", 1);
    assertThat(dimensionBean.getSummaryDimensions()).contains("Pent Roof");
    assertThat(dimensionBean.getSummaryArea()).contains("sq ft");
    assertThat(dimensionBean.getSummaryEaves()).isNotEmpty();
    assertThat(dimensionBean.getSummaryRidge()).isNotEmpty();

    ShedSilhouetteSvgs optionCards = new ShedSilhouetteSvgs();
    wizard.applyQuickSize("1.83", "2.44");
    assertThat(
            optionCards.isSizeSelected(
                wizard.getQuickSizePresets().get(2),
                createProjectBean.getWidthMeters(),
                createProjectBean.getLengthMeters()))
        .isTrue();
    assertThat(wizard.getUseCasePresets()).hasSize(4);

    // Template selection loads source project parameters and resets preset selection
    when(client.getProject("tok", PROJECT_ID))
        .thenReturn(
            new ProjectDetailDto(
                PROJECT_ID,
                "u1",
                "Source Shed",
                "Source desc",
                Instant.now(),
                "<svg/>",
                "<svg/>",
                List.of(
                    new ProjectParameterDto("width", "3.0", "m"),
                    new ProjectParameterDto("length", "4.0", "m"),
                    new ProjectParameterDto("roof_type", "Flat Roof", "")),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                List.of(),
                List.of()));
    templateBean.setSourceProjectId(PROJECT_ID.toString());
    wizard.onTemplateProjectSelected();
    assertThat(wizard.getSelectedPresetId()).isEmpty();
    assertThat(createProjectBean.getWidthMeters()).isEqualTo("3.0");
    assertThat(createProjectBean.getRoofType()).isEqualTo("Flat Roof");

    // Manual name edit stops future auto-suggestion overwrites
    createProjectBean.setName("My Custom Bike Store");
    wizard.onDesignChanged();
    wizard.selectOption("roofType", "Apex Roof");
    assertThat(createProjectBean.getName()).isEqualTo("My Custom Bike Store");

    // Manual description edit stops future description overwrites
    createProjectBean.setDescription("My custom description");
    wizard.onDesignChanged();
    wizard.selectOption("baseMaterial", "Paving Slabs");
    assertThat(createProjectBean.getDescription()).isEqualTo("My custom description");

    // Silhouette SVGs encode cleanly as Base64 SVG data URIs
    for (ShedOptionInfo roof : createProjectBean.getRoofTypeOptions()) {
      assertThat(optionCards.roofUri(roof.name())).startsWith("data:image/svg+xml;base64,");
    }
    for (ShedOptionInfo base : createProjectBean.getBaseMaterialOptions()) {
      assertThat(optionCards.baseUri(base.name())).startsWith("data:image/svg+xml;base64,");
    }
    assertThat(optionCards.roofUri(null)).isEmpty();
    assertThat(optionCards.baseUri(null)).isEmpty();

    // Lean-To filters and sanitizes blocked supporting wall for auto and manual openings
    openingsAndRoofForm.setFrontWall("Width");
    createProjectBean.setDoorPlacement("Left Side");
    openingsAndRoofForm.setWindowPlacement("Both Sides");
    wizard.selectOption("roofType", "Lean-To");
    assertThat(openingsAndRoofForm.getLeanToBlockedWall("Lean-To")).isEqualTo("LEFT_SIDE");
    assertThat(openingsAndRoofForm.getLeanToBlockedWallLabel("Lean-To")).isEqualTo("Left Side");
    assertThat(openingsAndRoofForm.getAvailableDoorPlacements("Lean-To"))
        .doesNotContain("Left Side");
    assertThat(openingsAndRoofForm.getAvailableWindowPlacements("Lean-To"))
        .doesNotContain("Left Side", "Front & Left Side", "Both Sides");
    assertThat(openingsAndRoofForm.getAvailableManualWallOptions("Lean-To"))
        .extracting(jakarta.faces.model.SelectItem::getValue)
        .containsExactly("FRONT", "BACK", "RIGHT_SIDE");
    assertThat(createProjectBean.getDoorPlacement()).isEmpty();
    assertThat(openingsAndRoofForm.getWindowPlacement()).isEmpty();

    openingsAndRoofForm.setFrontWall("Length");
    createProjectBean.setDoorPlacement("Back Center");
    openingsAndRoofForm.setWindowPlacement("Back");
    wizard.toggleOpeningsMode("Manual");
    wizard.addManualWindow();
    openingsAndRoofForm.getManualOpenings().get(0).setWall("BACK");
    wizard.onDesignChanged();
    assertThat(openingsAndRoofForm.getLeanToBlockedWall("Lean-To")).isEqualTo("BACK");
    assertThat(openingsAndRoofForm.getLeanToBlockedWallLabel("Lean-To")).isEqualTo("Back");
    assertThat(openingsAndRoofForm.getAvailableDoorPlacements("Lean-To"))
        .doesNotContain("Back Center");
    assertThat(openingsAndRoofForm.getAvailableWindowPlacements("Lean-To")).doesNotContain("Back");
    assertThat(openingsAndRoofForm.getAvailableManualWallOptions("Lean-To"))
        .extracting(jakarta.faces.model.SelectItem::getValue)
        .containsExactly("FRONT", "LEFT_SIDE", "RIGHT_SIDE");
    assertThat(openingsAndRoofForm.getManualOpenings().get(0).getWall()).isEqualTo("FRONT");
    assertThat(openingsAndRoofForm.getManualOpenings())
        .noneMatch(entry -> "BACK".equals(entry.getWall()));
  }
}
