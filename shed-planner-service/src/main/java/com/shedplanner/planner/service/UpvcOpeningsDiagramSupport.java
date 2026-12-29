package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.SvgBlueprintPrimitives.ACCENT_BLUE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.GUSSET_FILL;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.INK_COLOR;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.MUTED_COLOR;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.centeredText;

/**
 * Renders blueprint-style SVG installation panels for prefabricated uPVC and pre-hung glazed doors
 * and double-glazed uPVC windows.
 */
final class UpvcOpeningsDiagramSupport {

  private static final String HEADER_COLOR = "#5a3e1b";
  private static final String UPVC_FILL = "#f7fafc";
  private static final String UPVC_STROKE = "#4a5568";
  private static final String TIMBER_FRAME_FILL = "#e2c799";
  private static final String FOAM_FILL = "#fefcbf";
  private static final String FOAM_STROKE = "#d69e2e";
  private static final String GLASS_FILL = "#cfe8f7";
  private static final String PANE_FILL = "#90cdf4";
  private static final String DPC_FILL = "#2d3748";
  private static final String FLASHING_COLOR = "#4a5568";
  private static final String SILICONE_COLOR = "#a0aec0";
  private static final String SW_THIN = "0.2";
  private static final String SW_HAIRLINE = "0.4";
  private static final String SW_LIGHT = "0.6";
  private static final String SW_SOFT = "0.7";
  private static final String SW_MED = "0.8";
  private static final String SW_REG = "0.9";
  private static final double ROUND_EPSILON = 0.01;
  private static final String RECT_OPEN = "<rect x='";
  private static final String Y_ATTR = "' y='";
  private static final String WIDTH_ATTR = "' width='";
  private static final String HEIGHT_ATTR = "' height='";
  private static final String FILL_ATTR = "' fill='";
  private static final String STROKE_ATTR = "' stroke='";
  private static final String STROKE_WIDTH_ATTR = "' stroke-width='";
  private static final String END_SHAPE = "'/>";
  private static final String FONT_TITLE = "7.4";
  private static final String FONT_LABEL = "5.8";
  private static final int RIGHT_CENTER_X = 255;

  private UpvcOpeningsDiagramSupport() {}

  /**
   * Appends the right-hand SVG panel illustrating pre-hung door installation details for the
   * selected door type.
   *
   * <p>Called by the openings blueprint renderer when the shed uses a pre-hung uPVC or glazed
   * French door. Writes the centered panel heading from {@link #preHungDoorHeading} and dispatches
   * to {@link #appendBiFoldPanel}, {@link #appendFrenchDoorPanel}, or {@link
   * #appendSingleUpvcDoorPanel}.
   *
   * @param svg target SVG {@code StringBuilder}
   * @param dt selected pre-hung door type
   */
  static void appendPreHungDoorInstallPanel(StringBuilder svg, ShedDoorType dt) {
    String heading = preHungDoorHeading(dt);
    svg.append(centeredText(RIGHT_CENTER_X, 16, FONT_TITLE, INK_COLOR, heading));
    if (dt.isFullOpeningBiFold()) {
      appendBiFoldPanel(svg, dt);
      return;
    }
    if (dt.isFrenchDoor()) {
      appendFrenchDoorPanel(svg, dt);
      return;
    }
    appendSingleUpvcDoorPanel(svg);
  }

