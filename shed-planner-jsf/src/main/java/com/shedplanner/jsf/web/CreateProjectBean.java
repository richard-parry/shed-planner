package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

@Component("createProjectBean")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
@RequiredArgsConstructor
@SuppressWarnings({"PMD.GodClass", "PMD.ExcessivePublicCount"})
public class CreateProjectBean {

  static final String DEFAULT_BASE_MATERIAL = "Paving Slabs";
  static final String DEFAULT_FLAT_ROOF_FALL_DIRECTION = "Width";
  static final String DEFAULT_UK_PLANNING_BOUNDARY = "over_2m";
  static final String DEFAULT_UK_PLANNING_LAND = "none";

  private static final String FLAT_ROOF_OPTION_NAME = "Flat Roof";
  private static final String KEY_UK_PLANNING_CHECK = "uk_planning_check";
  private static final String KEY_UK_PLANNING_BOUNDARY = "uk_planning_boundary";
  private static final String KEY_UK_PLANNING_LAND = "uk_planning_land_designation";
  private static final String KEY_UK_PLANNING_GARDEN_AREA = "uk_planning_garden_area";
  private static final String KEY_UK_PLANNING_FRONT_OF_HOUSE = "uk_planning_front_of_house";
  private static final String KEY_UK_PLANNING_RAISED_PLATFORM = "uk_planning_raised_platform";
  private static final String KEY_UK_PLANNING_OVER_20M = "uk_planning_over_20m_from_house";

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final OpeningsAndRoofForm openingsAndRoof;
  private final MaterialsAndFinishForm materialsFinish;

  @Getter @Setter private String editId;
  @Getter @Setter private String name;
  @Getter @Setter private String description;
  @Getter @Setter private String baseMaterial = DEFAULT_BASE_MATERIAL;
  @Getter @Setter private String roofType = "";
  @Getter @Setter private String cladding = "";
  @Getter @Setter private String roofingMaterial = "";
  @Getter @Setter private String studSpacing = "";
  @Getter @Setter private String floorDecking = "";
  @Getter @Setter private String floorSupportStrategy = "";
  private final DimensionsForm dimensions = new DimensionsForm();
  private final UkPlanningForm ukPlanning = new UkPlanningForm();

  public String getWidthMeters() {
    return dimensions.widthMeters;
  }

  public void setWidthMeters(String widthMeters) {
    dimensions.widthMeters = widthMeters;
  }

  public String getLengthMeters() {
    return dimensions.lengthMeters;
  }

  public void setLengthMeters(String lengthMeters) {
    dimensions.lengthMeters = lengthMeters;
  }

  public String getHeightMeters() {
    return dimensions.heightMeters;
  }

  public void setHeightMeters(String heightMeters) {
    dimensions.heightMeters = heightMeters;
  }

  public String getFlatRoofFallDirection() {
    return openingsAndRoof.getFlatRoofFallDirection();
  }

  public void setFlatRoofFallDirection(String flatRoofFallDirection) {
    openingsAndRoof.setFlatRoofFallDirection(flatRoofFallDirection);
  }

  public String getDoorPlacement() {
    return openingsAndRoof.getDoorPlacement();
  }

  public void setDoorPlacement(String doorPlacement) {
    openingsAndRoof.setDoorPlacement(doorPlacement);
  }

  public String getIncludeWindows() {
    return openingsAndRoof.getIncludeWindows();
  }

  public void setIncludeWindows(String includeWindows) {
    openingsAndRoof.setIncludeWindows(includeWindows);
  }

  public boolean isFlatRoofSelected() {
    return FLAT_ROOF_OPTION_NAME.equals(roofType);
  }

  public String getCalculatedFlatRoofSummary() {
    return ShedFormOptions.formatFlatRoofSummary(
        dimensions.widthMeters,
        dimensions.lengthMeters,
        openingsAndRoof.getFlatRoofFallDirection());
  }

  public boolean isCheckUkPlanningPermission() {
    return ukPlanning.enabled;
  }

  public void setCheckUkPlanningPermission(boolean checkUkPlanningPermission) {
    ukPlanning.enabled = checkUkPlanningPermission;
  }

  public String getUkPlanningBoundary() {
    return ukPlanning.boundary;
  }

  public void setUkPlanningBoundary(String ukPlanningBoundary) {
    ukPlanning.boundary = ukPlanningBoundary;
  }

  public String getUkPlanningLandDesignation() {
    return ukPlanning.landDesignation;
  }

