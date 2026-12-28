package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.OpeningValidationIssueDto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Single source of truth for both automatic opening placement and manual opening validation.
 *
 * <p>Guarantees that auto-generated layouts always satisfy the exact clearance, head-height,
 * dimension-bound, and overlap rules enforced by {@link OpeningValidator}.
 */
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods"})
final class OpeningLayoutEngine {

  static final int MIN_CORNER_CLEARANCE_MM = 150;
  static final int MIN_OPENING_GAP_MM = 150;
  static final int MIN_HEAD_CLEARANCE_MM = 120;

  static final int MIN_DOOR_WIDTH_MM = 600;
  static final int MAX_DOOR_WIDTH_MM = 3600;
  static final int MIN_DOOR_HEIGHT_MM = 1600;
  static final int MAX_DOOR_HEIGHT_MM = 2200;

  static final int MIN_WINDOW_WIDTH_MM = 300;
  static final int MAX_WINDOW_WIDTH_MM = 1800;
  static final int MIN_WINDOW_HEIGHT_MM = 300;
  static final int MAX_WINDOW_HEIGHT_MM = 1200;
  static final int MIN_WINDOW_SILL_MM = 400;

  static final int DEFAULT_WINDOW_WIDTH_MM = 600;
  static final int DEFAULT_WINDOW_HEIGHT_MM = 600;
  static final int DEFAULT_WINDOW_SILL_MM = 1050;

  private static final List<WallFace> SPILLOVER_ORDER =
      List.of(WallFace.RIGHT_SIDE, WallFace.LEFT_SIDE, WallFace.FRONT, WallFace.BACK);

  private static final Map<String, List<WallFace>> PLACEMENT_PREFERENCES =
      Map.of(
          "both sides", List.of(WallFace.LEFT_SIDE, WallFace.RIGHT_SIDE),
          "front & left side", List.of(WallFace.FRONT, WallFace.LEFT_SIDE),
          "front & right side", List.of(WallFace.FRONT, WallFace.RIGHT_SIDE),
          "left side", List.of(WallFace.LEFT_SIDE),
          "right side", List.of(WallFace.RIGHT_SIDE),
          "back", List.of(WallFace.BACK),
          "front", List.of(WallFace.FRONT));

  private OpeningLayoutEngine() {}

  static List<ShedOpening> resolveOpenings(ShedParameters params, ShedCalculationResult calc) {
    if (params.openingsConfig().hasActiveManualOpenings()) {
      return params.openingsConfig().manualOpenings();
    }
    return generateAutoOpenings(params, calc);
  }

  static List<ShedOpening> generateAutoOpenings(ShedParameters params, ShedCalculationResult calc) {
    Map<WallFace, WallFrameSpec> walls = wallSpecsByFace(params, calc);
    List<ShedOpening> placed = new ArrayList<>();
    ShedOpening door = buildAutoDoor(params, walls);
    placed.add(door);

    int targetWindows = targetWindowCount(params);
    if (targetWindows <= 0) {
      return List.copyOf(placed);
    }
    placeAutoWindows(placed, params, walls, door, targetWindows);
    return List.copyOf(placed);
  }

  static List<OpeningValidationIssueDto> validate(
      List<ShedOpening> openings, ShedParameters params, ShedCalculationResult calc) {
    return OpeningValidator.validate(
        openings, wallSpecsByFace(params, calc), params.leanToBlockedWall());
  }

  static int wallHeightAtMm(WallFrameSpec wall, int xMm) {
    int wallLenMm = wallLengthMm(wall);
    if (wallLenMm <= 0 || wall.leftHeightMm() == wall.rightHeightMm()) {
      return wall.leftHeightMm();
    }
    int clampedX = Math.max(0, Math.min(wallLenMm, xMm));
    double ratio = clampedX / (double) wallLenMm;
    return (int)
        Math.round(wall.leftHeightMm() + ratio * (wall.rightHeightMm() - wall.leftHeightMm()));
  }

  static int minWallHeightAcrossSpanMm(WallFrameSpec wall, int startXMm, int widthMm) {
    return Math.min(
        wallHeightAtMm(wall, startXMm), wallHeightAtMm(wall, startXMm + Math.max(0, widthMm)));
  }

