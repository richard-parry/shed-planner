package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CreateProjectBeanTest {

  private static final UUID PROJECT_ID = UUID.randomUUID();

  private PlannerServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private OpeningsAndRoofForm openingsForm;
  private MaterialsAndFinishForm materialsFinishForm;
  private CreateProjectBean bean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    openingsForm = new OpeningsAndRoofForm();
    materialsFinishForm = new MaterialsAndFinishForm();
    bean = new CreateProjectBean(client, session, notifier, openingsForm, materialsFinishForm);
  }

  @Test
  void exposesExpectedOptionsDefaultsAndTooltips() {
    assertThat(bean.getBaseMaterial()).isEqualTo("Paving Slabs");
    assertThat(bean.getBaseMaterialOptions())
        .extracting(ShedOptionInfo::name)
        .containsExactly(
            "Poured Concrete",
            "Paving Slabs",
            "Plastic Grids",
            "Elevated Timber Frame",
            "Gravel Base",
            "Ground Screws",
            "QuickJack Pro (Soft Surfaces)");
    assertThat(bean.getRoofTypeOptions())
        .extracting(ShedOptionInfo::name)
        .containsExactly("Pent Roof", "Apex Roof", "Barn (Gambrel)", "Lean-To", "Flat Roof");
    assertThat(bean.getFlatRoofFallDirectionOptions()).containsExactly("Width", "Length");
    assertThat(openingsForm.getFrontWallOptions()).containsExactly("Width", "Length");
    assertThat(openingsForm.getWindowPlacementOptions())
        .containsExactly(
            "Front",
            "Back",
            "Left Side",
            "Right Side",
            "Both Sides",
            "Front & Left Side",
            "Front & Right Side");
    assertThat(openingsForm.isWindowsSelected()).isFalse();
    assertThat(bean.getDoorPlacementOptions())
        .containsExactly(
            "Front Center", "Front Left", "Front Right", "Left Side", "Right Side", "Back Center");
    assertThat(bean.getIncludeWindowsOptions()).containsExactly("Yes", "No");
    assertThat(bean.getCladdingOptions())
        .containsExactly("Metal", "Feather Board", "Tongue and Groove", "Shiplap", "Log");
    assertThat(bean.getRoofingMaterialOptions())
        .containsExactly(
            "Metal",
            "EPDM",
            "Felt",
            "Felt Shingles",
            "Liquid Roof",
            "Bitumen Sheets",
            "Polycarbonate Roofing Sheets",
            "Fibre Cement Corrugated Roofing Sheets");
    bean.setCladding("Shiplap");
    assertThat(bean.isCladdingOrientationApplicable()).isTrue();
    bean.setCladding("Tongue and Groove");
    assertThat(bean.isCladdingOrientationApplicable()).isTrue();
    bean.setCladding("Metal");
    assertThat(bean.isCladdingOrientationApplicable()).isFalse();
    bean.setCladding("");

    ShedOptionInfo defaultBase = bean.getSelectedBaseMaterialInfo();
    assertThat(defaultBase).isNotNull();
    assertThat(defaultBase.primaryDetail()).isEqualTo("Standard wooden or metal sheds");
    assertThat(defaultBase.secondaryDetail()).isEqualTo("Slow (through joints)");
    assertThat(defaultBase.tertiaryDetail()).isEqualTo("Moderate");
    assertThat(defaultBase.toTooltipText("Best for", "Drainage", "DIY difficulty"))
        .isEqualTo(
            "Best for: Standard wooden or metal sheds"
                + " | Drainage: Slow (through joints)"
                + " | DIY difficulty: Moderate");

    assertThat(bean.getSelectedRoofTypeInfo()).isNull();
    assertThat(bean.isFlatRoofSelected()).isFalse();
    bean.setRoofType("Apex Roof");
    assertThat(bean.getSelectedRoofTypeInfo())
        .isNotNull()
        .extracting(ShedOptionInfo::tertiaryDetail)
        .isEqualTo("Workshops, general storage, standing height");
    bean.setRoofType("Flat Roof");
    assertThat(bean.isFlatRoofSelected()).isTrue();
    bean.setWidthMeters("2.4");
    bean.setLengthMeters("3.6");
    bean.setFlatRoofFallDirection("Width");
    assertThat(bean.getCalculatedFlatRoofSummary()).contains("3.6°").contains("across 2.4m width");
    bean.setFlatRoofFallDirection("Length");
    assertThat(bean.getCalculatedFlatRoofSummary()).contains("2.4°").contains("across 3.6m length");
    bean.setRoofType("Unknown");
    assertThat(bean.getSelectedRoofTypeInfo()).isNull();
    assertThat(bean.isFlatRoofSelected()).isFalse();
  }

  @Test
  void initRedirectsWhenLoggedOutAndAllowsLoggedInUser() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(bean.init()).isNull();
  }

  @Test
  void createProjectSubmitsAllOptionalParametersAndRedirects() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setName("Workshop Shed");
    bean.setDescription("Heavy duty workshop");
    bean.setWidthMeters(" 3.0 ");
    bean.setLengthMeters(" 4.0 ");
    bean.setHeightMeters(" 2.4 ");
    bean.setBaseMaterial("Poured Concrete");
    bean.setRoofType("Flat Roof");
    bean.setFlatRoofFallDirection("Length");
    openingsForm.setFrontWall("Length");
    bean.setDoorPlacement("Front Left");
    bean.setIncludeWindows("Yes");
    openingsForm.setWindowPlacement("Front & Right Side");
    assertThat(openingsForm.isWindowsSelected()).isTrue();
    bean.setCladding("Tongue and Groove");
    bean.setRoofingMaterial("EPDM");
    bean.setStudSpacing("600");
    bean.setFloorDecking("22mm Flooring Boards");
    bean.setFloorSupportStrategy("More Ground Supports");

    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Workshop Shed",
            "Heavy duty workshop",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(),
            List.of());
    when(client.createProject(eq("tok"), any(CreateProjectRequest.class))).thenReturn(detail);

    String outcome = bean.createProject();

    assertThat(outcome).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addInfo("Project created: Workshop Shed");

    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(eq("tok"), captor.capture());
    assertThat(captor.getValue().name()).isEqualTo("Workshop Shed");
    assertThat(captor.getValue().description()).isEqualTo("Heavy duty workshop");
    assertThat(captor.getValue().parameters())
        .containsExactly(
            new ProjectParameterDto("width", "3.0", "m"),
            new ProjectParameterDto("length", "4.0", "m"),
            new ProjectParameterDto("height", "2.4", "m"),
            new ProjectParameterDto("base_material", "Poured Concrete", ""),
            new ProjectParameterDto("roof_type", "Flat Roof", ""),
            new ProjectParameterDto("flat_roof_fall_direction", "Length", ""),
            new ProjectParameterDto("front_wall", "Length", ""),
            new ProjectParameterDto("door_placement", "Front Left", ""),
            new ProjectParameterDto("door_type", "Single Door", ""),
            new ProjectParameterDto("include_windows", "Yes", ""),
            new ProjectParameterDto("window_type", "Fixed", ""),
            new ProjectParameterDto("window_placement", "Front & Right Side", ""),
            new ProjectParameterDto("cladding", "Tongue and Groove", ""),
            new ProjectParameterDto("roofing_material", "EPDM", ""),
            new ProjectParameterDto("stud_spacing", "600", "mm"),
            new ProjectParameterDto("floor_decking", "22mm Flooring Boards", ""),
            new ProjectParameterDto("floor_support_strategy", "More Ground Supports", ""));
  }

  @Test
  void createProjectOmitsBlankParametersAndHandlesErrors() {
    assertThat(bean.createProject()).isEqualTo("/login.xhtml?faces-redirect=true");
    verify(notifier).addError("Please log in to create a project");

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setName("Simple Shed");
    bean.setDescription("Default base only");
    bean.setWidthMeters(" ");
    bean.setHeightMeters(null);
    bean.setIncludeWindows("No");
    openingsForm.setWindowPlacement("Both Sides");
    when(client.createProject(eq("tok"), any(CreateProjectRequest.class)))
        .thenThrow(new RemoteServiceException(500, "Server error", null));

    assertThat(bean.createProject()).isNull();
    verify(notifier).addError("Server error");

    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(eq("tok"), captor.capture());
    assertThat(captor.getValue().parameters())
        .containsExactly(
            new ProjectParameterDto("base_material", "Paving Slabs", ""),
            new ProjectParameterDto("door_type", "Single Door", ""),
            new ProjectParameterDto("include_windows", "No", ""));
  }

  @Test
  void appliesAndResetsParametersWithoutTouchingNameOrDescription() {
    bean.setName("My New Shed");
    bean.setDescription("Keep this description");

    bean.applyParameters(
        List.of(
            new ProjectParameterDto(" width ", " 3.2 ", "m"),
            new ProjectParameterDto("length", "4.8", "m"),
            new ProjectParameterDto("height", "2.4", "m"),
            new ProjectParameterDto("base_material", "Ground Screws", ""),
            new ProjectParameterDto("roof_type", "Pent Roof", ""),
            new ProjectParameterDto("flat_roof_fall_direction", "Length", ""),
            new ProjectParameterDto("front_wall", "Length", ""),
            new ProjectParameterDto("door_placement", "Right Side", ""),
            new ProjectParameterDto("include_windows", "true", ""),
            new ProjectParameterDto("window_placement", "Both Sides", ""),
            new ProjectParameterDto("cladding", "Feather Board", ""),
            new ProjectParameterDto("roofing_material", "EPDM", ""),
            new ProjectParameterDto("stud_spacing", "600", "mm"),
            new ProjectParameterDto("floor_decking", "22mm Flooring Boards", ""),
            new ProjectParameterDto("floor_support_strategy", "More Ground Supports", ""),
            new ProjectParameterDto("unknown_key", "ignored", "")));

    assertThat(bean.getName()).isEqualTo("My New Shed");
    assertThat(bean.getDescription()).isEqualTo("Keep this description");
    assertThat(bean.getWidthMeters()).isEqualTo("3.2");
    assertThat(bean.getLengthMeters()).isEqualTo("4.8");
    assertThat(bean.getHeightMeters()).isEqualTo("2.4");
    assertThat(bean.getBaseMaterial()).isEqualTo("Ground Screws");
    assertThat(bean.getRoofType()).isEqualTo("Pent Roof");
    assertThat(bean.getFlatRoofFallDirection()).isEqualTo("Length");
    assertThat(openingsForm.getFrontWall()).isEqualTo("Length");
    assertThat(bean.getDoorPlacement()).isEqualTo("Right Side");
    assertThat(bean.getIncludeWindows()).isEqualTo("Yes");
    assertThat(openingsForm.getWindowPlacement()).isEqualTo("Both Sides");
    assertThat(bean.getCladding()).isEqualTo("Feather Board");
    assertThat(bean.getRoofingMaterial()).isEqualTo("EPDM");
    assertThat(bean.getStudSpacing()).isEqualTo("600");
    assertThat(bean.getFloorDecking()).isEqualTo("22mm Flooring Boards");
    assertThat(bean.getFloorSupportStrategy()).isEqualTo("More Ground Supports");

    // Applying a sparser template clears stale values including baseMaterial
    bean.applyParameters(List.of(new ProjectParameterDto("width", "2.0", "m")));
    assertThat(bean.getWidthMeters()).isEqualTo("2.0");
    assertThat(bean.getLengthMeters()).isEmpty();
    assertThat(bean.getBaseMaterial()).isEmpty();
    assertThat(bean.getRoofType()).isEmpty();
    assertThat(bean.getFlatRoofFallDirection())
        .isEqualTo(CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION);
    assertThat(bean.getDoorPlacement()).isEmpty();
    assertThat(openingsForm.getFrontWall()).isEmpty();
    assertThat(bean.getIncludeWindows()).isEmpty();
    assertThat(openingsForm.getWindowPlacement()).isEmpty();
    assertThat(bean.getCladding()).isEmpty();

    bean.applyParameters(
        List.of(
            new ProjectParameterDto("include_windows", "false", ""),
            new ProjectParameterDto("window_placement", "Back", "")));
    assertThat(bean.getIncludeWindows()).isEqualTo("No");
    assertThat(openingsForm.getWindowPlacement()).isEmpty();

    bean.applyParameters(null);
    assertThat(bean.getWidthMeters()).isEmpty();

    bean.resetParametersToDefaults();
    assertThat(bean.getBaseMaterial()).isEqualTo(CreateProjectBean.DEFAULT_BASE_MATERIAL);
    assertThat(bean.getWidthMeters()).isEmpty();
    assertThat(bean.getStudSpacing()).isEmpty();
    assertThat(bean.isCheckUkPlanningPermission()).isFalse();
    assertThat(bean.getUkPlanningBoundary())
        .isEqualTo(CreateProjectBean.DEFAULT_UK_PLANNING_BOUNDARY);
    assertThat(bean.getUkPlanningLandDesignation())
        .isEqualTo(CreateProjectBean.DEFAULT_UK_PLANNING_LAND);
    assertThat(bean.getUkPlanningGardenArea()).isEmpty();
    assertThat(bean.isUkPlanningFrontOfHouse()).isFalse();
    assertThat(bean.isUkPlanningRaisedPlatform()).isFalse();
    assertThat(bean.isUkPlanningOver20mFromHouse()).isFalse();
  }

  @Test
  void submitsUkPlanningParametersAndNotifiesAssessmentHeadlineWhenEnabled() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setName("UK Shed");
    bean.setDescription("Checked against Class E");
    bean.setCheckUkPlanningPermission(true);
    bean.setUkPlanningBoundary("within_2m");
    bean.setUkPlanningLandDesignation("designated_land");
    bean.setUkPlanningGardenArea(" 85.0 ");
    bean.setUkPlanningFrontOfHouse(true);
    bean.setUkPlanningRaisedPlatform(false);
    bean.setUkPlanningOver20mFromHouse(true);

    UkPlanningAssessmentDto assessment =
        new UkPlanningAssessmentDto(
            true,
            "PLANNING_PERMISSION_LIKELY_REQUIRED",
            "Planning Permission Likely Required",
            "Summary",
            2.61,
            2.2,
            7.2,
            List.of(),
            List.of());
    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "UK Shed",
            "Checked against Class E",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            assessment,
            null,
            List.of(),
            List.of());
    when(client.createProject(eq("tok"), any(CreateProjectRequest.class))).thenReturn(detail);

    assertThat(bean.createProject()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addInfo("Project created: UK Shed");
    verify(notifier).addInfo("UK Planning Check: Planning Permission Likely Required");

    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(eq("tok"), captor.capture());
    assertThat(captor.getValue().parameters())
        .contains(
            new ProjectParameterDto("uk_planning_check", "true", ""),
            new ProjectParameterDto("uk_planning_boundary", "within_2m", ""),
            new ProjectParameterDto("uk_planning_land_designation", "designated_land", ""),
            new ProjectParameterDto("uk_planning_garden_area", "85.0", "m2"),
            new ProjectParameterDto("uk_planning_front_of_house", "true", ""),
            new ProjectParameterDto("uk_planning_raised_platform", "false", ""),
            new ProjectParameterDto("uk_planning_over_20m_from_house", "true", ""));

    // Applying UK planning parameters restores toggle and site fields
    bean.resetParametersToDefaults();
    bean.applyParameters(
        List.of(
            new ProjectParameterDto("uk_planning_check", "true", ""),
            new ProjectParameterDto("uk_planning_boundary", "within_2m", ""),
            new ProjectParameterDto("uk_planning_land_designation", "listed_building", ""),
            new ProjectParameterDto("uk_planning_garden_area", "60", "m2"),
            new ProjectParameterDto("uk_planning_front_of_house", "true", ""),
            new ProjectParameterDto("uk_planning_raised_platform", "true", ""),
            new ProjectParameterDto("uk_planning_over_20m_from_house", "true", "")));
    assertThat(bean.isCheckUkPlanningPermission()).isTrue();
    assertThat(bean.getUkPlanningBoundary()).isEqualTo("within_2m");
    assertThat(bean.getUkPlanningLandDesignation()).isEqualTo("listed_building");
    assertThat(bean.getUkPlanningGardenArea()).isEqualTo("60");
    assertThat(bean.isUkPlanningFrontOfHouse()).isTrue();
    assertThat(bean.isUkPlanningRaisedPlatform()).isTrue();
    assertThat(bean.isUkPlanningOver20mFromHouse()).isTrue();
  }

  @Test
  void appliesDefaultBoundaryAndLandWhenBlankDuringSubmit() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setName("UK Shed Default");
    bean.setDescription("Blank dropdowns");
    bean.setCheckUkPlanningPermission(true);
    bean.setUkPlanningBoundary("  ");
    bean.setUkPlanningLandDesignation(null);
    bean.setUkPlanningGardenArea(" ");

    UkPlanningAssessmentDto disabledAssessment =
        new UkPlanningAssessmentDto(
            false, "NOT_CHECKED", "Not Checked", "", 2.2, 2.2, 6.0, List.of(), List.of());
    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "UK Shed Default",
            "Blank dropdowns",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            disabledAssessment,
            null,
            List.of(),
            List.of());
    when(client.createProject(eq("tok"), any(CreateProjectRequest.class))).thenReturn(detail);

    assertThat(bean.createProject()).isEqualTo("/projects.xhtml?faces-redirect=true");
    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(eq("tok"), captor.capture());
    assertThat(captor.getValue().parameters())
        .contains(
            new ProjectParameterDto("uk_planning_boundary", "over_2m", ""),
            new ProjectParameterDto("uk_planning_land_designation", "none", ""))
        .noneMatch(p -> "uk_planning_garden_area".equals(p.key()));
  }

  @Test
  void editModeLoadsExistingProjectAndUpdatesInPlace() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(bean.isEditMode()).isFalse();

    bean.setEditId("invalid-uuid");
    assertThat(bean.isEditMode()).isTrue();
    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("Invalid project identifier");

    bean.setEditId(" " + PROJECT_ID + " ");
    ProjectDetailDto existing =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Existing Shed",
            "Original desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.0", "m"),
                new ProjectParameterDto("roof_type", "Apex Roof", ""),
                new ProjectParameterDto("uk_planning_check", "true", "")),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(),
            List.of());
    when(client.getProject("tok", PROJECT_ID))
        .thenThrow(new RemoteServiceException(404, "Project not found", null))
        .thenReturn(existing);
    assertThat(bean.init()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("Project not found");

    assertThat(bean.init()).isNull();
    assertThat(bean.getName()).isEqualTo("Existing Shed");
    assertThat(bean.getDescription()).isEqualTo("Original desc");
    assertThat(bean.getWidthMeters()).isEqualTo("2.4");
    assertThat(bean.getLengthMeters()).isEqualTo("3.0");
    assertThat(bean.getRoofType()).isEqualTo("Apex Roof");
    assertThat(bean.isCheckUkPlanningPermission()).isTrue();

    UkPlanningAssessmentDto assessment =
        new UkPlanningAssessmentDto(
            true,
            "LIKELY_PERMITTED_DEVELOPMENT",
            "Likely Permitted Development",
            "All passed",
            2.65,
            2.2,
            12.0,
            List.of(),
            List.of());
    ProjectDetailDto updated =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Updated Shed",
            "Updated desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            assessment,
            null,
            List.of(),
            List.of());
    bean.setName("Updated Shed");
    bean.setDescription("Updated desc");
    bean.setWidthMeters("3.0");
    bean.setLengthMeters("4.0");
    when(client.updateProject(eq("tok"), eq(PROJECT_ID), any(CreateProjectRequest.class)))
        .thenReturn(updated);

    assertThat(bean.createProject())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addInfo("Project updated: Updated Shed");
    verify(notifier).addInfo("UK Planning Check: Likely Permitted Development");

    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).updateProject(eq("tok"), eq(PROJECT_ID), captor.capture());
    assertThat(captor.getValue().name()).isEqualTo("Updated Shed");
    assertThat(captor.getValue().parameters())
        .contains(
            new ProjectParameterDto("width", "3.0", "m"),
            new ProjectParameterDto("length", "4.0", "m"));
  }

  @Test
  void editModeHandlesLoggedOutInvalidIdAndRemoteErrorOnSave() {
    bean.setEditId(PROJECT_ID.toString());
    assertThat(bean.createProject()).isEqualTo("/login.xhtml?faces-redirect=true");
    verify(notifier).addError("Please log in to update a project");

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setEditId("bad-uuid");
    assertThat(bean.createProject()).isEqualTo("/projects.xhtml?faces-redirect=true");

    bean.setEditId("   ");
    assertThat(bean.isEditMode()).isFalse();

    bean.setEditId(PROJECT_ID.toString());
    bean.setName("Shed");
    bean.setDescription("Desc");
    when(client.updateProject(eq("tok"), eq(PROJECT_ID), any(CreateProjectRequest.class)))
        .thenThrow(new RemoteServiceException(500, "Update failed", null));
    assertThat(bean.createProject()).isNull();
    verify(notifier).addError("Update failed");
  }

  @Test
  void supportsDoubleDoorWhenWallFitsAndDowngradesWhenTooNarrow() {
    bean.setWidthMeters("1.83");
    bean.setLengthMeters("2.44");
    bean.setDoorPlacement("Left Side");
    openingsForm.setDoorType("Double");
    assertThat(openingsForm.isDoubleDoorAllowed("1.83", "2.44")).isTrue();
    assertThat(bean.buildParameters())
        .contains(new ProjectParameterDto("door_type", "Double Doors", ""));

    // Move door to narrow front wall (1.83m < 2.1m) -> automatically downgrades to Single Door
    bean.setDoorPlacement("Front Center");
    assertThat(openingsForm.isDoubleDoorAllowed("1.83", "2.44")).isFalse();
    assertThat(bean.buildParameters())
        .contains(new ProjectParameterDto("door_type", "Single Door", ""))
        .noneMatch(p -> "door_type".equals(p.key()) && "Double Doors".equals(p.value()));
    assertThat(openingsForm.getDoorType()).isEqualTo("Single Door");

    // Edit mode loads door_type cleanly
    bean.applyParameters(
        List.of(
            new ProjectParameterDto("width", "2.44", "m"),
            new ProjectParameterDto("length", "3.05", "m"),
            new ProjectParameterDto("door_type", "Double", "")));
    assertThat(openingsForm.getDoorType()).isEqualTo("Double Doors");

    bean.applyParameters(List.of(new ProjectParameterDto("door_type", "Stable Door", "")));
    assertThat(openingsForm.getDoorType()).isEqualTo("Stable Door");
  }
}
