package com.shedplanner.planner.service;

import java.util.Locale;

/** Generates compact, parameterized SVG schematics with blueprint dimensions for each stage. */
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods"})
public final class ShedDiagramBuilder {

  private static final int MAX_DIAGRAM_JOISTS = 12;
  private static final int MAX_DIAGRAM_STUDS = 12;
  private static final int SVG_BUFFER_CAPACITY = 2048;
  private static final int CENTER_X = 140;
  private static final int PRIMARY_Y = 135;
  private static final int SECONDARY_Y = 147;
  private static final int TOP_DIM_Y = 18;
  private static final int BOTTOM_DIM_Y = 112;
  private static final int LEFT_DIM_X = 32;
  private static final int RIGHT_DIM_X = 248;
  private static final String SVG_OPEN =
      "<svg viewBox='0 0 280 154' xmlns='http://www.w3.org/2000/svg'>";
  private static final String SVG_CLOSE = "</svg>";
  private static final String PRIMARY_COLOR = "#1a202c";
  private static final String SECONDARY_COLOR = "#4a5568";
  private static final String BROWN_STROKE = "#5a3e1b";
  private static final String DIM_COLOR = "#2d3748";
  private static final String PRIMARY_FONT = "8.5";
  private static final String LINE_X1 = "<line x1='";
  private static final String RECT_X = "<rect x='";
  private static final String MM_OPEN_PAREN = "mm (";
  private static final String TEXT_X = "<text x='";
  private static final String TEXT_CLOSE = "</text>";
  private static final String Y_ATTR = "' y='";
  private static final String CENTRES_SUFFIX = ") centres";
  private static final String OVERHANG_PREFIX = "300mm (1ft) overhang | Pitch ";

  private ShedDiagramBuilder() {}

  public static String buildFoundationSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append("<rect x='46' y='28' width='188' height='74' fill='#edf2f7' stroke='#4a5568'/>");
    boolean quickJack = params.usesQuickJack() && calc.quickJackSpec() != null;
    if (params.isSolidBase()) {
      svg.append(
              "<line x1='46' y1='65' x2='234' y2='65' stroke='#a0aec0' stroke-dasharray='4,4'/>"
                  + "<line x1='140' y1='28' x2='140' y2='102' stroke='#a0aec0'"
                  + " stroke-dasharray='4,4'/>")
          .append(
              text(69, "9", PRIMARY_COLOR, UnitFormatSupport.escapeSvgText(params.baseMaterial())));
    } else {
      appendSupportGrid(
          svg,
          params.usesGroundScrews(),
          quickJack,
          calc.activeBearerRows(),
          calc.supportsPerBearer());
    }
    appendDim(
        svg,
        46,
        TOP_DIM_Y,
        234,
        TOP_DIM_Y,
        -4,
        "W: " + UnitFormatSupport.formatDualMeters(params.widthMeters()));
    appendDim(
        svg,
        LEFT_DIM_X,
        28,
        LEFT_DIM_X,
        102,
        -6,
        "L: " + UnitFormatSupport.formatDualMeters(params.lengthMeters()));
    String bottomDim =
        quickJack
            ? calc.quickJackSpec().rows()
                + "x"
                + calc.quickJackSpec().cols()
                + " grid | "
                + calc.quickJackSpec().basePlateSizeMm()
                + MM_OPEN_PAREN
                + calc.quickJackSpec().basePlateSizeInches()
                + "in) plates"
            : params.isSolidBase()
                ? "+100mm (4in) working margin"
                : calc.activeBearerRows()
                    + " rows x "
                    + calc.supportsPerBearer()
                    + " (max 1.5m / 4ft 11in)";
    appendDim(svg, 46, BOTTOM_DIM_Y, 234, BOTTOM_DIM_Y, 9, bottomDim);

