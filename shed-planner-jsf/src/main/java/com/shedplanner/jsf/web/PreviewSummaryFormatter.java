package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.PreviewPlanningStatusDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Formats live preview costs, change deltas, and UK planning status pills. */
final class PreviewSummaryFormatter {

  private static final BigDecimal ZERO_MONEY = new BigDecimal("0.00");

  private PreviewSummaryFormatter() {}

  /**
   * Formats a monetary amount in pounds sterling with UK thousands grouping for the live preview.
   *
   * <p>Returns an em dash ({@code "—"}) when {@code amount} is {@code null}; otherwise scales to 2
   * decimal places with {@code RoundingMode.HALF_UP} and formats via {@code String.format} using
   * {@code Locale.UK} and {@code "£%,.2f"}.
   *
   * @param amount monetary amount to format, or {@code null}
   * @return formatted GBP currency string, or {@code "—"} when {@code amount} is {@code null}
   */
  static String formatGbp(BigDecimal amount) {
    if (amount == null) {
      return "—";
    }
    BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
    return String.format(Locale.UK, "£%,.2f", scaled);
  }

  /**
   * Formats the cost difference since the previous preview update as a signed change string.
   *
   * <p>Returns an empty string when {@code delta} is {@code null} or rounds to {@code 0.00} at
   * scale 2 ({@code RoundingMode.HALF_UP}). Otherwise prefixes {@code "+"} or {@code "-"}, formats
   * the absolute magnitude via {@code formatGbp(BigDecimal)}, and appends {@code " from last
   * change"}.
   *
   * @param delta signed cost delta, or {@code null}
   * @return formatted delta label, or an empty string when {@code null} or zero
   */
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

  /**
   * Determines the CSS badge class representing whether a preview cost delta rose or fell.
   *
   * <p>Scales {@code delta} to 2 decimal places ({@code RoundingMode.HALF_UP}) and compares with
   * {@code 0.00}: returns {@code "cost-delta-badge cost-delta-up"} when positive, {@code
   * "cost-delta-badge cost-delta-down"} when negative, and an empty string when {@code null} or
   * zero.
   *
   * @param delta signed cost delta, or {@code null}
   * @return CSS class list for the delta badge, or an empty string when unchanged or {@code null}
   */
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

  /**
   * Returns the display label for the live preview's UK planning status pill.
   *
   * <p>Returns {@code "UK Planning: Off"} when {@code status} is {@code null} or disabled, and
   * switches on {@code status.level()} ({@code "PASS"}, {@code "ADVISORY"}, {@code "FAIL"}, or
   * default) to select the matching pill text.
   *
   * @param status live preview planning status DTO, or {@code null}
   * @return concise UK planning status pill label
   */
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

  /**
   * Returns the CSS class list for the live preview's UK planning status pill.
   *
   * <p>Returns {@code "status-badge status-neutral"} when {@code status} is {@code null}, disabled,
   * or has an unrecognized level, and maps {@code "PASS"}, {@code "ADVISORY"}, and {@code "FAIL"}
   * to {@code status-pass}, {@code status-advisory}, and {@code status-fail} respectively.
   *
   * @param status live preview planning status DTO, or {@code null}
   * @return CSS class list for the preview planning badge
   */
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
