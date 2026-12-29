package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ProjectVisualImage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.GenerateVisualViewRequest;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.repository.ProjectVisualRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import com.shedplanner.planner.service.ProjectVisualSupport.GeneratedVisualSet;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectVisualService {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectVisualService.class);
  private static final String DEFAULT_ASPECT_RATIO = "16:9";

  private final ShedProjectRepository projectRepository;
  private final ProjectVisualRepository visualRepository;
  private final GeminiSettingsService geminiSettingsService;
  private final GeminiImageService geminiImageService;
  private final LocalAiImageService localAiImageService;

  /**
   * Retrieves any saved concept visual set for a user-owned project.
   *
   * <p>Validates ownership via {@link #requireOwnedProject(UUID, String)} inside a read-only
   * transaction and maps any persisted {@link ProjectVisual} entity with {@link
   * ProjectVisualSupport#toDto(ProjectVisual)}.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the authenticated project owner
   * @return an {@link Optional} containing the {@link ProjectVisualDto}, or empty if no visual has
   *     been generated yet
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
  @Transactional(readOnly = true)
  public Optional<ProjectVisualDto> getVisualForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return visualRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .map(ProjectVisualSupport::toDto);
  }

  /**
   * Generates multi-angle AI concept visuals for a user-owned project and persists the result.
   *
   * <p>Verifies project ownership, resolves the user's configured AI image provider (Gemini or
   * Local AI), extracts {@link ShedParameters} plus normalized setting note and aspect ratio,
   * delegates generation to {@link ProjectVisualSupport#generateGeminiViews} or {@link
   * ProjectVisualSupport#generateLocalAiViews}, upserts the {@link ProjectVisual} entity using the
   * first view as the hero image, replaces its child {@link ProjectVisualImage} collection, and
   * returns the saved DTO.
   *
   * @param projectId unique identifier of the project to visualize
   * @param ownerId identifier of the authenticated project owner
   * @param request optional generation options such as garden setting note and aspect ratio
   * @return saved {@link ProjectVisualDto} containing hero metadata and all generated views
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
  @Transactional
  public ProjectVisualDto generateVisualForUser(
      UUID projectId, String ownerId, GenerateVisualRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    String providerOverride = request == null ? null : request.providerOverride();
    ResolvedAiProvider resolved = resolveVisualProvider(ownerId, providerOverride);

    String settingNote = resolveSettingNote(request == null ? null : request.settingNote());
    String aspectRatio = resolveAspectRatio(request == null ? null : request.aspectRatio());
    ShedParameters params = ShedParameters.fromProject(project);
    String safeProjectId = sanitize(projectId.toString());
    String provider = sanitize(resolved.provider().displayName());
    LOGGER.info(
        "Generating concept visual(s) for project {} using {} (aspectRatio={})",
        safeProjectId,
        provider,
        sanitize(aspectRatio));

    GeneratedVisualSet generatedSet =
        resolved.isGemini()
            ? ProjectVisualSupport.generateGeminiViews(
                geminiImageService,
                resolved.geminiApiKey(),
                project,
                params,
                settingNote,
                aspectRatio)
            : ProjectVisualSupport.generateLocalAiViews(
                localAiImageService, project, params, settingNote, aspectRatio);
    List<ProjectVisualImage> generatedViews = generatedSet.views();
    ProjectVisualImage hero = generatedViews.get(0);
    Instant now = Instant.now();

    ProjectVisual visual =
        visualRepository
            .findByProjectIdAndOwnerId(project.getId(), ownerId)
            .map(
                existing -> {
                  existing.setMimeType(hero.getMimeType());
                  existing.setImageBase64(hero.getImageBase64());
                  existing.setSettingNote(settingNote);
                  existing.setAspectRatio(aspectRatio);
                  existing.setModelName(generatedSet.modelName());
                  existing.setPromptUsed(hero.getPromptUsed());
                  existing.setGeneratedAt(now);
                  return existing;
                })
            .orElseGet(
                () ->
                    new ProjectVisual(
                        project.getId(),
                        ownerId,
                        hero.getMimeType(),
                        hero.getImageBase64(),
                        settingNote,
                        aspectRatio,
                        generatedSet.modelName(),
                        hero.getPromptUsed(),
                        now));
    visual.replaceViews(generatedViews);
    LOGGER.info(
        "Generated {} concept visual view(s) for project {} using {} (model={}, mimeType={})",
        generatedViews.size(),
        safeProjectId,
        provider,
        sanitize(visual.getModelName()),
        sanitize(hero.getMimeType()));
    return ProjectVisualSupport.toDto(visualRepository.save(visual));
  }

  /**
   * Generates a single AI concept view for a user-owned project and upserts it into the saved
   * visual set.
   *
   * <p>Allows clients such as LocalAI sequential callers to render one view per HTTP request using
   * a shared deterministic seed without risking single-request timeouts.
   *
   * @param projectId unique identifier of the project to visualize
   * @param ownerId identifier of the authenticated project owner
   * @param viewKey canonical view key defined by {@link ShedVisualPromptBuilder}
   * @param request optional per-view generation options including seed and reset flag
   * @return updated {@link ProjectVisualDto} containing all persisted views in canonical order
   * @throws IllegalArgumentException if {@code viewKey} is unknown
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
  @Transactional
  public ProjectVisualDto generateVisualViewForUser(
      UUID projectId, String ownerId, String viewKey, GenerateVisualViewRequest request) {
    String normalizedKey = viewKey == null ? "" : viewKey.trim();
    if (ProjectVisualSupport.findViewByKey(normalizedKey).isEmpty()) {
      throw new IllegalArgumentException("Unknown visual view: " + viewKey);
    }
    ShedProject project = requireOwnedProject(projectId, ownerId);
    String providerOverride = request == null ? null : request.providerOverride();
    ResolvedAiProvider resolved = resolveVisualProvider(ownerId, providerOverride);

    String settingNote = resolveSettingNote(request == null ? null : request.settingNote());
    String aspectRatio = resolveAspectRatio(request == null ? null : request.aspectRatio());
    boolean resetExisting = request != null && request.resetExisting();
    Integer requestedSeed = request == null ? null : request.seed();
    String safeProjectId = sanitize(projectId.toString());
    String safeViewKey = sanitize(normalizedKey);
    String provider = sanitize(resolved.provider().displayName());
    LOGGER.info(
        "Generating concept visual view {} for project {} using {} (aspectRatio={},"
            + " resetExisting={})",
        safeViewKey,
        safeProjectId,
        provider,
        sanitize(aspectRatio),
        resetExisting);

    Optional<ProjectVisual> existingOpt =
        visualRepository.findByProjectIdAndOwnerId(project.getId(), ownerId);
    ProjectVisual visual =
        ProjectVisualSupport.generateAndUpsertSingleView(
            resolved,
            geminiImageService,
            localAiImageService,
            project,
            ownerId,
            normalizedKey,
            settingNote,
            aspectRatio,
            requestedSeed,
            resetExisting,
            existingOpt);
    ProjectVisual saved = visualRepository.save(visual);
    LOGGER.info(
        "Generated concept visual view {} for project {} using {} (model={}, mimeType={})",
        safeViewKey,
        safeProjectId,
        provider,
        sanitize(saved.getModelName()),
        sanitize(saved.getMimeType()));
    return ProjectVisualSupport.toDto(saved);
  }

  /**
   * Deletes any cached concept visual set associated with a user-owned project.
   *
   * <p>Verifies ownership via {@link #requireOwnedProject(UUID, String)} and removes the existing
   * {@link ProjectVisual} row if found.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the authenticated project owner
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
  @Transactional
  public void deleteVisualForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    visualRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .ifPresent(visualRepository::delete);
  }

  /**
   * Loads a {@link ShedProject} and ensures it belongs to the specified owner.
   *
   * <p>Queries {@code projectRepository.findByIdAndOwnerId} and throws {@link
   * ProjectNotFoundException} when absent.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the expected owner
   * @return the owned {@link ShedProject} entity
   * @throws ProjectNotFoundException if no project matches both {@code projectId} and {@code
   *     ownerId}
   */
  private ResolvedAiProvider resolveVisualProvider(String ownerId, String providerOverride) {
    return providerOverride == null || providerOverride.isBlank()
        ? geminiSettingsService.resolveProvider(ownerId, "Concept Visualization")
        : geminiSettingsService.resolveProvider(ownerId, "Concept Visualization", providerOverride);
  }

  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  /**
   * Extracts a trimmed setting note from an optional raw value.
   *
   * @param settingNote optional setting note text
   * @return trimmed setting note, or an empty string if omitted
   */
  private String resolveSettingNote(String settingNote) {
    return settingNote == null ? "" : settingNote.trim();
  }

  /**
   * Resolves the image aspect ratio from an optional raw value, defaulting to {@code "16:9"}.
   *
   * @param aspectRatio optional aspect ratio text
   * @return normalized non-blank aspect ratio string
   */
  private String resolveAspectRatio(String aspectRatio) {
    return aspectRatio == null || aspectRatio.isBlank() ? DEFAULT_ASPECT_RATIO : aspectRatio.trim();
  }

  /**
   * Neutralizes CR and LF characters in log-bound strings to prevent log injection.
   *
   * <p>Replaces {@code "\r"} and {@code "\n"} characters with single spaces.
   *
   * @param value raw string to sanitize
   * @return single-line string safe for logging
   */
  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
