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
