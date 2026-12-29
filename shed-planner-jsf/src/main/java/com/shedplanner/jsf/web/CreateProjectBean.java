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

  /**
   * Returns the shed width string stored in the nested dimensions form.
   *
   * <p>Bound to the JSF width input field. Delegates to {@code dimensions.widthMeters}.
   *
   * @return width value in metres as a string, or {@code null}/empty if unset
   */
  public String getWidthMeters() {
    return dimensions.widthMeters;
  }

  /**
   * Updates the shed width string on the nested dimensions form.
   *
   * <p>Invoked during JSF model update for the width input. Assigns {@code widthMeters} directly to
   * {@code dimensions.widthMeters}.
   *
   * @param widthMeters width value in metres as entered or converted by the form
   */
  public void setWidthMeters(String widthMeters) {
    dimensions.widthMeters = widthMeters;
  }

  /**
   * Returns the shed length string stored in the nested dimensions form.
   *
   * <p>Bound to the JSF length input field. Delegates to {@code dimensions.lengthMeters}.
   *
   * @return length value in metres as a string, or {@code null}/empty if unset
   */
  public String getLengthMeters() {
    return dimensions.lengthMeters;
  }

  /**
   * Updates the shed length string on the nested dimensions form.
   *
   * <p>Invoked during JSF model update for the length input. Assigns {@code lengthMeters} directly
   * to {@code dimensions.lengthMeters}.
   *
   * @param lengthMeters length value in metres as entered or converted by the form
   */
  public void setLengthMeters(String lengthMeters) {
    dimensions.lengthMeters = lengthMeters;
  }

  /**
   * Returns the shed height string stored in the nested dimensions form.
   *
   * <p>Bound to the JSF height input field. Delegates to {@code dimensions.heightMeters}.
   *
   * @return height value in metres as a string, or {@code null}/empty if unset
   */
  public String getHeightMeters() {
    return dimensions.heightMeters;
  }

  /**
   * Updates the shed height string on the nested dimensions form.
   *
   * <p>Invoked during JSF model update for the height input. Assigns {@code heightMeters} directly
   * to {@code dimensions.heightMeters}.
   *
   * @param heightMeters height value in metres as entered or converted by the form
   */
  public void setHeightMeters(String heightMeters) {
    dimensions.heightMeters = heightMeters;
  }

  /**
   * Returns the flat-roof slope fall direction from the openings and roof sub-form.
   *
   * <p>Bound to the flat-roof fall direction selector. Delegates to {@link
   * OpeningsAndRoofForm#getFlatRoofFallDirection()}.
   *
   * @return selected fall direction (e.g., {@code "Width"} or {@code "Length"})
   */
  public String getFlatRoofFallDirection() {
    return openingsAndRoof.getFlatRoofFallDirection();
  }

  /**
   * Sets the flat-roof slope fall direction on the openings and roof sub-form.
   *
   * <p>Invoked when the user changes the flat-roof direction control. Delegates to {@link
   * OpeningsAndRoofForm#setFlatRoofFallDirection(String)}.
   *
   * @param flatRoofFallDirection selected fall direction axis
   */
  public void setFlatRoofFallDirection(String flatRoofFallDirection) {
    openingsAndRoof.setFlatRoofFallDirection(flatRoofFallDirection);
  }

  /**
   * Returns the selected door placement from the openings and roof sub-form.
   *
   * <p>Bound to the door placement selector in the project wizard. Delegates to {@link
   * OpeningsAndRoofForm#getDoorPlacement()}.
   *
   * @return door placement label or empty string if unset
   */
  public String getDoorPlacement() {
    return openingsAndRoof.getDoorPlacement();
  }

  /**
   * Updates the door placement on the openings and roof sub-form.
   *
   * <p>Invoked during JSF model update for the door placement control. Delegates to {@link
   * OpeningsAndRoofForm#setDoorPlacement(String)}.
   *
   * @param doorPlacement selected door placement value
   */
  public void setDoorPlacement(String doorPlacement) {
    openingsAndRoof.setDoorPlacement(doorPlacement);
  }

  /**
   * Returns the window inclusion flag string from the openings and roof sub-form.
   *
   * <p>Bound to the include-windows selector in the project wizard. Delegates to {@link
   * OpeningsAndRoofForm#getIncludeWindows()}.
   *
   * @return normalized windows selection (e.g., {@code "Yes"}, {@code "No"}, or empty)
   */
  public String getIncludeWindows() {
    return openingsAndRoof.getIncludeWindows();
  }

  /**
   * Updates the window inclusion selection on the openings and roof sub-form.
   *
   * <p>Invoked when the include-windows selector changes. Delegates to {@link
   * OpeningsAndRoofForm#setIncludeWindows(String)}.
   *
   * @param includeWindows selected window inclusion option
   */
  public void setIncludeWindows(String includeWindows) {
    openingsAndRoof.setIncludeWindows(includeWindows);
  }

  /**
   * Checks whether the currently chosen roof type is {@code "Flat Roof"}.
   *
   * <p>Used by the UI to conditionally render flat-roof fall direction controls and by {@link
   * #buildParameters()} to decide whether flat-roof parameters apply. Compares {@code
   * FLAT_ROOF_OPTION_NAME} against {@code roofType} with {@link String#equals(Object)}.
   *
   * @return {@code true} when {@code roofType} equals {@code "Flat Roof"}
   */
  public boolean isFlatRoofSelected() {
    return FLAT_ROOF_OPTION_NAME.equals(roofType);
  }

  /**
   * Computes a human-readable summary of the flat-roof pitch and drop for the current dimensions.
   *
   * <p>Displayed below the flat-roof fall direction selector. Delegates to {@link
   * ShedFormOptions#formatFlatRoofSummary(String, String, String)} with {@code
   * dimensions.widthMeters}, {@code dimensions.lengthMeters}, and {@code
   * openingsAndRoof.getFlatRoofFallDirection()}.
   *
   * @return formatted flat-roof angle and fall summary string
   */
  public String getCalculatedFlatRoofSummary() {
    return ShedFormOptions.formatFlatRoofSummary(
        dimensions.widthMeters,
        dimensions.lengthMeters,
        openingsAndRoof.getFlatRoofFallDirection());
  }

  /**
   * Indicates whether the optional UK permitted-development planning check is enabled.
   *
   * <p>Controls visibility of UK planning inputs in the wizard. Reads {@code ukPlanning.enabled}.
   *
   * @return {@code true} if UK planning assessment parameters should be collected and submitted
   */
  public boolean isCheckUkPlanningPermission() {
    return ukPlanning.enabled;
  }

  /**
   * Enables or disables the UK permitted-development planning check on the nested form.
   *
   * <p>Bound to the UK planning checkbox in the wizard. Assigns {@code checkUkPlanningPermission}
   * to {@code ukPlanning.enabled}.
   *
   * @param checkUkPlanningPermission whether UK planning parameters are enabled
   */
  public void setCheckUkPlanningPermission(boolean checkUkPlanningPermission) {
    ukPlanning.enabled = checkUkPlanningPermission;
  }

  /**
   * Returns the selected boundary proximity option for the UK planning check.
   *
   * <p>Bound to the UK planning boundary distance control. Reads {@code ukPlanning.boundary}.
   *
   * @return boundary proximity key (defaults to {@code DEFAULT_UK_PLANNING_BOUNDARY})
   */
  public String getUkPlanningBoundary() {
    return ukPlanning.boundary;
  }

  /**
   * Sets the boundary proximity option on the nested UK planning form.
   *
   * <p>Invoked during JSF model update for the boundary distance selector. Assigns {@code
   * ukPlanningBoundary} to {@code ukPlanning.boundary}.
   *
   * @param ukPlanningBoundary boundary proximity key
   */
  public void setUkPlanningBoundary(String ukPlanningBoundary) {
    ukPlanning.boundary = ukPlanningBoundary;
  }

  /**
   * Returns the selected land designation code for the UK planning check.
   *
   * <p>Bound to the UK planning land designation selector. Reads {@code
   * ukPlanning.landDesignation}.
   *
   * @return land designation key (defaults to {@code DEFAULT_UK_PLANNING_LAND})
   */
  public String getUkPlanningLandDesignation() {
    return ukPlanning.landDesignation;
  }

  /**
   * Sets the land designation code on the nested UK planning form.
   *
   * <p>Invoked when the UK planning land designation selector is updated. Assigns {@code
   * ukPlanningLandDesignation} to {@code ukPlanning.landDesignation}.
   *
   * @param ukPlanningLandDesignation land designation key
   */
  public void setUkPlanningLandDesignation(String ukPlanningLandDesignation) {
    ukPlanning.landDesignation = ukPlanningLandDesignation;
  }

  /**
   * Returns the garden area input string (in square metres) for the UK planning check.
   *
   * <p>Used to evaluate the 50% curtilage coverage rule when planning check is enabled. Reads
   * {@code ukPlanning.gardenArea}.
   *
   * @return garden area string, or empty string if not provided
   */
  public String getUkPlanningGardenArea() {
    return ukPlanning.gardenArea;
  }

  /**
   * Updates the garden area input string on the nested UK planning form.
   *
   * <p>Invoked during JSF form submission for the garden area field. Assigns {@code
   * ukPlanningGardenArea} to {@code ukPlanning.gardenArea}.
   *
   * @param ukPlanningGardenArea garden area value in square metres
   */
  public void setUkPlanningGardenArea(String ukPlanningGardenArea) {
    ukPlanning.gardenArea = ukPlanningGardenArea;
  }

  /**
   * Returns whether the shed will sit forward of the principal elevation of the house.
   *
   * <p>Bound to the UK planning front-of-house checkbox. Reads {@code ukPlanning.frontOfHouse}.
   *
   * @return {@code true} if placed in front of the house
   */
  public boolean isUkPlanningFrontOfHouse() {
    return ukPlanning.frontOfHouse;
  }

  /**
   * Sets whether the shed will sit forward of the principal elevation on the UK planning form.
   *
   * <p>Invoked during JSF form update. Assigns {@code ukPlanningFrontOfHouse} to {@code
   * ukPlanning.frontOfHouse}.
   *
   * @param ukPlanningFrontOfHouse {@code true} when positioned in front of the house
   */
  public void setUkPlanningFrontOfHouse(boolean ukPlanningFrontOfHouse) {
    ukPlanning.frontOfHouse = ukPlanningFrontOfHouse;
  }

  /**
   * Returns whether the shed includes a raised platform, veranda, or balcony over 0.3 m high.
   *
   * <p>Bound to the UK planning raised-platform checkbox. Reads {@code ukPlanning.raisedPlatform}.
   *
   * @return {@code true} if a raised platform is included
   */
  public boolean isUkPlanningRaisedPlatform() {
    return ukPlanning.raisedPlatform;
  }

  /**
   * Sets the raised-platform flag on the nested UK planning form.
   *
   * <p>Invoked during JSF form update. Assigns {@code ukPlanningRaisedPlatform} to {@code
   * ukPlanning.raisedPlatform}.
   *
   * @param ukPlanningRaisedPlatform {@code true} if a raised platform is included
   */
  public void setUkPlanningRaisedPlatform(boolean ukPlanningRaisedPlatform) {
    ukPlanning.raisedPlatform = ukPlanningRaisedPlatform;
  }

  /**
   * Returns whether the shed is sited more than 20 metres from the house on designated land.
   *
   * <p>Bound to the UK planning 20 m distance checkbox. Reads {@code ukPlanning.over20mFromHouse}.
   *
   * @return {@code true} if located over 20 m from the main dwelling
   */
  public boolean isUkPlanningOver20mFromHouse() {
    return ukPlanning.over20mFromHouse;
  }

  /**
   * Sets the over-20-metres distance flag on the nested UK planning form.
   *
   * <p>Invoked during JSF form update. Assigns {@code ukPlanningOver20mFromHouse} to {@code
   * ukPlanning.over20mFromHouse}.
   *
   * @param ukPlanningOver20mFromHouse {@code true} if sited more than 20 m from the house
   */
  public void setUkPlanningOver20mFromHouse(boolean ukPlanningOver20mFromHouse) {
    ukPlanning.over20mFromHouse = ukPlanningOver20mFromHouse;
  }

  /**
   * Returns the configured list of shed base material choices for the wizard.
   *
   * <p>Populates the base material cards/dropdown in JSF. Reads {@code
   * ShedFormOptions.options().baseMaterials()}.
   *
   * @return list of {@link ShedOptionInfo} entries describing each base option
   */
  public List<ShedOptionInfo> getBaseMaterialOptions() {
    return ShedFormOptions.options().baseMaterials();
  }

  /**
   * Returns the configured list of shed roof type choices for the wizard.
   *
   * <p>Populates the roof style cards/dropdown in JSF. Reads {@code
   * ShedFormOptions.options().roofTypes()}.
   *
   * @return list of {@link ShedOptionInfo} entries describing each roof style
   */
  public List<ShedOptionInfo> getRoofTypeOptions() {
    return ShedFormOptions.options().roofTypes();
  }

  /**
   * Returns the available flat-roof fall direction options.
   *
   * <p>Populates the flat-roof direction selector when a flat roof is chosen. Reads {@code
   * ShedFormOptions.options().flatRoofFallDirections()}.
   *
   * @return list of fall direction option strings
   */
  public List<String> getFlatRoofFallDirectionOptions() {
    return ShedFormOptions.options().flatRoofFallDirections();
  }

  /**
   * Returns the available door placement options for the project form.
   *
   * <p>Populates the door placement selector in JSF. Reads {@code
   * ShedFormOptions.options().doorPlacements()}.
   *
   * @return list of door placement option labels
   */
  public List<String> getDoorPlacementOptions() {
    return ShedFormOptions.options().doorPlacements();
  }

  /**
   * Returns the available window inclusion options for the project form.
   *
   * <p>Populates the include-windows radio/select control in JSF. Reads {@code
   * ShedFormOptions.options().includeWindows()}.
   *
   * @return list of window inclusion option strings
   */
  public List<String> getIncludeWindowsOptions() {
    return ShedFormOptions.options().includeWindows();
  }

  /**
   * Determines whether cladding orientation selection applies to the currently selected cladding.
   *
   * <p>Used by the UI to show or hide orientation controls and by {@link #buildParameters()} when
   * serializing {@code cladding_orientation}. Returns {@code true} when {@code cladding} is
   * null/blank or when its ASCII-lowercased value (via {@code DoorOptionSupport.toAsciiLower})
   * contains {@code "tongue"} or {@code "shiplap"}; returns {@code false} for other cladding types.
   *
   * @return {@code true} if horizontal/vertical orientation is applicable
   */
  public boolean isCladdingOrientationApplicable() {
    if (cladding == null || cladding.isBlank()) {
      return true;
    }
    String lower = DoorOptionSupport.toAsciiLower(cladding);
    return lower.contains("tongue") || lower.contains("shiplap");
  }

  /**
   * Returns the configured exterior cladding options.
   *
   * <p>Populates the cladding selector in the materials step. Reads {@code
   * ShedFormOptions.options().claddings()}.
   *
   * @return list of cladding option names
   */
  public List<String> getCladdingOptions() {
    return ShedFormOptions.options().claddings();
  }

  /**
   * Returns the configured roofing material options.
   *
   * <p>Populates the roofing material selector in the materials step. Reads {@code
   * ShedFormOptions.options().roofingMaterials()}.
   *
   * @return list of roofing material option names
   */
  public List<String> getRoofingMaterialOptions() {
    return ShedFormOptions.options().roofingMaterials();
  }

  /**
   * Returns the configured floor decking options.
   *
   * <p>Populates the floor decking selector in the structure step. Reads {@code
   * ShedFormOptions.options().floorDeckings()}.
   *
   * @return list of floor decking option names
   */
  public List<String> getFloorDeckingOptions() {
    return ShedFormOptions.options().floorDeckings();
  }

  /**
   * Returns the configured floor support strategy options.
   *
   * <p>Populates the floor support strategy selector in the structure step. Reads {@code
   * ShedFormOptions.options().floorSupportStrategies()}.
   *
   * @return list of floor support strategy option names
   */
  public List<String> getFloorSupportStrategyOptions() {
    return ShedFormOptions.options().floorSupportStrategies();
  }

  /**
   * Looks up metadata for the currently selected base material.
   *
   * <p>Used by the UI to display guidance notes or descriptions for the active {@code
   * baseMaterial}. Delegates to {@link ShedFormOptions#findOption(List, String)} against {@code
   * baseMaterials()}.
   *
   * @return matching {@link ShedOptionInfo}, or {@code null} if none matches
   */
  public ShedOptionInfo getSelectedBaseMaterialInfo() {
    return ShedFormOptions.findOption(ShedFormOptions.options().baseMaterials(), baseMaterial);
  }

  /**
   * Looks up metadata for the currently selected roof type.
   *
   * <p>Used by the UI to display descriptions or pros/cons for the active {@code roofType}.
   * Delegates to {@link ShedFormOptions#findOption(List, String)} against {@code roofTypes()}.
   *
   * @return matching {@link ShedOptionInfo}, or {@code null} if none matches
   */
  public ShedOptionInfo getSelectedRoofTypeInfo() {
    return ShedFormOptions.findOption(ShedFormOptions.options().roofTypes(), roofType);
  }

  /**
   * Reports whether the wizard is editing an existing project rather than creating a new one.
   *
   * <p>Used in JSF templates to switch headings and submit button labels between Create and Update.
   * Delegates to {@link ProjectEditSupport#hasEditId(String)} with {@code editId}.
   *
   * @return {@code true} if {@code editId} is non-null and non-blank
   */
  public boolean isEditMode() {
    return ProjectEditSupport.hasEditId(editId);
  }

  /**
   * Initializes the create/edit project page before rendering.
   *
   * <p>Invoked as a JSF view action. Delegates to {@link
   * ProjectEditSupport#initPage(PlannerServiceClient, UserSessionBean, FacesNotifier, String,
   * java.util.function.Consumer)} to enforce login and, when {@code editId} is present, load the
   * existing project into this bean via {@link #applyProject(ProjectDetailDto)}.
   *
   * @return redirect outcome on auth/validation/service failure, or {@code null} to render the form
   */
  public String init() {
    return ProjectEditSupport.initPage(
        plannerServiceClient, userSession, notifier, editId, this::applyProject);
  }

  /**
   * Collects all populated form fields and sub-forms into an immutable parameter DTO list.
   *
   * <p>Called when submitting a new or updated project to the planner service. Appends dimension
   * parameters via {@code dimensions.appendTo}, core structural options ({@code base_material},
   * {@code roof_type}, {@code cladding}, {@code roofing_material}, {@code stud_spacing}, {@code
   * floor_decking}, {@code floor_support_strategy}) via {@code
   * ShedFormOptions.addParameterIfPresent}, opening/roof details via {@code openingsAndRoof},
   * finish and insulation details via {@code materialsFinish}, and UK planning fields via {@code
   * ukPlanning.appendIfEnabled}, then returns an unmodifiable copy via {@link List#copyOf}.
   *
   * @return immutable list of {@link ProjectParameterDto} entries representing the shed config
   */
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

  /**
   * Persists the new or edited project to the planner service and navigates to the project plan.
   *
   * <p>Bound to the wizard's primary submit button. Builds the parameter payload with {@link
   * #buildParameters()} and delegates creation or update (based on {@code editId}) to {@link
   * ProjectEditSupport#saveProject}.
   *
   * @return redirect outcome to the project plan page on success, or {@code null} / redirect on
   *     validation or remote errors
   */
  public String createProject() {
    return ProjectEditSupport.saveProject(
        plannerServiceClient, userSession, notifier, editId, name, description, buildParameters());
  }

  /**
   * Populates all bean and sub-form fields from an existing {@link ProjectDetailDto}.
   *
   * <p>Passed as the populator callback in {@link #init()} when editing an existing project. Copies
   * {@code name} and {@code description} and delegates parameter hydration to {@link
   * #applyParameters(List)}.
   *
   * @param project loaded project detail record from the planner service
   */
  private void applyProject(ProjectDetailDto project) {
    name = project.name();
    description = project.description();
    applyParameters(project.parameters());
  }

  /**
   * Resets all wizard parameters to empty defaults while restoring the default base material.
   *
   * <p>Used when starting a fresh configuration or applying template resets. Calls {@link
   * #applyParameters(List)} with an empty list and sets {@code baseMaterial} to {@code
   * DEFAULT_BASE_MATERIAL}.
   */
  public void resetParametersToDefaults() {
    applyParameters(List.of());
    baseMaterial = DEFAULT_BASE_MATERIAL;
  }

  /**
   * Hydrates the main bean fields and nested sub-forms from a list of project parameters.
   *
   * <p>Used both when loading an existing project for editing and when applying an AI or preset
   * configuration. Indexes {@code parameters} via {@link ShedFormOptions#toParameterMap(List)},
   * populates {@code baseMaterial}, {@code roofType}, {@code cladding}, {@code roofingMaterial},
   * {@code studSpacing}, {@code floorDecking}, and {@code floorSupportStrategy} with empty-string
   * defaults, and delegates remaining keys to {@code dimensions}, {@code openingsAndRoof}, {@code
   * materialsFinish}, and {@code ukPlanning}.
   *
   * @param parameters project parameter entries to apply to the form state
   */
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

    /**
     * Appends non-blank shed dimension parameters ({@code width}, {@code length}, {@code height})
     * with {@code "m"} units.
     *
     * <p>Called by {@link CreateProjectBean#buildParameters()} during project serialization.
     * Delegates each field to {@link ShedFormOptions#addParameterIfPresent(List, String, String,
     * String)}.
     *
     * @param parameters mutable target list receiving dimension {@link ProjectParameterDto} entries
     */
    void appendTo(List<ProjectParameterDto> parameters) {
      ShedFormOptions.addParameterIfPresent(parameters, "width", widthMeters, "m");
      ShedFormOptions.addParameterIfPresent(parameters, "length", lengthMeters, "m");
      ShedFormOptions.addParameterIfPresent(parameters, "height", heightMeters, "m");
    }

    /**
     * Populates {@code widthMeters}, {@code lengthMeters}, and {@code heightMeters} from a keyed
     * parameter map.
     *
     * <p>Called by {@link CreateProjectBean#applyParameters(List)}. Reads {@code "width"}, {@code
     * "length"}, and {@code "height"} from {@code values}, defaulting missing keys to {@code ""}.
     *
     * @param values parameter map keyed by parameter name
     */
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

    /**
     * Appends UK permitted-development parameters to {@code parameters} when the check is enabled.
     *
     * <p>Called by {@link CreateProjectBean#buildParameters()}. Returns immediately if {@code
     * enabled} is {@code false}; otherwise appends {@code uk_planning_check}, normalized {@code
     * uk_planning_boundary} and {@code uk_planning_land_designation} via {@link #valueOrDefault},
     * optional {@code uk_planning_garden_area} (in {@code "m2"}), and boolean string flags for
     * front-of-house, raised platform, and over-20m distance.
     *
     * @param parameters mutable target list receiving UK planning {@link ProjectParameterDto}
     *     entries
     */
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

    /**
     * Restores all UK planning form fields from a parameter key-value map.
     *
     * <p>Called by {@link CreateProjectBean#applyParameters(List)}. Parses boolean flags with
     * {@link #isTrue(String)}, resolves {@code boundary} and {@code landDesignation} via {@link
     * #valueOrDefault(String, String)} using class defaults, and defaults {@code gardenArea} to
     * {@code ""}.
     *
     * @param values parameter map keyed by parameter name
     */
    void apply(Map<String, String> values) {
      enabled = isTrue(values.get(KEY_UK_PLANNING_CHECK));
      boundary = valueOrDefault(values.get(KEY_UK_PLANNING_BOUNDARY), DEFAULT_UK_PLANNING_BOUNDARY);
      landDesignation = valueOrDefault(values.get(KEY_UK_PLANNING_LAND), DEFAULT_UK_PLANNING_LAND);
      gardenArea = values.getOrDefault(KEY_UK_PLANNING_GARDEN_AREA, "");
      frontOfHouse = isTrue(values.get(KEY_UK_PLANNING_FRONT_OF_HOUSE));
      raisedPlatform = isTrue(values.get(KEY_UK_PLANNING_RAISED_PLATFORM));
      over20mFromHouse = isTrue(values.get(KEY_UK_PLANNING_OVER_20M));
    }

    /**
     * Parses a trimmed string parameter as a boolean flag, returning {@code false} for null values.
     *
     * <p>Used when reading stored boolean parameter strings from {@link ProjectParameterDto} maps.
     * Returns {@code true} only when {@code raw} is non-null and {@link
     * Boolean#parseBoolean(String)} on {@code raw.trim()} evaluates to {@code true}.
     *
     * @param raw raw string parameter value, possibly {@code null}
     * @return {@code true} if {@code raw} trims to {@code "true"} (case-insensitive)
     */
    private static boolean isTrue(String raw) {
      return raw != null && Boolean.parseBoolean(raw.trim());
    }

    /**
     * Returns a trimmed string value or a fallback when null or blank.
     *
     * <p>Used to ensure UK planning select fields always retain valid defaults during form
     * hydration and serialization.
     *
     * @param raw raw input string, possibly {@code null} or blank
     * @param fallback default value returned when {@code raw} is null or blank
     * @return trimmed {@code raw} if non-blank, otherwise {@code fallback}
     */
    private static String valueOrDefault(String raw, String fallback) {
      return raw == null || raw.isBlank() ? fallback : raw.trim();
    }
  }
}
