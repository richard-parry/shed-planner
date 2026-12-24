package com.shedplanner.service.service;

import com.shedplanner.service.config.LocalAiProperties;
import com.shedplanner.service.domain.ProjectVisual;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.dto.GenerateVisualRequest;
import com.shedplanner.service.dto.ProjectVisualDto;
import com.shedplanner.service.repository.ProjectVisualRepository;
import com.shedplanner.service.repository.ShedProjectRepository;
import java.time.Instant;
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
  private final LocalAiProperties localAiProperties;

  @Transactional(readOnly = true)
  public Optional<ProjectVisualDto> getVisualForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return visualRepository.findByProjectIdAndOwnerId(projectId, ownerId).map(this::toDto);
  }

  @Transactional
  public ProjectVisualDto generateVisualForUser(
      UUID projectId, String ownerId, GenerateVisualRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    Optional<String> apiKey = geminiSettingsService.findDecryptedApiKey(ownerId);
    if (apiKey.isEmpty() && !localAiProperties.enabled()) {
      throw new GeminiKeyNotConfiguredException(
          "No Gemini API key configured for your account. Add your key in Gemini API Key settings"
              + " or enable the LocalAI fallback.");
    }

    String settingNote = resolveSettingNote(request);
    String aspectRatio = resolveAspectRatio(request);

    ShedParameters params = ShedParameters.fromProject(project);
    String prompt = ShedVisualPromptBuilder.buildPrompt(project, params, settingNote);
    String safeProjectId = sanitize(projectId.toString());
    String provider = apiKey.isPresent() ? "Gemini" : "LocalAI";
    LOGGER.info(
        "Generating concept visual for project {} using {} (aspectRatio={})",
        safeProjectId,
        provider,
        sanitize(aspectRatio));
    GeneratedImage generated = generateWithProvider(apiKey, prompt, aspectRatio);
    LOGGER.info(
        "Generated concept visual for project {} using {} (model={}, mimeType={})",
        safeProjectId,
        provider,
        sanitize(generated.modelName()),
        sanitize(generated.mimeType()));

    ProjectVisual visual =
        new ProjectVisual(
            project.getId(),
            ownerId,
            generated.mimeType(),
            generated.imageBase64(),
            settingNote,
            aspectRatio,
            generated.modelName(),
            prompt,
            Instant.now());
    ProjectVisual saved = visualRepository.save(visual);
    return toDto(saved);
  }

  private GeneratedImage generateWithProvider(
      Optional<String> apiKey, String prompt, String aspectRatio) {
    return apiKey
        .map(key -> geminiImageService.generateImage(key, prompt, aspectRatio))
        .orElseGet(() -> localAiImageService.generateImage(prompt, aspectRatio));
  }

  private String resolveSettingNote(GenerateVisualRequest request) {
    if (request == null || request.settingNote() == null) {
      return "";
    }
    return request.settingNote().trim();
  }

  private String resolveAspectRatio(GenerateVisualRequest request) {
    if (request == null || request.aspectRatio() == null || request.aspectRatio().isBlank()) {
      return DEFAULT_ASPECT_RATIO;
    }
    return request.aspectRatio().trim();
  }

  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }

  @Transactional
  public void deleteVisualForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    visualRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .ifPresent(visualRepository::delete);
  }

  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  private ProjectVisualDto toDto(ProjectVisual visual) {
    return new ProjectVisualDto(
        visual.getProjectId(),
        visual.getMimeType(),
        visual.getImageBase64(),
        visual.getSettingNote(),
        visual.getAspectRatio(),
        visual.getModelName(),
        visual.getGeneratedAt());
  }
}
