package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CoachMessageDto;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectCoachBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectCoachBean {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectCoachBean.class);
  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";
  private static final String PROJECTS_REDIRECT = "/projects.xhtml?faces-redirect=true";
  private static final List<String> SUGGESTED_PROMPTS =
      List.of(
          "Which build stage has the trickiest DIY mistake to avoid?",
          "Should I upgrade any timber or fixings for UK weather?",
          "How should I insulate and ventilate this shed?",
          "What tools should I have ready before starting Stage 1?");

  private final ProjectCoachClient projectCoachClient;
  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final ProjectPlanBean projectPlanBean;

  @Setter private String projectId;
  @Getter @Setter private String question = "";
  @Getter @Setter private String providerOverride = "";

  private GeminiKeyStatusDto keyStatus;
  private boolean conversationLoaded;
  private Optional<ProjectCoachConversationDto> conversation = Optional.empty();

  /**
   * Returns the active project identifier for build coach actions and lookups. Used by JSF views
   * and form submissions on the project plan page.
   *
   * <p>Uses the bean's {@code projectId} property when non-null and non-blank, falling back to
   * {@code projectPlanBean.getProjectId()} otherwise.
   *
   * @return active project ID string, or {@code null} if none is set
   */
  public String getProjectId() {
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
  }

  /**
   * Retrieves the current user's AI provider key configuration status. Used by coach availability
   * checks and UI model-status badges.
   *
   * <p>Returns {@code AiProviderUiSupport.EMPTY_STATUS} immediately when unauthenticated; otherwise
   * lazily fetches and caches {@code geminiServiceClient.getKeyStatus} for the request scope,
   * falling back to {@code EMPTY_STATUS} on {@code RemoteServiceException}.
   *
   * @return cached or newly fetched {@code GeminiKeyStatusDto}, never {@code null}
   */
  public GeminiKeyStatusDto getKeyStatus() {
    if (!userSession.isLoggedIn()) {
      return AiProviderUiSupport.EMPTY_STATUS;
    }
    if (keyStatus == null) {
      try {
        keyStatus = geminiServiceClient.getKeyStatus(userSession.getToken());
      } catch (RemoteServiceException ex) {
        keyStatus = AiProviderUiSupport.EMPTY_STATUS;
      }
    }
    return keyStatus;
  }

  /**
   * Reports whether the user has a Gemini API key configured. Used by JSF templates to
   * conditionally display Gemini key prompts or status indicators.
   *
   * <p>Delegates to {@code getKeyStatus().configured()}.
   *
   * @return {@code true} if a Gemini API key is configured, {@code false} otherwise
   */
  public boolean isGeminiKeyConfigured() {
    return getKeyStatus().configured();
  }

  /**
   * Indicates whether the AI build coach is usable via either Gemini or a local AI provider. Used
   * to enable or disable the coach question form in the UI.
   *
   * <p>Passes {@link #getKeyStatus()} to {@code AiProviderUiSupport.isDualProviderAvailable}.
   *
   * @return {@code true} if at least one supported AI provider is available
   */
  public boolean isCoachAvailable() {
    return AiProviderUiSupport.isDualProviderAvailable(getKeyStatus());
  }

  /**
   * Indicates whether build coach requests are currently routed to a local AI provider instead of
   * Gemini. Used by the UI to adjust provider labels and notices.
   *
   * <p>Delegates to {@code AiProviderUiSupport.isUsingLocalAi} using {@link #getKeyStatus()}.
   *
   * @return {@code true} if local AI is the active provider
   */
  public boolean isUsingLocalAi() {
    return AiProviderUiSupport.isUsingLocalAi(getKeyStatus());
  }

  /**
   * Reports whether the user can override the default AI provider for the build coach.
   *
   * @return {@code true} when both a Gemini API key is configured and LocalAI fallback is enabled
   */
  public boolean isCanOverrideProvider() {
    return AiProviderUiSupport.canOverrideProvider(getKeyStatus());
  }

  /**
   * Returns provider override dropdown options for the build coach.
   *
   * @return ordered list of provider override options
   */
  public List<AiProviderUiSupport.ProviderOverrideOption> getProviderOverrideOptions() {
    return AiProviderUiSupport.providerOverrideOptions(getKeyStatus());
  }

  /**
   * Returns the display label of the currently active text AI model. Used in the build coach header
   * to inform the user which model answers questions.
   *
   * <p>Formats the label via {@code AiProviderUiSupport.activeTextModelLabel} using {@link
   * #getKeyStatus()}.
   *
   * @return human-readable active text model label
   */
  public String getActiveModelLabel() {
    return AiProviderUiSupport.activeTextModelLabel(getKeyStatus());
  }

  /**
   * Returns the build coach conversation for the active project, loading it once per request. Used
   * by the project plan page to render existing Q&amp;A messages.
   *
   * <p>On first access ({@code !conversationLoaded}), marks the conversation as loaded, parses
   * {@link #getProjectId()}, and fetches {@code projectCoachClient.getConversation} if the user is
   * logged in and the UUID is valid, falling back to an empty {@link Optional} on {@code
   * RemoteServiceException}.
   *
   * @return loaded {@code ProjectCoachConversationDto}, or {@code null} if unavailable
   */
  public ProjectCoachConversationDto getConversation() {
    if (!conversationLoaded) {
      conversationLoaded = true;
      UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
      if (userSession.isLoggedIn() && parsedId != null) {
        try {
          conversation = projectCoachClient.getConversation(userSession.getToken(), parsedId);
        } catch (RemoteServiceException ex) {
          conversation = Optional.empty();
        }
      }
    }
    return conversation.orElse(null);
  }

  /**
   * Indicates whether the active project has at least one recorded coach message. Used to toggle
   * empty-state vs. thread views in the coach panel.
   *
   * <p>Loads the conversation via {@link #getConversation()} and checks that it is non-null with a
   * non-empty {@code messages()} list.
   *
   * @return {@code true} if there is at least one message in the conversation
   */
  public boolean isHasConversation() {
    ProjectCoachConversationDto current = getConversation();
    return current != null && !current.messages().isEmpty();
  }

  /**
   * Returns the ordered list of messages in the current project's build coach conversation. Used to
   * iterate over user questions and AI responses in JSF views.
   *
   * <p>Calls {@link #getConversation()} and returns its {@code messages()} list, or an immutable
   * empty list when no conversation is loaded.
   *
   * @return list of {@code CoachMessageDto} entries, never {@code null}
   */
  public List<CoachMessageDto> getMessages() {
    ProjectCoachConversationDto current = getConversation();
    return current == null ? List.of() : current.messages();
  }

  public List<String> getSuggestedPrompts() {
    return SUGGESTED_PROMPTS;
  }

  /**
   * Submits the user's {@code question} to the AI build coach and redirects back to the project
   * plan page. Used as a synchronous JSF form fallback action for asking coach questions.
   *
   * <p>Redirects to login if unauthenticated or to the projects list if the project UUID is
   * invalid. Trims {@code question} and adds a validation error if empty; otherwise posts a {@code
   * CoachQuestionRequest} to {@code projectCoachClient.askQuestion}, updates the cached {@code
   * conversation}, clears {@code question}, and records a confirmation or error notification
   * (logging sanitized failure details on {@code RemoteServiceException}).
   *
   * @return JSF navigation outcome with {@code faces-redirect=true}
   */
  public String askQuestion() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return PROJECTS_REDIRECT;
    }
    String redirectTarget = "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    String trimmed = question == null ? "" : question.trim();
    if (trimmed.isEmpty()) {
      notifier.addError("Please enter a question for the build coach.");
      return redirectTarget;
    }
    try {
      ProjectCoachConversationDto updated =
          projectCoachClient.askQuestion(
              userSession.getToken(),
              parsedId,
              new CoachQuestionRequest(trimmed, providerOverride));
      conversation = Optional.ofNullable(updated);
      conversationLoaded = true;
      question = "";
      notifier.addInfo("Build coach replied");
    } catch (RemoteServiceException ex) {
      String message = Objects.toString(ex.getMessage(), "");
      LOGGER.warn(
          "Build coach request failed for project {} (HTTP {}): {}",
          sanitize(parsedId.toString()),
          ex.getStatusCode(),
          sanitize(message));
      notifier.addError(ex.getMessage());
    }
    return redirectTarget;
  }

  /**
   * Clears the build coach conversation history for the active project and redirects back to the
   * project plan page. Invoked by the clear-conversation JSF action button.
   *
   * <p>Verifies authentication and project UUID validity, calls {@code
   * projectCoachClient.clearConversation}, resets the cached {@code conversation} to {@link
   * Optional#empty()} with {@code conversationLoaded = true}, and adds an info or error Faces
   * message (logging sanitized details on {@code RemoteServiceException}).
   *
   * @return JSF navigation outcome with {@code faces-redirect=true}
   */
  public String clearConversation() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return PROJECTS_REDIRECT;
    }
    String redirectTarget = "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    try {
      projectCoachClient.clearConversation(userSession.getToken(), parsedId);
      conversation = Optional.empty();
      conversationLoaded = true;
      notifier.addInfo("Build coach conversation cleared");
    } catch (RemoteServiceException ex) {
      String message = Objects.toString(ex.getMessage(), "");
      LOGGER.warn(
          "Build coach clear failed for project {} (HTTP {}): {}",
          sanitize(parsedId.toString()),
          ex.getStatusCode(),
          sanitize(message));
      notifier.addError(ex.getMessage());
    }
    return redirectTarget;
  }

  /**
   * Neutralizes CR and LF line breaks in log arguments to prevent log-forging injection. Used
   * before logging project IDs and remote error messages in coach action handlers.
   *
   * <p>Replaces all {@code "\r"} and {@code "\n"} sequences in {@code value} with single spaces.
   *
   * @param value untrusted string to sanitize for single-line logging
   * @return sanitized string without line-break characters
   */
  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
