package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.GenerateVisualViewRequest;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.ProjectVisualViewDto;
import com.shedplanner.jsf.web.ProjectVisualBean.VisualGalleryItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Pure helper converting project visual DTOs into safe gallery items and parsing IDs. */
final class VisualGallerySupport {

  static final List<String> VISUAL_VIEW_KEYS =
      List.of(
          "exterior_front_angle",
          "exterior_rear_side",
          "interior_from_door",
          "interior_toward_door");
  private static final Set<String> ALLOWED_MIME_TYPES =
      Set.of("image/png", "image/jpeg", "image/webp");

  private VisualGallerySupport() {}

  /**
   * Derives a strictly positive deterministic integer seed from a project UUID.
   *
   * @param projectId project identifier
   * @return positive seed integer ({@code >= 1})
   */
  static int deterministicSeedForProject(UUID projectId) {
    int raw = (int) (projectId.getMostSignificantBits() & 0x7FFFFFFFL);
    return raw == 0 ? 1 : raw;
  }

  /**
   * Generates concept visuals for a project using sequential per-view calls with a shared seed when
   * LocalAI is active, or the single bulk endpoint for Gemini.
   *
   * @param client backend visual service client
   * @param token JWT bearer token for the authenticated user
   * @param projectId target project UUID
   * @param request base visual generation parameters
   * @param onViewCompleted optional callback receiving each intermediate {@link ProjectVisualDto}
   * @return final {@link ProjectVisualDto} containing all generated views
   */
  static ProjectVisualDto generateProjectVisual(
      GeminiServiceClient client,
      String token,
      UUID projectId,
      GenerateVisualRequest request,
      Consumer<ProjectVisualDto> onViewCompleted) {
    String settingNote = request == null ? "" : request.settingNote();
    String aspectRatio = request == null ? "16:9" : request.aspectRatio();
    String providerOverride = request == null ? null : request.providerOverride();
    if (!isLocalAiActive(client, token, providerOverride)) {
      return client.generateProjectVisual(token, projectId, request);
    }
    int seed = deterministicSeedForProject(projectId);
    GenerateVisualViewRequest firstRequest =
        new GenerateVisualViewRequest(settingNote, aspectRatio, seed, true, providerOverride);
    GenerateVisualViewRequest followUpRequest =
        new GenerateVisualViewRequest(settingNote, aspectRatio, seed, false, providerOverride);
    ProjectVisualDto latest = null;
    for (int i = 0; i < VISUAL_VIEW_KEYS.size(); i++) {
      String viewKey = VISUAL_VIEW_KEYS.get(i);
      GenerateVisualViewRequest viewRequest = i == 0 ? firstRequest : followUpRequest;
      latest = client.generateProjectVisualView(token, projectId, viewKey, viewRequest);
      if (onViewCompleted != null && latest != null) {
        onViewCompleted.accept(latest);
      }
    }
    return latest;
  }

  private static boolean isLocalAiActive(
      GeminiServiceClient client, String token, String providerOverride) {
    if (providerOverride != null && !providerOverride.isBlank()) {
      String normalized = AiProviderUiSupport.toAsciiUpper(providerOverride);
      if (AiProviderUiSupport.PREF_LOCALAI.equals(normalized)) {
        return true;
      }
      if (AiProviderUiSupport.PREF_GEMINI.equals(normalized)) {
        return false;
      }
    }
    try {
      GeminiKeyStatusDto status = client.getKeyStatus(token);
      return status != null && AiProviderUiSupport.isUsingLocalAi(status);
    } catch (RemoteServiceException ex) {
      return false;
    }
  }

