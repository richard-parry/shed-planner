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
  @Getter @Setter private String providerOverride = "";

  private GeminiKeyStatusDto keyStatus;
  private boolean visualLoaded;
  private Optional<ProjectVisualDto> visual = Optional.empty();

  /**
   * Returns the active project identifier for visual generation and gallery queries.
   *
   * <p>Uses the bean's explicitly assigned {@code projectId} when non-null and non-blank, falling
   * back to {@code projectPlanBean.getProjectId()} otherwise.
   *
   * @return raw project ID string, or {@code null} if neither source provides one
   */
  public String getProjectId() {
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
  }

  public List<String> getAspectRatioOptions() {
    return ASPECT_RATIO_OPTIONS;
  }

  /**
   * Returns the user's AI provider key configuration status, cached for the current request.
   *
   * <p>Returns {@code AiProviderUiSupport.EMPTY_STATUS} if unauthenticated. Otherwise lazily
   * queries {@code GeminiServiceClient.getKeyStatus} once per request, falling back to {@code
   * AiProviderUiSupport.EMPTY_STATUS} if a {@code RemoteServiceException} occurs.
   *
   * @return current AI key status DTO, never {@code null}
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
   * Indicates whether concept visual generation is available via either Gemini or local AI.
   *
   * <p>Delegates to {@code AiProviderUiSupport.isDualProviderAvailable(getKeyStatus())}.
   *
   * @return {@code true} if at least one supported image provider is available
   */
  public boolean isVisualGenerationAvailable() {
    return AiProviderUiSupport.isDualProviderAvailable(getKeyStatus());
  }

  /**
   * Indicates whether visual generation will fall back to the local AI provider rather than Gemini.
   *
   * <p>Delegates to {@code AiProviderUiSupport.isUsingLocalAi(getKeyStatus())}.
   *
   * @return {@code true} when local AI fallback is active
   */
  public boolean isUsingLocalAiFallback() {
    return AiProviderUiSupport.isUsingLocalAi(getKeyStatus());
  }

  /**
   * Reports whether the user can override the default AI provider for concept visuals.
   *
   * @return {@code true} when both a Gemini API key is configured and LocalAI fallback is enabled
   */
  public boolean isCanOverrideProvider() {
    return AiProviderUiSupport.canOverrideProvider(getKeyStatus());
  }

  /**
   * Returns provider override dropdown options for concept visual generation.
   *
   * @return ordered list of provider override options
   */
  public List<AiProviderUiSupport.ProviderOverrideOption> getProviderOverrideOptions() {
    return AiProviderUiSupport.providerOverrideOptions(getKeyStatus());
  }

  /**
   * Returns the display label for the image generation model currently active for the user.
   *
   * <p>Delegates to {@code AiProviderUiSupport.activeImageModelLabel(getKeyStatus())}.
   *
   * @return human-readable active image model label
   */
  public String getActiveVisualModelLabel() {
    return AiProviderUiSupport.activeImageModelLabel(getKeyStatus());
  }

  /**
   * Lazily fetches and returns the stored concept visual for the current project.
   *
   * <p>On first call within the request ({@code !visualLoaded}), sets {@code visualLoaded = true},
   * parses {@code getProjectId()} into a UUID, and if authenticated and valid, calls {@code
   * GeminiServiceClient.getProjectVisual} (storing an empty optional on {@code
   * RemoteServiceException}).
   *
   * @return stored project visual DTO, or {@code null} if absent or unreachable
   */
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

  /**
   * Indicates whether the current project has at least one renderable concept visual view.
   *
   * <p>Checks {@code !getVisualViews().isEmpty()}.
   *
   * @return {@code true} when one or more visual gallery views exist
   */
  public boolean isHasVisual() {
    return !getVisualViews().isEmpty();
  }

  /**
   * Returns the data URI of the primary (first) concept visual image, or {@code ""} if none exist.
   *
   * <p>Retrieves {@code getVisualViews()} and returns {@code views.get(0).dataUri()} when
   * non-empty.
   *
   * @return primary visual image data URI, or {@code ""} when unavailable
   */
  public String getVisualDataUri() {
    List<VisualGalleryItem> views = getVisualViews();
    return views.isEmpty() ? "" : views.get(0).dataUri();
  }

  /**
   * Converts the stored {@code ProjectVisualDto} into an ordered list of gallery items.
   *
   * <p>Delegates to {@code VisualGallerySupport.toGalleryItems(getVisual())}.
   *
   * @return list of {@code VisualGalleryItem} entries, never {@code null}
   */
  public List<VisualGalleryItem> getVisualViews() {
    return VisualGallerySupport.toGalleryItems(getVisual());
  }

  /**
   * Returns the subset of concept visual views classified as exterior views.
   *
   * <p>Filters {@code getVisualViews()} to items whose {@code category()} is not {@code
   * "INTERIOR"}.
   *
   * @return list of exterior visual gallery items
   */
  public List<VisualGalleryItem> getExteriorViews() {
    return getVisualViews().stream().filter(item -> !"INTERIOR".equals(item.category())).toList();
  }

  /**
   * Returns the subset of concept visual views classified as interior views.
   *
   * <p>Filters {@code getVisualViews()} to items whose {@code category()} equals {@code
   * "INTERIOR"}.
   *
   * @return list of interior visual gallery items
   */
  public List<VisualGalleryItem> getInteriorViews() {
    return getVisualViews().stream().filter(item -> "INTERIOR".equals(item.category())).toList();
  }

  /**
   * Indicates whether the stored concept visual contains multiple camera/view angles.
   *
   * <p>Evaluates {@code getVisualViews().size() > 1}.
   *
   * @return {@code true} if more than one visual view is present
   */
  public boolean isMultipleViews() {
    return getVisualViews().size() > 1;
  }

  public record VisualGalleryItem(String viewKey, String label, String category, String dataUri) {}

  /**
   * Triggers AI generation of a concept visual for the current project and redirects to the plan
   * page.
   *
   * <p>Redirects to login if unauthenticated, or to the projects list with an error notice if the
   * project ID is invalid. Trims {@code settingNote} and {@code aspectRatio} (defaulting blank
   * aspect ratio to {@code "16:9"}), invokes {@code GeminiServiceClient.generateProjectVisual},
   * displays an info notice naming the generated model (or {@code "AI visualizer"}), or logs a
   * newline-sanitized warning and adds an error notice on {@code RemoteServiceException}.
   *
   * @return JSF redirect outcome to the project plan, login, or projects page
   */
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
          VisualGallerySupport.generateProjectVisual(
              geminiServiceClient,
              userSession.getToken(),
              parsedId,
              new GenerateVisualRequest(cleanNote, cleanRatio, providerOverride),
              null);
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

  /**
   * Deletes the stored concept visual for the current project and redirects to the plan page.
   *
   * <p>Redirects to login if unauthenticated, or to the projects list with an error notice if the
   * project ID is invalid. Calls {@code GeminiServiceClient.deleteProjectVisual}, clears the
   * request-scoped {@code visual} cache with {@code visualLoaded = true}, notifies the user, or
   * logs a newline-sanitized warning and displays an error notice on {@code
   * RemoteServiceException}.
   *
   * @return JSF redirect outcome to the project plan, login, or projects page
   */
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
