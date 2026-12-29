package com.shedplanner.jsf.web;

import com.shedplanner.jsf.web.ShedWizardPresets.QuickSizePreset;
import org.springframework.stereotype.Component;

/** Inline SVG silhouettes and stateless card helpers for the shed design wizard. */
@Component("shedOptionCards")
public class ShedSilhouetteSvgs {

  private static final String SVG_OPEN =
      "<svg viewBox='0 0 64 40' xmlns='http://www.w3.org/2000/svg' class='option-card-svg'>";
  private static final String SVG_CLOSE = "</svg>";
  private static final String ROOF_STROKE = " stroke='#2c4c3b' stroke-width='3'/>";
  private static final String THIN_STROKE = " stroke-width='1.2'/>";

  /**
   * Produces a Base64-encoded SVG data URI representing the silhouette icon for a roof style.
   *
   * <p>Generates inline SVG markup via {@link #roofSvg(String)} and encodes it with {@link
   * SvgDataUriHelper#toDataUri(String)}.
   *
   * @param roofName display name of the roof style
   * @return Base64 SVG data URI, or {@code ""} if {@code roofName} is {@code null}
   */
  public String roofUri(String roofName) {
    return SvgDataUriHelper.toDataUri(roofSvg(roofName));
  }

  /**
   * Produces a Base64-encoded SVG data URI representing the silhouette icon for a foundation base.
   *
   * <p>Generates inline SVG markup via {@link #baseSvg(String)} and encodes it with {@link
   * SvgDataUriHelper#toDataUri(String)}.
   *
   * @param baseName display name of the base material
   * @return Base64 SVG data URI, or {@code ""} if {@code baseName} is {@code null}
   */
  public String baseUri(String baseName) {
    return SvgDataUriHelper.toDataUri(baseSvg(baseName));
  }

  /**
   * Determines whether a quick-size preset matches the currently configured shed footprint.
   *
   * <p>Delegates tolerance-based dimension comparison to {@link
   * ShedWizardPresets#matchesSize(QuickSizePreset, String, String)} so the UI can highlight the
   * active quick-size chip.
   *
   * @param preset quick-size preset chip to evaluate
   * @param widthMeters current shed width string in metres
   * @param lengthMeters current shed length string in metres
   * @return {@code true} if both dimensions match {@code preset} within tolerance
   */
  public boolean isSizeSelected(QuickSizePreset preset, String widthMeters, String lengthMeters) {
    return ShedWizardPresets.matchesSize(preset, widthMeters, lengthMeters);
  }

  /**
   * Generates raw inline SVG markup depicting a cross-sectional silhouette for a roof style.
   *
   * <p>Returns {@code ""} if {@code roofName} is {@code null}. Otherwise switches on recognized
   * roof names ({@code "Pent Roof"}, {@code "Barn (Gambrel)"}, {@code "Lean-To"}, {@code "Flat
   * Roof"}, or the default apex gable profile) and wraps the vector {@code <polygon>}, {@code
   * <polyline>}, and {@code <line>} elements inside the shared 64x40 {@code <svg>} container.
   *
   * @param roofName display name of the roof style
   * @return inline SVG markup, or {@code ""} if {@code roofName} is {@code null}
   */
  static String roofSvg(String roofName) {
    if (roofName == null) {
      return "";
    }
    String body =
        switch (roofName) {
          case "Pent Roof" ->
              "<polygon points='10,13 54,19 54,34 10,34' fill='#e8d5b7' stroke='#5a3a1e'"
                  + " stroke-width='1.4'/><polyline points='6,13 58,20' fill='none'"
                  + ROOF_STROKE;
          case "Barn (Gambrel)" ->
              "<polygon points='12,22 20,11 32,7 44,11 52,22 52,34 12,34' fill='#e8d5b7'"
                  + " stroke='#5a3a1e' stroke-width='1.4'/>"
                  + "<polyline points='9,22 20,11 32,7 44,11 55,22' fill='none'"
                  + ROOF_STROKE;
          case "Lean-To" ->
              "<line x1='10' y1='6' x2='10' y2='35' stroke='#64748b' stroke-width='2.5'/>"
                  + "<polygon points='11,12 54,21 54,34 11,34' fill='#e8d5b7' stroke='#5a3a1e'"
                  + " stroke-width='1.4'/><polyline points='10,12 57,22' fill='none'"
                  + ROOF_STROKE;
          case "Flat Roof" ->
              "<polygon points='10,16 54,18 54,34 10,34' fill='#e8d5b7' stroke='#5a3a1e'"
                  + " stroke-width='1.4'/><polyline points='6,16 58,18' fill='none'"
                  + " stroke='#2c4c3b' stroke-width='3.5'/>";
          default ->
              "<polygon points='12,21 32,9 52,21 52,34 12,34' fill='#e8d5b7' stroke='#5a3a1e'"
                  + " stroke-width='1.4'/><polyline points='8,22 32,8 56,22' fill='none'"
                  + ROOF_STROKE;
        };
    return SVG_OPEN + body + SVG_CLOSE;
  }

