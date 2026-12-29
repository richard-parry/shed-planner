package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.ElevationSlope.WALL_BOTTOM;
import static com.shedplanner.planner.service.ElevationSlope.WALL_HEIGHT;
import static com.shedplanner.planner.service.ElevationSlope.WALL_LEFT;
import static com.shedplanner.planner.service.ElevationSlope.WALL_WIDTH;

/** Renders single, double, stable doors and fixed/opening/styrene windows on 2D SVG elevations. */
final class ElevationOpeningSvgRenderer {

  private static final String RECT_OPEN = "<rect x='";
  private static final String LINE_OPEN = "<line x1='";
  private static final String Y_ATTR = "' y='";
  private static final String WIDTH_ATTR = "' width='";
  private static final String HEIGHT_ATTR = "' height='";
  private static final String FILL_ATTR = "' fill='";
  private static final String Y1_ATTR = "' y1='";
  private static final String X2_ATTR = "' x2='";
  private static final String Y2_ATTR = "' y2='";
  private static final String STROKE_FRAME = "' stroke='#3e2715' stroke-width='1.5'/>";

  private ElevationOpeningSvgRenderer() {}

  /**
   * Appends SVG door and window elements for either the front or visible side elevation.
   *
   * <p>Used when building 2D elevation diagrams so openings reflect user placement, counts, and
   * door/window styles accurately.
   *
   * <p>Internally, it resolves the visible {@link WallFace}, selects white uPVC or exterior trim
   * fill, delegates to {@link #appendScaledOpenings} when manual openings, multiple face windows,
   * or pre-hung units are configured, and otherwise falls back to fixed-position legacy door and
   * window rendering via {@link ElevationSlope#resolveOpenings} and {@link OpeningsDiagramBuilder}.
   *
   * @param svg target SVG markup buffer
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results
   * @param frontView {@code true} for the front elevation, {@code false} for the side elevation
   */
  static void appendOpenings(
      StringBuilder svg, ShedParameters params, ShedCalculationResult calc, boolean frontView) {
    WallFace face = resolveVisibleFace(params, frontView);
    int faceWindows = WallFrameSpec.windowCountForFace(params, face);
    ShedDoorType dt = params.parsedDoorType();
    String leafFill = dt.isUpvc() ? "#f7fafc" : params.finishSpec().resolveTrimHex();
    if (params.openingsConfig().hasActiveManualOpenings()
        || faceWindows > 1
        || dt.isPreHungUnit()) {
      appendScaledOpenings(svg, params, calc, face, leafFill);
      return;
    }
    ElevationSlope.OpeningPositions positions = ElevationSlope.resolveOpenings(params, frontView);
    if (positions.doorX() >= 0) {
      OpeningsDiagramBuilder.appendElevationDoor(
          svg, positions.doorX(), positions.doubleDoor(), params.isStableDoor(), leafFill);
    }
    if (positions.winX() >= 0) {
      appendStyledWindow(svg, positions.winX(), 70, 40, 24, params.openingsConfig().windowType());
    }
  }

  /**
   * Determines which shed wall face is shown in the current 2D elevation view.
   *
   * <p>Used by {@link #appendOpenings} so the side elevation automatically picks the side wall that
   * contains the door or any side-only windows.
   *
   * <p>Internally, it returns {@link WallFace#FRONT} for {@code frontView}, otherwise prefers the
   * side containing the door ({@code LEFT_SIDE} or {@code RIGHT_SIDE}), or {@code LEFT_SIDE} if
   * only the left side has windows, defaulting to {@code RIGHT_SIDE}.
   *
   * @param params shed configuration parameters
   * @param frontView {@code true} for front view, {@code false} for side view
   * @return the {@link WallFace} rendered in the elevation
   */
  private static WallFace resolveVisibleFace(ShedParameters params, boolean frontView) {
    if (frontView) {
      return WallFace.FRONT;
    }
    if (params.isDoorOnLeftSide()) {
      return WallFace.LEFT_SIDE;
    }
    if (params.isDoorOnRightSide()) {
      return WallFace.RIGHT_SIDE;
    }
    boolean leftOnlyWin =
        WallFrameSpec.windowCountForFace(params, WallFace.LEFT_SIDE) > 0
            && WallFrameSpec.windowCountForFace(params, WallFace.RIGHT_SIDE) == 0;
    return leftOnlyWin ? WallFace.LEFT_SIDE : WallFace.RIGHT_SIDE;
  }

