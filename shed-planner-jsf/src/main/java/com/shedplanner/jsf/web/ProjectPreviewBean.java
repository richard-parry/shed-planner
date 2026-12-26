package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.OpeningValidationIssueDto;
import com.shedplanner.jsf.dto.PreviewCostCategoryDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

/** Holds the stateless live SVG preview, cost estimate, cost delta, and planning badge state. */
@Component("projectPreviewBean")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
@RequiredArgsConstructor
public class ProjectPreviewBean {

  static final String TAB_3D = "3d";
  static final String TAB_FRONT = "front";
  static final String TAB_SIDE = "side";
  static final String TAB_FLOOR = "floor";

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;

  @Getter private String activePreviewTab = TAB_FRONT;
  @Getter private ProjectPreviewDto preview;
  @Getter private BigDecimal lastEstimatedCost = BigDecimal.ZERO;
  @Getter private BigDecimal costDelta = BigDecimal.ZERO;
  private boolean hasBaselineCost;
  @Getter private boolean previewUnavailable;

  public void loadInitialPreview(List<ProjectParameterDto> parameters) {
    costDelta = BigDecimal.ZERO;
    hasBaselineCost = false;
    ProjectPreviewDto next = fetchPreview(parameters);
    if (next != null && next.estimatedTotalCost() != null) {
      preview = next;
      lastEstimatedCost = next.estimatedTotalCost().setScale(2, RoundingMode.HALF_UP);
      hasBaselineCost = true;
    } else if (next != null) {
      preview = next;
    }
  }

  public void refreshPreview(List<ProjectParameterDto> parameters) {
    ProjectPreviewDto next = fetchPreview(parameters);
    if (next == null) {
      return;
    }
    if (next.estimatedTotalCost() != null) {
      BigDecimal newCost = next.estimatedTotalCost().setScale(2, RoundingMode.HALF_UP);
      costDelta =
          hasBaselineCost
              ? newCost.subtract(lastEstimatedCost).setScale(2, RoundingMode.HALF_UP)
              : BigDecimal.ZERO;
      lastEstimatedCost = newCost;
      hasBaselineCost = true;
    } else {
      costDelta = BigDecimal.ZERO;
    }
    preview = next;
  }

  public void selectPreviewTab(String tab) {
    if (TAB_3D.equals(tab) || TAB_SIDE.equals(tab) || TAB_FLOOR.equals(tab)) {
      activePreviewTab = tab;
    } else {
      activePreviewTab = TAB_FRONT;
    }
  }

  public String getGeometry3dJson() {
    return preview == null ? "" : ShedGeometryJsonSupport.toJson(preview.geometry3d());
  }

  public String getFrontViewSvgDataUri() {
    return preview == null ? "" : SvgDataUriHelper.toDataUri(preview.frontViewSvg());
  }

  public String getSideViewSvgDataUri() {
    return preview == null ? "" : SvgDataUriHelper.toDataUri(preview.sideViewSvg());
  }

  public String getFloorFramingSvgDataUri() {
    return preview == null ? "" : SvgDataUriHelper.toDataUri(preview.floorFramingSvg());
  }

  public boolean isHasFrontSvg() {
    return preview != null && SvgDataUriHelper.isSvgContent(preview.frontViewSvg());
  }

  public boolean isHasSideSvg() {
    return preview != null && SvgDataUriHelper.isSvgContent(preview.sideViewSvg());
  }

  public boolean isHasFloorSvg() {
    return preview != null && SvgDataUriHelper.isSvgContent(preview.floorFramingSvg());
  }

  public List<OpeningValidationIssueDto> getOpeningValidationIssues() {
    return preview == null ? List.of() : preview.openingValidationIssues();
  }

  public boolean isHasOpeningValidationIssues() {
    return !getOpeningValidationIssues().isEmpty();
  }

  public List<OpeningValidationIssueDto> getIssuesForOpening(String openingId) {
    if (openingId == null || preview == null) {
      return List.of();
    }
    return preview.openingValidationIssues().stream()
        .filter(issue -> DoorOptionSupport.equalsAsciiIgnoreCase(openingId, issue.openingId()))
        .toList();
  }

  public boolean isHasPreviewSvg() {
    return SvgDataUriHelper.isSvgContent(resolveActiveSvg());
  }

  public String getActivePreviewSvgDataUri() {
    return SvgDataUriHelper.toDataUri(resolveActiveSvg());
  }

  public String getActivePreviewAltText() {
    return switch (activePreviewTab) {
      case TAB_3D -> "Interactive 3D shed preview";
      case TAB_SIDE -> "Live side elevation preview";
      case TAB_FLOOR -> "Live floor framing plan preview";
      default -> "Live front elevation preview";
    };
  }

  public String getFormattedTotalCost() {
    return PreviewSummaryFormatter.formatGbp(preview == null ? null : preview.estimatedTotalCost());
  }

  public boolean isHasCostDelta() {
    return !PreviewSummaryFormatter.formatCostDelta(costDelta).isEmpty();
  }

  public String getFormattedCostDelta() {
    return PreviewSummaryFormatter.formatCostDelta(costDelta);
  }

  public String getCostDeltaCssClass() {
    return PreviewSummaryFormatter.costDeltaCssClass(costDelta);
  }

  public List<PreviewCostCategoryDto> getCostBreakdown() {
    return preview == null ? List.of() : preview.costBreakdown();
  }

  public String formatCategoryCost(BigDecimal amount) {
    return PreviewSummaryFormatter.formatGbp(amount);
  }

  public String getPlanningPillLabel() {
    return PreviewSummaryFormatter.planningPillLabel(
        preview == null ? null : preview.planningStatus());
  }

  public String getPlanningPillCssClass() {
    return PreviewSummaryFormatter.planningPillCssClass(
        preview == null ? null : preview.planningStatus());
  }

  public String getPlanningHeadline() {
    if (preview == null || preview.planningStatus() == null) {
      return "Enable UK Permitted Development check in Step 4.";
    }
    return preview.planningStatus().headline();
  }

  public String getRoofPitchSummary() {
    return preview == null || preview.roofPitchSummary() == null ? "" : preview.roofPitchSummary();
  }

  private ProjectPreviewDto fetchPreview(List<ProjectParameterDto> parameters) {
    if (!userSession.isLoggedIn()) {
      return null;
    }
    try {
      ProjectPreviewDto result =
          plannerServiceClient.previewProject(
              userSession.getToken(), new ProjectPreviewRequest(parameters));
      previewUnavailable = result == null;
      return result;
    } catch (RemoteServiceException ex) {
      previewUnavailable = true;
      return null;
    }
  }

  private String resolveActiveSvg() {
    if (preview == null) {
      return "";
    }
    return switch (activePreviewTab) {
      case TAB_SIDE -> preview.sideViewSvg();
      case TAB_FLOOR -> preview.floorFramingSvg();
      default -> preview.frontViewSvg();
    };
  }
}
