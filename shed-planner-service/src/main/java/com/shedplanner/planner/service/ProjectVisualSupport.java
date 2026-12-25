package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ProjectVisualImage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.dto.ProjectVisualViewDto;
import com.shedplanner.planner.service.ShedVisualPromptBuilder.VisualView;
import java.util.ArrayList;
import java.util.List;

/** Helper methods for multi-angle visual generation and DTO mapping. */
final class ProjectVisualSupport {

  private ProjectVisualSupport() {}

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

  static GeneratedVisualSet generateLocalAiView(
      LocalAiImageService localAiImageService,
      ShedProject project,
      ShedParameters params,
      String settingNote,
      String aspectRatio) {
    VisualView heroView = ShedVisualPromptBuilder.geminiViews().get(0);
    String prompt = ShedVisualPromptBuilder.buildViewPrompt(project, params, settingNote, heroView);
    GeneratedImage generated = localAiImageService.generateImage(prompt, aspectRatio);
    return new GeneratedVisualSet(
        generated.modelName(),
        List.of(
            new ProjectVisualImage(
                0,
                heroView.viewKey(),
                heroView.label(),
                heroView.category(),
                generated.mimeType(),
                generated.imageBase64(),
                prompt)));
  }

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
}