  public void setUkPlanningLandDesignation(String ukPlanningLandDesignation) {
    ukPlanning.landDesignation = ukPlanningLandDesignation;
  }

  public String getUkPlanningGardenArea() {
    return ukPlanning.gardenArea;
  }

  public void setUkPlanningGardenArea(String ukPlanningGardenArea) {
    ukPlanning.gardenArea = ukPlanningGardenArea;
  }

  public boolean isUkPlanningFrontOfHouse() {
    return ukPlanning.frontOfHouse;
  }

  public void setUkPlanningFrontOfHouse(boolean ukPlanningFrontOfHouse) {
    ukPlanning.frontOfHouse = ukPlanningFrontOfHouse;
  }

  public boolean isUkPlanningRaisedPlatform() {
    return ukPlanning.raisedPlatform;
  }

  public void setUkPlanningRaisedPlatform(boolean ukPlanningRaisedPlatform) {
    ukPlanning.raisedPlatform = ukPlanningRaisedPlatform;
  }

  public boolean isUkPlanningOver20mFromHouse() {
    return ukPlanning.over20mFromHouse;
  }

  public void setUkPlanningOver20mFromHouse(boolean ukPlanningOver20mFromHouse) {
    ukPlanning.over20mFromHouse = ukPlanningOver20mFromHouse;
  }

  public List<ShedOptionInfo> getBaseMaterialOptions() {
    return ShedFormOptions.options().baseMaterials();
  }

  public List<ShedOptionInfo> getRoofTypeOptions() {
    return ShedFormOptions.options().roofTypes();
  }

  public List<String> getFlatRoofFallDirectionOptions() {
    return ShedFormOptions.options().flatRoofFallDirections();
  }

  public List<String> getDoorPlacementOptions() {
    return ShedFormOptions.options().doorPlacements();
  }

  public List<String> getIncludeWindowsOptions() {
    return ShedFormOptions.options().includeWindows();
  }

  public boolean isCladdingOrientationApplicable() {
    if (cladding == null || cladding.isBlank()) {
      return true;
    }
    String lower = DoorOptionSupport.toAsciiLower(cladding);
    return lower.contains("tongue") || lower.contains("shiplap");
  }

  public List<String> getCladdingOptions() {
    return ShedFormOptions.options().claddings();
  }

  public List<String> getRoofingMaterialOptions() {
    return ShedFormOptions.options().roofingMaterials();
  }

  public List<String> getFloorDeckingOptions() {
    return ShedFormOptions.options().floorDeckings();
  }

  public List<String> getFloorSupportStrategyOptions() {
    return ShedFormOptions.options().floorSupportStrategies();
  }

  public ShedOptionInfo getSelectedBaseMaterialInfo() {
    return ShedFormOptions.findOption(ShedFormOptions.options().baseMaterials(), baseMaterial);
  }

  public ShedOptionInfo getSelectedRoofTypeInfo() {
    return ShedFormOptions.findOption(ShedFormOptions.options().roofTypes(), roofType);
  }

  public boolean isEditMode() {
    return ProjectEditSupport.hasEditId(editId);
  }

  public String init() {
    return ProjectEditSupport.initPage(
        plannerServiceClient, userSession, notifier, editId, this::applyProject);
  }

  List<ProjectParameterDto> buildParameters() {
    List<ProjectParameterDto> parameters = new ArrayList<>();
    dimensions.appendTo(parameters);
    ShedFormOptions.addParameterIfPresent(parameters, "base_material", baseMaterial, "");
    ShedFormOptions.addParameterIfPresent(parameters, "roof_type", roofType, "");
    openingsAndRoof.appendTo(
        parameters, isFlatRoofSelected(), dimensions.widthMeters, dimensions.lengthMeters);
    ShedFormOptions.addParameterIfPresent(parameters, "cladding", cladding, "");
    ShedFormOptions.addParameterIfPresent(parameters, "roofing_material", roofingMaterial, "");
    ShedFormOptions.addParameterIfPresent(parameters, "stud_spacing", studSpacing, "mm");
    ShedFormOptions.addParameterIfPresent(parameters, "floor_decking", floorDecking, "");
    ShedFormOptions.addParameterIfPresent(
        parameters, "floor_support_strategy", floorSupportStrategy, "");
    materialsFinish.appendTo(parameters, isCladdingOrientationApplicable());
    ukPlanning.appendIfEnabled(parameters);
    return List.copyOf(parameters);
  }

  public String createProject() {
    return ProjectEditSupport.saveProject(
        plannerServiceClient, userSession, notifier, editId, name, description, buildParameters());
  }

