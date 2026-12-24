package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectVisualBeanTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private GeminiServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private ProjectPlanBean projectPlanBean;
  private ProjectVisualBean bean;

  @BeforeEach
  void setUp() {
    client = mock(GeminiServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    projectPlanBean = mock(ProjectPlanBean.class);
    when(projectPlanBean.getProjectId()).thenReturn(PROJECT_ID.toString());
    bean = new ProjectVisualBean(client, session, notifier, projectPlanBean);
  }

  @Test
  void returnsDefaultsWhenLoggedOutAndLoadsVisualLazilyWhenLoggedIn() {
    assertThat(bean.getKeyStatus().configured()).isFalse();
    assertThat(bean.isVisualGenerationAvailable()).isFalse();
    assertThat(bean.isUsingLocalAiFallback()).isFalse();
    assertThat(bean.getVisual()).isNull();
    assertThat(bean.isHasVisual()).isFalse();
    assertThat(bean.getVisualDataUri()).isEmpty();
    assertThat(bean.getAspectRatioOptions()).containsExactly("16:9", "4:3", "3:2", "1:1");

    // Reset with fresh bean for logged-in lazy loading check
    bean = new ProjectVisualBean(client, session, notifier, projectPlanBean);
    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(true, "AIza...1234", Instant.now(), true, "flux.1-dev-ggml"));
    ProjectVisualDto visual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Garden",
            "16:9",
            "gemini-nano-banana-2.1",
            Instant.now());
    when(client.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.of(visual));

    assertThat(bean.getKeyStatus().configured()).isTrue();
    assertThat(bean.getKeyStatus().maskedKey()).isEqualTo("AIza...1234");
    assertThat(bean.isVisualGenerationAvailable()).isTrue();
    assertThat(bean.isUsingLocalAiFallback()).isFalse();
    verify(client, times(1)).getKeyStatus("tok");

    assertThat(bean.isHasVisual()).isTrue();
    assertThat(bean.getVisualDataUri()).isEqualTo("data:image/png;base64,iVBORw0KGgo=");
    verify(client, times(1)).getProjectVisual("tok", PROJECT_ID);
  }

  @Test
  void reportsLocalAiFallbackStateWhenNoGeminiKeyConfigured() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(false, "", null, true, "flux.1-dev-ggml"));

    assertThat(bean.isVisualGenerationAvailable()).isTrue();
    assertThat(bean.isUsingLocalAiFallback()).isTrue();
    assertThat(bean.getKeyStatus().localAiModel()).isEqualTo("flux.1-dev-ggml");

    bean = new ProjectVisualBean(client, session, notifier, projectPlanBean);
    when(client.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(false, "", null, false, "flux.1-dev-ggml"));
    assertThat(bean.isVisualGenerationAvailable()).isFalse();
    assertThat(bean.isUsingLocalAiFallback()).isFalse();
  }

  @Test
  void rejectsDisallowedImageMimeType() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    ProjectVisualDto unsafe =
        new ProjectVisualDto(
            PROJECT_ID,
            "text/html",
            "PHNjcmlwdD4=",
            "",
            "16:9",
            "gemini-nano-banana-2.1",
            Instant.now());
    when(client.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.of(unsafe));

    assertThat(bean.isHasVisual()).isFalse();
    assertThat(bean.getVisualDataUri()).isEmpty();
  }

  @Test
  void generatesDeletesAndHandlesValidationAndErrors() {
    assertThat(bean.generateVisual()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(bean.deleteVisual()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setProjectId("invalid-uuid");
    assertThat(bean.generateVisual()).isEqualTo("/projects.xhtml?faces-redirect=true");
    assertThat(bean.deleteVisual()).isEqualTo("/projects.xhtml?faces-redirect=true");

    bean.setProjectId(PROJECT_ID.toString());
    bean.setSettingNote("  Sunny garden  ");
    bean.setAspectRatio("4:3");
    ProjectVisualDto generatedVisual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Sunny garden",
            "4:3",
            "flux.1-dev-ggml",
            Instant.now());
    when(client.generateProjectVisual(
            "tok", PROJECT_ID, new GenerateVisualRequest("Sunny garden", "4:3")))
        .thenReturn(generatedVisual);
    assertThat(bean.generateVisual())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(client)
        .generateProjectVisual("tok", PROJECT_ID, new GenerateVisualRequest("Sunny garden", "4:3"));
    verify(notifier).addInfo("Concept visual generated with flux.1-dev-ggml");

    when(client.generateProjectVisual(
            "tok", PROJECT_ID, new GenerateVisualRequest("Sunny garden", "4:3")))
        .thenReturn(
            new ProjectVisualDto(
                PROJECT_ID,
                "image/png",
                "iVBORw0KGgo=",
                "Sunny garden",
                "4:3",
                "  ",
                Instant.now()));
    assertThat(bean.generateVisual())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addInfo("Concept visual generated with AI visualizer");

    when(client.generateProjectVisual(
            "tok", PROJECT_ID, new GenerateVisualRequest("Sunny garden", "4:3")))
        .thenThrow(new RemoteServiceException(400, "Key invalid", null));
    assertThat(bean.generateVisual())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Key invalid");

    assertThat(bean.deleteVisual())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(client).deleteProjectVisual("tok", PROJECT_ID);
    verify(notifier).addInfo("Concept visual removed");

    doThrow(new RemoteServiceException(503, "Remove failed", null))
        .when(client)
        .deleteProjectVisual("tok", PROJECT_ID);
    assertThat(bean.deleteVisual())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Remove failed");
  }
}
