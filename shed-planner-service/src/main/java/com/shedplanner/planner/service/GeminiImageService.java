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
import org.springframework.stereotype.Service;

@Service
public class GeminiImageService {

  private static final String OPERATION_NAME = "Gemini image generation";
  private static final String DEFAULT_MIME_TYPE = "image/png";
  private static final String DEFAULT_IMAGE_SIZE = "1K";
  private static final String MODEL_OUTPUT_STEP = "model_output";
  private static final String IMAGE_CONTENT_TYPE = "image";
  private static final Set<String> ALLOWED_MIME_TYPES =
      Set.of("image/png", "image/jpeg", "image/webp");

  private final GeminiInteractionsClient interactionsClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiImageService(
      GeminiInteractionsClient interactionsClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.interactionsClient = interactionsClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  /**
   * Generates a shed visualization image from a text prompt and aspect ratio using Gemini.
   *
   * <p>Used when creating a fresh concept render without an existing reference image.
   *
   * <p>Internally, it delegates to {@link #generateImage(String, String, String, GeneratedImage)}
   * with a {@code null} {@code referenceImage}.
   *
   * @param apiKey user-supplied Gemini API key
   * @param prompt descriptive image generation prompt
   * @param aspectRatio target aspect ratio string (for example {@code "16:9"})
   * @return the generated image containing normalized MIME type, Base64 data, and model name
   */
  public GeneratedImage generateImage(String apiKey, String prompt, String aspectRatio) {
    return generateImage(apiKey, prompt, aspectRatio, null);
  }

  /**
   * Generates a shed visualization image from a prompt, aspect ratio, and optional reference image.
   *
   * <p>Used both for initial text-to-image renders and for image-conditioned refinements where a
   * schematic or prior render guides the output.
   *
   * <p>Internally, it constructs an {@link ImageFormat} fixed at {@code "1K"} resolution, builds
   * either a plain {@link InteractionRequest} or a {@link MultimodalInteractionRequest} with text
   * and Base64 image input parts, posts via {@link GeminiInteractionsClient#postInteraction}, and
   * extracts the resulting image via {@link #parseGeneratedImage}.
   *
   * @param apiKey user-supplied Gemini API key
   * @param prompt descriptive generation or editing prompt
   * @param aspectRatio target aspect ratio string passed in {@code response_format}
   * @param referenceImage optional reference image to condition generation, or {@code null}
   * @return the generated image payload with MIME type, Base64 image bytes, and model name
   */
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
    String responseBody = interactionsClient.postInteraction(apiKey, request, OPERATION_NAME);
    return parseGeneratedImage(responseBody);
  }

  /**
   * Parses the raw Gemini Interactions API JSON response and extracts the generated image.
   *
   * <p>Used by {@link #generateImage(String, String, String, GeneratedImage)} to turn the HTTP
   * response body into a validated {@link GeneratedImage}.
   *
   * <p>Internally, it rejects {@code null} or blank bodies, reads the {@code steps} node using
   * {@link ObjectMapper}, delegates to {@link #extractLastImage}, and throws {@link
   * GeminiIntegrationException} if parsing fails or no image content is found.
   *
   * @param responseBody raw JSON response body from the Gemini Interactions API
   * @return the extracted {@link GeneratedImage}
   * @throws GeminiIntegrationException if {@code responseBody} is empty, invalid JSON, or missing
   *     an image output part
   */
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

  /**
   * Scans all interaction steps and returns the last image emitted by the model.
   *
   * <p>Used by {@link #parseGeneratedImage} so multi-step generations (such as intermediate tool or
   * draft steps) yield the final produced image.
   *
   * <p>Internally, it verifies {@code steps} is a JSON array, iterates sequentially over each step
   * calling {@link #findLastImageInStep}, and retains the most recent non-empty match.
   *
   * @param steps JSON {@code steps} array node from the Interactions response
   * @return an {@link Optional} containing the last found image, or empty if none exist
   */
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

  /**
   * Extracts the last valid image content block within a single {@code model_output} step.
   *
   * <p>Used by {@link #extractLastImage} to inspect one step's {@code content} array.
   *
   * <p>Internally, it filters for steps whose {@code type} equals {@code "model_output"} with an
   * array {@code content} field, converts each item via {@link #toImage}, and returns the final
   * valid image found in that step.
   *
   * @param step JSON node representing a single entry in the response {@code steps} array
   * @return an {@link Optional} containing the last image in {@code step}, or empty if none match
   */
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

  /**
   * Converts a single content-item JSON node into a {@link GeneratedImage} if it contains image
   * data.
   *
   * <p>Used by {@link #findLastImageInStep} to validate and decode each content block.
   *
   * <p>Internally, it checks that {@code type} is {@code "image"} and {@code data} is non-blank,
   * normalizes {@code mime_type} via {@link #normalizeMimeType}, and constructs a {@link
   * GeneratedImage} tagged with {@code geminiProperties.model()}.
   *
   * @param item JSON content item inside a {@code model_output} step
   * @return an {@link Optional} with the constructed {@link GeneratedImage}, or empty if not a
   *     valid image block
   */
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

  /**
   * Normalizes an upstream image MIME type against the supported allow-list.
   *
   * <p>Used by {@link #toImage} to ensure returned images always carry a safe, supported media
   * type.
   *
   * <p>Internally, it trims and lowercases {@code rawMime}, returning it if present in {@code
   * ALLOWED_MIME_TYPES} ({@code image/png}, {@code image/jpeg}, {@code image/webp}) and otherwise
   * falling back to {@code "image/png"}.
   *
   * @param rawMime raw MIME type string from the Gemini response, or {@code null}/blank
   * @return normalized allow-listed image MIME type
   */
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
