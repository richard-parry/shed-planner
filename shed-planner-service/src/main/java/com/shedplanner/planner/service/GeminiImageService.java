package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class GeminiImageService {

  private static final Logger LOGGER = LoggerFactory.getLogger(GeminiImageService.class);
  private static final String DEFAULT_MIME_TYPE = "image/png";
  private static final String DEFAULT_IMAGE_SIZE = "1K";
  private static final String API_KEY_HEADER = "x-goog-api-key";
  private static final String API_REVISION_HEADER = "Api-Revision";
  private static final String MODEL_OUTPUT_STEP = "model_output";
  private static final String IMAGE_CONTENT_TYPE = "image";
  private static final int STATUS_UNAUTHORIZED = 401;
  private static final int STATUS_FORBIDDEN = 403;
  private static final int STATUS_TOO_MANY_REQUESTS = 429;
  private static final Set<String> ALLOWED_MIME_TYPES =
      Set.of("image/png", "image/jpeg", "image/webp");

  private final RestClient geminiRestClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiImageService(
      @Qualifier("geminiRestClient") RestClient geminiRestClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.geminiRestClient = geminiRestClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  public GeneratedImage generateImage(String apiKey, String prompt, String aspectRatio) {
    return generateImage(apiKey, prompt, aspectRatio, null);
  }

  public GeneratedImage generateImage(
      String apiKey, String prompt, String aspectRatio, GeneratedImage referenceImage) {
    ImageFormat imageFormat = new ImageFormat(IMAGE_CONTENT_TYPE, aspectRatio, DEFAULT_IMAGE_SIZE);
    Object request =
        referenceImage == null
            ? new InteractionRequest(geminiProperties.model(), prompt, imageFormat)
            : new MultimodalInteractionRequest(
                geminiProperties.model(),
                List.of(
                    new TextInputPart("text", prompt),
                    new ImageInputPart(
                        IMAGE_CONTENT_TYPE,
                        referenceImage.mimeType(),
                        referenceImage.imageBase64())),
                imageFormat);
    try {
      String responseBody =
          geminiRestClient
              .post()
              .uri("/interactions")
              .header(API_KEY_HEADER, apiKey)
              .header(API_REVISION_HEADER, geminiProperties.apiRevision())
              .contentType(MediaType.APPLICATION_JSON)
              .body(request)
              .retrieve()
              .body(String.class);
      return parseGeneratedImage(responseBody);
    } catch (RestClientResponseException ex) {
      throwMappedResponseException(ex);
      throw new GeminiIntegrationException("Gemini image generation failed.", ex);
    } catch (RestClientException ex) {
      LOGGER.warn("Gemini Interactions API call failed: {}", ex.getClass().getSimpleName());
      throw new GeminiIntegrationException(
          "Unable to communicate with the Gemini API. Please try again later.", ex);
    }
  }

  private void throwMappedResponseException(RestClientResponseException ex) {
    int status = ex.getStatusCode().value();
    String upstreamMessage =
        extractUpstreamErrorMessage(ex.getResponseBodyAsString())
            .replace("\r", " ")
            .replace("\n", " ");
    logUpstreamError(status, upstreamMessage);
    String sentenceEnd = upstreamMessage.isEmpty() ? "." : ": " + upstreamMessage;
    if (status == STATUS_UNAUTHORIZED || status == STATUS_FORBIDDEN) {
      throw new GeminiInvalidKeyException(
          "Your Gemini API key was rejected by Google. Please verify your key in Gemini API Key"
              + " settings"
              + sentenceEnd,
          ex);
    }
    if (status == STATUS_TOO_MANY_REQUESTS) {
      throw new GeminiRateLimitException(
          "Gemini API rate limit or quota exceeded. Please wait and try again" + sentenceEnd, ex);
    }
    String detailSuffix = upstreamMessage.isEmpty() ? "" : ": " + upstreamMessage;
    throw new GeminiIntegrationException(
        "Gemini image generation failed (HTTP " + status + ")" + detailSuffix, ex);
  }

  private void logUpstreamError(int status, String upstreamMessage) {
    if (upstreamMessage.isEmpty()) {
      LOGGER.warn("Gemini Interactions API returned HTTP {}", status);
      return;
    }
    LOGGER.warn(
        "Gemini Interactions API returned HTTP {}: {}",
        status,
        upstreamMessage.replace("\r", " ").replace("\n", " "));
  }

  private String extractUpstreamErrorMessage(String responseBody) {
    if (responseBody.isBlank()) {
      return "";
    }
    try {
      JsonNode root = objectMapper.readTree(responseBody);
      String nested = root.path("error").path("message").asText("").trim();
      if (!nested.isEmpty()) {
        return nested;
      }
      return root.path("message").asText("").trim();
    } catch (JsonProcessingException parseEx) {
      return "";
    }
  }

  private GeneratedImage parseGeneratedImage(String responseBody) {
    if (responseBody == null || responseBody.isBlank()) {
      throw new GeminiIntegrationException("Gemini API returned an empty response.");
    }
    try {
      JsonNode steps = objectMapper.readTree(responseBody).path("steps");
      return extractLastImage(steps)
          .orElseThrow(
              () ->
                  new GeminiIntegrationException(
                      "Gemini API returned no image content. Please try again."));
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to parse response from the Gemini API.", ex);
    }
  }

  private Optional<GeneratedImage> extractLastImage(JsonNode steps) {
    if (!steps.isArray()) {
      return Optional.empty();
    }
    GeneratedImage latest = null;
    for (JsonNode step : steps) {
      Optional<GeneratedImage> candidate = findLastImageInStep(step);
      if (candidate.isPresent()) {
        latest = candidate.get();
      }
    }
    return Optional.ofNullable(latest);
  }

  private Optional<GeneratedImage> findLastImageInStep(JsonNode step) {
    if (!MODEL_OUTPUT_STEP.equals(step.path("type").asText())) {
      return Optional.empty();
    }
    JsonNode content = step.path("content");
    if (!content.isArray()) {
      return Optional.empty();
    }
    GeneratedImage latest = null;
    for (JsonNode item : content) {
      Optional<GeneratedImage> candidate = toImage(item);
      if (candidate.isPresent()) {
        latest = candidate.get();
      }
    }
    return Optional.ofNullable(latest);
  }

  private Optional<GeneratedImage> toImage(JsonNode item) {
    if (!IMAGE_CONTENT_TYPE.equals(item.path("type").asText())) {
      return Optional.empty();
    }
    String data = item.path("data").asText("");
    if (data.isBlank()) {
      return Optional.empty();
    }
    String mimeType = normalizeMimeType(item.path("mime_type").asText(""));
    return Optional.of(new GeneratedImage(mimeType, data, geminiProperties.model()));
  }

  private String normalizeMimeType(String rawMime) {
    if (rawMime == null || rawMime.isBlank()) {
      return DEFAULT_MIME_TYPE;
    }
    String normalized = rawMime.trim().toLowerCase(Locale.ROOT);
    return ALLOWED_MIME_TYPES.contains(normalized) ? normalized : DEFAULT_MIME_TYPE;
  }

  record ImageFormat(
      String type,
      @JsonProperty("aspect_ratio") String aspectRatio,
      @JsonProperty("image_size") String imageSize) {}

  sealed interface InputContent permits TextInputPart, ImageInputPart {}

  record TextInputPart(String type, String text) implements InputContent {}

  record ImageInputPart(String type, @JsonProperty("mime_type") String mimeType, String data)
      implements InputContent {}

  record InteractionRequest(
      String model, String input, @JsonProperty("response_format") ImageFormat responseFormat) {}

  record MultimodalInteractionRequest(
      String model,
      List<InputContent> input,
      @JsonProperty("response_format") ImageFormat responseFormat) {}
}
