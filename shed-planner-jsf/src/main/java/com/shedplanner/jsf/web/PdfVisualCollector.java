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

  /**
   * Collects all PDF-embeddable PNG/JPEG views from a concept visual DTO and tracks WebP presence.
   *
   * <p>Delegates to {@code collectFromViews(List)} when {@code visual.views()} is non-empty;
   * otherwise falls back to the legacy single-image fields ({@code mimeType()} and {@code
   * imageBase64()}) via {@code collectSingle(String, String, String)} with the default alt label.
   *
   * @param visual concept visual DTO to inspect
   * @return collected embeddable views and a flag indicating whether any WebP image was seen
   */
  static CollectedViews collect(ProjectVisualDto visual) {
    if (!visual.views().isEmpty()) {
      return collectFromViews(visual.views());
    }
    return collectSingle(visual.mimeType(), visual.imageBase64(), DEFAULT_ALT);
  }

  /**
   * Aggregates embeddable views and WebP detection across a list of named concept visual views.
   *
   * <p>Substitutes {@code "Shed concept visualization"} for null or blank view labels, validates
   * each entry via {@code collectSingle(String, String, String)}, OR-accumulates {@code sawWebp},
   * and returns an immutable {@code CollectedViews} snapshot.
   *
   * @param views list of concept visual view entries
   * @return immutable collection of valid views and aggregated WebP flag
   */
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

  /**
   * Validates a single concept image's MIME type and Base64 payload for PDF embedding.
   *
   * <p>Resolves {@code rawMime} via {@code resolveMime(String)}: returns an empty view list with
   * {@code sawWebp = true} for {@code image/webp}, rejects unsupported or blank MIME types and
   * invalid Base64 strings via {@code isValidBase64(String)}, and otherwise returns a single {@code
   * RenderableView}.
   *
   * @param rawMime raw MIME type string from the DTO
   * @param rawBase64 raw Base64 image payload
   * @param label display label / alt text for the view
   * @return {@code CollectedViews} containing at most one valid view
   */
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

  /**
   * Normalizes recognized concept image MIME types to canonical lowercase values.
   *
   * <p>Returns an empty string for {@code null} or blank input; otherwise trims whitespace and
   * matches {@code "image/png"}, {@code "image/jpeg"}, or {@code "image/webp"} using {@code
   * equalsAsciiIgnoreCase(String, String)}, returning an empty string for unsupported types.
   *
   * @param rawMime raw MIME type string, or {@code null}
   * @return canonical MIME type constant or an empty string if unsupported
   */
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

  /**
   * Performs a locale-independent ASCII case-insensitive comparison against a lowercase target.
   *
   * <p>Returns {@code false} when lengths differ; otherwise scans character-by-character, folding
   * ASCII uppercase letters ({@code 'A'..'Z'}) by {@code ASCII_CASE_OFFSET} before comparing with
   * {@code lowerTarget}.
   *
   * @param value candidate string to test
   * @param lowerTarget expected all-lowercase ASCII target string
   * @return {@code true} if {@code value} matches {@code lowerTarget} ignoring ASCII case
   */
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

  /**
   * Validates that a trimmed image payload is non-empty valid Base64 decoding to at least one byte.
   *
   * <p>Rejects empty strings immediately, then decodes with {@code Base64.getDecoder()} and checks
   * that the decoded byte array is non-empty, returning {@code false} on {@code
   * IllegalArgumentException}.
   *
   * @param value trimmed Base64 string to validate
   * @return {@code true} if {@code value} decodes cleanly to one or more bytes
   */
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
