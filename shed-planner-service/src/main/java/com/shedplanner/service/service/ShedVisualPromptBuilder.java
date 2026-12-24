package com.shedplanner.service.service;

import com.shedplanner.service.domain.ShedProject;
import java.util.Locale;

public final class ShedVisualPromptBuilder {

  private static final String DEFAULT_SETTING =
      "a neat British back garden with green lawn, subtle flower beds, and soft natural daylight";

  private ShedVisualPromptBuilder() {}

  public static String buildPrompt(ShedProject project, ShedParameters params, String settingNote) {
    String setting =
        settingNote == null || settingNote.isBlank() ? DEFAULT_SETTING : settingNote.trim();
    String description = project.getDescription() == null ? "" : project.getDescription().trim();
    String dimensions =
        String.format(
            Locale.ROOT,
            "%.1fm wide by %.1fm deep by %.1fm high",
            params.widthMeters(),
            params.lengthMeters(),
            params.heightMeters());

    StringBuilder prompt = new StringBuilder(512);
    prompt
        .append("A photorealistic architectural photograph of a newly built garden shed named \"")
        .append(project.getName())
        .append("\" (")
        .append(dimensions)
        .append("). ");
    if (!description.isEmpty()) {
      prompt.append("Design summary: ").append(description).append(". ");
    }
    prompt
        .append("Structure: ")
        .append(params.roofType())
        .append(", ")
        .append(params.cladding())
        .append(" wall cladding, ")
        .append(params.roofingMaterial())
        .append(" roof covering, resting on a ")
        .append(params.baseMaterial())
        .append(" base. Setting: ")
        .append(setting)
        .append(
            ". Composition: three-quarter exterior view clearly showing the front entrance door"
                + " and side elevation, natural lighting, realistic timber and material textures,"
                + " high resolution, no text, no labels, no dimension lines, and no watermarks.");
    return prompt.toString();
  }
}
