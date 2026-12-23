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
  @Getter @Setter private String widthMeters;
  @Getter @Setter private String lengthMeters;
  @Getter @Setter private String heightMeters;
  @Getter @Setter private String baseMaterial = DEFAULT_BASE_MATERIAL;
  @Getter @Setter private String roofType = "";
  @Getter @Setter private String cladding = "";
  @Getter @Setter private String roofingMaterial = "";
  @Getter @Setter private String studSpacing = "";
  @Getter @Setter private String floorDecking = "";
  @Getter @Setter private String floorSupportStrategy = "";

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
    addParameterIfPresent(parameters, "width", widthMeters, "m");
    addParameterIfPresent(parameters, "length", lengthMeters, "m");
    addParameterIfPresent(parameters, "height", heightMeters, "m");
    addParameterIfPresent(parameters, "base_material", baseMaterial, "");
    addParameterIfPresent(parameters, "roof_type", roofType, "");
    addParameterIfPresent(parameters, "cladding", cladding, "");
    addParameterIfPresent(parameters, "roofing_material", roofingMaterial, "");
    addParameterIfPresent(parameters, "stud_spacing", studSpacing, "mm");
    addParameterIfPresent(parameters, "floor_decking", floorDecking, "");
    addParameterIfPresent(parameters, "floor_support_strategy", floorSupportStrategy, "");
    try {
      ProjectDetailDto created =
          plannerServiceClient.createProject(
              userSession.getToken(), new CreateProjectRequest(name, description, parameters));
      notifier.addInfo("Project created: " + created.name());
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
    widthMeters = values.getOrDefault("width", "");
    lengthMeters = values.getOrDefault("length", "");
    heightMeters = values.getOrDefault("height", "");
    baseMaterial = values.getOrDefault("base_material", "");
    roofType = values.getOrDefault("roof_type", "");
    cladding = values.getOrDefault("cladding", "");
    roofingMaterial = values.getOrDefault("roofing_material", "");
    studSpacing = values.getOrDefault("stud_spacing", "");
    floorDecking = values.getOrDefault("floor_decking", "");
    floorSupportStrategy = values.getOrDefault("floor_support_strategy", "");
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

  private void addParameterIfPresent(
      List<ProjectParameterDto> parameters, String key, String value, String unit) {
    if (value != null && !value.isBlank()) {
      parameters.add(new ProjectParameterDto(key, value.trim(), unit));
    }
  }
}