  /**
   * Generates raw inline SVG markup depicting a cross-sectional silhouette for a foundation base.
   *
   * <p>Returns {@code ""} if {@code baseName} is {@code null}. Otherwise switches on recognized
   * base types ({@code "Poured Concrete"}, {@code "Plastic Grids"}, {@code "Elevated Timber
   * Frame"}, {@code "Gravel Base"}, {@code "Ground Screws"}, {@code "QuickJack Pro (Soft
   * Surfaces)"}, or spaced paving slabs by default) and wraps the vector shapes inside the shared
   * 64x40 {@code <svg>} container.
   *
   * @param baseName display name of the base material
   * @return inline SVG markup, or {@code ""} if {@code baseName} is {@code null}
   */
  static String baseSvg(String baseName) {
    if (baseName == null) {
      return "";
    }
    String body =
        switch (baseName) {
          case "Poured Concrete" ->
              "<rect x='8' y='19' width='48' height='12' rx='1' fill='#94a3b8' stroke='#475569'"
                  + " stroke-width='1.4'/><rect x='14' y='9' width='36' height='10'"
                  + " fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
          case "Plastic Grids" ->
              "<rect x='8' y='21' width='48' height='8' fill='#cbd5e1' stroke='#475569'"
                  + THIN_STROKE
                  + "<line x1='20' y1='21' x2='20' y2='29' stroke='#334155'/>"
                  + "<line x1='32' y1='21' x2='32' y2='29' stroke='#334155'/>"
                  + "<line x1='44' y1='21' x2='44' y2='29' stroke='#334155'/>"
                  + "<rect x='14' y='9' width='36' height='12' fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
          case "Elevated Timber Frame" ->
              "<rect x='12' y='24' width='8' height='9' fill='#64748b' stroke='#334155'/>"
                  + "<rect x='44' y='24' width='8' height='9' fill='#64748b' stroke='#334155'/>"
                  + "<rect x='8' y='19' width='48' height='5' fill='#8b5a2b' stroke='#5a3a1e'/>"
                  + "<rect x='14' y='8' width='36' height='11' fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
          case "Gravel Base" ->
              "<rect x='8' y='22' width='48' height='9' fill='#d6d3d1' stroke='#57534e'"
                  + THIN_STROKE
                  + "<circle cx='18' cy='26' r='2' fill='#78716c'/>"
                  + "<circle cx='28' cy='25' r='1.8' fill='#78716c'/>"
                  + "<circle cx='38' cy='27' r='2' fill='#78716c'/>"
                  + "<circle cx='47' cy='26' r='1.7' fill='#78716c'/>"
                  + "<rect x='14' y='9' width='36' height='13' fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
          case "Ground Screws" ->
              "<line x1='18' y1='21' x2='18' y2='35' stroke='#2563eb' stroke-width='2.6'/>"
                  + "<line x1='46' y1='21' x2='46' y2='35' stroke='#2563eb' stroke-width='2.6'/>"
                  + "<line x1='14' y1='28' x2='22' y2='28' stroke='#1e3a8a' stroke-width='1.5'/>"
                  + "<line x1='42' y1='28' x2='50' y2='28' stroke='#1e3a8a' stroke-width='1.5'/>"
                  + "<rect x='10' y='17' width='44' height='4' fill='#8b5a2b' stroke='#5a3a1e'/>"
                  + "<rect x='14' y='7' width='36' height='10' fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
          case "QuickJack Pro (Soft Surfaces)" ->
              "<line x1='18' y1='21' x2='18' y2='31' stroke='#2c4c3b' stroke-width='2.4'/>"
                  + "<rect x='11' y='30' width='14' height='4' fill='#2c4c3b'/>"
                  + "<line x1='46' y1='21' x2='46' y2='31' stroke='#2c4c3b' stroke-width='2.4'/>"
                  + "<rect x='39' y='30' width='14' height='4' fill='#2c4c3b'/>"
                  + "<rect x='10' y='17' width='44' height='4' fill='#8b5a2b' stroke='#5a3a1e'/>"
                  + "<rect x='14' y='7' width='36' height='10' fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
          default ->
              "<rect x='8' y='21' width='15' height='8' fill='#cbd5e1' stroke='#475569'/>"
                  + "<rect x='24' y='21' width='16' height='8' fill='#cbd5e1' stroke='#475569'/>"
                  + "<rect x='41' y='21' width='15' height='8' fill='#cbd5e1' stroke='#475569'/>"
                  + "<rect x='14' y='9' width='36' height='12' fill='#e8d5b7' stroke='#5a3a1e'"
                  + THIN_STROKE;
        };
    return SVG_OPEN + body + SVG_CLOSE;
  }
}
