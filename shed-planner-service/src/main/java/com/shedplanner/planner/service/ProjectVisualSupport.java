package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ProjectVisualImage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.dto.ProjectVisualViewDto;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import com.shedplanner.planner.service.ShedVisualPromptBuilder.VisualView;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Helper methods for multi-angle visual generation and DTO mapping. */
final class ProjectVisualSupport {

  private ProjectVisualSupport() {}

  /**
   * Derives a strictly positive deterministic integer seed from a project UUID.
   *
   * @param projectId project identifier
   * @return positive seed integer ({@code >= 1})
   */
  static int deterministicSeedForProject(UUID projectId) {
    int raw = (int) (projectId.getMostSignificantBits() & 0x7FFFFFFFL);
    return raw == 0 ? 1 : raw;
  }

  /**
   * Finds a configured visual view descriptor matching the supplied view key.
   *
   * @param viewKey canonical view key identifier, possibly {@code null} or blank
   * @return an {@link Optional} containing the matching {@link VisualView}, or empty if unknown
   */
  static Optional<VisualView> findViewByKey(String viewKey) {
    if (viewKey == null || viewKey.isBlank()) {
      return Optional.empty();
    }
    String trimmed = viewKey.trim();
    return ShedVisualPromptBuilder.geminiViews().stream()
        .filter(view -> view.viewKey().equals(trimmed))
        .findFirst();
  }

  /**
   * Returns the zero-based canonical display order for a visual view key.
   *
   * @param viewKey canonical view key identifier
   * @return zero-based index inside {@link ShedVisualPromptBuilder#geminiViews()}, or {@code -1} if
   *     not found
   */
  static int viewOrderOf(String viewKey) {
    if (viewKey == null || viewKey.isBlank()) {
      return -1;
    }
    String trimmed = viewKey.trim();
    List<VisualView> views = ShedVisualPromptBuilder.geminiViews();
    for (int i = 0; i < views.size(); i++) {
      if (views.get(i).viewKey().equals(trimmed)) {
        return i;
      }
    }
    return -1;
  }

  /**
   * Resolves the view descriptor, generates the requested single view for the active provider, and
   * upserts it onto the existing or newly constructed {@link ProjectVisual} entity.
   *
   * @param resolved active AI provider selection
   * @param geminiImageService Gemini image client
   * @param localAiImageService LocalAI image client
   * @param project project being visualized
   * @param ownerId authenticated owner identifier
   * @param viewKey canonical view key identifier
   * @param settingNote trimmed garden setting note
   * @param aspectRatio normalized aspect ratio
   * @param requestedSeed optional positive seed for LocalAI
   * @param resetExisting whether to clear existing views before inserting
   * @param existingOpt existing persisted {@link ProjectVisual}, if any
   * @return mutated or newly created {@link ProjectVisual} ready to save
   */
  @SuppressWarnings("PMD.ExcessiveParameterList")
  static ProjectVisual generateAndUpsertSingleView(
      ResolvedAiProvider resolved,
      GeminiImageService geminiImageService,
      LocalAiImageService localAiImageService,
      ShedProject project,
      String ownerId,
      String viewKey,
      String settingNote,
      String aspectRatio,
      Integer requestedSeed,
      boolean resetExisting,
      Optional<ProjectVisual> existingOpt) {
    VisualView view =
        findViewByKey(viewKey)
            .orElseThrow(() -> new IllegalArgumentException("Unknown visual view: " + viewKey));
    int viewOrder = viewOrderOf(view.viewKey());
    ShedParameters params = ShedParameters.fromProject(project);
    GeneratedSingleView generated =
        resolved.isGemini()
            ? generateSingleGeminiView(
                geminiImageService,
                resolved.geminiApiKey(),
                project,
                params,
                settingNote,
                aspectRatio,
                view,
                viewOrder,
                existingOpt,
                resetExisting)
            : generateSingleLocalAiView(
                localAiImageService,
                project,
                params,
                settingNote,
                aspectRatio,
                view,
                viewOrder,
                requestedSeed);

    ProjectVisualImage generatedImage = generated.view();
    Instant now = Instant.now();
    if (existingOpt.isPresent()) {
      ProjectVisual visual = existingOpt.get();
      visual.setSettingNote(settingNote);
      visual.setAspectRatio(aspectRatio);
      visual.setModelName(generated.modelName());
      visual.setGeneratedAt(now);
      if (resetExisting || viewOrder == 0) {
        visual.setMimeType(generatedImage.getMimeType());
        visual.setImageBase64(generatedImage.getImageBase64());
        visual.setPromptUsed(generatedImage.getPromptUsed());
      }
      visual.upsertView(generatedImage, resetExisting);
      return visual;
    }
    ProjectVisual visual =
        new ProjectVisual(
            project.getId(),
            ownerId,
            generatedImage.getMimeType(),
            generatedImage.getImageBase64(),
            settingNote,
            aspectRatio,
            generated.modelName(),
            generatedImage.getPromptUsed(),
            now);
    visual.upsertView(generatedImage, true);
    return visual;
  }

