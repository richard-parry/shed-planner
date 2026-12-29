package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectPriceCheckBeanTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Mock private GeminiServiceClient geminiServiceClient;
  @Mock private UserSessionBean userSession;
  @Mock private FacesNotifier notifier;
  @Mock private ProjectPlanBean projectPlanBean;

  private ProjectPriceCheckBean bean;

  @BeforeEach
  void setUp() {
    bean = new ProjectPriceCheckBean(geminiServiceClient, userSession, notifier, projectPlanBean);
  }

  @Test
  void checksKeyStatusAndLoadsPriceCheck() {
    when(userSession.isLoggedIn()).thenReturn(false);
    assertThat(bean.isGeminiKeyConfigured()).isFalse();
    assertThat(bean.getPriceCheck()).isNull();
    assertThat(bean.isHasPriceCheck()).isFalse();

    ProjectPriceCheckBean loggedInBean =
        new ProjectPriceCheckBean(geminiServiceClient, userSession, notifier, projectPlanBean);
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(true, "AIza...1234", null, false, "", "", "AUTO"));
    assertThat(loggedInBean.isGeminiKeyConfigured()).isTrue();

    when(projectPlanBean.getProjectId()).thenReturn(PROJECT_ID.toString());
    ProjectPriceCheckDto dto =
        new ProjectPriceCheckDto(
            PROJECT_ID,
            "UK",
            "gemini-helium",
            "Summary",
            new BigDecimal("100.00"),
            new BigDecimal("110.00"),
            new BigDecimal("10.00"),
            Instant.parse("2026-01-15T10:00:00Z"),
            List.of(),
            List.of(),
            List.of());
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID)).thenReturn(Optional.of(dto));
    assertThat(loggedInBean.getPriceCheck()).isEqualTo(dto);
    assertThat(loggedInBean.isHasPriceCheck()).isTrue();
  }

  @Test
  void handlesRemoteErrorsWhenLoadingKeyStatusOrPriceCheck() {
    ProjectPriceCheckBean fresh =
        new ProjectPriceCheckBean(geminiServiceClient, userSession, notifier, projectPlanBean);
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenThrow(new RemoteServiceException(503, "down", null));
    assertThat(fresh.isGeminiKeyConfigured()).isFalse();

    fresh.setProjectId(PROJECT_ID.toString());
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID))
        .thenThrow(new RemoteServiceException(500, "boom", null));
    assertThat(fresh.getPriceCheck()).isNull();
    assertThat(fresh.isHasPriceCheck()).isFalse();
  }

  @Test
  void runsAndDeletesPriceCheckWithValidationAndErrorHandling() {
    when(userSession.isLoggedIn()).thenReturn(false);
    assertThat(bean.runPriceCheck()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(bean.deletePriceCheck()).isEqualTo("/login.xhtml?faces-redirect=true");

    when(userSession.isLoggedIn()).thenReturn(true);
    bean.setProjectId("not-a-uuid");
    assertThat(bean.runPriceCheck()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(bean.deletePriceCheck()).isEqualTo("/projects.xhtml?faces-redirect=true");

    bean.setProjectId(PROJECT_ID.toString());
    bean.setRegion("  ");
    when(userSession.getToken()).thenReturn("tok");
    ProjectPriceCheckDto dto =
        new ProjectPriceCheckDto(
            PROJECT_ID,
            "UK",
            "gemini-helium",
            "Summary",
            new BigDecimal("100.00"),
            new BigDecimal("95.00"),
            new BigDecimal("-5.00"),
            Instant.parse("2026-01-15T10:00:00Z"),
            List.of(),
            List.of(),
            List.of());
    when(geminiServiceClient.runProjectPriceCheck("tok", PROJECT_ID, new CheckPricesRequest("UK")))
        .thenReturn(dto);
    assertThat(bean.runPriceCheck())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addInfo("Live UK prices updated with gemini-helium");

    bean.setRegion("Midlands");
    when(geminiServiceClient.runProjectPriceCheck(
            "tok", PROJECT_ID, new CheckPricesRequest("Midlands")))
        .thenThrow(new RemoteServiceException(429, "Rate limited", null));
    assertThat(bean.runPriceCheck())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Rate limited");

    assertThat(bean.deletePriceCheck())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(geminiServiceClient).deleteProjectPriceCheck("tok", PROJECT_ID);
    verify(notifier).addInfo("Live price check cleared");

    org.mockito.Mockito.doThrow(new RemoteServiceException(503, "Delete failed", null))
        .when(geminiServiceClient)
        .deleteProjectPriceCheck("tok", PROJECT_ID);
    assertThat(bean.deletePriceCheck())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Delete failed");
  }

  @Test
  void formatsSignedGbpCssClassesAndValidatesUrls() {
    assertThat(bean.formatSignedGbp(null)).isEqualTo("£0.00");
    assertThat(bean.formatSignedGbp(BigDecimal.ZERO)).isEqualTo("£0.00");
    assertThat(bean.formatSignedGbp(new BigDecimal("14.5"))).isEqualTo("+£14.50");
    assertThat(bean.formatSignedGbp(new BigDecimal("-8.25"))).isEqualTo("-£8.25");

    assertThat(bean.differenceCssClass(null)).isEqualTo("price-diff-even");
    assertThat(bean.differenceCssClass(BigDecimal.ZERO)).isEqualTo("price-diff-even");
    assertThat(bean.differenceCssClass(new BigDecimal("0.01"))).isEqualTo("price-diff-up");
    assertThat(bean.differenceCssClass(new BigDecimal("-0.01"))).isEqualTo("price-diff-down");

    assertThat(bean.hasValidSourceUrl("https://www.wickes.co.uk")).isTrue();
    assertThat(bean.hasValidSourceUrl("HTTP://example.com")).isTrue();
    assertThat(bean.hasValidSourceUrl("javascript:alert(1)")).isFalse();
    assertThat(bean.hasValidSourceUrl(" ")).isFalse();
    assertThat(bean.hasValidSourceUrl(null)).isFalse();
  }
}
