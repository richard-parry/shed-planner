package com.shedplanner.service.service;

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

  @Transactional(readOnly = true)
  public Optional<ProjectVisualDto> getVisualForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return visualRepository.findByProjectIdAndOwnerId(projectId, ownerId).map(this::toDto);
  }

  @Transactional
  public ProjectVisualDto generateVisualForUser(
      UUID projectId, String ownerId, GenerateVisualRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    String apiKey = geminiSettingsService.requireDecryptedApiKey(ownerId);

    String settingNote =
        request == null || request.settingNote() == null ? "" : request.settingNote().trim();
    String aspectRatio =
        request == null || request.aspectRatio() == null || request.aspectRatio().isBlank()
            ? DEFAULT_ASPECT_RATIO
            : request.aspectRatio().trim();

    ShedParameters params = ShedParameters.fromProject(project);
    String prompt = ShedVisualPromptBuilder.buildPrompt(project, params, settingNote);
    String safeProjectId = projectId.toString().replace("\r", "").replace("\n", "");
    LOGGER.info(
        "Generating concept visual for project {} (aspectRatio={})",
        safeProjectId,
        aspectRatio.replace("\r", " ").replace("\n", " "));
    GeminiImageService.GeneratedImage generated =
        geminiImageService.generateImage(apiKey, prompt, aspectRatio);
    LOGGER.info(
        "Generated concept visual for project {} (model={}, mimeType={})",
        safeProjectId,
        generated.modelName().replace("\r", " ").replace("\n", " "),
        generated.mimeType().replace("\r", " ").replace("\n", " "));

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
