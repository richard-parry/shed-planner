package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.OpeningLayoutEngine.MAX_DOOR_HEIGHT_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MAX_DOOR_WIDTH_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MAX_WINDOW_HEIGHT_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MAX_WINDOW_WIDTH_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_CORNER_CLEARANCE_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_DOOR_HEIGHT_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_DOOR_WIDTH_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_HEAD_CLEARANCE_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_OPENING_GAP_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_WINDOW_HEIGHT_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_WINDOW_SILL_MM;
import static com.shedplanner.planner.service.OpeningLayoutEngine.MIN_WINDOW_WIDTH_MM;

import com.shedplanner.planner.dto.OpeningValidationIssueDto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Validates door and window openings against clearance, head-height, bound, and overlap rules. */
final class OpeningValidator {

  private static final int PAIR_MINIMUM = 2;

  private OpeningValidator() {}

  /**
   * Validates all door and window openings for a shed layout and returns every detected issue.
   *
   * <p>Requires at least one door opening (emitting a {@code MISSING_DOOR} issue for {@code D1} if
   * {@code openings} is null, empty, or contains no doors), groups openings by {@link WallFace},
   * checks individual bounds and clearances via {@code validateBoundsAndClearance}, and checks
   * inter-opening spacing on each wall via {@code validateWallOverlaps}.
   *
   * @param openings list of configured shed openings to validate; may be null or empty
   * @param walls map from wall face to its structural frame specification
   * @param blockedWall optional wall face that cannot host openings (for example, a Lean-To tall
   *     supporting wall), or {@code null} if all walls are open
   * @return immutable list of validation issues, empty when all openings are valid
   */
  static List<OpeningValidationIssueDto> validate(
      List<ShedOpening> openings, Map<WallFace, WallFrameSpec> walls, WallFace blockedWall) {
    List<OpeningValidationIssueDto> issues = new ArrayList<>();
    if (openings == null || openings.isEmpty()) {
      issues.add(
          new OpeningValidationIssueDto(
              "D1", "MISSING_DOOR", "At least one door opening (D1) is required."));
      return List.copyOf(issues);
    }
    if (openings.stream().noneMatch(ShedOpening::isDoor)) {
      issues.add(
          new OpeningValidationIssueDto(
              "D1", "MISSING_DOOR", "At least one door opening (D1) is required."));
    }
    Map<WallFace, List<ShedOpening>> byWall = new EnumMap<>(WallFace.class);
    byWall.put(WallFace.FRONT, new ArrayList<>());
    byWall.put(WallFace.BACK, new ArrayList<>());
    byWall.put(WallFace.LEFT_SIDE, new ArrayList<>());
    byWall.put(WallFace.RIGHT_SIDE, new ArrayList<>());
    for (ShedOpening opening : openings) {
      WallFrameSpec wall = walls.get(opening.wall());
      validateBoundsAndClearance(opening, wall, blockedWall, issues);
      byWall.get(opening.wall()).add(opening);
    }
    for (Map.Entry<WallFace, List<ShedOpening>> entry : byWall.entrySet()) {
      validateWallOverlaps(entry.getKey(), entry.getValue(), issues);
    }
    return List.copyOf(issues);
  }