  /**
   * Appends a cross-section SVG panel illustrating pre-hung double-glazed uPVC window installation
   * in a timber wall reveal.
   *
   * <p>Used on window framing blueprints when the configured window type is uPVC. Draws head and
   * sill framing, dashed breather membrane wrap, low-expansion foam perimeter gaps, bridge packers
   * with fixing screws, a multi-chamber uPVC outer frame with clip-in bead, twin-pane DGU with
   * spacer, head drip flashing, and a projecting uPVC stub cill with drain slot, plus callout
   * labels tailored for opening vs. fixed sashes.
   *
   * @param svg target SVG {@code StringBuilder}
   * @param winType configured {@code ShedWindowType} controlling sash callout labels
   */
  static void appendUpvcWindowInstallPanel(StringBuilder svg, ShedWindowType winType) {
    svg.append(
        centeredText(RIGHT_CENTER_X, 16, FONT_TITLE, INK_COLOR, "2. Pre-Hung uPVC Window Install"));
    // Timber wall head and sill framing
    rectStroked(svg, 212, 24, 26, 20, GUSSET_FILL, HEADER_COLOR, SW_REG);
    rectStroked(svg, 212, 116, 26, 20, GUSSET_FILL, HEADER_COLOR, SW_REG);
    // Breather membrane wrapped into reveal
    svg.append("<path d='M241 24V44H212M212 116H241V136' fill='none' stroke='")
        .append(ACCENT_BLUE)
        .append("' stroke-width='1.3' stroke-dasharray='3,2'/>");
    // Low-expansion foam perimeter gaps
    rectStroked(svg, 218, 44, 22, 6, FOAM_FILL, FOAM_STROKE, SW_LIGHT);
    rectStroked(svg, 218, 108, 22, 8, FOAM_FILL, FOAM_STROKE, SW_LIGHT);
    // Blue bridge packers and screw ticks
    rectStroked(svg, 223, 44, 6, 6, ACCENT_BLUE, DPC_FILL, "0.5");
    rectStroked(svg, 223, 108, 6, 8, ACCENT_BLUE, DPC_FILL, "0.5");
    svg.append("<path d='M226 39V51M226 105V119' stroke='")
        .append(DPC_FILL)
        .append("' stroke-width='1.1'/>");
    // Prefabricated multi-chamber uPVC outer frame
    rectStroked(svg, 218, 50, 22, 58, UPVC_FILL, UPVC_STROKE, "1.1");
    // Internal chamber lines + clip-in glazing bead
    svg.append("<path d='M223 50V108M218 59H240M218 99H240' stroke='")
        .append(SILICONE_COLOR)
        .append("' stroke-width='0.7'/>");
    rectStroked(svg, 224, 96, 5, 4, "#e2e8f0", UPVC_STROKE, SW_LIGHT);
    // Double-glazed unit (two parallel panes + spacer bar)
    rectStroked(svg, 230, 56, 3, 46, PANE_FILL, ACCENT_BLUE, SW_LIGHT);
    rectStroked(svg, 235, 56, 3, 46, PANE_FILL, ACCENT_BLUE, SW_LIGHT);
    rectStroked(svg, 233, 98, 2, 4, "#718096", DPC_FILL, SW_HAIRLINE);
    // Head drip flashing over exterior top edge
    svg.append("<path d='M241 36L249 48H258' fill='none' stroke='")
        .append(FLASHING_COLOR)
        .append("' stroke-width='2.2'/>");
    // Projecting uPVC stub cill bedded on neutral-cure silicone with drain slot
    rectStroked(svg, 216, 114, 42, 3, SILICONE_COLOR, UPVC_STROKE, SW_HAIRLINE);
    svg.append("<polygon points='216,108 258,111 258,115 216,114' fill='")
        .append(UPVC_FILL)
        .append(STROKE_ATTR)
        .append(UPVC_STROKE)
        .append(STROKE_WIDTH_ATTR)
        .append("1.0'/>");
    rectStroked(svg, 248, 111, 5, 2, DPC_FILL, DPC_FILL, SW_THIN);
    String unitLabel =
        winType == ShedWindowType.UPVC_OPENING ? "Opening sash + DGU" : "uPVC frame + DGU";
    String footer =
        winType == ShedWindowType.UPVC_OPENING
            ? "De-glaze, pack screws, toe-and-heel sash"
            : "De-glaze, pack screws, keep drains clear";
    svg.append(centeredText(293, 46, FONT_LABEL, DPC_FILL, "Drip flashing"))
        .append(centeredText(293, 59, FONT_LABEL, ACCENT_BLUE, "Packers + screws"))
        .append(centeredText(293, 76, FONT_LABEL, INK_COLOR, unitLabel))
        .append(centeredText(293, 93, FONT_LABEL, "#975a16", "Low-exp foam"))
        .append(centeredText(293, 114, FONT_LABEL, UPVC_STROKE, "uPVC cill + silicone"))
        .append(centeredText(195, 78, FONT_LABEL, MUTED_COLOR, "Inside"))
        .append(centeredText(RIGHT_CENTER_X, 149, "6.2", MUTED_COLOR, footer));
  }

