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

  /**
   * Runs a Google Search-grounded UK material price check for a shed project via Gemini.
   *
   * <p>Called by the price-check workflow to fetch current regional merchant pricing and grounded
   * source links for the project's bill of materials.
   *
   * <p>Internally, it builds a {@link PriceCheckInteractionRequest} with the configured text model,
   * system/user prompts from {@link PriceCheckPromptSupport}, the {@code google_search} tool, and a
   * strict {@code application/json} response schema, posts it through {@link
   * GeminiInteractionsClient#postInteraction}, and parses the response with {@link
   * PriceCheckResponseParser#parse}.
   *
   * @param apiKey user-supplied Gemini API key
   * @param project saved shed project whose materials are priced
   * @param region UK region or postcode area used to localize merchant price lookups
   * @return grounded price-check result with per-material estimates and source citations
   */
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
