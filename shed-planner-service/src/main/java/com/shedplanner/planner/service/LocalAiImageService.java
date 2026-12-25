package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.LocalAiProperties;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class LocalAiImageService {

  private static final Logger LOGGER = LoggerFactory.getLogger(LocalAiImageService.class);
  private static final String DEFAULT_MIME_TYPE = "image/png";
  private static final String DEFAULT_SIZE = "1024x576";
  private static final String RESPONSE_FORMAT_B64_JSON = "b64_json";
  private static final String DATA_URI_PREFIX = "data:";
  private static final String BASE64_MARKER = ";base64,";
  private static final Set<String> ALLOWED_MIME_TYPES =
      Set.of("image/png", "image/jpeg", "image/webp");

  private final RestClient localAiRestClient;
  private final LocalAiProperties localAiProperties;
  private final ObjectMapper objectMapper;

  public LocalAiImageService(
      @Qualifier("localAiRestClient") RestClient localAiRestClient,
      LocalAiProperties localAiProperties,
      ObjectMapper objectMapper) {
    this.localAiRestClient = localAiRestClient;
    this.localAiProperties = localAiProperties;
    this.objectMapper = objectMapper;
  }

  public GeneratedImage generateImage(String prompt, String aspectRatio) {
    ImageGenerationRequest request =
        new ImageGenerationRequest(
            localAiProperties.model(),
            prompt,
            1,
            mapAspectRatioToSize(aspectRatio),
            RESPONSE_FORMAT_B64_JSON);
    try {
      RestClient.RequestBodySpec requestSpec =
          localAiRestClient
              .post()
              .uri("/v1/images/generations")
              .contentType(MediaType.APPLICATION_JSON);
      String apiKey = localAiProperties.apiKey();
      if (apiKey != null && !apiKey.isBlank()) {
        requestSpec = requestSpec.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey.trim());
      }
      String responseBody = requestSpec.body(request).retrieve().body(String.class);
      return parseGeneratedImage(responseBody);
    } catch (RestClientResponseException ex) {
      throwMappedResponseException(ex);
      throw new LocalAiIntegrationException("LocalAI image generation failed.", ex);
    } catch (RestClientException ex) {
      LOGGER.warn("LocalAI image generation call failed: {}", ex.getClass().getSimpleName());
      throw new LocalAiIntegrationException(
          "Unable to communicate with LocalAI at "
              + localAiProperties.baseUrl()
              + ". Ensure the LocalAI Docker container is running and the model is loaded, or"
              + " configure a Gemini API key in settings.",
          ex);
    }
  }

  private String mapAspectRatioToSize(String aspectRatio) {
    if (aspectRatio == null || aspectRatio.isBlank()) {
      return DEFAULT_SIZE;
    }
    return switch (aspectRatio.trim()) {
      case "4:3" -> "1024x768";
      case "3:2" -> "960x640";
      case "1:1" -> "1024x1024";
      default -> DEFAULT_SIZE;
    };
  }

  private void throwMappedResponseException(RestClientResponseException ex) {
    int status = ex.getStatusCode().value();
    String upstreamMessage =
        sanitizeForLog(extractUpstreamErrorMessage(ex.getResponseBodyAsString()));
    if (upstreamMessage.isEmpty()) {
      LOGGER.warn("LocalAI image generation returned HTTP {}", status);
      throw new LocalAiIntegrationException(
          "LocalAI image generation failed (HTTP " + status + ")", ex);
    }
    LOGGER.warn("LocalAI image generation returned HTTP {}: {}", status, upstreamMessage);
    throw new LocalAiIntegrationException(
        "LocalAI image generation failed (HTTP " + status + "): " + upstreamMessage, ex);
  }

  private String extractUpstreamErrorMessage(String responseBody) {
    if (responseBody == null || responseBody.isBlank()) {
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
      throw new LocalAiIntegrationException("LocalAI returned an empty response.");
    }
    try {
      String rawImage = extractBase64Image(objectMapper.readTree(responseBody));
      return toGeneratedImage(rawImage);
    } catch (JsonProcessingException ex) {
      throw new LocalAiIntegrationException("Unable to parse response from LocalAI.", ex);
    }
  }

  private String extractBase64Image(JsonNode root) {
    JsonNode data = root.path("data");
    if (!data.isArray() || data.isEmpty()) {
      throw new LocalAiIntegrationException(
          "LocalAI returned no image content. Please ensure the model is loaded and try again.");
    }
    String rawImage = data.get(0).path("b64_json").asText("").trim();
    if (rawImage.isEmpty()) {
      throw new LocalAiIntegrationException(
          "LocalAI returned no base64 image content. Please try again.");
    }
    return rawImage;
  }

  private GeneratedImage toGeneratedImage(String rawImage) {
    int markerIndex = rawImage.indexOf(BASE64_MARKER);
    if (!rawImage.startsWith(DATA_URI_PREFIX) || markerIndex <= DATA_URI_PREFIX.length()) {
      return new GeneratedImage(DEFAULT_MIME_TYPE, rawImage, localAiProperties.model());
    }
    String base64 = rawImage.substring(markerIndex + BASE64_MARKER.length()).trim();
    if (base64.isEmpty()) {
      throw new LocalAiIntegrationException(
          "LocalAI returned no base64 image content. Please try again.");
    }
    String rawMime = rawImage.substring(DATA_URI_PREFIX.length(), markerIndex);
    return new GeneratedImage(normalizeMimeType(rawMime), base64, localAiProperties.model());
  }

  private String normalizeMimeType(String rawMime) {
    if (rawMime == null || rawMime.isBlank()) {
      return DEFAULT_MIME_TYPE;
    }
    String normalized = rawMime.trim().toLowerCase(Locale.ROOT);
    return ALLOWED_MIME_TYPES.contains(normalized) ? normalized : DEFAULT_MIME_TYPE;
  }

  private String sanitizeForLog(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }

  record ImageGenerationRequest(
      String model,
      String prompt,
      int n,
      String size,
      @JsonProperty("response_format") String responseFormat) {}
}
