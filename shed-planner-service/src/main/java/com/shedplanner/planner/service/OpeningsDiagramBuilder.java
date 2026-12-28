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
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods"})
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

  static String doorDiagramTitle(ShedParameters params) {
    ShedDoorType dt = params.parsedDoorType();
    if (dt.isUpvc()) {
      return "Door Opening & Pre-Hung uPVC Door Installation";
    }
    return dt.isPreHungUnit()
        ? "Door Opening & Pre-Hung Door Installation"
        : "Door Opening & Ledged Door Construction";
  }

  static String windowDiagramTitle(ShedParameters params) {
    return params.openingsConfig().windowType().isUpvc()
        ? "Window Opening & Pre-Hung uPVC Window Installation"
        : "Window Opening & Timber Frame Detail";
  }

  static String buildDoorConstructionSvg(ShedParameters params, ShedCalculationResult calc) {
    ShedDoorType dt = params.parsedDoorType();
    boolean doubleDoor = dt.isWideOpening();
    boolean stableDoor = dt == ShedDoorType.STABLE;
    int roughW = WallPlanCalculator.doorRoughWidthMm(params);
    int roughH = WallPlanCalculator.doorRoughHeightMm(params);
    int headerMm = roughW + 2 * calc.wallStudSection().thicknessMm();
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(SVG_OPEN).append(PANEL_DIVIDER);
    appendDoorOpeningPanel(svg, dt, roughW, roughH, headerMm);
    if (dt.isPreHungUnit()) {
      UpvcOpeningsDiagramSupport.appendPreHungDoorInstallPanel(svg, dt);
    } else {
      appendDoorLeafPanel(svg, doubleDoor, stableDoor);
    }

    String line1 =
        String.format(
            Locale.ROOT,
            "%s on %s | Opening: %dx%dmm",
            dt.label(),
            params.doorPlacement(),
            roughW,
            roughH);
    String line2 =
        dt.isUpvc()
            ? String.format(
                Locale.ROOT,
                "Studs: %s | Header: %s | Packers + low-exp foam + toe-and-heel",
                calc.wallStudSection().displayLabel(),
                doubleDoor ? "2x " + headerMm + "mm" : headerMm + "mm")
            : String.format(
                Locale.ROOT,
                "Studs: %s | Header: %s | %s",
                calc.wallStudSection().displayLabel(),
                doubleDoor ? "2x " + headerMm + "mm" : headerMm + "mm",
                dt.isPreHungUnit() ? "Plumb frame & seal exterior" : "Brace UP from hinge side");
    svg.append(txt(170, 165, "7.8", INK_COLOR, line1))
        .append(txt(170, 177, "7", MUTED_COLOR, line2))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  static String buildWindowFrameSvg(ShedParameters params, ShedCalculationResult calc) {
    ShedWindowType winType = params.openingsConfig().windowType();
    int winW = WallPlanCalculator.windowOpeningSizeMm(params);
    int headerMm = winW + 2 * calc.wallStudSection().thicknessMm();
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(SVG_OPEN).append(PANEL_DIVIDER);
    appendWindowOpeningPanel(svg, winW, headerMm, winType.isUpvc());
    if (winType.isUpvc()) {
      UpvcOpeningsDiagramSupport.appendUpvcWindowInstallPanel(svg, winType);
    } else {
      appendWindowSectionPanel(svg);
    }

    String status =
        calc.windowCount() > 0
            ? String.format(
                Locale.ROOT,
                "Active: %dx %dx%dmm %s on %s",
                calc.windowCount(),
                winW,
                winW,
                winType.label(),
                WallFrameSpec.describeWindowPlacement(params))
            : "Optional retrofit detail (current shed is windowless)";
    String detail =
        winType.isUpvc()
            ? "Header: " + headerMm + "mm | uPVC cill + packers + low-exp foam + neutral silicone"
            : "Header: " + headerMm + "mm | 15 deg sloped drip sill | Wrap membrane into reveal";
    svg.append(txt(170, 165, "7.8", INK_COLOR, status))
        .append(txt(170, 177, "7", MUTED_COLOR, detail))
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
      StringBuilder svg, ShedDoorType dt, int roughW, int roughH, int headerMm) {
    boolean biFold = dt.isFullOpeningBiFold();
    int openW = biFold ? 72 : dt.isWideOpening() ? 64 : 44;
    int openX = 85 - openW / 2;
    svg.append(txt(85, 16, FONT_TITLE, INK_COLOR, doorOpeningHeading(dt)))
        .append(GROUP_STROKE)
        .append(HEADER_COLOR)
        .append(STROKE_W_09);
    // Top/bottom plates, king studs, jack studs, header
    rect(svg, 26, 28, 118, 5, GUSSET_FILL);
    rect(svg, 26, 128, 118, 5, GUSSET_FILL);
    appendDoorOpeningStuds(svg, openX, openW, biFold);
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
        roughW + "mm (" + UnitFormatSupport.formatFeetInches(roughW / 1000.0) + ")");
    appendDimV(svg, biFold ? openX - 21 : openX - 16, 50, 128, -5, roughH + "mm");
    String headerLabel =
        dt.isWideOpening() ? "2x " + headerMm + "mm lintel" : headerMm + "mm header";
    svg.append(txt(85, 40, FONT_LABEL, INK_COLOR, headerLabel))
        .append(txt(85, 86, FONT_LABEL, MUTED_COLOR, doorMidNote(dt, true)))
        .append(txt(85, 94, FONT_LABEL, MUTED_COLOR, doorMidNote(dt, false)));
  }

  private static void appendDoorOpeningStuds(
      StringBuilder svg, int openX, int openW, boolean biFold) {
    if (biFold) {
      rect(svg, openX - 15, 33, 5, 95, GUSSET_FILL);
      rect(svg, openX + openW + 10, 33, 5, 95, GUSSET_FILL);
      rect(svg, openX - 10, 50, 5, 78, TRIM_FILL);
      rect(svg, openX - 5, 50, 5, 78, TRIM_FILL);
      rect(svg, openX + openW, 50, 5, 78, TRIM_FILL);
      rect(svg, openX + openW + 5, 50, 5, 78, TRIM_FILL);
      rect(svg, openX - 10, 42, openW + 20, 8, HEADER_COLOR);
      return;
    }
    rect(svg, openX - 10, 33, 5, 95, GUSSET_FILL);
    rect(svg, openX + openW + 5, 33, 5, 95, GUSSET_FILL);
    rect(svg, openX - 5, 50, 5, 78, TRIM_FILL);
    rect(svg, openX + openW, 50, 5, 78, TRIM_FILL);
    rect(svg, openX - 5, 42, openW + 10, 8, HEADER_COLOR);
  }

  private static String doorOpeningHeading(ShedDoorType dt) {
    if (dt.isFullOpeningBiFold()) {
      return "1. Structural Opening (+20mm)";
    }
    return dt.isPreHungUnit() ? "1. Rough Opening (+20mm)" : "1. Rough Opening Frame";
  }

  private static String doorMidNote(ShedDoorType dt, boolean firstLine) {
    if (dt.isFullOpeningBiFold()) {
      return firstLine ? "4x jack studs" : "Level DPC (<2mm)";
    }
    if (dt.isPreHungUnit()) {
      return firstLine ? "10mm gap/side" : "Level DPC threshold";
    }
    return firstLine ? "Cut sole plate" : "after raising wall";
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

  private static void appendWindowOpeningPanel(
      StringBuilder svg, int winW, int headerMm, boolean upvc) {
    String heading = "1. " + winW + "x" + winW + "mm Wall Opening";
    svg.append(txt(85, 16, FONT_TITLE, INK_COLOR, heading))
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
    appendDimH(svg, 58, 112, 142, 8, upvc ? winW + "mm (+20mm)" : "600mm (2ft)");
    appendDimV(svg, 38, 52, 100, -5, winW + "mm");
    svg.append(txt(85, 42, FONT_LABEL, INK_COLOR, headerMm + "mm header"));
    if (upvc) {
      svg.append(txt(85, 78, FONT_LABEL, MUTED_COLOR, "10mm gap/side"));
    }
    svg.append(txt(85, 118, FONT_LABEL, MUTED_COLOR, "Cripple studs"));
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
