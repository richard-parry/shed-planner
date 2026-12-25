package com.shedplanner.planner.service;

import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ProjectVisualImage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.repository.ProjectVisualRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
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
  private final LocalAiProperties localAiProperties;

  @Transactional(readOnly = true)
  public Optional<ProjectVisualDto> getVisualForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return visualRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .map(ProjectVisualSupport::toDto);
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
    String safeProjectId = sanitize(projectId.toString());
    String provider = apiKey.isPresent() ? "Gemini" : "LocalAI";
    LOGGER.info(
        "Generating concept visual(s) for project {} using {} (aspectRatio={})",
        safeProjectId,
        provider,
        sanitize(aspectRatio));

    GeneratedVisualSet generatedSet =
        apiKey
            .map(
                key ->
                    ProjectVisualSupport.generateGeminiViews(
                        geminiImageService, key, project, params, settingNote, aspectRatio))
            .orElseGet(
                () ->
                    ProjectVisualSupport.generateLocalAiView(
                        localAiImageService, project, params, settingNote, aspectRatio));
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

  private String resolveSettingNote(GenerateVisualRequest request) {
    return request == null || request.settingNote() == null ? "" : request.settingNote().trim();
  }

  private String resolveAspectRatio(GenerateVisualRequest request) {
    return request == null || request.aspectRatio() == null || request.aspectRatio().isBlank()
        ? DEFAULT_ASPECT_RATIO
        : request.aspectRatio().trim();
  }

  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