  static int wallLengthMm(WallFrameSpec wall) {
    return (int) Math.round(wall.wallLengthMeters() * 1000.0);
  }

  private static void placeAutoWindows(
      List<ShedOpening> placed,
      ShedParameters params,
      Map<WallFace, WallFrameSpec> walls,
      ShedOpening door,
      int targetWindows) {
    List<WallFace> preferredOrder = buildPreferredWallOrder(params);
    Map<WallFace, List<ShedOpening>> byWall = initWallMap();
    byWall.get(door.wall()).add(door);
    ShedWindowType windowType = params.openingsConfig().windowType();

    int windowIndex = 1;
    boolean progress = true;
    while (windowIndex <= targetWindows && progress) {
      progress = false;
      for (WallFace face : preferredOrder) {
        if (windowIndex > targetWindows) {
          break;
        }
        ShedOpening candidate =
            tryPlaceWindowOnWall("W" + windowIndex, windowType, walls.get(face), byWall.get(face));
        if (candidate != null) {
          byWall.get(face).add(candidate);
          placed.add(candidate);
          windowIndex++;
          progress = true;
        }
      }
    }
  }

  private static Map<WallFace, List<ShedOpening>> initWallMap() {
    Map<WallFace, List<ShedOpening>> map = new EnumMap<>(WallFace.class);
    map.put(WallFace.FRONT, new ArrayList<>());
    map.put(WallFace.BACK, new ArrayList<>());
    map.put(WallFace.LEFT_SIDE, new ArrayList<>());
    map.put(WallFace.RIGHT_SIDE, new ArrayList<>());
    return map;
  }

  private static ShedOpening buildAutoDoor(
      ShedParameters params, Map<WallFace, WallFrameSpec> walls) {
    WallFace doorWall = resolveDoorWall(params);
    WallFrameSpec wall = walls.get(doorWall);
    int wallLenMm = wallLengthMm(wall);
    ShedDoorType dt = params.parsedDoorType();
    int widthMm =
        Math.min(
            dt.roughWidthMm(),
            Math.max(MIN_DOOR_WIDTH_MM, wallLenMm - 2 * MIN_CORNER_CLEARANCE_MM));
    int maxOffset =
        Math.max(MIN_CORNER_CLEARANCE_MM, wallLenMm - MIN_CORNER_CLEARANCE_MM - widthMm);
    int offsetMm = computeDoorOffset(params, wallLenMm, widthMm, maxOffset);
    int minTop = minWallHeightAcrossSpanMm(wall, offsetMm, widthMm);
    int heightMm =
        clamp(
            Math.min(dt.roughHeightMm(), minTop - MIN_HEAD_CLEARANCE_MM),
            MIN_DOOR_HEIGHT_MM,
            MAX_DOOR_HEIGHT_MM);
    return new ShedOpening(
        "D1", ShedOpening.OpeningKind.DOOR, doorWall, offsetMm, widthMm, heightMm, 0, dt.label());
  }

  private static int computeDoorOffset(
      ShedParameters params, int wallLenMm, int widthMm, int maxOffset) {
    int edgeInset = (int) Math.round(wallLenMm * 0.14);
    if (params.isDoorFrontLeft()) {
      return clamp(edgeInset, MIN_CORNER_CLEARANCE_MM, maxOffset);
    }
    if (params.isDoorFrontRight()) {
      return clamp(wallLenMm - widthMm - edgeInset, MIN_CORNER_CLEARANCE_MM, maxOffset);
    }
    return clamp((wallLenMm - widthMm) / 2, MIN_CORNER_CLEARANCE_MM, maxOffset);
  }

