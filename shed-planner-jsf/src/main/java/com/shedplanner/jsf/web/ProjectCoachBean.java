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

  private GeminiKeyStatusDto keyStatus;
  private boolean conversationLoaded;
  private Optional<ProjectCoachConversationDto> conversation = Optional.empty();

  public String getProjectId() {
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
  }

  public boolean isGeminiKeyConfigured() {
    if (!userSession.isLoggedIn()) {
      return false;
    }
    if (keyStatus == null) {
      try {
        keyStatus = geminiServiceClient.getKeyStatus(userSession.getToken());
      } catch (RemoteServiceException ex) {
        keyStatus = new GeminiKeyStatusDto(false, "", null, false, "");
      }
    }
    return keyStatus.configured();
  }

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

  public boolean isHasConversation() {
    ProjectCoachConversationDto current = getConversation();
    return current != null && !current.messages().isEmpty();
  }

  public List<CoachMessageDto> getMessages() {
    ProjectCoachConversationDto current = getConversation();
    return current == null ? List.of() : current.messages();
  }

  public List<String> getSuggestedPrompts() {
    return SUGGESTED_PROMPTS;
  }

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
              userSession.getToken(), parsedId, new CoachQuestionRequest(trimmed));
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

  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