    String dim =
        quickJack
            ? String.format(
                Locale.ROOT,
                "%.1fm x %.1fm (QuickJack: %dx %dmm/%din)",
                params.widthMeters(),
                params.lengthMeters(),
                calc.quickJackSpec().totalJacks(),
                calc.quickJackSpec().basePlateSizeMm(),
                calc.quickJackSpec().basePlateSizeInches())
            : String.format(
                Locale.ROOT,
                "%.1fm x %.1fm (%s)",
                params.widthMeters(),
                params.lengthMeters(),
                params.baseMaterial());
    String imperialDim =
        String.format(
            Locale.ROOT,
            "Imperial: %s x %s",
            UnitFormatSupport.formatFeetInches(params.widthMeters()),
            UnitFormatSupport.formatFeetInches(params.lengthMeters()));
    svg.append(text(PRIMARY_Y, PRIMARY_FONT, PRIMARY_COLOR, UnitFormatSupport.escapeSvgText(dim)))
        .append(
            text(SECONDARY_Y, "8", SECONDARY_COLOR, UnitFormatSupport.escapeSvgText(imperialDim)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildFloorFramingSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append(
            "<rect x='46' y='28' width='188' height='74' fill='#fdf6e7' stroke='#8b5a2b'"
                + " stroke-width='3'/>");
    int count = Math.min(MAX_DIAGRAM_JOISTS, Math.max(2, calc.floorJoistCount()));
    for (int i = 1; i < count - 1; i++) {
      int x = 46 + i * 188 / (count - 1);
      svg.append(LINE_X1)
          .append(x)
          .append("' y1='28' x2='")
          .append(x)
          .append("' y2='102' stroke='#8b5a2b' stroke-width='1.5'/>");
    }
    appendDim(
        svg,
        46,
        TOP_DIM_Y,
        234,
        TOP_DIM_Y,
        -4,
        "L: " + UnitFormatSupport.formatDualMeters(params.lengthMeters()));
    appendDim(
        svg,
        LEFT_DIM_X,
        28,
        LEFT_DIM_X,
        102,
        -6,
        "W: " + UnitFormatSupport.formatDualMeters(params.widthMeters()));
    appendDim(
        svg,
        46,
        BOTTOM_DIM_Y,
        234,
        BOTTOM_DIM_Y,
        9,
        "Joists @ "
            + params.studSpacingMm()
            + MM_OPEN_PAREN
            + UnitFormatSupport.formatSpacingInches(params.studSpacingMm())
            + CENTRES_SUFFIX);

    String framingLine =
        UnitFormatSupport.formatTimberDual(calc.selectedFloorOption().section())
            + " @ "
            + params.studSpacingMm()
            + MM_OPEN_PAREN
            + UnitFormatSupport.formatSpacingInches(params.studSpacingMm())
            + ")";
    String deckLine =
        params.usesFlooringBoards22mm()
            ? calc.flooring22Boards() + "x " + UnitFormatSupport.formatThicknessDual(22) + " boards"
            : calc.osb18FloorSheets() + "x " + UnitFormatSupport.formatThicknessDual(18) + " OSB";
    svg.append(
            text(
                PRIMARY_Y,
                PRIMARY_FONT,
                PRIMARY_COLOR,
                UnitFormatSupport.escapeSvgText(framingLine)))
        .append(text(SECONDARY_Y, "8", SECONDARY_COLOR, UnitFormatSupport.escapeSvgText(deckLine)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildWallFramingSvg(ShedParameters params, ShedCalculationResult calc) {
    return buildWallFramingSvg(params, calc, WallFace.FRONT);
  }

  public static String buildWallFramingSvg(
      ShedParameters params, ShedCalculationResult calc, WallFace face) {
    WallFrameSpec spec = WallFrameSpec.forFace(params, calc, face);
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN);
    if (spec.isTapered()) {
      svg.append("<polygon points='46,")
          .append(spec.leftTopY())
          .append(" 234,")
          .append(spec.rightTopY())
          .append(" 234,102 46,102' fill='#f7efe5' stroke='#8b5a2b' stroke-width='3'/>");
    } else {
      svg.append("<rect x='46' y='")
          .append(spec.leftTopY())
          .append("' width='188' height='")
          .append(WallFrameSpec.FRAME_BOTTOM_Y - spec.leftTopY())
          .append("' fill='#f7efe5' stroke='#8b5a2b' stroke-width='3'/>");
    }
    int bays = Math.min(MAX_DIAGRAM_STUDS, Math.max(3, spec.studCount() - 1));
    for (int i = 1; i < bays; i++) {
      int x = WallFrameSpec.FRAME_LEFT_X + i * WallFrameSpec.FRAME_WIDTH_PX / bays;
      svg.append(LINE_X1)
          .append(x)
          .append("' y1='")
          .append(spec.studTopY(x))
          .append("' x2='")
          .append(x)
          .append("' y2='102' stroke='#8b5a2b' stroke-width='1.5'/>");
    }
    appendWallOpenings(svg, spec, params);
    appendDim(
        svg,
        46,
        TOP_DIM_Y,
        234,
        TOP_DIM_Y,
        -4,
        UnitFormatSupport.formatDualMeters(spec.wallLengthMeters()));
    appendDim(
        svg,
        LEFT_DIM_X,
        spec.leftTopY(),
        LEFT_DIM_X,
        WallFrameSpec.FRAME_BOTTOM_Y,
        -6,
        UnitFormatSupport.formatDualMeters(spec.leftHeightMm() / 1000.0));
    if (spec.isTapered()) {
      appendDim(
          svg,
          RIGHT_DIM_X,
          spec.rightTopY(),
          RIGHT_DIM_X,
          WallFrameSpec.FRAME_BOTTOM_Y,
          9,
          UnitFormatSupport.formatDualMeters(spec.rightHeightMm() / 1000.0));
    }
    appendDim(
        svg,
        46,
        BOTTOM_DIM_Y,
        234,
        BOTTOM_DIM_Y,
        9,
        "Studs @ "
            + params.studSpacingMm()
            + MM_OPEN_PAREN
            + UnitFormatSupport.formatSpacingInches(params.studSpacingMm())
            + CENTRES_SUFFIX);

    double leftM = spec.leftHeightMm() / 1000.0;
    String dimLine =
        spec.isTapered()
            ? String.format(
                Locale.ROOT,
                "%s: %s | %.1fm-%.1fm (%s-%s)",
                spec.face().shortLabel(),
                UnitFormatSupport.formatDualMeters(spec.wallLengthMeters()),
                leftM,
                spec.rightHeightMm() / 1000.0,
                UnitFormatSupport.formatFeetInches(leftM),
                UnitFormatSupport.formatFeetInches(spec.rightHeightMm() / 1000.0))
            : String.format(
                Locale.ROOT,
                "%s: %s x %s H",
                spec.face().shortLabel(),
                UnitFormatSupport.formatDualMeters(spec.wallLengthMeters()),
                UnitFormatSupport.formatDualMeters(leftM));
    String studLine =
        UnitFormatSupport.formatTimberDual(calc.wallStudSection())
            + " @ "
            + params.studSpacingMm()
            + MM_OPEN_PAREN
            + UnitFormatSupport.formatSpacingInches(params.studSpacingMm())
            + ") | "
            + spec.studCount()
            + " studs | "
            + spec.openingsSummary();
    svg.append(text(PRIMARY_Y, "8", PRIMARY_COLOR, UnitFormatSupport.escapeSvgText(dimLine)))
        .append(
            text(SECONDARY_Y, "7.8", SECONDARY_COLOR, UnitFormatSupport.escapeSvgText(studLine)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  private static void appendWallOpenings(
      StringBuilder svg, WallFrameSpec spec, ShedParameters params) {
    if (spec.doorSlot() != WallFrameSpec.DoorSlot.NONE) {
      appendWallDoorOpening(svg, spec, params.parsedDoorType());
    }
    appendWallWindowOpenings(svg, spec, params.openingsConfig().windowType());
  }

  private static void appendWallDoorOpening(
      StringBuilder svg, WallFrameSpec spec, ShedDoorType doorType) {
    boolean wide = spec.doubleDoor();
    int doorX = resolveWallDoorX(spec.doorSlot(), wide);
    int doorW = wide ? 64 : 42;
    int doorCenterX = doorX + doorW / 2;
    String doorTitle = doorFrameLabel(doorType, wide);
    String doorMetric = doorFrameMetric(doorType, wide);
    String doorImperial = doorFrameImperial(doorType, wide);
    String doorStroke = doorType.isUpvc() ? SECONDARY_COLOR : BROWN_STROKE;
    String doorFill = doorType.isUpvc() ? "#f7fafc" : "#ffffff";
    svg.append(RECT_X)
        .append(doorX)
        .append("' y='46' width='")
        .append(doorW)
        .append("' height='56' fill='")
        .append(doorFill)
        .append("' stroke='")
        .append(doorStroke)
        .append("' stroke-width='2'/>")
        .append(LINE_X1)
        .append(doorX - 3)
        .append("' y1='44' x2='")
        .append(doorX + doorW + 3)
        .append("' y2='44' stroke='")
        .append(BROWN_STROKE)
        .append("' stroke-width='")
        .append(wide ? "3.5" : "2.5")
        .append("'/>");
    if (wide) {
      svg.append(LINE_X1)
          .append(doorCenterX)
          .append("' y1='46' x2='")
          .append(doorCenterX)
          .append("' y2='102' stroke='#8b5a2b' stroke-dasharray='3,2' stroke-width='1'/>");
    }
    appendSvgLabel(svg, doorCenterX, 66, wide ? "5.8" : "6.5", doorStroke, doorTitle);
    appendSvgLabel(svg, doorCenterX, 76, "5.5", DIM_COLOR, doorMetric);
    appendSvgLabel(svg, doorCenterX, 85, wide ? "4.8" : "5", SECONDARY_COLOR, doorImperial);
  }

  private static int resolveWallDoorX(WallFrameSpec.DoorSlot slot, boolean wide) {
    return switch (slot) {
      case LEFT -> wide ? 56 : 60;
      case RIGHT -> wide ? 160 : 178;
      default -> wide ? 108 : 119;
    };
  }

  private static String doorFrameLabel(ShedDoorType doorType, boolean wide) {
    if (!wide) {
      return doorType.isUpvc() ? "uPVC DOOR" : "DOOR";
    }
    if (doorType.isFullOpeningBiFold()) {
      return "uPVC BI-FOLD";
    }
    if (doorType == ShedDoorType.FRENCH_UPVC) {
      return "uPVC FRENCH";
    }
    return doorType == ShedDoorType.FRENCH_TIMBER ? "FRENCH DOORS" : "DOUBLE DOOR";
  }

  private static String doorFrameMetric(ShedDoorType doorType, boolean wide) {
    if (doorType.isPreHungUnit()) {
      return String.format(
          Locale.ROOT,
          "%.2fx%.2fm",
          doorType.roughWidthMm() / 1000.0,
          doorType.roughHeightMm() / 1000.0);
    }
    return wide ? "1.5x1.9m" : "0.85x1.9m";
  }

  private static String doorFrameImperial(ShedDoorType doorType, boolean wide) {
    if (doorType.isPreHungUnit()) {
      return UnitFormatSupport.formatFeetInches(doorType.roughWidthMm() / 1000.0)
          + " x "
          + UnitFormatSupport.formatFeetInches(doorType.roughHeightMm() / 1000.0);
    }
    return wide ? "4ft 11in x 6ft 3in" : "2ft 9in x 6ft 3in";
  }

  private static void appendWallWindowOpenings(
      StringBuilder svg, WallFrameSpec spec, ShedWindowType winType) {
    String winStroke = winType.isUpvc() ? "#f7fafc" : BROWN_STROKE;
    String winLineStroke = winType.isUpvc() ? SECONDARY_COLOR : BROWN_STROKE;
    String winMetric = winType.isUpvc() ? "0.62x0.62m" : "0.6x0.6m";
    String winSubLabel = winType.isUpvc() ? "uPVC (+20mm)" : "2ft x 2ft";
    for (int winX : spec.windowXs()) {
      int winCenterX = winX + 18;
      svg.append(RECT_X)
          .append(winX)
          .append("' y='52' width='36' height='24' fill='#cfe8f7' stroke='")
          .append(winStroke)
          .append("' stroke-width='")
          .append(winType.isUpvc() ? "2.0" : "1.5")
          .append("'/>");
      if (winType.isUpvc()) {
        svg.append(RECT_X)
            .append(winX)
            .append("' y='52' width='36' height='24' fill='none' stroke='")
            .append(SECONDARY_COLOR)
            .append("' stroke-width='0.8'/>");
      }
      svg.append(LINE_X1)
          .append(winCenterX)
          .append("' y1='52' x2='")
          .append(winCenterX)
          .append("' y2='76' stroke='")
          .append(winLineStroke)
          .append("' stroke-width='1'/>")
          .append(LINE_X1)
          .append(winX)
          .append("' y1='64' x2='")
          .append(winX + 36)
          .append("' y2='64' stroke='")
          .append(winLineStroke)
          .append("' stroke-width='1'/>");
      appendSvgLabel(svg, winCenterX, 83, "5.5", DIM_COLOR, winMetric);
      appendSvgLabel(svg, winCenterX, 90, "5", SECONDARY_COLOR, winSubLabel);
    }
  }

  private static void appendSvgLabel(
      StringBuilder svg, int x, int y, String fontSize, String fill, String label) {
    svg.append(TEXT_X)
        .append(x)
        .append(Y_ATTR)
        .append(y)
        .append("' text-anchor='middle' font-size='")
        .append(fontSize)
        .append("' fill='")
        .append(fill)
        .append("'>")
        .append(UnitFormatSupport.escapeSvgText(label))
        .append(TEXT_CLOSE);
  }

  public static String buildRoofProfileSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    String profile;
    if (params.isFlatRoof()) {
      profile =
          "<polygon points='64,60 216,68 216,102 64,102' fill='#e8d5b7' stroke='#8b5a2b'/>"
              + "<polygon points='48,52 232,60 232,68 48,60' fill='#4a5568' stroke='#1a202c'/>";
    } else if (lowerRoof.contains("pent")) {
      profile =
          "<polygon points='64,46 216,68 216,102 64,102' fill='#e8d5b7' stroke='#8b5a2b'/>"
              + "<polygon points='48,36 232,62 232,70 48,44' fill='#4a5568' stroke='#1a202c'/>";
    } else if (lowerRoof.contains("lean")) {
      profile =
          "<line x1='64' y1='32' x2='64' y2='104' stroke='#64748b' stroke-width='2.5'/>"
              + "<polygon points='64,46 216,68 216,102 64,102' fill='#e8d5b7' stroke='#8b5a2b'/>"
              + "<polygon points='64,38 232,62 232,70 64,46' fill='#4a5568' stroke='#1a202c'/>";
    } else if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      profile =
          "<polygon points='50,70 78,38 140,26 202,38 230,70' fill='#4a5568' stroke='#1a202c'/>"
              + "<rect x='64' y='70' width='152' height='32' fill='#e8d5b7' stroke='#8b5a2b'/>";
    } else {
      profile =
          "<polygon points='48,68 140,28 232,68' fill='#4a5568' stroke='#1a202c'/>"
              + "<rect x='64' y='68' width='152' height='34' fill='#e8d5b7' stroke='#8b5a2b'/>";
    }
    svg.append(SVG_OPEN).append(profile);
    appendDim(
        svg,
        48,
        TOP_DIM_Y,
        232,
        TOP_DIM_Y,
        -4,
        String.format(Locale.ROOT, "%s%.1f deg", OVERHANG_PREFIX, calc.roofPitchDegrees()));
    appendDim(
        svg,
        LEFT_DIM_X,
        68,
        LEFT_DIM_X,
        102,
        -6,
        "Eaves: " + UnitFormatSupport.formatDualMeters(params.heightMeters()));
    appendDim(
        svg,
        RIGHT_DIM_X,
        28,
        RIGHT_DIM_X,
        102,
        9,
        "Peak: " + UnitFormatSupport.formatDualMeters(params.heightMeters() + calc.roofRiseM()));
    appendDim(
        svg,
        64,
        BOTTOM_DIM_Y,
        216,
        BOTTOM_DIM_Y,
        9,
        "Span: " + UnitFormatSupport.formatDualMeters(calc.roofClearSpanM()));

    String roofLine =
        params.isFlatRoof()
            ? String.format(
                Locale.ROOT,
                "%s (%.1f deg) | %s",
                params.roofType(),
                calc.roofPitchDegrees(),
                UnitFormatSupport.formatTimberDual(calc.rafterSection()))
            : params.roofType() + " | " + UnitFormatSupport.formatTimberDual(calc.rafterSection());
    String spanLine =
        String.format(
            Locale.ROOT,
            "%dx %s OSB | Span %s",
            calc.osb18RoofSheets(),
            UnitFormatSupport.formatThicknessDual(18),
            UnitFormatSupport.formatDualMeters(calc.roofClearSpanM()));
    svg.append(
            text(PRIMARY_Y, PRIMARY_FONT, PRIMARY_COLOR, UnitFormatSupport.escapeSvgText(roofLine)))
        .append(text(SECONDARY_Y, "8", SECONDARY_COLOR, UnitFormatSupport.escapeSvgText(spanLine)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  public static String buildCladdingSectionSvg(ShedParameters params, ShedCalculationResult calc) {
    int wallThickMm = calc.wallStudSection().depthMm() + 31;
    String claddingLine =
        String.format(
            Locale.ROOT,
            "Cladding: %d m2 (%d sq ft)",
            calc.claddingAreaM2(),
            UnitFormatSupport.toSqFt(calc.claddingAreaM2()));
    String membraneLine =
        String.format(Locale.ROOT, "Membrane: %d rolls", calc.breatherMembraneRolls());
    StringBuilder svg = new StringBuilder(SVG_BUFFER_CAPACITY);
    svg.append(SVG_OPEN)
        .append(
            "<rect x='42' y='30' width='30' height='70' fill='#d6a77a' stroke='#6b4423'/>"
                + "<rect x='72' y='30' width='16' height='70' fill='#e2c799' stroke='#6b4423'/>"
                + "<rect x='88' y='30' width='10' height='70' fill='#90cdf4' stroke='#2b6cb0'/>"
                + "<rect x='98' y='30' width='20' height='70' fill='#a0522d' stroke='#4a2511'/>"
                + "<text x='126' y='46' font-size='8.5' fill='#2d3748'>Stud: ")
        .append(
            UnitFormatSupport.escapeSvgText(
                UnitFormatSupport.formatTimberDual(calc.wallStudSection())))
        .append(TEXT_CLOSE + "<text x='126' y='62' font-size='8.5' fill='#2d3748'>")
        .append(UnitFormatSupport.escapeSvgText(UnitFormatSupport.formatThicknessDual(9)))
        .append(
            " OSB3 Sheathing</text>"
                + "<text x='126' y='78' font-size='8.5' fill='#2d3748'>Breather Membrane</text>"
                + "<text x='126' y='94' font-size='8.5' fill='#2d3748'>")
        .append(UnitFormatSupport.escapeSvgText(params.cladding()))
        .append(TEXT_CLOSE);
    appendDim(
        svg,
        42,
        TOP_DIM_Y,
        118,
        TOP_DIM_Y,
        -4,
        "Wall ~" + wallThickMm + MM_OPEN_PAREN + Math.round(wallThickMm / 25.4) + "in)");
    appendDim(
        svg,
        28,
        30,
        28,
        100,
        -6,
        "H: " + UnitFormatSupport.formatDualMeters(params.heightMeters()));
    appendDim(
        svg, 42, BOTTOM_DIM_Y, 234, BOTTOM_DIM_Y, 9, "Keep cladding >=150mm (6in) above soil");
    svg.append(
            text(
                PRIMARY_Y,
                PRIMARY_FONT,
                PRIMARY_COLOR,
                UnitFormatSupport.escapeSvgText(claddingLine)))
        .append(
            text(SECONDARY_Y, "8", SECONDARY_COLOR, UnitFormatSupport.escapeSvgText(membraneLine)))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  private static void appendSupportGrid(
      StringBuilder svg, boolean screws, boolean quickJack, int bearerRows, int supportsPerBearer) {
    int rows = Math.max(2, bearerRows);
    int cols = Math.max(2, supportsPerBearer);
    for (int r = 0; r < rows; r++) {
      int y = 36 + r * 58 / (rows - 1);
      svg.append(LINE_X1 + "54' y1='")
          .append(y)
          .append("' x2='226' y2='")
          .append(y)
          .append("' stroke='#8b5a2b' stroke-width='3'/>");
      for (int c = 0; c < cols; c++) {
        int x = 54 + c * 172 / (cols - 1);
        if (quickJack) {
          svg.append("<circle cx='")
              .append(x)
              .append("' cy='")
              .append(y)
              .append("' r='5.5' fill='#d97706' stroke='#92400e'/><circle cx='")
              .append(x)
              .append("' cy='")
              .append(y)
              .append("' r='2.5' fill='#1a202c'/>");
        } else if (screws) {
          svg.append("<circle cx='")
              .append(x)
              .append("' cy='")
              .append(y)
              .append("' r='4' fill='#2b6cb0' stroke='#1a365d'/>");
        } else {
          svg.append(RECT_X)
              .append(x - 4)
              .append("' y='")
              .append(y - 4)
              .append("' width='8' height='8' fill='#718096' stroke='#2d3748'/>");
        }
      }
    }
  }

  private static void appendDim(
      StringBuilder svg, int x1, int y1, int x2, int y2, int textOffset, String label) {
    svg.append("<path d='");
    if (y1 == y2) {
      int mx = (x1 + x2) / 2;
      int ty = y1 + textOffset;
      svg.append('M')
          .append(x1)
          .append(' ')
          .append(y1 - 3)
          .append("v6M")
          .append(x2)
          .append(' ')
          .append(y1 - 3)
          .append("v6M")
          .append(x1)
          .append(' ')
          .append(y1)
          .append('H')
          .append(x2)
          .append("' stroke='#2d3748' stroke-width='0.8' fill='none'/>" + TEXT_X)
          .append(mx)
          .append(Y_ATTR)
          .append(ty)
          .append("' text-anchor='middle' font-size='6.8' fill='")
          .append(DIM_COLOR)
          .append("'>");
    } else {
      int tx = x1 + textOffset;
      int my = (y1 + y2) / 2;
      svg.append('M')
          .append(x1 - 3)
          .append(' ')
          .append(y1)
          .append("h6M")
          .append(x1 - 3)
          .append(' ')
          .append(y2)
          .append("h6M")
          .append(x1)
          .append(' ')
          .append(y1)
          .append('V')
          .append(y2)
          .append("' stroke='#2d3748' stroke-width='0.8' fill='none'/>" + TEXT_X)
          .append(tx)
          .append(Y_ATTR)
          .append(my)
          .append("' text-anchor='middle' font-size='6.8' fill='")
          .append(DIM_COLOR)
          .append("' transform='rotate(-90 ")
          .append(tx)
          .append(' ')
          .append(my)
          .append(")'>");
    }
    svg.append(UnitFormatSupport.escapeSvgText(label)).append(TEXT_CLOSE);
  }

  private static String text(int y, String fontSize, String fill, String content) {
    return TEXT_X
        + CENTER_X
        + Y_ATTR
        + y
        + "' text-anchor='middle' font-size='"
        + fontSize
        + "' fill='"
        + fill
        + "'>"
        + content
        + TEXT_CLOSE;
  }
}
