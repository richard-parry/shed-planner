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

  /**
   * Builds the system instruction that grounds the AI shed-building coach in a specific project.
   *
   * <p>Use this before starting or continuing a coach conversation so the model answers concisely
   * in UK metric units and references England GPDO Class E only with facts from the saved plan.
   *
   * <p>Internally, it allocates a {@link StringBuilder} and concatenates the coach persona rules,
   * project name and description, and formatted sections for parameters, materials, and build
   * stages via helper appenders.
   *
   * @param project the shed project whose metadata, parameters, materials, and stages ground the
   *     prompt
   * @return the assembled system instruction string
   */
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

  /**
   * Formats a standalone prompt containing recent conversation turns plus the new user question.
   *
   * <p>Used as a fallback when a server-side Gemini interaction chain cannot be resumed via {@code
   * previousInteractionId} and prior context must be replayed inline.
   *
   * <p>Internally, if {@code history} is non-empty, it slices at most the last {@code 8} messages,
   * labels each turn as {@code User:} or {@code Coach:}, and appends the current question at the
   * end.
   *
   * @param history prior coach conversation messages in chronological order, or {@code null}/empty
   * @param newQuestion the user's latest question to append after any history summary
   * @return the combined fallback prompt text
   */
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

  /**
   * Parses and validates a raw Gemini Interactions API JSON response into a {@link CoachReply}.
   *
   * <p>Called by the coach service after receiving the HTTP response body from Gemini so callers
   * receive a structured interaction ID, answer text, and model name.
   *
   * <p>Internally, it rejects {@code null} or blank response bodies, parses the JSON with the
   * supplied {@link ObjectMapper}, delegates validation to {@link #extractValidatedReply}, and
   * wraps JSON parsing failures in a {@link GeminiIntegrationException}.
   *
   * @param responseBody raw JSON string returned by the Gemini Interactions API
   * @param modelName model identifier used for the request, stored on the returned reply
   * @param objectMapper Jackson mapper used to parse {@code responseBody}
   * @return the validated coach reply containing interaction ID, answer text, and model name
   * @throws GeminiIntegrationException if {@code responseBody} is blank, malformed JSON, or lacks
   *     valid reply text
   */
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

  /**
   * Validates the parsed Gemini response tree and extracts the interaction ID and coach reply text.
   *
   * <p>Used internally by {@link #parseReply} to enforce that the response contains a valid {@code
   * steps} array and non-empty model output text.
   *
   * <p>Internally, it verifies {@code root.path("steps")} is an array, trims {@code
   * root.path("id")}, concatenates text parts via {@link #extractAnswerText}, and throws if the
   * resulting answer is empty.
   *
   * @param root parsed JSON root node of the Gemini Interactions API response
   * @param modelName model identifier to attach to the constructed {@link CoachReply}
   * @return a validated {@link CoachReply} record
   * @throws GeminiIntegrationException if {@code steps} is not an array or contains no text content
   */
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

  /**
   * Concatenates all text content fragments emitted across {@code model_output} steps.
   *
   * <p>Used by {@link #extractValidatedReply} to assemble the full plain-text answer when a model
   * response spans multiple steps or content blocks.
   *
   * <p>Internally, it iterates over {@code steps}, skips entries whose {@code type} is not {@code
   * "model_output"} or whose {@code content} is not an array, and appends the {@code text} field of
   * every {@code "text"} content item in order.
   *
   * @param steps JSON array node representing the {@code steps} field of the API response
   * @return concatenated model text, or an empty string if no text blocks were present
   */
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

  /**
   * Appends formatted shed project parameters to the system instruction builder.
   *
   * <p>Used by {@link #buildSystemInstruction} to ground the coach in exact shed dimensions,
   * roof/base choices, and configuration settings.
   *
   * <p>Internally, it returns immediately if {@code parameters} is empty; otherwise it writes a
   * {@code Parameters:} heading and one bullet line per entry with optional unit suffix.
   *
   * @param builder target buffer receiving the formatted parameter lines
   * @param parameters list of project parameters to append
   */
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

  /**
   * Appends formatted bill-of-materials entries to the system instruction builder.
   *
   * <p>Used by {@link #buildSystemInstruction} so the coach can reference actual item names,
   * quantities, units, and GBP cost estimates.
   *
   * <p>Internally, it returns early when {@code materials} is empty; otherwise it writes a {@code
   * Materials:} section listing each item's name, quantity, unit, and {@code £} cost.
   *
   * @param builder target buffer receiving the formatted material lines
   * @param materials list of project material items to append
   */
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

  /**
   * Appends ordered construction stages to the system instruction builder.
   *
   * <p>Used by {@link #buildSystemInstruction} so the coach knows the user's build stage sequence.
   *
   * <p>Internally, it exits early when {@code stages} is empty; otherwise it writes a {@code Build
   * stages:} heading and formats each stage's order number and title as a bullet.
   *
   * @param builder target buffer receiving the formatted build stage lines
   * @param stages list of build stages associated with the project
   */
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