  /**
   * Generates all configured concept views using the Gemini image generation service.
   *
   * <p>Iterates over {@code ShedVisualPromptBuilder.geminiViews()}, builds view-specific prompts,
   * generates the initial hero view without a reference image, and passes that hero {@link
   * GeneratedImage} as a visual consistency reference for subsequent views marked {@code
   * usesReferenceImage()}. Each result is wrapped as an ordered {@link ProjectVisualImage}.
   *
   * @param geminiImageService Gemini image client used to render each view
   * @param apiKey decrypted Gemini API key for the user
   * @param project project being visualized
   * @param params parsed shed design parameters
   * @param settingNote optional user-supplied garden setting note
   * @param aspectRatio target image aspect ratio (for example {@code "16:9"})
   * @return {@link GeneratedVisualSet} pairing the model name with the generated views
   */
  static GeneratedVisualSet generateGeminiViews(
      GeminiImageService geminiImageService,
      String apiKey,
      ShedProject project,
      ShedParameters params,
      String settingNote,
      String aspectRatio) {
    List<VisualView> views = ShedVisualPromptBuilder.geminiViews();
    List<ProjectVisualImage> results = new ArrayList<>(views.size());
    GeneratedImage heroReference = null;
    for (int i = 0; i < views.size(); i++) {
      VisualView view = views.get(i);
      String prompt = ShedVisualPromptBuilder.buildViewPrompt(project, params, settingNote, view);
      GeneratedImage generated =
          view.usesReferenceImage() && heroReference != null
              ? geminiImageService.generateImage(apiKey, prompt, aspectRatio, heroReference)
              : geminiImageService.generateImage(apiKey, prompt, aspectRatio);
      if (heroReference == null) {
        heroReference = generated;
      }
      results.add(
          new ProjectVisualImage(
              i,
              view.viewKey(),
              view.label(),
              view.category(),
              generated.mimeType(),
              generated.imageBase64(),
              prompt));
    }
    return new GeneratedVisualSet(heroReference.modelName(), results);
  }

  /**
   * Generates a single concept view using the Gemini image generation service, reusing any stored
   * hero view as a consistency reference when applicable.
   *
   * @param geminiImageService Gemini image client used to render the view
   * @param apiKey decrypted Gemini API key for the user
   * @param project project being visualized
   * @param params parsed shed design parameters
   * @param settingNote optional user-supplied garden setting note
   * @param aspectRatio target image aspect ratio
   * @param view target camera view descriptor
   * @param viewOrder canonical zero-based view order
   * @param existingOpt existing persisted visual record, if any
   * @param resetExisting whether existing views are being cleared by this generation
   * @return {@link GeneratedSingleView} holding model name and generated image entity
   */
  static GeneratedSingleView generateSingleGeminiView(
      GeminiImageService geminiImageService,
      String apiKey,
      ShedProject project,
      ShedParameters params,
      String settingNote,
      String aspectRatio,
      VisualView view,
      int viewOrder,
      Optional<ProjectVisual> existingOpt,
      boolean resetExisting) {
    GeneratedImage reference =
        !resetExisting && view.usesReferenceImage() ? extractHeroReference(existingOpt) : null;
    String prompt =
        ShedVisualPromptBuilder.buildViewPrompt(
            project, params, settingNote, view, reference != null);
    GeneratedImage generated =
        reference != null
            ? geminiImageService.generateImage(apiKey, prompt, aspectRatio, reference)
            : geminiImageService.generateImage(apiKey, prompt, aspectRatio);
    ProjectVisualImage image =
        new ProjectVisualImage(
            viewOrder,
            view.viewKey(),
            view.label(),
            view.category(),
            generated.mimeType(),
            generated.imageBase64(),
            prompt);
    return new GeneratedSingleView(generated.modelName(), null, image);
  }

  private static GeneratedImage extractHeroReference(Optional<ProjectVisual> existingOpt) {
    if (existingOpt.isEmpty()) {
      return null;
    }
    ProjectVisual existing = existingOpt.get();
    return existing.getViews().stream()
        .filter(v -> ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT.equals(v.getViewKey()))
        .findFirst()
        .map(v -> new GeneratedImage(v.getMimeType(), v.getImageBase64(), existing.getModelName()))
        .orElseGet(
            () ->
                new GeneratedImage(
                    existing.getMimeType(), existing.getImageBase64(), existing.getModelName()));
  }

