package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("createProjectBean")
@RequestScope
@RequiredArgsConstructor
public class CreateProjectBean {

  public static final String DEFAULT_BASE_MATERIAL = "Paving Slabs";
  public static final String DEFAULT_UK_PLANNING_BOUNDARY = "over_2m";
  public static final String DEFAULT_UK_PLANNING_LAND = "none";

  private static final String KEY_UK_PLANNING_CHECK = "uk_planning_check";
  private static final String KEY_UK_PLANNING_BOUNDARY = "uk_planning_boundary";
  private static final String KEY_UK_PLANNING_LAND = "uk_planning_land_designation";
  private static final String KEY_UK_PLANNING_GARDEN_AREA = "uk_planning_garden_area";
  private static final String KEY_UK_PLANNING_FRONT_OF_HOUSE = "uk_planning_front_of_house";
  private static final String KEY_UK_PLANNING_RAISED_PLATFORM = "uk_planning_raised_platform";
  private static final String KEY_UK_PLANNING_OVER_20M = "uk_planning_over_20m_from_house";

  private static final List<ShedOptionInfo> BASE_MATERIAL_OPTIONS =
      List.of(
          new ShedOptionInfo(
              "Poured Concrete",
              "Heavy workshops, log cabins, permanent builds",
              "Surface run-off only",
              "Hard"),
          new ShedOptionInfo(
              DEFAULT_BASE_MATERIAL,
              "Standard wooden or metal sheds",
              "Slow (through joints)",
              "Moderate"),
          new ShedOptionInfo(
              "Plastic Grids",
              "Wet gardens, quick installs, plastic/wooden sheds",
              "Excellent (permeable)",
              "Easy"),
          new ShedOptionInfo(
              "Elevated Timber Frame",
              "Sloping ground, budget builds",
              "Good (elevated airflow)",
              "Easy–Moderate"),
          new ShedOptionInfo(
              "Gravel Base", "Medium sheds in poorly drained areas", "Excellent", "Moderate"),
          new ShedOptionInfo(
              "Ground Screws",
              "Steep slopes, restricted garden access",
              "Excellent (elevated)",
              "Pro install usual"));

  private static final List<ShedOptionInfo> ROOF_TYPE_OPTIONS =
      List.of(
          new ShedOptionInfo(
              "Pent Roof",
              "Tallest at the front, lower at the back",
              "Directs water off the back edge",
              "Placing against fences, meeting boundary height limits"),
          new ShedOptionInfo(
              "Apex Roof",
              "High central peak for standing or shelving",
              "Sheds rain and snow evenly on both sides",
              "Workshops, general storage, standing height"),
          new ShedOptionInfo(
              "Barn (Gambrel)",
              "Maximum overhead loft space",
              "Good drainage, handles snow well",
              "Storing long items, maximizing vertical volume"),
          new ShedOptionInfo(
              "Lean-To",
              "Tallest against the supporting wall",
              "Directs water away from the main building",
              "Narrow side passages, tight garden spaces"));

  private static final List<String> CLADDING_OPTIONS =
      List.of("Metal", "Feather Board", "Tongue and Groove", "Log");

  private static final List<String> ROOFING_MATERIAL_OPTIONS =
      List.of("Metal", "EPDM", "Felt", "Felt Shingles", "Liquid Roof");

  private static final List<String> STUD_SPACING_OPTIONS = List.of("400", "600");

  private static final List<String> FLOOR_DECKING_OPTIONS =
      List.of("18mm OSB", "22mm Flooring Boards");

