package com.shedplanner.jsf.web;

public record ShedOptionInfo(
    String name, String primaryDetail, String secondaryDetail, String tertiaryDetail) {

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
