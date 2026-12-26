package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.PreviewCostCategoryDto;
import com.shedplanner.jsf.dto.PreviewPlanningStatusDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectPreviewBeanTest {

  private PlannerServiceClient client;
  private UserSessionBean session;
  private ProjectPreviewBean bean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    bean = new ProjectPreviewBean(client, session);
  }

  private static ProjectPreviewDto previewWith(String cost, String level) {
    return new ProjectPreviewDto(
        "<svg id='front'/>",
        "<svg id='side'/>",
        "<svg id='floor'/>",
        2.4,
        3.0,
        7.2,
        2.2,
        2.69,
        22.0,
        "Apex Roof · 22.0° dual pitch",
        new BigDecimal(cost),
        List.of(new PreviewCostCategoryDto("Foundation & Base", new BigDecimal("200.00"))),
        new PreviewPlanningStatusDto(true, level, "STATUS", "Headline text"));
  }

  @Test
  void skipsRemoteCallWhenLoggedOutAndHandlesErrorsGracefully() {
    bean.loadInitialPreview(List.of());
    verifyNoInteractions(client);
    assertThat(bean.getFormattedTotalCost()).isEqualTo("—");
    assertThat(bean.isHasPreviewSvg()).isFalse();
    assertThat(bean.getPlanningHeadline()).contains("Step 4");

    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.previewProject(eq("tok"), any(ProjectPreviewRequest.class)))
        .thenThrow(new RemoteServiceException(503, "down", null));
    bean.refreshPreview(List.of());
    assertThat(bean.isPreviewUnavailable()).isTrue();
    assertThat(bean.getPreview()).isNull();
  }

  @Test
  void tracksCostDeltaAndSwitchesPreviewTabs() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.previewProject(eq("tok"), any(ProjectPreviewRequest.class)))
        .thenReturn(previewWith("1000.00", "PASS"))
        .thenReturn(previewWith("1125.50", "ADVISORY"))
        .thenReturn(previewWith("1125.50", "ADVISORY"))
        .thenReturn(previewWith("980.00", "FAIL"));

    bean.loadInitialPreview(List.of());
    assertThat(bean.isPreviewUnavailable()).isFalse();
    assertThat(bean.getFormattedTotalCost()).isEqualTo("£1,000.00");
    assertThat(bean.isHasCostDelta()).isFalse();
    assertThat(bean.getPlanningPillLabel()).isEqualTo("UK PD: Likely Permitted");
    assertThat(bean.getPlanningHeadline()).isEqualTo("Headline text");
    assertThat(bean.getRoofPitchSummary()).contains("Apex Roof");
    assertThat(bean.formatCategoryCost(new BigDecimal("200.00"))).isEqualTo("£200.00");
    assertThat(bean.getCostBreakdown()).hasSize(1);

    bean.refreshPreview(List.of());
    assertThat(bean.isHasCostDelta()).isTrue();
    assertThat(bean.getFormattedCostDelta()).isEqualTo("+£125.50 from last change");
    assertThat(bean.getCostDeltaCssClass()).isEqualTo("cost-delta-badge cost-delta-up");
    assertThat(bean.getPlanningPillLabel()).isEqualTo("UK PD: Advisory Checks");

    bean.refreshPreview(List.of());
    assertThat(bean.isHasCostDelta()).isFalse();

    bean.refreshPreview(List.of());
    assertThat(bean.isHasCostDelta()).isTrue();
    assertThat(bean.getFormattedCostDelta()).isEqualTo("-£145.50 from last change");
    assertThat(bean.getCostDeltaCssClass()).isEqualTo("cost-delta-badge cost-delta-down");
    assertThat(bean.getPlanningPillLabel()).isEqualTo("UK PD: Permission Needed");

    assertThat(bean.isHasPreviewSvg()).isTrue();
    assertThat(bean.getActivePreviewSvgDataUri()).startsWith("data:image/svg+xml;base64,");
    assertThat(bean.getActivePreviewAltText()).contains("front");

    bean.selectPreviewTab("side");
    assertThat(bean.getActivePreviewTab()).isEqualTo("side");
    assertThat(bean.getActivePreviewAltText()).contains("side");

    bean.selectPreviewTab("floor");
    assertThat(bean.getActivePreviewTab()).isEqualTo("floor");
    assertThat(bean.getActivePreviewAltText()).contains("floor");

    bean.selectPreviewTab("3d");
    assertThat(bean.getActivePreviewTab()).isEqualTo("3d");
    assertThat(bean.getActivePreviewAltText()).contains("3D");
    assertThat(bean.getGeometry3dJson()).isEmpty();
    assertThat(bean.getFrontViewSvgDataUri()).startsWith("data:image/svg+xml;base64,");
    assertThat(bean.getSideViewSvgDataUri()).startsWith("data:image/svg+xml;base64,");
    assertThat(bean.getFloorFramingSvgDataUri()).startsWith("data:image/svg+xml;base64,");
    assertThat(bean.isHasFrontSvg()).isTrue();
    assertThat(bean.isHasSideSvg()).isTrue();
    assertThat(bean.isHasFloorSvg()).isTrue();
    assertThat(bean.isHasOpeningValidationIssues()).isFalse();
    assertThat(bean.getIssuesForOpening("D1")).isEmpty();

    bean.selectPreviewTab("invalid");
    assertThat(bean.getActivePreviewTab()).isEqualTo("front");
  }
}
