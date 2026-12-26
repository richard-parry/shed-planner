package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.SvgBlueprintPrimitives.ACCENT_BLUE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.GUSSET_FILL;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.INK_COLOR;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.MUTED_COLOR;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.TIMBER_STROKE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendDimH;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendDimV;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendLine;

import java.util.Locale;

/**
 * Generates compact, blueprint-style SVG construction diagrams for door rough openings, ledged and
 * braced shed doors (single and double), window rough openings, and timber window frame sections.
 */
final class OpeningsDiagramBuilder {

  private static final int SVG_CAPACITY = 2600;
  private static final String SVG_OPEN =
      "<svg viewBox='0 0 340 185' xmlns='http://www.w3.org/2000/svg'>";
  private static final String SVG_CLOSE = "</svg>";
  private static final String PANEL_DIVIDER =
      "<path d='M170 14V152' stroke='#cbd5e0' stroke-dasharray='3,3'/>";
  private static final String HEADER_COLOR = "#5a3e1b";
  private static final String LEAF_FILL = "#c89666";
  private static final String LEDGE_FILL = "#a47148";
  private static final String TRIM_FILL = "#e2c799";
  private static final String MID_WOOD = "#8d5b34";
  private static final String BRACE_COLOR = "#5a3a1e";
  private static final String HARDWARE_COLOR = "#2d3748";
  private static final String LATCH_COLOR = "#718096";
  private static final String BRACE_STROKE_THIN = "1.1";
  private static final String DARK_TIMBER = "#3e2715";
  private static final String RECT_OPEN = "<rect x='";
  private static final String GROUP_STROKE = "<g stroke='";
  private static final String STROKE_W_09 = "' stroke-width='.9'>";
  private static final String FONT_TITLE = "7.4";
  private static final String FONT_LABEL = "5.8";
  private static final String STROKE_END = "'/>";

  private OpeningsDiagramBuilder() {}

