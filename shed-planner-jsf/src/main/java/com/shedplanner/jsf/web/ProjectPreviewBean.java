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

  /**
   * Loads the initial live preview and establishes the baseline cost when opening the design
   * wizard.
   *
   * <p>Resets {@code costDelta} to zero and clears the baseline flag, then calls {@code
   * fetchPreview}. If a preview with a non-null total cost is returned, stores it, records {@code
   * lastEstimatedCost} rounded to 2 decimal places ({@code HALF_UP}), and marks the baseline as
   * initialized; if cost is null, still retains the fetched preview.
   *
   * @param parameters initial shed configuration parameters sent to the preview endpoint
   */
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

  /**
   * Refreshes the live preview after a design change and computes the cost delta from the prior
   * estimate.
   *
   * <p>Fetches an updated preview via {@code fetchPreview} and keeps the existing preview intact if
   * the request returns {@code null}. When a non-null {@code estimatedTotalCost} is present, scales
   * it to 2 decimal places, computes {@code costDelta} against {@code lastEstimatedCost} (or zero
   * if no baseline existed), updates {@code lastEstimatedCost}, and marks the baseline ready;
   * otherwise resets {@code costDelta} to zero before replacing {@code preview}.
   *
   * @param parameters updated shed configuration parameters to preview
   */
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

  /**
   * Switches the active preview tab in the wizard UI.
   *
   * <p>Accepts {@code "3d"}, {@code "side"}, or {@code "floor"}, falling back to the default {@code
   * "front"} tab for any other or null value.
   *
   * @param tab identifier of the preview tab selected by the user
   */
  public void selectPreviewTab(String tab) {
    if (TAB_3D.equals(tab) || TAB_SIDE.equals(tab) || TAB_FLOOR.equals(tab)) {
      activePreviewTab = tab;
    } else {
      activePreviewTab = TAB_FRONT;
    }
  }

  /**
   * Returns the serialized 3D geometry JSON payload for the interactive 3D preview widget.
   *
   * <p>Returns an empty string when no preview is loaded, or delegates to {@code
   * ShedGeometryJsonSupport.toJson} for the current preview's {@code geometry3d}.
   *
   * @return JSON representation of the 3D shed geometry, or {@code ""} if unavailable
   */
  public String getGeometry3dJson() {
    return preview == null ? "" : ShedGeometryJsonSupport.toJson(preview.geometry3d());
  }

  /**
   * Returns the front elevation SVG encoded as a data URI for {@code <img>} rendering.
   *
   * <p>Returns {@code ""} when {@code preview} is {@code null}, otherwise converts {@code
   * preview.frontViewSvg()} via {@code SvgDataUriHelper.toDataUri}.
   *
   * @return front elevation SVG data URI, or {@code ""} if unavailable
   */
  public String getFrontViewSvgDataUri() {
    return preview == null ? "" : SvgDataUriHelper.toDataUri(preview.frontViewSvg());
  }

  /**
   * Returns the side elevation SVG encoded as a data URI for {@code <img>} rendering.
   *
   * <p>Returns {@code ""} when {@code preview} is {@code null}, otherwise converts {@code
   * preview.sideViewSvg()} via {@code SvgDataUriHelper.toDataUri}.
   *
   * @return side elevation SVG data URI, or {@code ""} if unavailable
   */
  public String getSideViewSvgDataUri() {
    return preview == null ? "" : SvgDataUriHelper.toDataUri(preview.sideViewSvg());
  }

  /**
   * Returns the floor framing SVG encoded as a data URI for {@code <img>} rendering.
   *
   * <p>Returns {@code ""} when {@code preview} is {@code null}, otherwise converts {@code
   * preview.floorFramingSvg()} via {@code SvgDataUriHelper.toDataUri}.
   *
   * @return floor framing SVG data URI, or {@code ""} if unavailable
   */
  public String getFloorFramingSvgDataUri() {
    return preview == null ? "" : SvgDataUriHelper.toDataUri(preview.floorFramingSvg());
  }

  /**
   * Indicates whether the current preview includes valid front elevation SVG markup.
   *
   * <p>Checks that {@code preview} is non-null and {@code SvgDataUriHelper.isSvgContent} accepts
   * {@code preview.frontViewSvg()}.
   *
   * @return {@code true} if a valid front elevation SVG is available
   */
  public boolean isHasFrontSvg() {
    return preview != null && SvgDataUriHelper.isSvgContent(preview.frontViewSvg());
  }

  /**
   * Indicates whether the current preview includes valid side elevation SVG markup.
   *
   * <p>Checks that {@code preview} is non-null and {@code SvgDataUriHelper.isSvgContent} accepts
   * {@code preview.sideViewSvg()}.
   *
   * @return {@code true} if a valid side elevation SVG is available
   */
  public boolean isHasSideSvg() {
    return preview != null && SvgDataUriHelper.isSvgContent(preview.sideViewSvg());
  }

  /**
   * Indicates whether the current preview includes valid floor framing SVG markup.
   *
   * <p>Checks that {@code preview} is non-null and {@code SvgDataUriHelper.isSvgContent} accepts
   * {@code preview.floorFramingSvg()}.
   *
   * @return {@code true} if a valid floor framing SVG is available
   */
  public boolean isHasFloorSvg() {
    return preview != null && SvgDataUriHelper.isSvgContent(preview.floorFramingSvg());
  }

  /**
   * Returns all door and window placement validation issues reported by the current preview.
   *
   * <p>Returns an immutable empty list when {@code preview} is {@code null}, or {@code
   * preview.openingValidationIssues()} otherwise.
   *
   * @return list of opening validation issues, never {@code null}
   */
  public List<OpeningValidationIssueDto> getOpeningValidationIssues() {
    return preview == null ? List.of() : preview.openingValidationIssues();
  }

  /**
   * Indicates whether the current preview has any opening placement validation issues to display.
   *
   * <p>Evaluates {@code !getOpeningValidationIssues().isEmpty()}.
   *
   * @return {@code true} if at least one opening validation issue exists
   */
  public boolean isHasOpeningValidationIssues() {
    return !getOpeningValidationIssues().isEmpty();
  }

  /**
   * Filters opening validation issues for a specific door or window identifier.
   *
   * <p>Returns an empty list if {@code openingId} or {@code preview} is {@code null}; otherwise
   * streams {@code preview.openingValidationIssues()} and matches {@code issue.openingId()} using
   * {@code DoorOptionSupport.equalsAsciiIgnoreCase}.
   *
   * @param openingId identifier of the opening to filter issues for
   * @return matching validation issues for the specified opening
   */
  public List<OpeningValidationIssueDto> getIssuesForOpening(String openingId) {
    if (openingId == null || preview == null) {
      return List.of();
    }
    return preview.openingValidationIssues().stream()
        .filter(issue -> DoorOptionSupport.equalsAsciiIgnoreCase(openingId, issue.openingId()))
        .toList();
  }

  /**
   * Indicates whether the currently selected preview tab has valid SVG content to render.
   *
   * <p>Resolves the active SVG string via {@code resolveActiveSvg()} and validates it using {@code
   * SvgDataUriHelper.isSvgContent}.
   *
   * @return {@code true} if the active tab's SVG markup is valid
   */
  public boolean isHasPreviewSvg() {
    return SvgDataUriHelper.isSvgContent(resolveActiveSvg());
  }

  /**
   * Returns the data URI for the SVG corresponding to the currently active preview tab.
   *
   * <p>Delegates to {@code resolveActiveSvg()} and encodes the result with {@code
   * SvgDataUriHelper.toDataUri}.
   *
   * @return data URI of the active tab's SVG, or {@code ""} if absent
   */
  public String getActivePreviewSvgDataUri() {
    return SvgDataUriHelper.toDataUri(resolveActiveSvg());
  }

  /**
   * Returns accessible alt text describing the currently selected preview tab.
   *
   * <p>Switches on {@code activePreviewTab} to return descriptive text for the 3D, side, floor, or
   * default front elevation view.
   *
   * @return human-readable alt text for the active preview image
   */
  public String getActivePreviewAltText() {
    return switch (activePreviewTab) {
      case TAB_3D -> "Interactive 3D shed preview";
      case TAB_SIDE -> "Live side elevation preview";
      case TAB_FLOOR -> "Live floor framing plan preview";
      default -> "Live front elevation preview";
    };
  }

  /**
   * Returns the formatted GBP total estimated cost for the current preview.
   *
   * <p>Passes {@code preview.estimatedTotalCost()} (or {@code null} when no preview exists) to
   * {@code PreviewSummaryFormatter.formatGbp}.
   *
   * @return formatted GBP cost string
   */
  public String getFormattedTotalCost() {
    return PreviewSummaryFormatter.formatGbp(preview == null ? null : preview.estimatedTotalCost());
  }

  /**
   * Indicates whether there is a non-zero cost delta to display in the preview summary badge.
   *
   * <p>Checks whether {@code PreviewSummaryFormatter.formatCostDelta(costDelta)} produces a
   * non-empty string.
   *
   * @return {@code true} when {@code costDelta} formats to a displayable change
   */
  public boolean isHasCostDelta() {
    return !PreviewSummaryFormatter.formatCostDelta(costDelta).isEmpty();
  }

  /**
   * Formats the change in estimated cost since the previous preview refresh.
   *
   * <p>Delegates directly to {@code PreviewSummaryFormatter.formatCostDelta(costDelta)}.
   *
   * @return formatted signed GBP delta string, or {@code ""} when unchanged
   */
  public String getFormattedCostDelta() {
    return PreviewSummaryFormatter.formatCostDelta(costDelta);
  }

  /**
   * Returns the CSS class name for styling the cost delta indicator badge.
   *
   * <p>Delegates to {@code PreviewSummaryFormatter.costDeltaCssClass(costDelta)}.
   *
   * @return CSS class representing an increase, decrease, or neutral delta
   */
  public String getCostDeltaCssClass() {
    return PreviewSummaryFormatter.costDeltaCssClass(costDelta);
  }

  /**
   * Returns the itemized cost breakdown categories from the current preview.
   *
   * <p>Returns an empty list when {@code preview} is {@code null}, or {@code
   * preview.costBreakdown()} otherwise.
   *
   * @return list of cost breakdown categories, never {@code null}
   */
  public List<PreviewCostCategoryDto> getCostBreakdown() {
    return preview == null ? List.of() : preview.costBreakdown();
  }

  /**
   * Formats an individual cost breakdown category amount in GBP for display in JSF templates.
   *
   * <p>Delegates to {@code PreviewSummaryFormatter.formatGbp(amount)}.
   *
   * @param amount category cost amount; may be {@code null}
   * @return formatted GBP currency string
   */
  public String formatCategoryCost(BigDecimal amount) {
    return PreviewSummaryFormatter.formatGbp(amount);
  }

  /**
   * Returns the short badge label summarizing the UK Permitted Development planning status.
   *
   * <p>Passes {@code preview.planningStatus()} (or {@code null}) to {@code
   * PreviewSummaryFormatter.planningPillLabel}.
   *
   * @return planning status pill label
   */
  public String getPlanningPillLabel() {
    return PreviewSummaryFormatter.planningPillLabel(
        preview == null ? null : preview.planningStatus());
  }

  /**
   * Returns the CSS class name for the UK Permitted Development planning status badge.
   *
   * <p>Passes {@code preview.planningStatus()} (or {@code null}) to {@code
   * PreviewSummaryFormatter.planningPillCssClass}.
   *
   * @return CSS class name corresponding to the planning status
   */
  public String getPlanningPillCssClass() {
    return PreviewSummaryFormatter.planningPillCssClass(
        preview == null ? null : preview.planningStatus());
  }

  /**
   * Returns the explanatory headline for the UK Permitted Development check in the preview panel.
   *
   * <p>Prompts the user to enable the check in Step 4 if {@code preview} or its {@code
   * planningStatus()} is {@code null}; otherwise returns {@code
   * preview.planningStatus().headline()}.
   *
   * @return planning assessment headline or instructional fallback text
   */
  public String getPlanningHeadline() {
    if (preview == null || preview.planningStatus() == null) {
      return "Enable UK Permitted Development check in Step 4.";
    }
    return preview.planningStatus().headline();
  }

  /**
   * Returns the calculated roof pitch summary string from the current preview.
   *
   * <p>Returns {@code ""} when {@code preview} or its {@code roofPitchSummary()} is {@code null}.
   *
   * @return roof pitch summary text, or {@code ""} if unavailable
   */
  public String getRoofPitchSummary() {
    return preview == null || preview.roofPitchSummary() == null ? "" : preview.roofPitchSummary();
  }

  /**
   * Calls the planner service to compute a stateless preview for the supplied parameters.
   *
   * <p>Returns {@code null} immediately if the user is not logged in. Otherwise sends a {@code
   * ProjectPreviewRequest} via {@code PlannerServiceClient.previewProject}, sets {@code
   * previewUnavailable} based on whether a null result or {@code RemoteServiceException} occurred,
   * and returns the resulting DTO or {@code null} on failure.
   *
   * @param parameters shed parameters to evaluate in the preview request
   * @return preview DTO from the planner service, or {@code null} if unauthenticated or failed
   */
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

  /**
   * Resolves the raw SVG markup string for the currently selected preview tab.
   *
   * <p>Returns {@code ""} when {@code preview} is {@code null}; otherwise selects {@code
   * sideViewSvg}, {@code floorFramingSvg}, or defaults to {@code frontViewSvg} based on {@code
   * activePreviewTab}.
   *
   * @return raw SVG string for the active tab, or {@code ""} if no preview is loaded
   */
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
