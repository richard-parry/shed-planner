package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.PreviewPlanningStatusDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Formats live preview costs, change deltas, and UK planning status pills. */
final class PreviewSummaryFormatter {

  private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");

  private PreviewSummaryFormatter() {}

  static String formatGbp(BigDecimal amount) {
    if (amount == null) {
      return "—";
    }
    BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
    return String.format(Locale.UK, "£%,.2f", scaled);
  }

  static String formatCostDelta(BigDecimal delta) {
    if (delta == null) {
      return "";
    }
    BigDecimal scaled = delta.setScale(2, RoundingMode.HALF_UP);
    int cmp = scaled.compareTo(ZERO_MONEY);
    if (cmp == 0) {
      return "";
    }
    String sign = cmp > 0 ? "+" : "-";
    return sign + formatGbp(scaled.abs()) + " from last change";
  }

  static String costDeltaCssClass(BigDecimal delta) {
    if (delta == null) {
      return "";
    }
    int cmp = delta.setScale(2, RoundingMode.HALF_UP).compareTo(ZERO_MONEY);
    if (cmp > 0) {
      return "cost-delta-badge cost-delta-up";
    }
    if (cmp < 0) {
      return "cost-delta-badge cost-delta-down";
    }
    return "";
  }

  static String planningPillLabel(PreviewPlanningStatusDto status) {
    if (status == null || !status.enabled()) {
      return "UK Planning: Off";
    }
    return switch (status.level()) {
      case "PASS" -> "UK PD: Likely Permitted";
      case "ADVISORY" -> "UK PD: Advisory Checks";
      case "FAIL" -> "UK PD: Permission Needed";
      default -> "UK Planning: Off";
    };
  }

  static String planningPillCssClass(PreviewPlanningStatusDto status) {
    if (status == null || !status.enabled()) {
      return "status-badge status-neutral";
    }
    return switch (status.level()) {
      case "PASS" -> "status-badge status-pass";
      case "ADVISORY" -> "status-badge status-advisory";
      case "FAIL" -> "status-badge status-fail";
      default -> "status-badge status-neutral";
    };
  }
}
