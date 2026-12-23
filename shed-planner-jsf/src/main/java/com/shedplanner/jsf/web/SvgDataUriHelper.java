package com.shedplanner.jsf.web;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Encodes trusted SVG markup safely as Base64 data URIs for {@code <img>} elements. */
final class SvgDataUriHelper {

  private SvgDataUriHelper() {}

  static boolean isSvgContent(String svg) {
    return svg != null && svg.trim().startsWith("<svg");
  }

  static String toDataUri(String svg) {
    if (!isSvgContent(svg)) {
      return "";
    }
    String encoded =
        Base64.getEncoder().encodeToString(svg.trim().getBytes(StandardCharsets.UTF_8));
    return "data:image/svg+xml;base64," + encoded;
  }
}
