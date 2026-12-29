package com.shedplanner.jsf.web;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Encodes trusted SVG markup safely as Base64 data URIs for {@code <img>} elements. */
final class SvgDataUriHelper {

  private SvgDataUriHelper() {}

  /**
   * Checks whether a string contains trusted inline SVG markup suitable for data-URI encoding.
   *
   * <p>Verifies that {@code svg} is non-null and its trimmed content starts with {@code "<svg"}.
   *
   * @param svg candidate SVG markup string
   * @return {@code true} if {@code svg} begins with an {@code <svg} opening tag after trimming
   */
  static boolean isSvgContent(String svg) {
    return svg != null && svg.trim().startsWith("<svg");
  }

  /**
   * Encodes inline SVG markup as a Base64 {@code data:image/svg+xml} URI for {@code <img>} tags.
   *
   * <p>Validates the input via {@link #isSvgContent(String)} (returning {@code ""} if invalid),
   * trims the markup, encodes its UTF-8 bytes with {@link Base64#getEncoder()}, and prepends {@code
   * "data:image/svg+xml;base64,"}.
   *
   * @param svg inline SVG markup string
   * @return Base64-encoded SVG data URI, or {@code ""} if {@code svg} is not valid SVG markup
   */
  static String toDataUri(String svg) {
    if (!isSvgContent(svg)) {
      return "";
    }
    String encoded =
        Base64.getEncoder().encodeToString(svg.trim().getBytes(StandardCharsets.UTF_8));
    return "data:image/svg+xml;base64," + encoded;
  }
}
