package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CoachMessageDto;
import java.util.List;

/** Helper methods for building grounded AI Shed Build Coach prompts and parsing replies. */
final class CoachPromptSupport {

  static final String ROLE_USER = "USER";
  static final String ROLE_ASSISTANT = "ASSISTANT";

  private static final int MAX_FALLBACK_HISTORY = 8;
  private static final int INITIAL_CAPACITY = 512;
  private static final String MODEL_OUTPUT_STEP = "model_output";
  private static final String TEXT_CONTENT_TYPE = "text";

  private CoachPromptSupport() {}

  static String buildSystemInstruction(ShedProject project) {
    StringBuilder builder = new StringBuilder(INITIAL_CAPACITY);
    builder
        .append(
            "You are a practical, safety-first UK DIY shed-building coach. "
                + "Answer concisely in plain text using metric units and UK timber/building "
                + "standards (reference England GPDO Class E when relevant to planning questions). "
                + "Base all advice strictly on the shed project below and do not invent "
                + "unstated dimensions.\n\nProject: ")
        .append(project.getName())
        .append("\nDescription: ")
        .append(project.getDescription())
        .append('\n');

    appendParameters(builder, project.getParameters());
    appendMaterials(builder, project.getMaterials());
    appendStages(builder, project.getStages());
    return builder.toString();
  }

  static String buildFallbackPromptWithHistory(List<CoachMessageDto> history, String newQuestion) {
    StringBuilder builder = new StringBuilder(INITIAL_CAPACITY);
    if (history != null && !history.isEmpty()) {
      int startIndex = Math.max(0, history.size() - MAX_FALLBACK_HISTORY);
      builder.append("Previous conversation summary:\n");
      for (int i = startIndex; i < history.size(); i++) {
        CoachMessageDto message = history.get(i);
        String speaker = ROLE_USER.equals(message.role()) ? "User" : "Coach";
        builder.append(speaker).append(": ").append(message.content()).append('\n');
      }
      builder.append('\n');
    }
    builder.append("Current question: ").append(newQuestion);
    return builder.toString();
  }

  static CoachReply parseReply(String responseBody, String modelName, ObjectMapper objectMapper) {
    if (responseBody == null || responseBody.isBlank()) {
      throw new GeminiIntegrationException("Gemini API returned an empty response.");
    }
    try {
      return extractValidatedReply(objectMapper.readTree(responseBody), modelName);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to parse response from the Gemini API.", ex);
    }
  }

  private static CoachReply extractValidatedReply(JsonNode root, String modelName) {
    JsonNode steps = root.path("steps");
    if (!steps.isArray()) {
      throw new GeminiIntegrationException("Gemini API returned no steps for build coach reply.");
    }
    String interactionId = root.path("id").asText("").trim();
    String answerText = extractAnswerText(steps).trim();
    if (answerText.isEmpty()) {
      throw new GeminiIntegrationException(
          "Gemini API returned no text content for build coach reply.");
    }
    return new CoachReply(interactionId, answerText, modelName);
  }

  private static String extractAnswerText(JsonNode steps) {
    StringBuilder textBuilder = new StringBuilder();
    for (JsonNode step : steps) {
      if (!MODEL_OUTPUT_STEP.equals(step.path("type").asText(""))) {
        continue;
      }
      JsonNode content = step.path("content");
      if (!content.isArray()) {
        continue;
      }
      for (JsonNode item : content) {
        if (TEXT_CONTENT_TYPE.equals(item.path("type").asText(""))) {
          textBuilder.append(item.path(TEXT_CONTENT_TYPE).asText(""));
        }
      }
    }
    return textBuilder.toString();
  }

  private static void appendParameters(StringBuilder builder, List<ProjectParameter> parameters) {
    if (parameters.isEmpty()) {
      return;
    }
    builder.append("\nParameters:\n");
    for (ProjectParameter param : parameters) {
      builder.append("- ").append(param.getParamKey()).append(" = ").append(param.getParamValue());
      if (param.getUnit() != null && !param.getUnit().isBlank()) {
        builder.append(' ').append(param.getUnit());
      }
      builder.append('\n');
    }
  }

  private static void appendMaterials(StringBuilder builder, List<MaterialItem> materials) {
    if (materials.isEmpty()) {
      return;
    }
    builder.append("\nMaterials:\n");
    for (MaterialItem item : materials) {
      builder
          .append("- ")
          .append(item.getName())
          .append(": ")
          .append(item.getQuantity())
          .append(' ')
          .append(item.getUnit())
          .append(", £")
          .append(item.getEstimatedCost())
          .append('\n');
    }
  }

  private static void appendStages(StringBuilder builder, List<BuildStage> stages) {
    if (stages.isEmpty()) {
      return;
    }
    builder.append("\nBuild stages:\n");
    for (BuildStage stage : stages) {
      builder
          .append("- Stage ")
          .append(stage.getStageOrder())
          .append(": ")
          .append(stage.getTitle())
          .append('\n');
    }
  }

  record CoachTurnRequest(
      String apiKey, String systemInstruction, String input, String previousInteractionId) {}

  record CoachReply(String interactionId, String answerText, String modelName) {}
}