  private void applyProject(ProjectDetailDto project) {
    name = project.name();
    description = project.description();
    applyParameters(project.parameters());
  }

  public void resetParametersToDefaults() {
    applyParameters(List.of());
    baseMaterial = DEFAULT_BASE_MATERIAL;
  }

  public void applyParameters(List<ProjectParameterDto> parameters) {
    Map<String, String> values = ShedFormOptions.toParameterMap(parameters);
    dimensions.apply(values);
    baseMaterial = values.getOrDefault("base_material", "");
    roofType = values.getOrDefault("roof_type", "");
    cladding = values.getOrDefault("cladding", "");
    roofingMaterial = values.getOrDefault("roofing_material", "");
    studSpacing = values.getOrDefault("stud_spacing", "");
    floorDecking = values.getOrDefault("floor_decking", "");
    floorSupportStrategy = values.getOrDefault("floor_support_strategy", "");
    openingsAndRoof.apply(values);
    materialsFinish.apply(values);
    ukPlanning.apply(values);
  }

  private static final class DimensionsForm {
    private String widthMeters;
    private String lengthMeters;
    private String heightMeters;

    void appendTo(List<ProjectParameterDto> parameters) {
      ShedFormOptions.addParameterIfPresent(parameters, "width", widthMeters, "m");
      ShedFormOptions.addParameterIfPresent(parameters, "length", lengthMeters, "m");
      ShedFormOptions.addParameterIfPresent(parameters, "height", heightMeters, "m");
    }

    void apply(Map<String, String> values) {
      widthMeters = values.getOrDefault("width", "");
      lengthMeters = values.getOrDefault("length", "");
      heightMeters = values.getOrDefault("height", "");
    }
  }

  private static final class UkPlanningForm {
    private boolean enabled;
    private String boundary = DEFAULT_UK_PLANNING_BOUNDARY;
    private String landDesignation = DEFAULT_UK_PLANNING_LAND;
    private String gardenArea = "";
    private boolean frontOfHouse;
    private boolean raisedPlatform;
    private boolean over20mFromHouse;

    void appendIfEnabled(List<ProjectParameterDto> parameters) {
      if (!enabled) {
        return;
      }
      parameters.add(new ProjectParameterDto(KEY_UK_PLANNING_CHECK, "true", ""));
      parameters.add(
          new ProjectParameterDto(
              KEY_UK_PLANNING_BOUNDARY,
              valueOrDefault(boundary, DEFAULT_UK_PLANNING_BOUNDARY),
              ""));
      parameters.add(
          new ProjectParameterDto(
              KEY_UK_PLANNING_LAND, valueOrDefault(landDesignation, DEFAULT_UK_PLANNING_LAND), ""));
      ShedFormOptions.addParameterIfPresent(
          parameters, KEY_UK_PLANNING_GARDEN_AREA, gardenArea, "m2");
      parameters.add(
          new ProjectParameterDto(
              KEY_UK_PLANNING_FRONT_OF_HOUSE, String.valueOf(frontOfHouse), ""));
      parameters.add(
          new ProjectParameterDto(
              KEY_UK_PLANNING_RAISED_PLATFORM, String.valueOf(raisedPlatform), ""));
      parameters.add(
          new ProjectParameterDto(KEY_UK_PLANNING_OVER_20M, String.valueOf(over20mFromHouse), ""));
    }

    void apply(Map<String, String> values) {
      enabled = isTrue(values.get(KEY_UK_PLANNING_CHECK));
      boundary = valueOrDefault(values.get(KEY_UK_PLANNING_BOUNDARY), DEFAULT_UK_PLANNING_BOUNDARY);
      landDesignation = valueOrDefault(values.get(KEY_UK_PLANNING_LAND), DEFAULT_UK_PLANNING_LAND);
      gardenArea = values.getOrDefault(KEY_UK_PLANNING_GARDEN_AREA, "");
      frontOfHouse = isTrue(values.get(KEY_UK_PLANNING_FRONT_OF_HOUSE));
      raisedPlatform = isTrue(values.get(KEY_UK_PLANNING_RAISED_PLATFORM));
      over20mFromHouse = isTrue(values.get(KEY_UK_PLANNING_OVER_20M));
    }

    private static boolean isTrue(String raw) {
      return raw != null && Boolean.parseBoolean(raw.trim());
    }

    private static String valueOrDefault(String raw, String fallback) {
      return raw == null || raw.isBlank() ? fallback : raw.trim();
    }
  }
}