  static String buildDoorConstructionSvg(ShedParameters params, ShedCalculationResult calc) {
    boolean doubleDoor = params.isDoubleDoor();
    boolean stableDoor = params.isStableDoor();
    int roughW = WallPlanCalculator.doorRoughWidthMm(params);
    int headerMm = roughW + 2 * calc.wallStudSection().thicknessMm();
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(SVG_OPEN).append(PANEL_DIVIDER);
    appendDoorOpeningPanel(svg, doubleDoor, roughW, headerMm);
    appendDoorLeafPanel(svg, doubleDoor, stableDoor);

    String doorLabel = doubleDoor ? "Double" : stableDoor ? "Stable" : "Single";
    String line1 =
        String.format(
            Locale.ROOT,
            "%s Door on %s | Opening: %dx%dmm (%s)",
            doorLabel,
            params.doorPlacement(),
            roughW,
            WallPlanCalculator.DOOR_ROUGH_HEIGHT_MM,
            doubleDoor ? "4ft 11in x 6ft 3in" : "2ft 9in x 6ft 3in");
    String line2 =
        String.format(
            Locale.ROOT,
            "Studs: %s | Header: %s | Brace UP from hinge side",
            calc.wallStudSection().displayLabel(),
            doubleDoor ? "2x " + headerMm + "mm" : headerMm + "mm");
    svg.append(txt(170, 165, "7.8", INK_COLOR, line1))
        .append(txt(170, 177, "7", MUTED_COLOR, line2))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  static String buildWindowFrameSvg(ShedParameters params, ShedCalculationResult calc) {
    int winW = WallPlanCalculator.WINDOW_OPENING_WIDTH_MM;
    int headerMm = winW + 2 * calc.wallStudSection().thicknessMm();
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(SVG_OPEN).append(PANEL_DIVIDER);
    appendWindowOpeningPanel(svg, headerMm);
    appendWindowSectionPanel(svg);

    String status =
        calc.windowCount() > 0
            ? String.format(
                Locale.ROOT,
                "Active: %dx 600x600mm (2ft x 2ft) on %s",
                calc.windowCount(),
                WallFrameSpec.describeWindowPlacement(params))
            : "Optional retrofit detail (current shed is windowless)";
    svg.append(txt(170, 165, "7.8", INK_COLOR, status))
        .append(
            txt(
                170,
                177,
                "7",
                MUTED_COLOR,
                "Header: " + headerMm + "mm | 15 deg sloped drip sill | Wrap membrane into reveal"))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  static void appendElevationDoor(StringBuilder svg, int doorX, boolean doubleDoor) {
    appendElevationDoor(svg, doorX, doubleDoor, false, "#8d5b34");
  }

  static void appendElevationDoor(
      StringBuilder svg, int doorX, boolean doubleDoor, boolean stableDoor, String leafFill) {
    if (!doubleDoor) {
      svg.append(RECT_OPEN)
          .append(doorX)
          .append("' y='68' width='38' height='44' fill='")
          .append(leafFill)
          .append("' stroke='#3e2715' stroke-width='1.5'/>");
      if (stableDoor) {
        appendLine(svg, doorX, 90, doorX + 38, 90, DARK_TIMBER, "1.6");
        appendLine(svg, doorX + 4, 88, doorX + 34, 71, BRACE_COLOR, BRACE_STROKE_THIN);
        appendLine(svg, doorX + 4, 109, doorX + 34, 92, BRACE_COLOR, BRACE_STROKE_THIN);
        svg.append("<circle cx='")
            .append(doorX + 32)
            .append("' cy='82' r='1.7' fill='#e2e8f0'/><circle cx='")
            .append(doorX + 32)
            .append("' cy='99' r='1.7' fill='#e2e8f0'/>");
        return;
      }
      appendLine(svg, doorX + 4, 72, doorX + 34, 108, BRACE_COLOR, "1.2");
      appendLine(svg, doorX + 34, 72, doorX + 4, 90, BRACE_COLOR, "1.2");
      svg.append("<circle cx='").append(doorX + 32).append("' cy='90' r='2' fill='#e2e8f0'/>");
      return;
    }
    int midX = doorX + 30;
    svg.append(RECT_OPEN)
        .append(doorX)
        .append("' y='68' width='60' height='44' fill='")
        .append(leafFill)
        .append("' stroke='#3e2715' stroke-width='1.5'/>");
    appendLine(svg, midX, 68, midX, 112, DARK_TIMBER, "1.4");
    appendLine(svg, doorX + 3, 108, midX - 3, 72, BRACE_COLOR, BRACE_STROKE_THIN);
    appendLine(svg, doorX + 57, 108, midX + 3, 72, BRACE_COLOR, BRACE_STROKE_THIN);
    svg.append("<circle cx='")
        .append(midX - 4)
        .append("' cy='90' r='1.8' fill='#e2e8f0'/><circle cx='")
        .append(midX + 4)
        .append("' cy='90' r='1.8' fill='#e2e8f0'/>");
  }

  private static void appendDoorOpeningPanel(
      StringBuilder svg, boolean doubleDoor, int roughW, int headerMm) {
    int openW = doubleDoor ? 64 : 44;
    int openX = 85 - openW / 2;
    svg.append(txt(85, 16, FONT_TITLE, INK_COLOR, "1. Rough Opening Frame"))
        .append(GROUP_STROKE)
        .append(HEADER_COLOR)
        .append(STROKE_W_09);
    // Top/bottom plates, king studs, jack studs, header
    rect(svg, 26, 28, 118, 5, GUSSET_FILL);
    rect(svg, 26, 128, 118, 5, GUSSET_FILL);
    rect(svg, openX - 10, 33, 5, 95, GUSSET_FILL);
    rect(svg, openX + openW + 5, 33, 5, 95, GUSSET_FILL);
    rect(svg, openX - 5, 50, 5, 78, TRIM_FILL);
    rect(svg, openX + openW, 50, 5, 78, TRIM_FILL);
    rect(svg, openX - 5, 42, openW + 10, 8, HEADER_COLOR);
    svg.append("</g><path d='M68 33V42M102 33V42' stroke='")
        .append(TIMBER_STROKE)
        .append("' stroke-width='2.5'/><path d='M")
        .append(openX)
        .append(" 130H")
        .append(openX + openW)
        .append("' stroke='#c53030' stroke-width='2' stroke-dasharray='3,2'/>");
    appendDimH(
        svg,
        openX,
        openX + openW,
        142,
        8,
        roughW + "mm (" + (doubleDoor ? "4ft 11in" : "2ft 9in") + ")");
    appendDimV(svg, openX - 16, 50, 128, -5, "1900mm");
    svg.append(
            txt(
                85,
                40,
                FONT_LABEL,
                INK_COLOR,
                doubleDoor ? "2x " + headerMm + "mm lintel" : headerMm + "mm header"))
        .append(txt(85, 86, FONT_LABEL, MUTED_COLOR, "Cut sole plate"))
        .append(txt(85, 94, FONT_LABEL, MUTED_COLOR, "after raising wall"));
  }

  private static void appendDoorLeafPanel(
      StringBuilder svg, boolean doubleDoor, boolean stableDoor) {
    String heading =
        doubleDoor
            ? "2. Twin Double Door Leaves"
            : stableDoor ? "2. Split Stable (Dutch) Door" : "2. Ledged & Braced Door";
    svg.append(txt(255, 16, FONT_TITLE, INK_COLOR, heading));
    if (!doubleDoor) {
      svg.append(GROUP_STROKE).append(BRACE_COLOR).append(STROKE_W_09);
      rect(svg, 224, 28, 62, 106, LEAF_FILL);
      svg.append(
          "<path d='M236 28V134M248 28V134M260 28V134M272 28V134' stroke='#8b5a2b'"
              + " stroke-width='.7'/>");
      if (stableDoor) {
        rect(svg, 227, 36, 56, 6, LEDGE_FILL);
        rect(svg, 227, 71, 56, 6, LEDGE_FILL);
        rect(svg, 222, 79, 66, 5, DARK_TIMBER);
        rect(svg, 227, 87, 56, 6, LEDGE_FILL);
        rect(svg, 227, 120, 56, 6, LEDGE_FILL);
        svg.append(
            "<path d='M230 71L280 42M230 120L280 93' stroke-width='4'/>"
                + "<path d='M221 39H237M221 74H237M221 90H237M221 123H237' stroke='#2d3748'"
                + " stroke-width='3.5'/></g>");
        rect(svg, 276, 68, 12, 4, LATCH_COLOR);
        rect(svg, 276, 98, 12, 4, LATCH_COLOR);
        svg.append(txt(255, 144, FONT_LABEL, INK_COLOR, "2x ~834x940mm split leaves"))
            .append(txt(255, 152, FONT_LABEL, ACCENT_BLUE, "Weather drip bar + dual latches"));
        return;
      }
      rect(svg, 227, 38, 56, 7, LEDGE_FILL);
      rect(svg, 227, 77, 56, 7, LEDGE_FILL);
      rect(svg, 227, 117, 56, 7, LEDGE_FILL);
      svg.append(
          "<path d='M230 77L280 45M230 117L280 84' stroke-width='4'/>"
              + "<path d='M221 41H237M221 80H237M221 120H237' stroke='#2d3748' stroke-width='4'/>"
              + "</g>");
      rect(svg, 276, 79, 12, 4, LATCH_COLOR);
      svg.append(txt(255, 144, FONT_LABEL, INK_COLOR, "834x1885mm leaf (3mm gap)"))
          .append(txt(255, 152, FONT_LABEL, ACCENT_BLUE, "Braces slope UP from hinge"));
      return;
    }
    svg.append(GROUP_STROKE).append(BRACE_COLOR).append(STROKE_W_09);
    rect(svg, 203, 28, 49, 106, LEAF_FILL);
    rect(svg, 258, 28, 49, 106, LEAF_FILL);
    rect(svg, 252, 28, 6, 106, MID_WOOD);
    for (int ly : new int[] {38, 77, 117}) {
      rect(svg, 206, ly, 43, 6, LEDGE_FILL);
      rect(svg, 261, ly, 43, 6, LEDGE_FILL);
    }
    svg.append(
        "<path d='M208 77L248 44M208 117L248 83M302 77L262 44M302 117L262 83' stroke-width='3.5'/>"
            + "<path d='M200 41H213M297 41H310M200 80H213M297 80H310M200 120H213M297 120H310'"
            + " stroke='#2d3748' stroke-width='3.5'/>"
            + "<path d='M248 30V40M248 122V132' stroke='#4a5568' stroke-width='3'/></g>");
    rect(svg, 249, 78, 12, 4, LATCH_COLOR);
    svg.append(txt(255, 144, FONT_LABEL, INK_COLOR, "2x ~740mm leaves + cover strip"))
        .append(txt(255, 152, FONT_LABEL, ACCENT_BLUE, "Shoot bolts + mirrored Z-braces"));
  }

  private static void appendWindowOpeningPanel(StringBuilder svg, int headerMm) {
    svg.append(txt(85, 16, FONT_TITLE, INK_COLOR, "1. 600x600mm Wall Opening"))
        .append(GROUP_STROKE)
        .append(HEADER_COLOR)
        .append(STROKE_W_09);
    rect(svg, 26, 28, 118, 5, GUSSET_FILL);
    rect(svg, 26, 128, 118, 5, GUSSET_FILL);
    rect(svg, 48, 33, 5, 95, GUSSET_FILL);
    rect(svg, 117, 33, 5, 95, GUSSET_FILL);
    rect(svg, 53, 52, 5, 48, TRIM_FILL);
    rect(svg, 112, 52, 5, 48, TRIM_FILL);
    rect(svg, 53, 45, 64, 7, HEADER_COLOR);
    rect(svg, 58, 100, 54, 6, HEADER_COLOR);
    svg.append("</g><path d='M72 33V45M98 33V45M72 106V128M98 106V128' stroke='")
        .append(TIMBER_STROKE)
        .append(
            "' stroke-width='2.5'/><rect x='58' y='52' width='54' height='48' fill='#cfe8f7'"
                + " stroke='")
        .append(ACCENT_BLUE)
        .append(STROKE_END);
    appendDimH(svg, 58, 112, 142, 8, "600mm (2ft)");
    appendDimV(svg, 38, 52, 100, -5, "600mm");
    svg.append(txt(85, 42, FONT_LABEL, INK_COLOR, headerMm + "mm header"))
        .append(txt(85, 118, FONT_LABEL, MUTED_COLOR, "Cripple studs"));
  }

  private static void appendWindowSectionPanel(StringBuilder svg) {
    svg.append(txt(255, 16, FONT_TITLE, INK_COLOR, "2. Frame & Drip Sill Section"))
        .append(GROUP_STROKE)
        .append(HEADER_COLOR)
        .append(STROKE_W_09);
    rect(svg, 214, 26, 26, 22, GUSSET_FILL);
    rect(svg, 214, 114, 26, 24, GUSSET_FILL);
    rect(svg, 222, 48, 22, 8, LEDGE_FILL);
    rect(svg, 227, 56, 5, 5, MID_WOOD);
    rect(svg, 236, 56, 5, 5, MID_WOOD);
    rect(svg, 227, 101, 5, 5, MID_WOOD);
    rect(svg, 236, 101, 5, 5, MID_WOOD);
    svg.append("</g><rect x='232' y='56' width='4' height='50' fill='#90cdf4' stroke='")
        .append(ACCENT_BLUE)
        .append(
            "'/><path d='M242 26V48H214' fill='none' stroke='#2b6cb0' stroke-width='1.5'"
                + " stroke-dasharray='3,2'/><path d='M242 36L250 48H258' fill='none'"
                + " stroke='#4a5568' stroke-width='2.2'/>"
                + "<polygon points='218,106 259,112 259,119 218,114' fill='#a47148'"
                + " stroke='#3e2715'/>")
        .append(txt(289, 49, FONT_LABEL, HARDWARE_COLOR, "Drip flashing"))
        .append(txt(289, 64, FONT_LABEL, ACCENT_BLUE, "Glazing pane"))
        .append(txt(289, 80, FONT_LABEL, INK_COLOR, "Inner/outer beads"))
        .append(txt(289, 88, FONT_LABEL, MUTED_COLOR, "+ silicone seal"))
        .append(txt(291, 114, FONT_LABEL, HEADER_COLOR, "15 deg drip sill"))
        .append(txt(200, 74, FONT_LABEL, MUTED_COLOR, "Inside"))
        .append(txt(255, 149, "6.2", MUTED_COLOR, "Membrane wrapped into reveal"));
  }

  private static void rect(StringBuilder svg, int x, int y, int w, int h, String fill) {
    svg.append(RECT_OPEN)
        .append(x)
        .append("' y='")
        .append(y)
        .append("' width='")
        .append(w)
        .append("' height='")
        .append(h)
        .append("' fill='")
        .append(fill)
        .append(STROKE_END);
  }

  private static String txt(int x, int y, String size, String fill, String text) {
    return "<text x='"
        + x
        + "' y='"
        + y
        + "' text-anchor='middle' font-size='"
        + size
        + "' fill='"
        + fill
        + "'>"
        + UnitFormatSupport.escapeSvgText(text)
        + "</text>";
  }
}