  /**
   * Validates a single opening against blocked-wall rules, dimension bounds, sill limits, corner
   * clearances, and head clearance below the wall top plate.
   *
   * <p>Appends {@code BLOCKED_WALL} when placed on {@code blockedWall}, delegates door/window width
   * and height checks to {@code checkRange}, enforces a {@code 0mm} sill for doors or at least
   * {@code MIN_WINDOW_SILL_MM} for windows, verifies {@code MIN_CORNER_CLEARANCE_MM} from both wall
   * ends using {@code OpeningLayoutEngine.wallLengthMm}, and verifies {@code MIN_HEAD_CLEARANCE_MM}
   * above {@code sillHeightMm + heightMm} relative to {@code minWallHeightAcrossSpanMm}.
   *
   * @param opening the opening being validated
   * @param wall structural specification of the wall hosting {@code opening}
   * @param blockedWall wall face prohibited from having openings, or {@code null}
   * @param issues mutable collector list to which any detected {@code OpeningValidationIssueDto}
   *     entries are appended
   */
  private static void validateBoundsAndClearance(
      ShedOpening opening,
      WallFrameSpec wall,
      WallFace blockedWall,
      List<OpeningValidationIssueDto> issues) {
    String id = opening.id();
    if (blockedWall != null && opening.wall() == blockedWall) {
      issues.add(
          new OpeningValidationIssueDto(
              id,
              "BLOCKED_WALL",
              String.format(
                  Locale.ROOT,
                  "%s cannot be placed on the %s wall because it is the tall supporting wall of a"
                      + " Lean-To shed.",
                  id,
                  blockedWall.shortLabel())));
    }
    int wallLenMm = OpeningLayoutEngine.wallLengthMm(wall);
    if (opening.isDoor()) {
      checkRange(issues, id, opening.widthMm(), MIN_DOOR_WIDTH_MM, MAX_DOOR_WIDTH_MM, "Door width");
      checkRange(
          issues, id, opening.heightMm(), MIN_DOOR_HEIGHT_MM, MAX_DOOR_HEIGHT_MM, "Door height");
      if (opening.sillHeightMm() != 0) {
        issues.add(
            new OpeningValidationIssueDto(
                id, "OUT_OF_RANGE", id + " door sill height must be 0mm."));
      }
    } else {
      checkRange(
          issues, id, opening.widthMm(), MIN_WINDOW_WIDTH_MM, MAX_WINDOW_WIDTH_MM, "Window width");
      checkRange(
          issues,
          id,
          opening.heightMm(),
          MIN_WINDOW_HEIGHT_MM,
          MAX_WINDOW_HEIGHT_MM,
          "Window height");
      if (opening.sillHeightMm() < MIN_WINDOW_SILL_MM) {
        issues.add(
            new OpeningValidationIssueDto(
                id,
                "OUT_OF_RANGE",
                String.format(
                    Locale.ROOT,
                    "%s sill height (%dmm) must be at least %dmm.",
                    id,
                    opening.sillHeightMm(),
                    MIN_WINDOW_SILL_MM)));
      }
    }

    int rightEdge = opening.offsetFromLeftMm() + opening.widthMm();
    if (opening.offsetFromLeftMm() < MIN_CORNER_CLEARANCE_MM
        || rightEdge > wallLenMm - MIN_CORNER_CLEARANCE_MM) {
      issues.add(
          new OpeningValidationIssueDto(
              id,
              "CORNER_CLEARANCE",
              String.format(
                  Locale.ROOT,
                  "%s must stay at least %dmm clear of both %s wall corners (wall length %dmm).",
                  id,
                  MIN_CORNER_CLEARANCE_MM,
                  wall.face().shortLabel(),
                  wallLenMm)));
    }

    int minTop =
        OpeningLayoutEngine.minWallHeightAcrossSpanMm(
            wall, opening.offsetFromLeftMm(), opening.widthMm());
    int openingTop = opening.sillHeightMm() + opening.heightMm();
    if (openingTop > minTop - MIN_HEAD_CLEARANCE_MM) {
      issues.add(
          new OpeningValidationIssueDto(
              id,
              "HEAD_CLEARANCE",
              String.format(
                  Locale.ROOT,
                  "%s top edge (%dmm) leaves less than %dmm head clearance below %s wall top"
                      + " (%dmm).",
                  id,
                  openingTop,
                  MIN_HEAD_CLEARANCE_MM,
                  wall.face().shortLabel(),
                  minTop)));
    }
  }

  /**
   * Validates that openings on the same wall face do not overlap and maintain the minimum required
   * horizontal gap between adjacent frames.
   *
   * <p>Skips walls with fewer than {@code PAIR_MINIMUM} openings. Otherwise sorts openings by
   * {@code offsetFromLeftMm} ascending and computes the horizontal gap between consecutive pairs;
   * when the gap is less than {@code MIN_OPENING_GAP_MM}, records an {@code OVERLAP} issue
   * distinguishing direct overlap ({@code gap < 0}) from insufficient spacing.
   *
   * @param face the wall face being checked
   * @param wallOpenings openings assigned to {@code face}
   * @param issues mutable collector list to which overlap or gap issues are appended
   */
  private static void validateWallOverlaps(
      WallFace face, List<ShedOpening> wallOpenings, List<OpeningValidationIssueDto> issues) {
    if (wallOpenings.size() < PAIR_MINIMUM) {
      return;
    }
    List<ShedOpening> sorted =
        wallOpenings.stream()
            .sorted(Comparator.comparingInt(ShedOpening::offsetFromLeftMm))
            .toList();
    for (int i = 1; i < sorted.size(); i++) {
      ShedOpening prev = sorted.get(i - 1);
      ShedOpening curr = sorted.get(i);
      int gap = curr.offsetFromLeftMm() - (prev.offsetFromLeftMm() + prev.widthMm());
      if (gap < MIN_OPENING_GAP_MM) {
        String msg =
            gap < 0
                ? String.format(
                    Locale.ROOT,
                    "%s overlaps %s on %s wall.",
                    curr.id(),
                    prev.id(),
                    face.shortLabel())
                : String.format(
                    Locale.ROOT,
                    "%s and %s on %s wall are %dmm apart (minimum %dmm gap required).",
                    prev.id(),
                    curr.id(),
                    face.shortLabel(),
                    gap,
                    MIN_OPENING_GAP_MM);
        issues.add(new OpeningValidationIssueDto(curr.id(), "OVERLAP", msg));
      }
    }
  }

  /**
   * Checks whether an integer dimension lies within an inclusive millimeter range and records an
   * {@code OUT_OF_RANGE} issue if it falls outside.
   *
   * @param issues mutable collector list to which an issue is appended on violation
   * @param id identifier of the opening being checked (for example, {@code D1} or {@code W1})
   * @param value measured dimension value in millimeters
   * @param min inclusive minimum allowed value in millimeters
   * @param max inclusive maximum allowed value in millimeters
   * @param label human-readable dimension description used in the issue message
   */
  private static void checkRange(
      List<OpeningValidationIssueDto> issues,
      String id,
      int value,
      int min,
      int max,
      String label) {
    if (value < min || value > max) {
      issues.add(
          new OpeningValidationIssueDto(
              id,
              "OUT_OF_RANGE",
              String.format(
                  Locale.ROOT,
                  "%s %s (%dmm) must be between %dmm and %dmm.",
                  id,
                  label,
                  value,
                  min,
                  max)));
    }
  }
}
