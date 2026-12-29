package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CoachMessageDto;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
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
class ProjectCoachBeanTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Mock private ProjectCoachClient projectCoachClient;
  @Mock private GeminiServiceClient geminiServiceClient;
  @Mock private UserSessionBean userSession;
  @Mock private FacesNotifier notifier;
  @Mock private ProjectPlanBean projectPlanBean;

  private ProjectCoachBean bean;

  @BeforeEach
  void setUp() {
    bean =
        new ProjectCoachBean(
            projectCoachClient, geminiServiceClient, userSession, notifier, projectPlanBean);
  }

  @Test
  void resolvesProjectIdKeyStatusConversationAndSuggestedPrompts() {
    when(userSession.isLoggedIn()).thenReturn(false);
    assertThat(bean.isGeminiKeyConfigured()).isFalse();
    assertThat(bean.getSuggestedPrompts()).hasSize(4);

    when(projectPlanBean.getProjectId()).thenReturn(PROJECT_ID.toString());
    assertThat(bean.getProjectId()).isEqualTo(PROJECT_ID.toString());
    bean.setProjectId("custom-id");
    assertThat(bean.getProjectId()).isEqualTo("custom-id");
    bean.setProjectId(PROJECT_ID.toString());

    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(true, "AIza...1234", null, false, "", "", "AUTO"));
    assertThat(bean.isGeminiKeyConfigured()).isTrue();
    // Second call uses cached value
    assertThat(bean.isGeminiKeyConfigured()).isTrue();

    ProjectCoachConversationDto conversation =
        new ProjectCoachConversationDto(
            PROJECT_ID,
            "gemini-helium",
            "int_1",
            Instant.parse("2026-01-15T10:00:00Z"),
            List.of(new CoachMessageDto("USER", "Hi", Instant.parse("2026-01-15T10:00:00Z"))));
    when(projectCoachClient.getConversation("tok", PROJECT_ID))
        .thenReturn(Optional.of(conversation));
    assertThat(bean.isHasConversation()).isTrue();
    assertThat(bean.getMessages()).hasSize(1);
  }

  @Test
  void handlesRemoteErrorsOnLazyLoads() {
    bean.setProjectId(PROJECT_ID.toString());
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenThrow(new RemoteServiceException(503, "Unavailable", null));
    when(projectCoachClient.getConversation("tok", PROJECT_ID))
        .thenThrow(new RemoteServiceException(503, "Unavailable", null));

    assertThat(bean.isGeminiKeyConfigured()).isFalse();
    assertThat(bean.getConversation()).isNull();
    assertThat(bean.isHasConversation()).isFalse();
    assertThat(bean.getMessages()).isEmpty();
  }

  @Test
  void asksQuestionValidatesAuthProjectIdBlankInputAndHandlesErrors() {
    when(userSession.isLoggedIn()).thenReturn(false);
    assertThat(bean.askQuestion()).isEqualTo("/login.xhtml?faces-redirect=true");

    when(userSession.isLoggedIn()).thenReturn(true);
    bean.setProjectId("not-a-uuid");
    assertThat(bean.askQuestion()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("Invalid project identifier");

    bean.setProjectId(PROJECT_ID.toString());
    bean.setQuestion("   ");
    assertThat(bean.askQuestion())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Please enter a question for the build coach.");

    when(userSession.getToken()).thenReturn("tok");
    bean.setQuestion("  Which nails?  ");
    ProjectCoachConversationDto reply =
        new ProjectCoachConversationDto(
            PROJECT_ID,
            "gemini-helium",
            "int_2",
            Instant.parse("2026-01-15T10:01:00Z"),
            List.of(
                new CoachMessageDto(
                    "ASSISTANT", "Ring-shank nails", Instant.parse("2026-01-15T10:01:00Z"))));
    when(projectCoachClient.askQuestion(
            "tok", PROJECT_ID, new CoachQuestionRequest("Which nails?")))
        .thenReturn(reply);
    assertThat(bean.askQuestion())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    assertThat(bean.getQuestion()).isEmpty();
    assertThat(bean.isHasConversation()).isTrue();
    verify(notifier).addInfo("Build coach replied");

    bean.setQuestion("Trigger failure");
    when(projectCoachClient.askQuestion(
            "tok", PROJECT_ID, new CoachQuestionRequest("Trigger failure")))
        .thenThrow(new RemoteServiceException(429, "Quota exceeded", null));
    assertThat(bean.askQuestion())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Quota exceeded");
  }

  @Test
  void clearsConversationAndHandlesErrors() {
    when(userSession.isLoggedIn()).thenReturn(false);
    assertThat(bean.clearConversation()).isEqualTo("/login.xhtml?faces-redirect=true");

    when(userSession.isLoggedIn()).thenReturn(true);
    bean.setProjectId("bad");
    assertThat(bean.clearConversation()).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addError("Invalid project identifier");

    bean.setProjectId(PROJECT_ID.toString());
    when(userSession.getToken()).thenReturn("tok");
    assertThat(bean.clearConversation())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(projectCoachClient).clearConversation("tok", PROJECT_ID);
    verify(notifier).addInfo("Build coach conversation cleared");

    org.mockito.Mockito.doThrow(new RemoteServiceException(500, "Failed to clear", null))
        .when(projectCoachClient)
        .clearConversation("tok", PROJECT_ID);
    assertThat(bean.clearConversation())
        .isEqualTo("/project-plan.xhtml?id=" + PROJECT_ID + "&faces-redirect=true");
    verify(notifier).addError("Failed to clear");
  }

  @Test
  void forwardsProviderOverrideWhenBothProvidersAreAvailable() {
    bean.setProjectId(PROJECT_ID.toString());
    when(userSession.isLoggedIn()).thenReturn(true);
    when(userSession.getToken()).thenReturn("tok");
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                true, "AIza...1234", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "LOCALAI"));
    assertThat(bean.isCanOverrideProvider()).isTrue();
    assertThat(bean.getProviderOverrideOptions()).hasSize(3);

    bean.setQuestion("Roof pitch?");
    bean.setProviderOverride("GEMINI");
    CoachQuestionRequest expected = new CoachQuestionRequest("Roof pitch?", "GEMINI");
    when(projectCoachClient.askQuestion("tok", PROJECT_ID, expected))
        .thenReturn(
            new ProjectCoachConversationDto(
                PROJECT_ID, "gemini-helium", "int_9", Instant.now(), List.of()));
    bean.askQuestion();
    verify(projectCoachClient).askQuestion("tok", PROJECT_ID, expected);
  }
}
