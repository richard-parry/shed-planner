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

  static BigDecimal totalEstimatedCost(ProjectDetailDto project) {
    if (project == null) {
      return BigDecimal.ZERO;
    }
    return project.materials().stream()
        .map(MaterialItemDto::estimatedCost)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  static boolean isDiyChecklistAvailable(DiyChecklistDto checklist) {
    if (checklist == null) {
      return false;
    }
    return !checklist.toolsAndPpe().isEmpty()
        || !checklist.baseGotchas().isEmpty()
        || !checklist.roofGotchas().isEmpty()
        || !checklist.costTips().isEmpty();
  }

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

  private static long countCompleted(List<ChecklistItemDto> items) {
    return items.stream().filter(ChecklistItemDto::completed).count();
  }
}
