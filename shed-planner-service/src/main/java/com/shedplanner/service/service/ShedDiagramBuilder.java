package com.shedplanner.service.service;

import java.util.Locale;

/** Generates compact, parameterized SVG schematics for each build stage. */
public final class ShedDiagramBuilder {

  private static final int MAX_DIAGRAM_JOISTS = 12;
  private static final int MAX_DIAGRAM_STUDS = 12;
  private static final int SVG_BUFFER_CAPACITY = 768;
  private static final String SVG_OPEN =
      "<svg viewBox='0 0 260 120' xmlns='http://www.w3.org/2000/svg'>";
  private static final String SVG_CLOSE = "</svg>";

  private ShedDiagramBuilder() {}

  public static String buildFoundationSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append("<rect x='30' y='18' width='200' height='74' fill='#edf2f7' stroke='#4a5568'/>");
    if (params.isSolidBase()) {
      svg.append(
              "<line x1='30' y1='55' x2='230' y2='55' stroke='#a0aec0' stroke-dasharray='4,4'/>"
                  + "<line x1='130' y1='18' x2='130' y2='92' stroke='#a0aec0' stroke-dasharray='4,4'/>")
          .append(text(130, 59, escape(params.baseMaterial())));
    } else {
      appendSupportGrid(
          svg, params.usesGroundScrews(), calc.activeBearerRows(), calc.supportsPerBearer());
    }
    String dim =
        String.format(
            Locale.ROOT,
            "%.1fm x %.1fm (%s)",
            params.widthMeters(),
            params.lengthMeters(),
            params.baseMaterial());
    svg.append(text(130, 109, escape(dim))).append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildFloorFramingSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append(
            "<rect x='30' y='18' width='200' height='74' fill='#fdf6e7' stroke='#8b5a2b' stroke-width='3'/>");
    int count = Math.min(MAX_DIAGRAM_JOISTS, Math.max(2, calc.floorJoistCount()));
    for (int i = 1; i < count - 1; i++) {
      int x = 30 + i * 200 / (count - 1);
      svg.append("<line x1='")
          .append(x)
          .append("' y1='18' x2='")
          .append(x)
          .append("' y2='92' stroke='#8b5a2b' stroke-width='1.5'/>");
    }
    String label =
        calc.selectedFloorOption().section().imperialLabel()
            + " @ "
            + params.studSpacingMm()
            + "mm | "
            + (params.usesFlooringBoards22mm()
                ? calc.flooring22Boards() + "x 22mm boards"
                : calc.osb18FloorSheets() + "x 18mm OSB");
    svg.append(text(130, 109, escape(label))).append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildWallFramingSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append(
            "<rect x='30' y='18' width='200' height='74' fill='#f7efe5' stroke='#8b5a2b' stroke-width='3'/>");
    int studs = Math.min(MAX_DIAGRAM_STUDS, Math.max(4, calc.wallStudCount() / 4));
    for (int i = 1; i < studs; i++) {
      int x = 30 + i * 200 / studs;
      svg.append("<line x1='")
          .append(x)
          .append("' y1='18' x2='")
          .append(x)
          .append("' y2='92' stroke='#8b5a2b' stroke-width='1.5'/>");
    }
    String heightNote = "";
    if (calc.wallHeightSpec().monoPitch()) {
      heightNote =
          String.format(
              Locale.ROOT,
              " | Low %.1fm / High %.1fm",
              calc.wallHeightSpec().lowWallHeightMm() / 1000.0,
              calc.wallHeightSpec().highWallHeightMm() / 1000.0);
    }
    String label =
        calc.wallStudSection().imperialLabel()
            + " @ "
            + params.studSpacingMm()
            + "mm | "
            + calc.osb9WallSheets()
            + "x 9mm OSB"
            + heightNote;
    svg.append(
            "<rect x='108' y='34' width='44' height='58' fill='#ffffff' stroke='#5a3e1b' stroke-width='2'/>")
        .append(text(130, 109, escape(label)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildRoofProfileSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    String profile;
    if (lowerRoof.contains("pent")) {
      profile =
          "<polygon points='50,36 210,58 210,92 50,92' fill='#e8d5b7' stroke='#8b5a2b'/>"
              + "<polygon points='36,26 224,52 224,60 36,34' fill='#4a5568' stroke='#1a202c'/>";
    } else if (lowerRoof.contains("lean")) {
      profile =
          "<polygon points='50,58 210,36 210,92 50,92' fill='#e8d5b7' stroke='#8b5a2b'/>"
              + "<polygon points='36,52 224,26 224,34 36,60' fill='#4a5568' stroke='#1a202c'/>";
    } else if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      profile =
          "<polygon points='38,60 66,28 130,16 194,28 222,60' fill='#4a5568' stroke='#1a202c'/>"
              + "<rect x='50' y='60' width='160' height='32' fill='#e8d5b7' stroke='#8b5a2b'/>";
    } else {
      profile =
          "<polygon points='35,58 130,18 225,58' fill='#4a5568' stroke='#1a202c'/>"
              + "<rect x='50' y='58' width='160' height='34' fill='#e8d5b7' stroke='#8b5a2b'/>";
    }
    String label =
        params.roofType()
            + " | "
            + calc.rafterSection().imperialLabel()
            + " | "
            + calc.osb18RoofSheets()
            + "x 18mm OSB";
    svg.append(SVG_OPEN).append(profile).append(text(130, 109, escape(label))).append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildCladdingSectionSvg(ShedParameters params, ShedCalculationResult calc) {
    String label =
        String.format(
            Locale.ROOT,
            "Cladding: %d m2 | Membrane: %d rolls",
            calc.claddingAreaM2(),
            calc.breatherMembraneRolls());
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append(
            "<rect x='55' y='20' width='32' height='70' fill='#d6a77a' stroke='#6b4423'/>"
                + "<rect x='87' y='20' width='18' height='70' fill='#e2c799' stroke='#6b4423'/>"
                + "<rect x='105' y='20' width='10' height='70' fill='#90cdf4' stroke='#2b6cb0'/>"
                + "<rect x='115' y='20' width='22' height='70' fill='#a0522d' stroke='#4a2511'/>"
                + "<text x='150' y='36' font-size='9' fill='#2d3748'>Stud: ")
        .append(escape(calc.wallStudSection().imperialLabel()))
        .append(
            "</text>"
                + "<text x='150' y='52' font-size='9' fill='#2d3748'>9mm OSB3 Sheathing</text>"
                + "<text x='150' y='68' font-size='9' fill='#2d3748'>Breather Membrane</text>"
                + "<text x='150' y='84' font-size='9' fill='#2d3748'>")
        .append(escape(params.cladding()))
        .append("</text>")
        .append(text(130, 109, escape(label)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  private static void appendSupportGrid(
      StringBuilder svg, boolean screws, int bearerRows, int supportsPerBearer) {
    int rows = Math.max(2, bearerRows);
    int cols = Math.max(2, supportsPerBearer);
    for (int r = 0; r < rows; r++) {
      int y = 26 + r * 58 / (rows - 1);
      svg.append("<line x1='38' y1='")
          .append(y)
          .append("' x2='222' y2='")
          .append(y)
          .append("' stroke='#8b5a2b' stroke-width='3'/>");
      for (int c = 0; c < cols; c++) {
        int x = 38 + c * 184 / (cols - 1);
        if (screws) {
          svg.append("<circle cx='")
              .append(x)
              .append("' cy='")
              .append(y)
              .append("' r='4' fill='#2b6cb0' stroke='#1a365d'/>");
        } else {
          svg.append("<rect x='")
              .append(x - 4)
              .append("' y='")
              .append(y - 4)
              .append("' width='8' height='8' fill='#718096' stroke='#2d3748'/>");
        }
      }
    }
  }

  private static String text(int x, int y, String content) {
    return "<text x='"
        + x
        + "' y='"
        + y
        + "' text-anchor='middle' font-size='9' fill='#1a202c'>"
        + content
        + "</text>";
  }

  private static String escape(String raw) {
    return raw.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "");
  }
}