  /**
   * Resolves the panel title string for a pre-hung door installation diagram.
   *
   * <p>Returns distinct headings for bi-fold doors, uPVC French doors, timber French doors, and
   * single uPVC doors.
   *
   * @param dt selected {@code ShedDoorType}
   * @return panel heading text
   */
  private static String preHungDoorHeading(ShedDoorType dt) {
    if (dt.isFullOpeningBiFold()) {
      return "2. Pre-Hung uPVC Bi-Fold Install";
    }
    if (dt == ShedDoorType.FRENCH_UPVC) {
      return "2. Pre-Hung uPVC French Install";
    }
    if (dt == ShedDoorType.FRENCH_TIMBER) {
      return "2. Pre-Hung French Door Install";
    }
    return "2. Pre-Hung uPVC Door Install";
  }

  /**
   * Draws the single pre-hung uPVC door elevation inside a timber reveal shell.
   *
   * <p>Renders the reveal via {@link #appendRevealShell}, outer uPVC frame and leaf, glazed upper
   * sash, lower insulated panel, dashed toe-and-heel diagonal with corner packers, multi-point
   * handle, and footer installation notes.
   *
   * @param svg target SVG {@code StringBuilder}
   */
  private static void appendSingleUpvcDoorPanel(StringBuilder svg) {
    appendRevealShell(svg, 213, 84, 7, 4, true);
    // Prefabricated white uPVC outer frame + leaf
    rectStroked(svg, 224, 34, 62, 92, UPVC_FILL, UPVC_STROKE, "1.3");
    rectStroked(svg, 229, 39, 52, 83, UPVC_FILL, UPVC_STROKE, SW_REG);
    // Glazed upper sash & lower insulated panel
    rectStroked(svg, 234, 44, 42, 42, GLASS_FILL, ACCENT_BLUE, SW_MED);
    rectStroked(svg, 234, 91, 42, 26, "#edf2f7", UPVC_STROKE, SW_SOFT);
    // Toe-and-heel diagonal + corner packers
    svg.append("<line x1='234' y1='86' x2='276' y2='44' stroke='")
        .append(ACCENT_BLUE)
        .append("' stroke-width='0.9' stroke-dasharray='3,2'/>");
    rectStroked(svg, 234, 83, 4, 3, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
    rectStroked(svg, 272, 44, 4, 3, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
    // Multi-point handle
    rectStroked(svg, 277, 81, 2.5, 9, DPC_FILL, DPC_FILL, SW_THIN);
    svg.append(
            centeredText(
                RIGHT_CENTER_X,
                144,
                FONT_LABEL,
                INK_COLOR,
                "Pre-hung unit + cill on neutral silicone"))
        .append(
            centeredText(
                RIGHT_CENTER_X,
                152,
                FONT_LABEL,
                ACCENT_BLUE,
                "Bridge packers @ screws + toe-and-heel"));
  }

  /**
   * Draws the twin-leaf pre-hung French door elevation for either uPVC or glazed timber variants.
   *
   * <p>Selects uPVC or timber frame colors based on {@code dt.isUpvc()}, renders the reveal shell
   * via {@link #appendRevealShell}, draws the twin full-height glazed sashes and central meeting
   * stile handles, and adds either uPVC toe-and-heel diagonal/packer callouts or timber
   * hinge-shimming and sealing guidance.
   *
   * @param svg target SVG {@code StringBuilder}
   * @param dt French door type ({@code FRENCH_UPVC} or {@code FRENCH_TIMBER})
   */
  private static void appendFrenchDoorPanel(StringBuilder svg, ShedDoorType dt) {
    boolean upvc = dt.isUpvc();
    String frameFill = upvc ? UPVC_FILL : TIMBER_FRAME_FILL;
    String frameStroke = upvc ? UPVC_STROKE : HEADER_COLOR;
    appendRevealShell(svg, 196, 118, 6, 4, upvc);
    // Outer frame + twin full-height glazed sashes
    rectStroked(svg, 206, 34, 98, 92, frameFill, frameStroke, "1.3");
    rectStroked(svg, 211, 39, 42, 83, frameFill, frameStroke, SW_REG);
    rectStroked(svg, 257, 39, 42, 83, frameFill, frameStroke, SW_REG);
    rectStroked(svg, 215, 44, 34, 66, GLASS_FILL, ACCENT_BLUE, SW_MED);
    rectStroked(svg, 261, 44, 34, 66, GLASS_FILL, ACCENT_BLUE, SW_MED);
    // Central meeting stile handles
    rectStroked(svg, 250, 77, 2.5, 9, DPC_FILL, DPC_FILL, SW_THIN);
    rectStroked(svg, 257.5, 77, 2.5, 9, DPC_FILL, DPC_FILL, SW_THIN);
    if (upvc) {
      svg.append("<path d='M215 110L249 44M295 110L261 44' stroke='")
          .append(ACCENT_BLUE)
          .append("' stroke-width='0.9' stroke-dasharray='3,2'/>");
      rectStroked(svg, 215, 107, 4, 3, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
      rectStroked(svg, 245, 44, 4, 3, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
      rectStroked(svg, 291, 107, 4, 3, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
      rectStroked(svg, 261, 44, 4, 3, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
      svg.append(
              centeredText(
                  RIGHT_CENTER_X,
                  144,
                  FONT_LABEL,
                  INK_COLOR,
                  "Pre-hung unit + cill on neutral silicone"))
          .append(
              centeredText(
                  RIGHT_CENTER_X,
                  152,
                  FONT_LABEL,
                  ACCENT_BLUE,
                  "Bridge packers @ screws + toe-and-heel"));
      return;
    }
    svg.append(
            centeredText(
                RIGHT_CENTER_X,
                144,
                FONT_LABEL,
                INK_COLOR,
                "Pre-hung glazed frame + DPC threshold"))
        .append(
            centeredText(
                RIGHT_CENTER_X,
                152,
                FONT_LABEL,
                ACCENT_BLUE,
                "Plumb equal diagonals + shim hinges + seal"));
  }

  /**
   * Draws the multi-panel pre-hung uPVC bi-fold door elevation inside a wide timber reveal.
   *
   * <p>Computes per-leaf width from {@code dt.panelCount()}, renders the reveal shell, outer frame,
   * top roller track, level threshold track, and head packers, then loops over each folding leaf to
   * draw glazed panels and alternating fold-direction chevrons before appending footer notes.
   *
   * @param svg target SVG {@code StringBuilder}
   * @param dt bi-fold {@code ShedDoorType} providing panel count
   */
  private static void appendBiFoldPanel(StringBuilder svg, ShedDoorType dt) {
    int panels = dt.panelCount();
    appendRevealShell(svg, 184, 142, 6, 4, true);
    // Outer frame, top roller track, and level bottom threshold track
    rectStroked(svg, 194, 34, 122, 92, UPVC_FILL, UPVC_STROKE, "1.3");
    rectStroked(svg, 196, 36, 118, 5, "#cbd5e0", UPVC_STROKE, SW_SOFT);
    rectStroked(svg, 196, 121, 118, 4, "#cbd5e0", UPVC_STROKE, SW_SOFT);
    // Head packers above roller track
    rectStroked(svg, 224, 30, 6, 4, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
    rectStroked(svg, 280, 30, 6, 4, ACCENT_BLUE, DPC_FILL, SW_HAIRLINE);
    // Glazed folding panels with fold-direction chevrons
    double innerX = 197;
    double innerW = 116;
    double panelW = innerW / panels;
    for (int i = 0; i < panels; i++) {
      double px = innerX + i * panelW;
      rectStroked(svg, px + 1, 42, panelW - 2, 78, UPVC_FILL, UPVC_STROKE, SW_MED);
      rectStroked(svg, px + 3.5, 46, panelW - 7, 66, GLASS_FILL, ACCENT_BLUE, SW_SOFT);
      double cx = px + panelW / 2;
      double arrowDir = (i % 2 == 0) ? 4 : -4;
      svg.append("<path d='M")
          .append(formatNum(cx - arrowDir / 2))
          .append(" 75L")
          .append(formatNum(cx + arrowDir / 2))
          .append(" 79L")
          .append(formatNum(cx - arrowDir / 2))
          .append(" 83' fill='none' stroke='")
          .append(ACCENT_BLUE)
          .append("' stroke-width='0.9'/>");
    }
    svg.append(
            centeredText(
                RIGHT_CENTER_X,
                144,
                FONT_LABEL,
                INK_COLOR,
                panels + "-panel pre-hung track + level DPC (<2mm)"))
        .append(
            centeredText(
                RIGHT_CENTER_X,
                152,
                FONT_LABEL,
                ACCENT_BLUE,
                "Pack every screw + low-exp foam + toe-and-heel"));
  }

  /**
   * Renders the shared structural timber reveal, weatherproofing layers, perimeter foam gap, bridge
   * packers, and threshold cill surrounding a pre-hung door frame.
   *
   * <p>Draws the header and left/right jamb timbers, dashed breather membrane wrap, head drip
   * flashing, low-expansion foam border, three pairs of bridge packers with fixing screw lines at
   * top/mid/bottom jamb positions, external cill (colored for uPVC vs. timber), silicone bed, and
   * DPC threshold strip.
   *
   * @param svg target SVG {@code StringBuilder}
   * @param leftX left x-coordinate of the timber reveal in SVG pixels
   * @param totalW total width across both jambs in SVG pixels
   * @param jambW width of each timber jamb in SVG pixels
   * @param gapW width of the perimeter fitting/foam gap in SVG pixels
   * @param upvc {@code true} to style the cill as white uPVC, {@code false} for timber
   */
  private static void appendRevealShell(
      StringBuilder svg, int leftX, int totalW, int jambW, int gapW, boolean upvc) {
    int rightX = leftX + totalW - jambW;
    int foamLeftX = leftX + jambW;
    int foamRightX = rightX - gapW;
    int frameW = totalW - 2 * (jambW + gapW);
    // Timber reveal header and jambs
    rectStroked(svg, leftX, 24, totalW, 6, GUSSET_FILL, HEADER_COLOR, SW_REG);
    rectStroked(svg, leftX, 30, jambW, 100, GUSSET_FILL, HEADER_COLOR, SW_REG);
    rectStroked(svg, rightX, 30, jambW, 100, GUSSET_FILL, HEADER_COLOR, SW_REG);
    // Breather membrane dashed wrap
    svg.append("<path d='M")
        .append(foamLeftX)
        .append(" 128V30H")
        .append(rightX)
        .append("V128' fill='none' stroke='")
        .append(ACCENT_BLUE)
        .append("' stroke-width='1.0' stroke-dasharray='3,2'/>");
    // Head drip flashing
    rectStroked(svg, foamLeftX, 27, totalW - 2 * jambW, 3, FLASHING_COLOR, DPC_FILL, SW_HAIRLINE);
    // Perimeter low-expansion foam gap
    rectStroked(svg, foamLeftX, 30, totalW - 2 * jambW, gapW, FOAM_FILL, FOAM_STROKE, SW_HAIRLINE);
    rectStroked(svg, foamLeftX, 34, gapW, 92, FOAM_FILL, FOAM_STROKE, SW_HAIRLINE);
    rectStroked(svg, foamRightX, 34, gapW, 92, FOAM_FILL, FOAM_STROKE, SW_HAIRLINE);
    // Blue bridge packers and fixing screws (150mm from corners & mid-jamb)
    for (int py : new int[] {44, 78, 112}) {
      rectStroked(svg, foamLeftX, py, gapW, 5, ACCENT_BLUE, DPC_FILL, "0.3");
      rectStroked(svg, foamRightX, py, gapW, 5, ACCENT_BLUE, DPC_FILL, "0.3");
      svg.append("<path d='M")
          .append(leftX + 2)
          .append(' ')
          .append(py + 2.5)
          .append('H')
          .append(foamLeftX + gapW + 2)
          .append('M')
          .append(foamRightX - 2)
          .append(' ')
          .append(py + 2.5)
          .append('H')
          .append(rightX + jambW - 2)
          .append("' stroke='")
          .append(DPC_FILL)
          .append("' stroke-width='0.9'/>");
    }
    // External cill + silicone bed + DPC threshold strip
    rectStroked(
        svg,
        foamLeftX,
        126,
        frameW + 2 * gapW,
        4,
        upvc ? UPVC_FILL : TIMBER_FRAME_FILL,
        UPVC_STROKE,
        SW_SOFT);
    rectStroked(svg, foamLeftX, 130, totalW - 2 * jambW, 2, SILICONE_COLOR, UPVC_STROKE, "0.3");
    rectStroked(svg, leftX, 132, totalW, 3, DPC_FILL, DPC_FILL, SW_THIN);
  }

  /**
   * Appends a styled {@code <rect>} SVG element using formatted coordinates and dimensions.
   *
   * <p>Centralizes repetitive SVG rectangle attribute serialization across all opening installation
   * diagram helpers, formatting numeric coordinates via {@link #formatNum}.
   *
   * @param svg target SVG {@code StringBuilder}
   * @param x top-left x-coordinate
   * @param y top-left y-coordinate
   * @param w rectangle width
   * @param h rectangle height
   * @param fill SVG fill color
   * @param stroke SVG stroke color
   * @param strokeWidth SVG stroke width string
   */
  private static void rectStroked(
      StringBuilder svg,
      double x,
      double y,
      double w,
      double h,
      String fill,
      String stroke,
      String strokeWidth) {
    svg.append(RECT_OPEN)
        .append(formatNum(x))
        .append(Y_ATTR)
        .append(formatNum(y))
        .append(WIDTH_ATTR)
        .append(formatNum(w))
        .append(HEIGHT_ATTR)
        .append(formatNum(h))
        .append(FILL_ATTR)
        .append(fill)
        .append(STROKE_ATTR)
        .append(stroke)
        .append(STROKE_WIDTH_ATTR)
        .append(strokeWidth)
        .append(END_SHAPE);
  }

  /**
   * Formats a floating-point SVG coordinate compactly, omitting {@code .0} when within {@link
   * #ROUND_EPSILON} of a whole integer.
   *
   * <p>Keeps generated SVG markup concise and readable; falls back to one-decimal {@code
   * Locale.ROOT} formatting when fractional precision is meaningful.
   *
   * @param value numeric coordinate or dimension
   * @return compact numeric string representation
   */
  private static String formatNum(double value) {
    long rounded = Math.round(value);
    if (Math.abs(value - rounded) < ROUND_EPSILON) {
      return Long.toString(rounded);
    }
    return String.format(java.util.Locale.ROOT, "%.1f", value);
  }
}
