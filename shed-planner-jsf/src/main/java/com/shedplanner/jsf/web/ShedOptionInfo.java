package com.shedplanner.jsf.web;

public record ShedOptionInfo(
    String name, String primaryDetail, String secondaryDetail, String tertiaryDetail) {

  /**
   * Formats this option's three descriptive detail fields into a single tooltip string for UI
   * cards.
   *
   * <p>Concatenates each supplied label with its corresponding record component ({@code
   * primaryDetail}, {@code secondaryDetail}, {@code tertiaryDetail}) using {@code ": "} and joins
   * the three pairs with {@code " | "}.
   *
   * @param primaryLabel heading label for {@code primaryDetail}
   * @param secondaryLabel heading label for {@code secondaryDetail}
   * @param tertiaryLabel heading label for {@code tertiaryDetail}
   * @return formatted pipe-delimited tooltip text
   */
  public String toTooltipText(String primaryLabel, String secondaryLabel, String tertiaryLabel) {
    return primaryLabel
        + ": "
        + primaryDetail
        + " | "
        + secondaryLabel
        + ": "
        + secondaryDetail
        + " | "
        + tertiaryLabel
        + ": "
        + tertiaryDetail;
  }
}