  /**
   * Renders all resolved openings on a wall face scaled proportionally to the SVG wall box.
   *
   * <p>Used by {@link #appendOpenings} when exact opening offsets, multiple windows, or pre-hung
   * doors/windows are active and fixed schematic coordinates would be inaccurate.
   *
   * <p>Internally, it derives wall length and minimum wall height from {@link WallFrameSpec}, maps
   * each {@link ShedOpening} belonging to {@code face} from millimetres into SVG pixel coordinates
   * relative to {@code WALL_LEFT}, {@code WALL_WIDTH}, {@code WALL_BOTTOM}, and {@code WALL_HEIGHT}
   * (clamping minimum rendered size), and dispatches doors to {@link #appendScaledDoor} and windows
   * to {@link #appendStyledWindow}.
   *
   * @param svg target SVG markup buffer
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results
   * @param face wall face whose openings are rendered
   * @param leafFill default SVG hex fill colour for timber door leaves
   */
  private static void appendScaledOpenings(
      StringBuilder svg,
      ShedParameters params,
      ShedCalculationResult calc,
      WallFace face,
      String leafFill) {
    WallFrameSpec wall = WallFrameSpec.forFace(params, calc, face);
    int wallLenMm = Math.max(1000, OpeningLayoutEngine.wallLengthMm(wall));
    int wallHeightMm = Math.max(1800, Math.min(wall.leftHeightMm(), wall.rightHeightMm()));
    ShedWindowType winType = params.openingsConfig().windowType();
    for (ShedOpening op : OpeningLayoutEngine.resolveOpenings(params, calc)) {
      if (op.wall() != face) {
        continue;
      }
      int x = WALL_LEFT + Math.round(op.offsetFromLeftMm() * (WALL_WIDTH / (float) wallLenMm));
      int w = Math.max(12, Math.round(op.widthMm() * (WALL_WIDTH / (float) wallLenMm)));
      int h = Math.max(10, Math.round(op.heightMm() * (WALL_HEIGHT / (float) wallHeightMm)));
      int y =
          WALL_BOTTOM
              - Math.round(
                  (op.sillHeightMm() + op.heightMm()) * (WALL_HEIGHT / (float) wallHeightMm));
      if (op.isDoor()) {
        ShedDoorType dt = ShedDoorType.parse(op.style());
        String fill = dt.isUpvc() ? "#f7fafc" : leafFill;
        appendScaledDoor(svg, x, y, w, h, dt, fill);
      } else {
        appendStyledWindow(svg, x, y, w, h, winType);
      }
    }
  }

  /**
   * Appends SVG geometry for a single scaled door opening according to its {@link ShedDoorType}.
   *
   * <p>Used by {@link #appendScaledOpenings} to draw timber, uPVC, double, French, stable, or
   * multi-panel bi-fold doors with appropriate panel dividers and glazing panes.
   *
   * <p>Internally, it emits the outer door rectangle with uPVC or timber stroke styling, then
   * branches on {@code dt}: bi-fold doors draw {@code panelCount()} vertical mullions and a large
   * glazing pane; double/French doors draw a centre stile and optional twin glass panes; stable
   * doors draw a horizontal split line; and single uPVC doors draw an upper half-glazed pane.
   *
   * @param svg target SVG markup buffer
   * @param x left SVG x-coordinate in pixels
   * @param y top SVG y-coordinate in pixels
   * @param w rendered door width in pixels
   * @param h rendered door height in pixels
   * @param dt parsed door type controlling frame stroke and leaf details
   * @param leafFill SVG fill colour for the door leaf
   */
  private static void appendScaledDoor(
      StringBuilder svg, int x, int y, int w, int h, ShedDoorType dt, String leafFill) {
    svg.append(RECT_OPEN)
        .append(x)
        .append(Y_ATTR)
        .append(y)
        .append(WIDTH_ATTR)
        .append(w)
        .append(HEIGHT_ATTR)
        .append(h)
        .append(FILL_ATTR)
        .append(leafFill)
        .append(
            dt.isUpvc()
                ? "' stroke='#718096' stroke-width='1.5'/>"
                : "' stroke='#3e2715' stroke-width='1.4'/>");
    if (dt.isFullOpeningBiFold()) {
      int panels = dt.panelCount();
      for (int i = 1; i < panels; i++) {
        int px = x + i * w / panels;
        svg.append(LINE_OPEN)
            .append(px)
            .append(Y1_ATTR)
            .append(y)
            .append(X2_ATTR)
            .append(px)
            .append(Y2_ATTR)
            .append(y + h)
            .append("' stroke='#718096' stroke-width='1.2'/>");
      }
      svg.append(RECT_OPEN)
          .append(x + 3)
          .append(Y_ATTR)
          .append(y + 4)
          .append(WIDTH_ATTR)
          .append(Math.max(4, w - 6))
          .append(HEIGHT_ATTR)
          .append(Math.max(6, h - 10))
          .append("' fill='#cfe8f7' opacity='0.75' stroke='#4a5568' stroke-width='0.7'/>");
    } else if (dt == ShedDoorType.DOUBLE || dt.isFrenchDoor()) {
      int mid = x + w / 2;
      svg.append(LINE_OPEN)
          .append(mid)
          .append(Y1_ATTR)
          .append(y)
          .append(X2_ATTR)
          .append(mid)
          .append(Y2_ATTR)
          .append(y + h)
          .append("' stroke='#3e2715' stroke-width='1.2'/>");
      if (dt.isFrenchDoor()) {
        svg.append(RECT_OPEN)
            .append(x + 3)
            .append(Y_ATTR)
            .append(y + 4)
            .append(WIDTH_ATTR)
            .append(Math.max(3, w / 2 - 5))
            .append(HEIGHT_ATTR)
            .append(Math.max(6, h - 12))
            .append("' fill='#cfe8f7' opacity='0.8'/><rect x='")
            .append(mid + 2)
            .append(Y_ATTR)
            .append(y + 4)
            .append(WIDTH_ATTR)
            .append(Math.max(3, w / 2 - 5))
            .append(HEIGHT_ATTR)
            .append(Math.max(6, h - 12))
            .append("' fill='#cfe8f7' opacity='0.8'/>");
      }
    } else if (dt == ShedDoorType.STABLE) {
      int midY = y + h / 2;
      svg.append(LINE_OPEN)
          .append(x)
          .append(Y1_ATTR)
          .append(midY)
          .append(X2_ATTR)
          .append(x + w)
          .append(Y2_ATTR)
          .append(midY)
          .append("' stroke='#3e2715' stroke-width='1.4'/>");
    } else if (dt.isUpvc()) {
      svg.append(RECT_OPEN)
          .append(x + 4)
          .append(Y_ATTR)
          .append(y + 4)
          .append(WIDTH_ATTR)
          .append(Math.max(4, w - 8))
          .append(HEIGHT_ATTR)
          .append(Math.max(6, h / 2 - 4))
          .append("' fill='#cfe8f7' stroke='#718096' stroke-width='0.8'/>");
    }
  }