  /**
   * Converts a project visual DTO into renderable gallery items for the visual concept gallery.
   *
   * <p>Returns an empty list if {@code current} is {@code null}. Uses {@link #mapViews(List)} when
   * {@code current.views()} is non-empty; otherwise attempts to build a single fallback {@code
   * "exterior_front_angle"} item from the top-level MIME type and Base64 image payload via {@link
   * #toAllowedDataUri(String, String)}.
   *
   * @param current project visual payload from the backend, may be {@code null}
   * @return immutable list of safe gallery items, or an empty list if none are valid
   */
  static List<VisualGalleryItem> toGalleryItems(ProjectVisualDto current) {
    if (current == null) {
      return List.of();
    }
    if (!current.views().isEmpty()) {
      return mapViews(current.views());
    }
    String fallbackUri = toAllowedDataUri(current.mimeType(), current.imageBase64());
    if (fallbackUri.isEmpty()) {
      return List.of();
    }
    return List.of(
        new VisualGalleryItem(
            "exterior_front_angle", "Front Three-Quarter Exterior", "EXTERIOR", fallbackUri));
  }

  /**
   * Filters and transforms backend visual view entries into safe {@link VisualGalleryItem} records.
   *
   * <p>Validates each view's MIME type and Base64 payload via {@link #toAllowedDataUri(String,
   * String)}, omits views producing an empty URI, converts valid views with {@link
   * #toItem(ProjectVisualViewDto, String)}, and returns an immutable list copy.
   *
   * @param views list of raw visual view DTOs
   * @return immutable list of valid {@link VisualGalleryItem} records
   */
  private static List<VisualGalleryItem> mapViews(List<ProjectVisualViewDto> views) {
    List<VisualGalleryItem> items = new ArrayList<>(views.size());
    for (ProjectVisualViewDto view : views) {
      String uri = toAllowedDataUri(view.mimeType(), view.imageBase64());
      if (!uri.isEmpty()) {
        items.add(toItem(view, uri));
      }
    }
    return List.copyOf(items);
  }

  /**
   * Builds a normalized {@link VisualGalleryItem} from a visual view DTO and its validated data
   * URI.
   *
   * <p>Defaults {@code null} view keys to {@code ""}, {@code null} or blank labels to {@code
   * "Concept View"}, and {@code null} or blank categories to {@code "EXTERIOR"} (otherwise trimming
   * and uppercasing the category with {@link Locale#ROOT}).
   *
   * @param view source visual view DTO
   * @param uri validated {@code data:} URI for the view image
   * @return normalized {@link VisualGalleryItem}
   */
  private static VisualGalleryItem toItem(ProjectVisualViewDto view, String uri) {
    String key = view.viewKey() == null ? "" : view.viewKey();
    String label = view.label() == null || view.label().isBlank() ? "Concept View" : view.label();
    String category =
        view.category() == null || view.category().isBlank()
            ? "EXTERIOR"
            : view.category().trim().toUpperCase(Locale.ROOT);
    return new VisualGalleryItem(key, label, category, uri);
  }

  /**
   * Validates an image MIME type and Base64 payload and formats them as a safe {@code data:} URI.
   *
   * <p>Returns {@code ""} if {@code mimeType} or {@code imageBase64} is {@code null} or blank.
   * Normalizes {@code mimeType} via trim and {@link Locale#ROOT} lowercase, permits only {@code
   * image/png}, {@code image/jpeg}, and {@code image/webp}, and returns {@code
   * "data:<mime>;base64,<trimmedBase64>"}.
   *
   * @param mimeType declared image MIME type
   * @param imageBase64 Base64-encoded image bytes
   * @return safe image data URI, or {@code ""} if missing or disallowed
   */
  static String toAllowedDataUri(String mimeType, String imageBase64) {
    if (mimeType == null || imageBase64 == null || imageBase64.isBlank()) {
      return "";
    }
    String mime = mimeType.trim().toLowerCase(Locale.ROOT);
    if (!ALLOWED_MIME_TYPES.contains(mime)) {
      return "";
    }
    return "data:" + mime + ";base64," + imageBase64.trim();
  }

  /**
   * Safely parses a raw project identifier string into a {@link UUID}.
   *
   * <p>Returns {@code null} when {@code raw} is {@code null} or blank. Otherwise trims {@code raw}
   * and delegates to {@link UUID#fromString(String)}, catching {@link IllegalArgumentException} and
   * returning {@code null} for invalid UUIDs.
   *
   * @param raw raw project ID string from request or view parameters
   * @return parsed {@link UUID}, or {@code null} if blank or malformed
   */
  static UUID parseProjectIdOrNull(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(raw.trim());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
