package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.ProjectVisualViewDto;
import com.shedplanner.jsf.web.ProjectVisualBean.VisualGalleryItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Pure helper converting project visual DTOs into safe gallery items and parsing IDs. */
final class VisualGallerySupport {

  private static final Set<String> ALLOWED_MIME_TYPES =
      Set.of("image/png", "image/jpeg", "image/webp");

  private VisualGallerySupport() {}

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

  private static VisualGalleryItem toItem(ProjectVisualViewDto view, String uri) {
    String key = view.viewKey() == null ? "" : view.viewKey();
    String label = view.label() == null || view.label().isBlank() ? "Concept View" : view.label();
    String category =
        view.category() == null || view.category().isBlank()
            ? "EXTERIOR"
            : view.category().trim().toUpperCase(Locale.ROOT);
    return new VisualGalleryItem(key, label, category, uri);
  }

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
