package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonInclude;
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

  /**
   * Generates an image from LocalAI using the default/null deterministic seed.
   *
   * <p>Delegates directly to {@link #generateImage(String, String, Integer)} with a {@code null}
   * seed.
   *
   * @param prompt text prompt describing the image to generate
   * @param aspectRatio requested aspect ratio label (e.g., {@code "4:3"}, {@code "3:2"}, {@code
   *     "1:1"})
   * @return generated image payload containing MIME type, base64 data, and model name
   */
  public GeneratedImage generateImage(String prompt, String aspectRatio) {
    return generateImage(prompt, aspectRatio, null);
  }

  /**
   * Calls the LocalAI {@code /v1/images/generations} endpoint to synthesize a single base64-encoded
   * image.
   *
   * <p>Builds an {@link ImageGenerationRequest} with the configured model, {@code n = 1}, mapped
   * pixel dimensions from {@link #mapAspectRatioToSize(String)}, {@code b64_json} response format,
   * and optional {@code seed}. Adds a Bearer {@code Authorization} header when {@code
   * localAiProperties.apiKey()} is non-blank, parses the JSON response via {@link
   * #parseGeneratedImage(String)}, and maps HTTP or transport errors into {@link
   * LocalAiIntegrationException}.
   *
   * @param prompt text prompt describing the image to generate
   * @param aspectRatio requested aspect ratio label mapped to pixel dimensions
   * @param seed optional random seed for reproducible generation, or {@code null} if unset
   * @return parsed {@link GeneratedImage} containing normalized MIME type, base64 image data, and
   *     model identifier
   * @throws LocalAiIntegrationException if LocalAI returns an HTTP error, invalid payload, or is
   *     unreachable
   */
  public GeneratedImage generateImage(String prompt, String aspectRatio, Integer seed) {
    ImageGenerationRequest request =
        new ImageGenerationRequest(
            localAiProperties.model(),
            prompt,
            1,
            mapAspectRatioToSize(aspectRatio),
            RESPONSE_FORMAT_B64_JSON,
            seed);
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

  /**
   * Maps a human-readable aspect ratio string to a LocalAI pixel dimension specification.
   *
   * <p>Trims {@code aspectRatio} and maps {@code "4:3"} to {@code "1024x768"}, {@code "3:2"} to
   * {@code "960x640"}, {@code "1:1"} to {@code "1024x1024"}, and any null, blank, or unrecognized
   * value to {@code "1024x576"}.
   *
   * @param aspectRatio requested aspect ratio string, possibly {@code null} or blank
   * @return {@code "<width>x<height>"} dimension string expected by LocalAI
   */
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

  /**
   * Logs an HTTP error response from LocalAI and throws a descriptive {@link
   * LocalAiIntegrationException}.
   *
   * <p>Extracts the HTTP status code and any upstream JSON error message via {@link
   * #extractUpstreamErrorMessage(String)}, sanitizes CR/LF characters for safe logging, logs a
   * warning, and always throws {@link LocalAiIntegrationException} wrapping {@code ex}.
   *
   * @param ex HTTP error exception raised by {@link RestClient}
   * @throws LocalAiIntegrationException always thrown with the HTTP status and sanitized upstream
   *     detail
   */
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

  /**
   * Extracts an error message string from a LocalAI JSON error response body.
   *
   * <p>Checks {@code error.message} first and falls back to top-level {@code message}. Returns an
   * empty string when {@code responseBody} is null/blank, unparseable JSON, or lacks both fields.
   *
   * @param responseBody raw HTTP error body returned by LocalAI
   * @return trimmed upstream error message, or empty string if unavailable
   */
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

  /**
   * Parses the LocalAI JSON image generation response into a {@link GeneratedImage}.
   *
   * <p>Verifies {@code responseBody} is non-null and non-blank, parses it into a {@link JsonNode},
   * extracts the first {@code b64_json} entry via {@link #extractBase64Image(JsonNode)}, and
   * converts any optional data-URI prefix via {@link #toGeneratedImage(String)}.
   *
   * @param responseBody raw JSON response body from {@code /v1/images/generations}
   * @return decoded {@link GeneratedImage} record
   * @throws LocalAiIntegrationException if the response is empty, malformed JSON, or lacks image
   *     data
   */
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

  /**
   * Extracts the first {@code b64_json} string from the {@code data} array of a LocalAI response.
   *
   * <p>Validates that {@code root.path("data")} is a non-empty array and that element {@code 0}'s
   * trimmed {@code b64_json} text is non-empty, throwing {@link LocalAiIntegrationException}
   * otherwise.
   *
   * @param root parsed JSON root node of the LocalAI image response
   * @return raw base64 string (possibly prefixed with a {@code data:} URI)
   * @throws LocalAiIntegrationException if {@code data} is missing/empty or {@code b64_json} is
   *     blank
   */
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

  /**
   * Converts a raw {@code b64_json} payload (bare base64 or {@code data:...;base64,...} URI) into a
   * {@link GeneratedImage}.
   *
   * <p>If {@code rawImage} does not start with {@code data:} containing {@code ;base64,}, treats
   * the whole string as raw base64 with {@code image/png}. Otherwise splits out the MIME subtype,
   * validates that the base64 payload after {@code ;base64,} is non-empty, normalizes the MIME type
   * via {@link #normalizeMimeType(String)}, and attaches {@code localAiProperties.model()}.
   *
   * @param rawImage raw base64 payload or data URI extracted from LocalAI
   * @return {@link GeneratedImage} with normalized MIME type and stripped base64 data
   * @throws LocalAiIntegrationException if a data URI contains an empty base64 payload
   */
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

  /**
   * Normalizes and allow-lists an image MIME type extracted from a data URI.
   *
   * <p>Trims and lowercases {@code rawMime}, returning it only if present in {@code
   * ALLOWED_MIME_TYPES} ({@code image/png}, {@code image/jpeg}, {@code image/webp}); otherwise
   * falls back to {@code "image/png"}.
   *
   * @param rawMime raw MIME type string from a data URI, possibly {@code null} or blank
   * @return validated lowercase MIME type string
   */
  private String normalizeMimeType(String rawMime) {
    if (rawMime == null || rawMime.isBlank()) {
      return DEFAULT_MIME_TYPE;
    }
    String normalized = rawMime.trim().toLowerCase(Locale.ROOT);
    return ALLOWED_MIME_TYPES.contains(normalized) ? normalized : DEFAULT_MIME_TYPE;
  }

  /**
   * Replaces CR and LF characters with spaces to prevent log injection.
   *
   * @param value non-null string to sanitize for single-line logging
   * @return string with {@code \r} and {@code \n} replaced by spaces
   */
  private String sanitizeForLog(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record ImageGenerationRequest(
      String model,
      String prompt,
      int n,
      String size,
      @JsonProperty("response_format") String responseFormat,
      Integer seed) {}
}
