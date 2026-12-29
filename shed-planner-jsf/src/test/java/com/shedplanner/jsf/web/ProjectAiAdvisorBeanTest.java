package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectAiAdvisorBeanTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

  private ProjectAiAdvisorClient advisorClient;
  private GeminiServiceClient geminiClient;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private ProjectPlanBean planBean;
  private ProjectAiAdvisorBean bean;

  @BeforeEach
  void setUp() {
    advisorClient = mock(ProjectAiAdvisorClient.class);
    geminiClient = mock(GeminiServiceClient.class);
    session = mock(UserSessionBean.class);
    notifier = mock(FacesNotifier.class);
    planBean = mock(ProjectPlanBean.class);
    when(planBean.getProjectId()).thenReturn(PROJECT_ID.toString());
    bean = new ProjectAiAdvisorBean(advisorClient, geminiClient, session, notifier, planBean);
  }

  @Test
  void managesAdvisorLifecycleAndFormattingHelpers() {
    when(session.isLoggedIn()).thenReturn(false);
    assertThat(bean.isAdvisorAvailable()).isFalse();
    assertThat(bean.runDesignAudit()).isEqualTo("/login.xhtml?faces-redirect=true");

    when(session.isLoggedIn()).thenReturn(true);
    when(session.getToken()).thenReturn("tok");
    when(geminiClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO"));
    assertThat(bean.isAdvisorAvailable()).isTrue();
    assertThat(bean.isUsingLocalAi()).isTrue();
    assertThat(bean.getActiveModelLabel()).isEqualTo("gemma-3-4b-it");
    assertThat(bean.getGoalOptions()).isNotEmpty();
    assertThat(bean.getSkillOptions()).isNotEmpty();
    assertThat(bean.getToolOptions()).isNotEmpty();

    assertThat(bean.formatSignedGbp(new BigDecimal("10.5"))).isEqualTo("+£10.50");
    assertThat(bean.formatSignedGbp(new BigDecimal("-4.2"))).isEqualTo("-£4.20");
    assertThat(bean.formatSignedGbp(BigDecimal.ZERO)).isEqualTo("£0.00");
    assertThat(bean.deltaCssClass(new BigDecimal("1"))).isEqualTo("price-diff-up");
    assertThat(bean.deltaCssClass(new BigDecimal("-1"))).isEqualTo("price-diff-down");
    assertThat(bean.deltaCssClass(BigDecimal.ZERO)).isEqualTo("price-diff-even");

    when(advisorClient.runDesignAudit("tok", PROJECT_ID))
        .thenReturn(
            new DesignAuditReportDto(
                PROJECT_ID, "LocalAI", "qwen", NOW, "SOLID", "Good", BigDecimal.ZERO, List.of()));
    assertThat(bean.runDesignAudit()).contains(PROJECT_ID.toString());
    assertThat(bean.isHasDesignAudit()).isTrue();
    bean.deleteDesignAudit();
    verify(advisorClient).deleteDesignAudit("tok", PROJECT_ID);

    when(advisorClient.runMaterialSubstitutions(eq("tok"), eq(PROJECT_ID), any()))
        .thenReturn(
            new MaterialSubstitutionReportDto(
                PROJECT_ID,
                "BALANCED",
                "LocalAI",
                "qwen",
                NOW,
                "Ok",
                BigDecimal.TEN,
                BigDecimal.ZERO,
                List.of()));
    assertThat(bean.runSubstitutions()).contains(PROJECT_ID.toString());
    assertThat(bean.isHasSubstitutions()).isTrue();

    when(advisorClient.generateWeekendSchedule(eq("tok"), eq(PROJECT_ID), any()))
        .thenReturn(
            new WeekendScheduleReportDto(
                PROJECT_ID,
                "INTERMEDIATE",
                1,
                6,
                "STANDARD_DIY_POWER_TOOLS",
                "LocalAI",
                "qwen",
                NOW,
                2,
                12,
                "Ok",
                List.of(),
                List.of()));
    assertThat(bean.generateSchedule()).contains(PROJECT_ID.toString());
    assertThat(bean.isHasWeekendSchedule()).isTrue();

    when(advisorClient.generatePlanningExplainer(eq("tok"), eq(PROJECT_ID), any()))
        .thenReturn(
            new PlanningExplainerReportDto(
                PROJECT_ID, "LocalAI", "qwen", NOW, "P", "S", List.of(), "Hi", "Note"));
    assertThat(bean.generatePlanningExplainer()).contains(PROJECT_ID.toString());
    assertThat(bean.isHasPlanningExplainer()).isTrue();

    when(advisorClient.getDesignAudit("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(advisorClient.runDesignAudit("tok", PROJECT_ID))
        .thenThrow(new RemoteServiceException(502, "Upstream failed", null));
    bean.runDesignAudit();
    verify(notifier).addError("Upstream failed");

    when(geminiClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                true, "AIza...1234", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO"));
    ProjectAiAdvisorBean overrideBean =
        new ProjectAiAdvisorBean(advisorClient, geminiClient, session, notifier, planBean);
    assertThat(overrideBean.isCanOverrideProvider()).isTrue();
    assertThat(overrideBean.getProviderOverrideOptions()).hasSize(3);
    overrideBean.setDesignAuditProviderOverride("LOCALAI");
    when(advisorClient.runDesignAudit("tok", PROJECT_ID, "LOCALAI"))
        .thenReturn(
            new DesignAuditReportDto(
                PROJECT_ID, "LocalAI", "qwen", NOW, "SOLID", "Good", BigDecimal.ZERO, List.of()));
    overrideBean.runDesignAudit();
    verify(advisorClient).runDesignAudit("tok", PROJECT_ID, "LOCALAI");
  }
}
