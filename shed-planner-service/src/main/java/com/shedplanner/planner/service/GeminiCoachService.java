package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import com.shedplanner.planner.service.CoachPromptSupport.CoachTurnRequest;
import org.springframework.stereotype.Service;

@Service
public class GeminiCoachService {

  private static final String OPERATION_NAME = "Gemini build coach request";

  private final GeminiInteractionsClient interactionsClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiCoachService(
      GeminiInteractionsClient interactionsClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.interactionsClient = interactionsClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  /**
   * Sends a single turn to the Gemini Build Coach via the Interactions API and returns the parsed
   * reply.
   *
   * <p>Called by the build coach orchestrator to answer a user's shed-building question while
   * optionally chaining onto an earlier server-side interaction.
   *
   * <p>Internally, it selects {@code geminiProperties.textModel()}, normalizes {@code
   * previousInteractionId}, builds a stored {@link CoachInteractionRequest}, posts to {@link
   * GeminiInteractionsClient#postInteraction} with expired-interaction detection enabled when a
   * previous ID is present, and parses the response via {@link CoachPromptSupport#parseReply}.
   *
   * @param turn request payload containing API key, system instruction, user input, and optional
   *     previous interaction ID
   * @return the validated {@link CoachReply} containing the new interaction ID, answer text, and
   *     model name
   */
  public CoachReply askCoach(CoachTurnRequest turn) {
    String model = geminiProperties.textModel();
    String effectivePrevId = normalizePrevId(turn.previousInteractionId());
    CoachInteractionRequest request =
        new CoachInteractionRequest(
            model, turn.systemInstruction(), turn.input(), effectivePrevId, true);
    String responseBody =
        interactionsClient.postInteraction(
            turn.apiKey(), request, OPERATION_NAME, effectivePrevId != null);
    return CoachPromptSupport.parseReply(responseBody, model, objectMapper);
  }

  /**
   * Trims a previous interaction ID and converts null or blank values to {@code null}.
   *
   * <p>Used by {@link #askCoach} so Jackson {@code NON_NULL} serialization omits {@code
   * previous_interaction_id} on initial turns or fallback retries.
   *
   * <p>Internally, it checks {@code previousInteractionId == null ||
   * previousInteractionId.isBlank()} and otherwise returns the trimmed string.
   *
   * @param previousInteractionId raw interaction ID from persisted conversation state, or {@code
   *     null}
   * @return trimmed non-blank interaction ID, or {@code null}
   */
  private String normalizePrevId(String previousInteractionId) {
    return previousInteractionId == null || previousInteractionId.isBlank()
        ? null
        : previousInteractionId.trim();
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record CoachInteractionRequest(
      String model,
      @JsonProperty("system_instruction") String systemInstruction,
      String input,
      @JsonProperty("previous_interaction_id") String previousInteractionId,
      boolean store) {}
}
