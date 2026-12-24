package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectVisualBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectVisualBean {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectVisualBean.class);
  private static final List<String> ASPECT_RATIO_OPTIONS = List.of("16:9", "4:3", "3:2", "1:1");
  private static final Set<String> ALLOWED_MIME_TYPES =
      Set.of("image/png", "image/jpeg", "image/webp");
  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";
  private static final String PROJECTS_REDIRECT = "/projects.xhtml?faces-redirect=true";

  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final ProjectPlanBean projectPlanBean;

  @Setter private String projectId;
  @Getter @Setter private String settingNote = "";
  @Getter @Setter private String aspectRatio = "16:9";

  private GeminiKeyStatusDto keyStatus;
  private boolean visualLoaded;
  private Optional<ProjectVisualDto> visual = Optional.empty();

  public String getProjectId() {
    if (projectId != null && !projectId.isBlank()) {
      return projectId;
    }
    return projectPlanBean.getProjectId();
  }

  public List<String> getAspectRatioOptions() {
    return ASPECT_RATIO_OPTIONS;
  }

  public GeminiKeyStatusDto getKeyStatus() {
    if (!userSession.isLoggedIn()) {
      return new GeminiKeyStatusDto(false, "", null, false, "");
    }
    if (keyStatus == null) {
      try {
        keyStatus = geminiServiceClient.getKeyStatus(userSession.getToken());
      } catch (RemoteServiceException ex) {
        keyStatus = new GeminiKeyStatusDto(false, "", null, false, "");
      }
    }
    return keyStatus;
  }

  public boolean isVisualGenerationAvailable() {
    GeminiKeyStatusDto status = getKeyStatus();
    return status.configured() || status.localAiFallbackEnabled();
  }

  public boolean isUsingLocalAiFallback() {
    GeminiKeyStatusDto status = getKeyStatus();
    return !status.configured() && status.localAiFallbackEnabled();
  }

  public ProjectVisualDto getVisual() {
    if (!visualLoaded) {
      visualLoaded = true;
      UUID parsedId = parseProjectIdOrNull();
      if (userSession.isLoggedIn() && parsedId != null) {
        try {
          visual = geminiServiceClient.getProjectVisual(userSession.getToken(), parsedId);
        } catch (RemoteServiceException ex) {
          visual = Optional.empty();
        }
      }
    }
    return visual.orElse(null);
  }

  public boolean isHasVisual() {
    ProjectVisualDto current = getVisual();
    return current != null
        && current.mimeType() != null
        && ALLOWED_MIME_TYPES.contains(current.mimeType().trim().toLowerCase(Locale.ROOT))
        && current.imageBase64() != null
        && !current.imageBase64().isBlank();
  }

  public String getVisualDataUri() {
    if (!isHasVisual()) {
      return "";
    }
    ProjectVisualDto current = getVisual();
    String mime = current.mimeType().trim().toLowerCase(Locale.ROOT);
    return "data:" + mime + ";base64," + current.imageBase64().trim();
  }

  public String generateVisual() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = parseProjectIdOrNull();
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return PROJECTS_REDIRECT;
    }
    String redirectTarget = "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    try {
      String cleanNote = Objects.toString(settingNote, "").trim();
      String cleanRatio =
          Optional.ofNullable(aspectRatio)
              .map(String::trim)
              .filter(s -> !s.isEmpty())
              .orElse("16:9");
      ProjectVisualDto generated =
          geminiServiceClient.generateProjectVisual(
              userSession.getToken(), parsedId, new GenerateVisualRequest(cleanNote, cleanRatio));
      String modelLabel =
          Optional.ofNullable(generated)
              .map(ProjectVisualDto::modelName)
              .map(String::trim)
              .filter(s -> !s.isEmpty())
              .orElse("AI visualizer");
      notifier.addInfo("Concept visual generated with " + modelLabel);
    } catch (RemoteServiceException ex) {
      String message = Objects.toString(ex.getMessage(), "");
      LOGGER.warn(
          "Concept visual generation failed for project {} (HTTP {}): {}",
          parsedId.toString().replace("\r", "").replace("\n", ""),
          ex.getStatusCode(),
          message.replace("\r", " ").replace("\n", " "));
      notifier.addError(ex.getMessage());
    }
    return redirectTarget;
  }

  public String deleteVisual() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = parseProjectIdOrNull();
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      return PROJECTS_REDIRECT;
    }
    String redirectTarget = "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
    try {
      geminiServiceClient.deleteProjectVisual(userSession.getToken(), parsedId);
      visual = Optional.empty();
      visualLoaded = true;
      notifier.addInfo("Concept visual removed");
    } catch (RemoteServiceException ex) {
      String message = ex.getMessage() == null ? "" : ex.getMessage();
      LOGGER.warn(
          "Concept visual removal failed for project {} (HTTP {}): {}",
          parsedId.toString().replace("\r", "").replace("\n", ""),
          ex.getStatusCode(),
          message.replace("\r", " ").replace("\n", " "));
      notifier.addError(ex.getMessage());
    }
    return redirectTarget;
  }

  private UUID parseProjectIdOrNull() {
    String raw = getProjectId();
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(raw.trim());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