  /**
   * Generates all configured concept views using the local AI image generation service.
   *
   * <p>Iterates over {@code ShedVisualPromptBuilder.geminiViews()} with reference-image mode
   * disabled, derives a deterministic positive integer seed from {@link
   * #deterministicSeedForProject(UUID)}, and calls {@link #generateSingleLocalAiView} for each view
   * to produce an ordered list of {@link ProjectVisualImage} records.
   *
   * @param localAiImageService local AI image generation service
   * @param project project being visualized
   * @param params parsed shed design parameters
   * @param settingNote optional user-supplied garden setting note
   * @param aspectRatio target image aspect ratio
   * @return {@link GeneratedVisualSet} containing the resolved local model name and views
   */
  static GeneratedVisualSet generateLocalAiViews(
      LocalAiImageService localAiImageService,
      ShedProject project,
      ShedParameters params,
      String settingNote,
      String aspectRatio) {
    List<VisualView> views = ShedVisualPromptBuilder.geminiViews();
    List<ProjectVisualImage> results = new ArrayList<>(views.size());
    int seed = deterministicSeedForProject(project.getId());
    String modelName = "";
    for (int i = 0; i < views.size(); i++) {
      GeneratedSingleView generated =
          generateSingleLocalAiView(
              localAiImageService,
              project,
              params,
              settingNote,
              aspectRatio,
              views.get(i),
              i,
              seed);
      if (modelName.isEmpty()) {
        modelName = generated.modelName();
      }
      results.add(generated.view());
    }
    return new GeneratedVisualSet(modelName, results);
  }

  /**
   * Generates a single concept view using LocalAI with either the supplied seed or the project's
   * deterministic positive seed.
   *
   * @param localAiImageService local AI image generation service
   * @param project project being visualized
   * @param params parsed shed design parameters
   * @param settingNote optional user-supplied garden setting note
   * @param aspectRatio target image aspect ratio
   * @param view target camera view descriptor
   * @param viewOrder canonical zero-based view order
   * @param requestedSeed optional positive seed, or {@code null} to derive from project ID
   * @return {@link GeneratedSingleView} holding model name, seed used, and generated image entity
   */
  static GeneratedSingleView generateSingleLocalAiView(
      LocalAiImageService localAiImageService,
      ShedProject project,
      ShedParameters params,
      String settingNote,
      String aspectRatio,
      VisualView view,
      int viewOrder,
      Integer requestedSeed) {
    int seed = requestedSeed != null ? requestedSeed : deterministicSeedForProject(project.getId());
    String prompt =
        ShedVisualPromptBuilder.buildViewPrompt(project, params, settingNote, view, false);
    GeneratedImage generated = localAiImageService.generateImage(prompt, aspectRatio, seed);
    ProjectVisualImage image =
        new ProjectVisualImage(
            viewOrder,
            view.viewKey(),
            view.label(),
            view.category(),
            generated.mimeType(),
            generated.imageBase64(),
            prompt);
    return new GeneratedSingleView(generated.modelName(), seed, image);
  }

  /**
   * Maps a persisted {@link ProjectVisual} entity and its child views to a {@link
   * ProjectVisualDto}.
   *
   * <p>If the entity has no stored child views (legacy single-image records), synthesizes a single
   * {@code "Front Three-Quarter Exterior"} view from the root {@code ProjectVisual} image fields;
   * otherwise sorts child views by {@code viewOrder} and maps each {@link ProjectVisualImage} to a
   * {@link ProjectVisualViewDto}.
   *
   * @param visual persisted project visual entity
   * @return populated {@link ProjectVisualDto} for API responses
   */
  static ProjectVisualDto toDto(ProjectVisual visual) {
    List<ProjectVisualViewDto> viewDtos =
        visual.getViews().isEmpty()
            ? List.of(
                new ProjectVisualViewDto(
                    ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
                    "Front Three-Quarter Exterior",
                    ShedVisualPromptBuilder.CATEGORY_EXTERIOR,
                    visual.getMimeType(),
                    visual.getImageBase64()))
            : visual.getViews().stream()
                .sorted(Comparator.comparingInt(ProjectVisualImage::getViewOrder))
                .map(
                    v ->
                        new ProjectVisualViewDto(
                            v.getViewKey(),
                            v.getViewLabel(),
                            v.getViewCategory(),
                            v.getMimeType(),
                            v.getImageBase64()))
                .toList();
    return new ProjectVisualDto(
        visual.getProjectId(),
        visual.getMimeType(),
        visual.getImageBase64(),
        visual.getSettingNote(),
        visual.getAspectRatio(),
        visual.getModelName(),
        visual.getGeneratedAt(),
        viewDtos);
  }

  record GeneratedVisualSet(String modelName, List<ProjectVisualImage> views) {}

  record GeneratedSingleView(String modelName, Integer seedUsed, ProjectVisualImage view) {}
}
