package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.ProjectVisualViewDto;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Pure helper validating and collecting embeddable PNG/JPEG concept visual views for PDF export.
 */
final class PdfVisualCollector {

  private static final String MIME_PNG = "image/png";
  private static final String MIME_JPEG = "image/jpeg";
  private static final String MIME_WEBP = "image/webp";
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';
  private static final String DEFAULT_ALT = "Shed concept visualization";

  private PdfVisualCollector() {}

  static CollectedViews collect(ProjectVisualDto visual) {
    if (!visual.views().isEmpty()) {
      return collectFromViews(visual.views());
    }
    return collectSingle(visual.mimeType(), visual.imageBase64(), DEFAULT_ALT);
  }

  private static CollectedViews collectFromViews(List<ProjectVisualViewDto> views) {
    List<RenderableView> embeddable = new ArrayList<>();
    boolean sawWebp = false;
    for (ProjectVisualViewDto view : views) {
      String label = view.label() == null || view.label().isBlank() ? DEFAULT_ALT : view.label();
      CollectedViews single = collectSingle(view.mimeType(), view.imageBase64(), label);
      sawWebp = sawWebp || single.sawWebp();
      embeddable.addAll(single.views());
    }
    return new CollectedViews(List.copyOf(embeddable), sawWebp);
  }

  private static CollectedViews collectSingle(String rawMime, String rawBase64, String label) {
    String mime = resolveMime(rawMime);
    if (MIME_WEBP.equals(mime)) {
      return new CollectedViews(List.of(), true);
    }
    String base64 = rawBase64 == null ? "" : rawBase64.trim();
    if (mime.isEmpty() || !isValidBase64(base64)) {
      return new CollectedViews(List.of(), false);
    }
    return new CollectedViews(List.of(new RenderableView(label, mime, base64)), false);
  }

  private static String resolveMime(String rawMime) {
    if (rawMime == null || rawMime.isBlank()) {
      return "";
    }
    String trimmed = rawMime.trim();
    if (equalsAsciiIgnoreCase(trimmed, MIME_PNG)) {
      return MIME_PNG;
    }
    if (equalsAsciiIgnoreCase(trimmed, MIME_JPEG)) {
      return MIME_JPEG;
    }
    return equalsAsciiIgnoreCase(trimmed, MIME_WEBP) ? MIME_WEBP : "";
  }

  private static boolean equalsAsciiIgnoreCase(String value, String lowerTarget) {
    if (value.length() != lowerTarget.length()) {
      return false;
    }
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      char lower = ch >= 'A' && ch <= 'Z' ? (char) (ch + ASCII_CASE_OFFSET) : ch;
      if (lower != lowerTarget.charAt(i)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isValidBase64(String value) {
    if (value.isEmpty()) {
      return false;
    }
    try {
      return Base64.getDecoder().decode(value).length > 0;
    } catch (IllegalArgumentException ex) {
      return false;
    }
  }

  record RenderableView(String label, String mime, String base64) {}

  record CollectedViews(List<RenderableView> views, boolean sawWebp) {}
}