  private static ShedOpening tryPlaceWindowOnWall(
      String id, ShedWindowType windowType, WallFrameSpec wall, List<ShedOpening> existing) {
    Interval best =
        computeFreeIntervals(wallLengthMm(wall), existing).stream()
            .filter(iv -> iv.length() >= MIN_WINDOW_WIDTH_MM)
            .max(Comparator.comparingInt(Interval::length))
            .orElse(null);
    if (best == null) {
      return null;
    }
    int defaultSizeMm = windowType.roughOpeningSizeMm();
    int widthMm = Math.min(defaultSizeMm, best.length());
    int offsetMm = best.start() + (best.length() - widthMm) / 2;
    if (existing.stream().noneMatch(ShedOpening::isWindow)
        && best.length() >= 2 * defaultSizeMm + MIN_OPENING_GAP_MM) {
      int pairMargin = Math.max(0, (best.length() - (2 * widthMm + MIN_OPENING_GAP_MM)) / 3);
      offsetMm = best.start() + pairMargin;
    }
    int maxWinTop = minWallHeightAcrossSpanMm(wall, offsetMm, widthMm) - MIN_HEAD_CLEARANCE_MM;
    int heightMm = defaultSizeMm;
    int sillMm = Math.min(DEFAULT_WINDOW_SILL_MM, maxWinTop - heightMm);
    if (sillMm < MIN_WINDOW_SILL_MM) {
      heightMm = Math.min(defaultSizeMm, maxWinTop - MIN_WINDOW_SILL_MM);
      sillMm = MIN_WINDOW_SILL_MM;
    }
    if (heightMm < MIN_WINDOW_HEIGHT_MM) {
      return null;
    }
    return new ShedOpening(
        id,
        ShedOpening.OpeningKind.WINDOW,
        wall.face(),
        offsetMm,
        widthMm,
        heightMm,
        sillMm,
        windowType.label());
  }

  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  private static List<Interval> computeFreeIntervals(int wallLenMm, List<ShedOpening> existing) {
    int lo = MIN_CORNER_CLEARANCE_MM;
    int hi = wallLenMm - MIN_CORNER_CLEARANCE_MM;
    if (hi <= lo) {
      return List.of();
    }
    List<ShedOpening> sorted =
        existing.stream().sorted(Comparator.comparingInt(ShedOpening::offsetFromLeftMm)).toList();
    List<Interval> result = new ArrayList<>();
    int cursor = lo;
    for (ShedOpening op : sorted) {
      int blockedStart = op.offsetFromLeftMm() - MIN_OPENING_GAP_MM;
      if (blockedStart > cursor) {
        result.add(new Interval(cursor, Math.min(hi, blockedStart)));
      }
      cursor = Math.max(cursor, op.offsetFromLeftMm() + op.widthMm() + MIN_OPENING_GAP_MM);
    }
    if (cursor < hi) {
      result.add(new Interval(cursor, hi));
    }
    return result;
  }

  private static int targetWindowCount(ShedParameters params) {
    Integer explicit = params.openingsConfig().explicitWindowCount();
    return explicit != null ? explicit : WallWindowLayout.totalWindowCount(params);
  }

  private static List<WallFace> buildPreferredWallOrder(ShedParameters params) {
    List<WallFace> ordered = new ArrayList<>();
    List<WallFace> explicit =
        PLACEMENT_PREFERENCES.get(UkPlanningInputs.normalizeAsciiLower(params.windowPlacement()));
    if (explicit != null) {
      ordered.addAll(explicit);
    } else {
      for (WallFace face : WallFace.values()) {
        if (WallWindowLayout.legacyWindowCountForFace(params, face) > 0) {
          ordered.add(face);
        }
      }
    }
    for (WallFace fallback : SPILLOVER_ORDER) {
      if (!ordered.contains(fallback)) {
        ordered.add(fallback);
      }
    }
    ordered.removeIf(params::isWallBlockedForOpenings);
    return ordered;
  }

  private static WallFace resolveDoorWall(ShedParameters params) {
    WallFace candidate;
    if (params.isDoorOnBack()) {
      candidate = WallFace.BACK;
    } else if (params.isDoorOnLeftSide()) {
      candidate = WallFace.LEFT_SIDE;
    } else {
      candidate = params.isDoorOnRightSide() ? WallFace.RIGHT_SIDE : WallFace.FRONT;
    }
    return params.isWallBlockedForOpenings(candidate) ? WallFace.FRONT : candidate;
  }

  private static Map<WallFace, WallFrameSpec> wallSpecsByFace(
      ShedParameters params, ShedCalculationResult calc) {
    Map<WallFace, WallFrameSpec> map = new EnumMap<>(WallFace.class);
    for (WallFace face : WallFace.values()) {
      map.put(face, WallFrameSpec.forFace(params, calc, face));
    }
    return map;
  }

  private static int clamp(int val, int min, int max) {
    return Math.max(min, Math.min(max, val));
  }

  private record Interval(int start, int end) {
    int length() {
      return end - start;
    }
  }
}
