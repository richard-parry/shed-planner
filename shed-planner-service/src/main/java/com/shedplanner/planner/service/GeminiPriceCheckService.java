package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.service.PriceCheckPromptSupport.GroundedPriceCheckResult;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class GeminiPriceCheckService {

  private static final String OPERATION_NAME = "Gemini material price check";
  private static final String GOOGLE_SEARCH_TOOL = "google_search";
  private static final String TEXT_FORMAT_TYPE = "text";

  private final GeminiInteractionsClient interactionsClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiPriceCheckService(
      GeminiInteractionsClient interactionsClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.interactionsClient = interactionsClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  public GroundedPriceCheckResult checkMaterialPrices(
      String apiKey, ShedProject project, String region) {
    String model = geminiProperties.textModel();
    PriceCheckInteractionRequest request =
        new PriceCheckInteractionRequest(
            model,
            PriceCheckPromptSupport.buildSystemInstruction(),
            PriceCheckPromptSupport.buildUserPrompt(project, region),
            List.of(new ToolConfig(GOOGLE_SEARCH_TOOL)),
            new JsonResponseFormat(
                TEXT_FORMAT_TYPE,
                MediaType.APPLICATION_JSON_VALUE,
                PriceCheckPromptSupport.buildResponseSchema()));
    String responseBody = interactionsClient.postInteraction(apiKey, request, OPERATION_NAME);
    return PriceCheckResponseParser.parse(
        responseBody, project.getMaterials(), model, objectMapper);
  }

  record ToolConfig(String type) {}

  record JsonResponseFormat(
      String type, @JsonProperty("mime_type") String mimeType, Map<String, Object> schema) {}

  record PriceCheckInteractionRequest(
      String model,
      @JsonProperty("system_instruction") String systemInstruction,
      String input,
      List<ToolConfig> tools,
      @JsonProperty("response_format") JsonResponseFormat responseFormat) {}
}
