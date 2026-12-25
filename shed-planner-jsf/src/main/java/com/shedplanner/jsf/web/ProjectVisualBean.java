package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.ProjectVisualDto;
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

@Component("projectVisualBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectVisualBean {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectVisualBean.class);
  private static final List<String> ASPECT_RATIO_OPTIONS = List.of("16:9", "4:3", "3:2", "1:1");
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
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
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
      UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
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
    return !getVisualViews().isEmpty();
  }

  public String getVisualDataUri() {
    List<VisualGalleryItem> views = getVisualViews();
    return views.isEmpty() ? "" : views.get(0).dataUri();
  }

  public List<VisualGalleryItem> getVisualViews() {
    return VisualGallerySupport.toGalleryItems(getVisual());
  }

  public List<VisualGalleryItem> getExteriorViews() {
    return getVisualViews().stream().filter(item -> !"INTERIOR".equals(item.category())).toList();
  }

  public List<VisualGalleryItem> getInteriorViews() {
    return getVisualViews().stream().filter(item -> "INTERIOR".equals(item.category())).toList();
  }

  public boolean isMultipleViews() {
    return getVisualViews().size() > 1;
  }

  public record VisualGalleryItem(String viewKey, String label, String category, String dataUri) {}

  public String generateVisual() {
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
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(getProjectId());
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
}
