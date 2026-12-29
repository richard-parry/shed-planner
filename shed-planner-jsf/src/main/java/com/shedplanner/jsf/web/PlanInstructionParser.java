package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Shared helpers for rendering project build plans in both JSF views and exported PDFs. */
final class PlanInstructionParser {

  private static final int MAX_HEADING_LENGTH = 40;

  private PlanInstructionParser() {}

  /**
   * Parses multi-line build instructions into typed lines for JSF and PDF rendering.
   *
   * <p>Returns an empty list when {@code instructions} is {@code null} or blank; otherwise streams
   * lines, trims whitespace, filters out empty lines, and classifies each line via {@code
   * classifyLine(String)}.
   *
   * @param instructions raw multi-line stage instructions, or {@code null}
   * @return immutable list of classified instruction lines
   */
  static List<ProjectPlanBean.InstructionLine> parse(String instructions) {
    if (instructions == null || instructions.isBlank()) {
      return List.of();
    }
    return instructions
        .lines()
        .map(String::trim)
        .filter(line -> !line.isEmpty())
        .map(PlanInstructionParser::classifyLine)
        .toList();
  }

  /**
   * Computes the total estimated cost across all materials in a project.
   *
   * <p>Returns {@code BigDecimal.ZERO} if {@code project} is {@code null}; otherwise streams {@code
   * project.materials()}, ignores {@code null} item costs, and sums the remaining values starting
   * from {@code BigDecimal.ZERO}.
   *
   * @param project project detail DTO, or {@code null}
   * @return sum of non-null material estimated costs, or {@code BigDecimal.ZERO}
   */
  static BigDecimal totalEstimatedCost(ProjectDetailDto project) {
    if (project == null) {
      return BigDecimal.ZERO;
    }
    return project.materials().stream()
        .map(MaterialItemDto::estimatedCost)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  /**
   * Determines whether a DIY checklist contains at least one item to display.
   *
   * <p>Returns {@code false} if {@code checklist} is {@code null}; otherwise returns {@code true}
   * when any of {@code toolsAndPpe()}, {@code baseGotchas()}, {@code roofGotchas()}, or {@code
   * costTips()} is non-empty.
   *
   * @param checklist DIY checklist DTO, or {@code null}
   * @return {@code true} if at least one checklist item exists
   */
  static boolean isDiyChecklistAvailable(DiyChecklistDto checklist) {
    if (checklist == null) {
      return false;
    }
    return !checklist.toolsAndPpe().isEmpty()
        || !checklist.baseGotchas().isEmpty()
        || !checklist.roofGotchas().isEmpty()
        || !checklist.costTips().isEmpty();
  }

  /**
   * Builds a human-readable completion counter for a DIY checklist (for example {@code "3 / 8
   * completed"}).
   *
   * <p>Returns an empty string when {@code checklist} is {@code null} or contains zero total items
   * across all four lists; otherwise sums total and completed items via {@code
   * countCompleted(List)} and formats {@code "<done> / <total> completed"}.
   *
   * @param checklist DIY checklist DTO, or {@code null}
   * @return formatted progress summary string, or an empty string if unavailable
   */
  static String checklistProgressSummary(DiyChecklistDto checklist) {
    if (checklist == null) {
      return "";
    }
    int total =
        checklist.toolsAndPpe().size()
            + checklist.baseGotchas().size()
            + checklist.roofGotchas().size()
            + checklist.costTips().size();
    if (total == 0) {
      return "";
    }
    long done =
        countCompleted(checklist.toolsAndPpe())
            + countCompleted(checklist.baseGotchas())
            + countCompleted(checklist.roofGotchas())
            + countCompleted(checklist.costTips());
    return done + " / " + total + " completed";
  }

  /**
   * Classifies a single trimmed instruction line into a heading, bullet, numbered step, or
   * paragraph.
   *
   * <p>Lines ending with {@code ':'} of length {@code <= 40} become {@code "HEADING"}; lines
   * starting with {@code "- "} become {@code "BULLET"} with that prefix stripped and trimmed; lines
   * whose substring before {@code ". "} consists solely of digits become {@code "STEP"}; all other
   * lines become {@code "PARAGRAPH"}.
   *
   * @param line non-empty trimmed instruction line
   * @return typed {@code ProjectPlanBean.InstructionLine} record
   */
  private static ProjectPlanBean.InstructionLine classifyLine(String line) {
    if (line.endsWith(":") && line.length() <= MAX_HEADING_LENGTH) {
      return new ProjectPlanBean.InstructionLine("HEADING", line);
    }
    if (line.startsWith("- ")) {
      return new ProjectPlanBean.InstructionLine("BULLET", line.substring(2).trim());
    }
    int dotSpace = line.indexOf(". ");
    if (dotSpace > 0 && line.substring(0, dotSpace).chars().allMatch(Character::isDigit)) {
      return new ProjectPlanBean.InstructionLine("STEP", line);
    }
    return new ProjectPlanBean.InstructionLine("PARAGRAPH", line);
  }

  /**
   * Counts the number of completed items within a single checklist category list.
   *
   * <p>Streams {@code items} and counts entries where {@code ChecklistItemDto.completed()} is
   * {@code true}.
   *
   * @param items checklist items in one category
   * @return number of completed items
   */
  private static long countCompleted(List<ChecklistItemDto> items) {
    return items.stream().filter(ChecklistItemDto::completed).count();
  }
}