  /**
   * Appends SVG geometry for a styled window opening (fixed, opening, styrene, or uPVC).
   *
   * <p>Used by both {@link #appendOpenings} and {@link #appendScaledOpenings} to render timber or
   * uPVC frames, crossbars, styrene reflection lines, and opening casement indicators.
   *
   * <p>Internally, it draws the base window rectangle with styrene or glass fill and timber or uPVC
   * frame stroke, adds a thin outer border for uPVC frames, draws a diagonal highlight and returns
   * early for {@link ShedWindowType#STYRENE_PANEL}, or draws centred horizontal/vertical glazing
   * bars plus an inner casement outline and handle dot for opening window types.
   *
   * @param svg target SVG markup buffer
   * @param x left SVG x-coordinate in pixels
   * @param y top SVG y-coordinate in pixels
   * @param w rendered window width in pixels
   * @param h rendered window height in pixels
   * @param winType window style controlling frame colour, glazing bars, and opening sash details
   */
  private static void appendStyledWindow(
      StringBuilder svg, int x, int y, int w, int h, ShedWindowType winType) {
    String paneFill = winType == ShedWindowType.STYRENE_PANEL ? "#e6f4fb" : "#cfe8f7";
    String frameStroke =
        winType.isUpvc() ? "' stroke='#f7fafc' stroke-width='2.4'/>" : STROKE_FRAME;
    svg.append(RECT_OPEN)
        .append(x)
        .append(Y_ATTR)
        .append(y)
        .append(WIDTH_ATTR)
        .append(w)
        .append(HEIGHT_ATTR)
        .append(h)
        .append(FILL_ATTR)
        .append(paneFill)
        .append(frameStroke);
    if (winType.isUpvc()) {
      svg.append(RECT_OPEN)
          .append(x)
          .append(Y_ATTR)
          .append(y)
          .append(WIDTH_ATTR)
          .append(w)
          .append(HEIGHT_ATTR)
          .append(h)
          .append("' fill='none' stroke='#718096' stroke-width='0.9'/>");
    }
    if (winType == ShedWindowType.STYRENE_PANEL) {
      svg.append(LINE_OPEN)
          .append(x + 4)
          .append(Y1_ATTR)
          .append(y + h - 4)
          .append(X2_ATTR)
          .append(x + w - 4)
          .append(Y2_ATTR)
          .append(y + 4)
          .append("' stroke='#ffffff' stroke-width='1.2' opacity='0.8'/>");
      return;
    }
    int mx = x + w / 2;
    int my = y + h / 2;
    String barStroke = winType.isUpvc() ? "#e2e8f0" : "#3e2715";
    svg.append(LINE_OPEN)
        .append(mx)
        .append(Y1_ATTR)
        .append(y)
        .append(X2_ATTR)
        .append(mx)
        .append(Y2_ATTR)
        .append(y + h)
        .append("' stroke='")
        .append(barStroke)
        .append("' stroke-width='1'/>" + LINE_OPEN)
        .append(x)
        .append(Y1_ATTR)
        .append(my)
        .append(X2_ATTR)
        .append(x + w)
        .append(Y2_ATTR)
        .append(my)
        .append("' stroke='")
        .append(barStroke)
        .append("' stroke-width='1'/>");
    if (winType == ShedWindowType.OPENING || winType == ShedWindowType.UPVC_OPENING) {
      svg.append(RECT_OPEN)
          .append(x + 2)
          .append(Y_ATTR)
          .append(y + 2)
          .append(WIDTH_ATTR)
          .append(Math.max(4, w - 4))
          .append(HEIGHT_ATTR)
          .append(Math.max(4, h - 4))
          .append("' fill='none' stroke='#2b6cb0' stroke-width='0.9'/><circle cx='")
          .append(mx + Math.max(2, w / 4))
          .append("' cy='")
          .append(y + h - 4)
          .append("' r='1.3' fill='#2d3748'/>");
    }
  }
}