  private static final List<String> FLOOR_SUPPORT_STRATEGY_OPTIONS =
      List.of("Deeper Timber Joists", "More Ground Supports");

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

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
    return BASE_MATERIAL_OPTIONS;
  }

  public List<ShedOptionInfo> getRoofTypeOptions() {
    return ROOF_TYPE_OPTIONS;
  }

  public List<String> getCladdingOptions() {
    return CLADDING_OPTIONS;
  }

  public List<String> getRoofingMaterialOptions() {
    return ROOFING_MATERIAL_OPTIONS;
  }

  public List<String> getStudSpacingOptions() {
    return STUD_SPACING_OPTIONS;
  }

  public List<String> getFloorDeckingOptions() {
    return FLOOR_DECKING_OPTIONS;
  }

  public List<String> getFloorSupportStrategyOptions() {
    return FLOOR_SUPPORT_STRATEGY_OPTIONS;
  }

  public ShedOptionInfo getSelectedBaseMaterialInfo() {
    return findOption(BASE_MATERIAL_OPTIONS, baseMaterial);
  }

  public ShedOptionInfo getSelectedRoofTypeInfo() {
    return findOption(ROOF_TYPE_OPTIONS, roofType);
  }

  public String init() {
    if (!userSession.isLoggedIn()) {
      return "/login.xhtml?faces-redirect=true";
    }
    return null;
  }

  public String createProject() {
    if (!userSession.isLoggedIn()) {
      notifier.addError("Please log in to create a project");
      return "/login.xhtml?faces-redirect=true";
    }
    List<ProjectParameterDto> parameters = new ArrayList<>();
    dimensions.appendTo(parameters);
    addParameterIfPresent(parameters, "base_material", baseMaterial, "");
    addParameterIfPresent(parameters, "roof_type", roofType, "");
    addParameterIfPresent(parameters, "cladding", cladding, "");
    addParameterIfPresent(parameters, "roofing_material", roofingMaterial, "");
    addParameterIfPresent(parameters, "stud_spacing", studSpacing, "mm");
    addParameterIfPresent(parameters, "floor_decking", floorDecking, "");
    addParameterIfPresent(parameters, "floor_support_strategy", floorSupportStrategy, "");
    ukPlanning.appendIfEnabled(parameters);
    try {
      ProjectDetailDto created =
          plannerServiceClient.createProject(
              userSession.getToken(), new CreateProjectRequest(name, description, parameters));
      notifier.addInfo("Project created: " + created.name());
      if (created.ukPlanningAssessment() != null && created.ukPlanningAssessment().enabled()) {
        notifier.addInfo("UK Planning Check: " + created.ukPlanningAssessment().headline());
      }
      return "/projects.xhtml?faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }

  public void resetParametersToDefaults() {
    applyParameters(List.of());
    baseMaterial = DEFAULT_BASE_MATERIAL;
  }

  public void applyParameters(List<ProjectParameterDto> parameters) {
    Map<String, String> values = toParameterMap(parameters);
    dimensions.apply(values);
    baseMaterial = values.getOrDefault("base_material", "");
    roofType = values.getOrDefault("roof_type", "");
    cladding = values.getOrDefault("cladding", "");
    roofingMaterial = values.getOrDefault("roofing_material", "");
    studSpacing = values.getOrDefault("stud_spacing", "");
    floorDecking = values.getOrDefault("floor_decking", "");
    floorSupportStrategy = values.getOrDefault("floor_support_strategy", "");
    ukPlanning.apply(values);
  }

  private Map<String, String> toParameterMap(List<ProjectParameterDto> parameters) {
    if (parameters == null) {
      return Map.of();
    }
    return parameters.stream()
        .filter(p -> p != null && p.key() != null)
        .collect(
            Collectors.toMap(
                p -> p.key().trim(),
                p -> p.value() == null ? "" : p.value().trim(),
                (existing, replacement) -> replacement));
  }

  private ShedOptionInfo findOption(List<ShedOptionInfo> options, String selectedName) {
    if (selectedName == null || selectedName.isBlank()) {
      return null;
    }
    return options.stream()
        .filter(option -> option.name().equals(selectedName))
        .findFirst()
        .orElse(null);
  }

  private static void addParameterIfPresent(
      List<ProjectParameterDto> parameters, String key, String value, String unit) {
    if (value != null && !value.isBlank()) {
      parameters.add(new ProjectParameterDto(key, value.trim(), unit));
    }
  }

  private static final class DimensionsForm {
    private String widthMeters;
    private String lengthMeters;
    private String heightMeters;

    void appendTo(List<ProjectParameterDto> parameters) {
      addParameterIfPresent(parameters, "width", widthMeters, "m");
      addParameterIfPresent(parameters, "length", lengthMeters, "m");
      addParameterIfPresent(parameters, "height", heightMeters, "m");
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
      addParameterIfPresent(parameters, KEY_UK_PLANNING_GARDEN_AREA, gardenArea, "m2");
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
