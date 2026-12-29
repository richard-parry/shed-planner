package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectPlanBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectPlanBean {

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  @Getter @Setter private String projectId;
  @Getter private ProjectDetailDto project;

  /**
   * Initializes the project plan view by loading the requested project for the current user. Called
   * by the JSF pre-render view action on {@code project-plan.xhtml}.
   *
   * <p>Redirects to login if unauthenticated; validates that {@code projectId} is non-blank and
   * parses as a {@link UUID} (emitting a Faces error and redirecting to {@code /projects.xhtml} on
   * failure); then calls {@code plannerServiceClient.getProject} to populate {@code project},
   * notifying and redirecting to projects on {@code RemoteServiceException}.
   *
   * @return JSF redirect outcome on authentication/validation/load failure, or {@code null} to
   *     render the page
   */
  public String init() {
    if (!userSession.isLoggedIn()) {
      return "/login.xhtml?faces-redirect=true";
    }
    if (projectId == null || projectId.isBlank()) {
      notifier.addError("No project selected");
      return "/projects.xhtml?faces-redirect=true";
    }
    UUID parsedId;
    try {
      parsedId = UUID.fromString(projectId.trim());
    } catch (IllegalArgumentException ex) {
      notifier.addError("Invalid project identifier");
      return "/projects.xhtml?faces-redirect=true";
    }
    try {
      project = plannerServiceClient.getProject(userSession.getToken(), parsedId);
      return null;
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return "/projects.xhtml?faces-redirect=true";
    }
  }

  /**
   * Computes the total estimated material cost for the loaded project. Used by JSF summaries and
   * cost breakdown displays.
   *
   * <p>Delegates to {@code PlanInstructionParser.totalEstimatedCost(project)}.
   *
   * @return total estimated cost as a {@link BigDecimal}
   */
  public BigDecimal getTotalEstimatedCost() {
    return PlanInstructionParser.totalEstimatedCost(project);
  }

  /**
   * Formats the loaded project's estimated cost in GBP for display. Used in the project plan
   * summary header.
   *
   * <p>Delegates to {@code PlanSummaryFormatter.formatEstimatedCostGbp(project)}.
   *
   * @return formatted GBP cost string
   */
  public String getFormattedEstimatedCost() {
    return PlanSummaryFormatter.formatEstimatedCostGbp(project);
  }

  /**
   * Returns a concise summary of the project's dimensions. Used in the project plan summary header
   * and metadata badges.
   *
   * <p>Delegates to {@code PlanSummaryFormatter.dimensionsSummary(project)}.
   *
   * @return formatted dimensions summary string
   */
  public String getDimensionsSummary() {
    return PlanSummaryFormatter.dimensionsSummary(project);
  }

  /**
   * Returns the configured roof type parameter value for the loaded project. Used in the project
   * plan overview header.
   *
   * <p>Looks up the {@code "roof_type"} parameter via {@code
   * PlanSummaryFormatter.findParameterValue}.
   *
   * @return roof type string, or empty string if unspecified
   */
  public String getRoofTypeSummary() {
    return PlanSummaryFormatter.findParameterValue(project, "roof_type");
  }

  /**
   * Returns the short pill label summarizing the project's UK planning assessment status. Used in
   * the project plan header status badge.
   *
   * <p>Passes the project's {@code UkPlanningAssessmentDto} (or {@code null} if no project is
   * loaded) to {@code PlanSummaryFormatter.ukPlanningPillLabel}.
   *
   * @return UK planning pill label
   */
  public String getUkPlanningStatusPillLabel() {
    return PlanSummaryFormatter.ukPlanningPillLabel(
        project == null ? null : project.ukPlanningAssessment());
  }

  /**
   * Returns the CSS class for the UK planning status pill in the project header. Used to style the
   * planning status badge according to the assessment result.
   *
   * <p>Passes the project's {@code UkPlanningAssessmentDto} (or {@code null} if no project is
   * loaded) to {@code PlanSummaryFormatter.ukPlanningPillCssClass}.
   *
   * @return CSS class string for the UK planning pill
   */
  public String getUkPlanningStatusPillCssClass() {
    return PlanSummaryFormatter.ukPlanningPillCssClass(
        project == null ? null : project.ukPlanningAssessment());
  }

  /**
   * Returns the indicator state token for the UK Planning navigation tab. Used by the JSF tab bar
   * to display a status dot or badge state on the planning tab.
   *
   * <p>Delegates to {@code PlanSummaryFormatter.planningTabIndicatorState} with the project's
   * {@code UkPlanningAssessmentDto} (or {@code null} if unloaded).
   *
   * @return planning tab indicator state string
   */
  public String getPlanningTabIndicatorState() {
    return PlanSummaryFormatter.planningTabIndicatorState(
        project == null ? null : project.ukPlanningAssessment());
  }

  /**
   * Checks whether a raw string contains valid SVG markup. Used by JSF views before rendering an
   * inline or data-URI SVG image.
   *
   * <p>Delegates to {@code SvgDataUriHelper.isSvgContent(svg)}.
   *
   * @param svg candidate SVG markup string
   * @return {@code true} if {@code svg} represents SVG content
   */
  public boolean hasSvg(String svg) {
    return SvgDataUriHelper.isSvgContent(svg);
  }

  /**
   * Converts raw SVG markup into an {@code img}-compatible data URI. Used to embed generated SVG
   * diagrams safely in JSF markup.
   *
   * <p>Delegates to {@code SvgDataUriHelper.toDataUri(svg)}.
   *
   * @param svg raw SVG markup string
   * @return SVG data URI string
   */
  public String toSvgDataUri(String svg) {
    return SvgDataUriHelper.toDataUri(svg);
  }

  /**
   * Serializes the project's 3D shed geometry model to JSON for the interactive client-side viewer.
   * Used by the 3D preview script on the project plan page.
   *
   * <p>Returns an empty string when {@code project} is {@code null}; otherwise delegates to {@code
   * ShedGeometryJsonSupport.toJson(project.geometry3d())}.
   *
   * @return JSON representation of the 3D geometry, or {@code ""} if no project is loaded
   */
  public String getGeometry3dJson() {
    return project == null ? "" : ShedGeometryJsonSupport.toJson(project.geometry3d());
  }

  /**
   * Indicates whether the loaded project includes a 3D geometry model. Used to conditionally render
   * the 3D shed preview panel.
   *
   * <p>Checks that both {@code project} and {@code project.geometry3d()} are non-null.
   *
   * @return {@code true} if 3D geometry data is present
   */
  public boolean isHasGeometry3d() {
    return project != null && project.geometry3d() != null;
  }

  /**
   * Extracts the SVG markup for the Stage 2 floor-framing diagram, if present. Used to display the
   * floor framing schematic directly in the overview or framing view.
   *
   * <p>Streams {@code project.stages()}, filters for {@code stageOrder() == 2}, flattens their
   * diagrams, keeps the first passing {@link #isSvgDiagram(StageDiagramDto)}, and returns its
   * {@code contentRef()}, or {@code ""} if none is found.
   *
   * @return floor framing SVG markup string, or {@code ""} if unavailable
   */
  public String getFloorFramingSvg() {
    if (project == null || project.stages() == null) {
      return "";
    }
    return project.stages().stream()
        .filter(s -> s.stageOrder() == 2)
        .flatMap(s -> s.diagrams().stream())
        .filter(this::isSvgDiagram)
        .map(StageDiagramDto::contentRef)
        .findFirst()
        .orElse("");
  }

  /**
   * Checks whether a {@code StageDiagramDto} contains renderable SVG content. Used to filter stage
   * diagrams before converting them into SVG data URIs.
   *
   * <p>Verifies that {@code diagram}, its {@code format()}, and its {@code contentRef()} are
   * non-null, that the trimmed format equals {@code "SVG"} or {@code "svg"}, and that {@code
   * SvgDataUriHelper.isSvgContent} validates the content.
   *
   * @param diagram stage diagram DTO to inspect
   * @return {@code true} if the diagram is a valid SVG diagram
   */
  public boolean isSvgDiagram(StageDiagramDto diagram) {
    if (diagram == null || diagram.format() == null || diagram.contentRef() == null) {
      return false;
    }
    String fmt = diagram.format().trim();
    return ("SVG".equals(fmt) || "svg".equals(fmt))
        && SvgDataUriHelper.isSvgContent(diagram.contentRef());
  }

  /**
   * Converts a {@code StageDiagramDto} into an SVG data URI if it contains valid SVG content. Used
   * when rendering stage diagram images in the build guide.
   *
   * <p>Validates {@code diagram} with {@link #isSvgDiagram(StageDiagramDto)} and returns {@code ""}
   * if invalid; otherwise encodes {@code diagram.contentRef()} via {@code
   * SvgDataUriHelper.toDataUri}.
   *
   * @param diagram stage diagram DTO containing SVG content
   * @return SVG data URI string, or {@code ""} if the diagram is not an SVG
   */
  public String toSvgDataUri(StageDiagramDto diagram) {
    if (!isSvgDiagram(diagram)) {
      return "";
    }
    return SvgDataUriHelper.toDataUri(diagram.contentRef());
  }

  /**
   * Indicates whether UK Permitted Development assessment is enabled for the loaded project. Used
   * to control visibility of the detailed UK planning assessment panel.
   *
   * <p>Checks that {@code project}, {@code project.ukPlanningAssessment()}, and {@code
   * project.ukPlanningAssessment().enabled()} are all present and {@code true}.
   *
   * @return {@code true} if UK planning assessment data is enabled
   */
  public boolean isUkPlanningAssessmentEnabled() {
    return project != null
        && project.ukPlanningAssessment() != null
        && project.ukPlanningAssessment().enabled();
  }

  /**
   * Maps the loaded project's UK planning assessment status to a banner CSS class. Used to color
   * the planning summary banner on the UK Planning tab.
   *
   * <p>Returns {@code "planning-banner-neutral"} if the project or assessment is {@code null}, and
   * switches on {@code assessment.status()} to map {@code "LIKELY_PERMITTED_DEVELOPMENT"} to {@code
   * "planning-banner-pass"}, {@code "LIKELY_PERMITTED_WITH_CHECKS"} to {@code
   * "planning-banner-advisory"}, {@code "PLANNING_PERMISSION_LIKELY_REQUIRED"} to {@code
   * "planning-banner-fail"}, and null or unrecognized statuses to {@code
   * "planning-banner-neutral"}.
   *
   * @return CSS class name for the UK planning banner
   */
  public String getUkPlanningStatusCssClass() {
    if (project == null || project.ukPlanningAssessment() == null) {
      return "planning-banner-neutral";
    }
    UkPlanningAssessmentDto assessment = project.ukPlanningAssessment();
    return switch (assessment.status()) {
      case "LIKELY_PERMITTED_DEVELOPMENT" -> "planning-banner-pass";
      case "LIKELY_PERMITTED_WITH_CHECKS" -> "planning-banner-advisory";
      case "PLANNING_PERMISSION_LIKELY_REQUIRED" -> "planning-banner-fail";
      case null, default -> "planning-banner-neutral";
    };
  }

  /**
   * Indicates whether a DIY build checklist is available for the loaded project. Used to toggle
   * checklist UI sections on the project plan page.
   *
   * <p>Checks that {@code project} is non-null and delegates to {@code
   * PlanInstructionParser.isDiyChecklistAvailable(project.diyChecklist())}.
   *
   * @return {@code true} if the project has an available DIY checklist
   */
  public boolean isDiyChecklistAvailable() {
    return project != null && PlanInstructionParser.isDiyChecklistAvailable(project.diyChecklist());
  }

  /**
   * Parses raw stage build instructions into structured lines for rendering headings, steps, and
   * notes in JSF. Used in the step-by-step build instructions view.
   *
   * <p>Delegates to {@code PlanInstructionParser.parse(instructions)}.
   *
   * @param instructions raw instruction text for a build stage
   * @return list of parsed {@link InstructionLine} items
   */
  public List<InstructionLine> parseInstructions(String instructions) {
    return PlanInstructionParser.parse(instructions);
  }

  public record InstructionLine(String type, String text) {}
}
