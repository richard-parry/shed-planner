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

  public BigDecimal getTotalEstimatedCost() {
    return PlanInstructionParser.totalEstimatedCost(project);
  }

  public String getFormattedEstimatedCost() {
    return PlanSummaryFormatter.formatEstimatedCostGbp(project);
  }

  public String getDimensionsSummary() {
    return PlanSummaryFormatter.dimensionsSummary(project);
  }

  public String getRoofTypeSummary() {
    return PlanSummaryFormatter.findParameterValue(project, "roof_type");
  }

  public String getUkPlanningStatusPillLabel() {
    return PlanSummaryFormatter.ukPlanningPillLabel(
        project == null ? null : project.ukPlanningAssessment());
  }

  public String getUkPlanningStatusPillCssClass() {
    return PlanSummaryFormatter.ukPlanningPillCssClass(
        project == null ? null : project.ukPlanningAssessment());
  }

  public String getPlanningTabIndicatorState() {
    return PlanSummaryFormatter.planningTabIndicatorState(
        project == null ? null : project.ukPlanningAssessment());
  }

  public boolean hasSvg(String svg) {
    return SvgDataUriHelper.isSvgContent(svg);
  }

  public String toSvgDataUri(String svg) {
    return SvgDataUriHelper.toDataUri(svg);
  }

  public String getGeometry3dJson() {
    return project == null ? "" : ShedGeometryJsonSupport.toJson(project.geometry3d());
  }

  public boolean isHasGeometry3d() {
    return project != null && project.geometry3d() != null;
  }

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

  public boolean isSvgDiagram(StageDiagramDto diagram) {
    if (diagram == null || diagram.format() == null || diagram.contentRef() == null) {
      return false;
    }
    String fmt = diagram.format().trim();
    return ("SVG".equals(fmt) || "svg".equals(fmt))
        && SvgDataUriHelper.isSvgContent(diagram.contentRef());
  }

  public String toSvgDataUri(StageDiagramDto diagram) {
    if (!isSvgDiagram(diagram)) {
      return "";
    }
    return SvgDataUriHelper.toDataUri(diagram.contentRef());
  }

  public boolean isUkPlanningAssessmentEnabled() {
    return project != null
        && project.ukPlanningAssessment() != null
        && project.ukPlanningAssessment().enabled();
  }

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

  public boolean isDiyChecklistAvailable() {
    return project != null && PlanInstructionParser.isDiyChecklistAvailable(project.diyChecklist());
  }

  public List<InstructionLine> parseInstructions(String instructions) {
    return PlanInstructionParser.parse(instructions);
  }

  public record InstructionLine(String type, String text) {}
}
