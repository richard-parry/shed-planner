package com.shedplanner.jsf.web;

/** Tracks whether the user customized auto-suggested project name and description fields. */
final class WizardNameState {

  private boolean nameCustomized;
  private boolean descriptionCustomized;
  private String lastSuggestedName = "";
  private String lastSuggestedDescription = "";

  void markCustomized() {
    nameCustomized = true;
    descriptionCustomized = true;
  }

  void detectManualEdit(CreateProjectBean bean) {
    String currentName = bean.getName() == null ? "" : bean.getName().trim();
    if (!nameCustomized && !currentName.isEmpty() && !currentName.equals(lastSuggestedName)) {
      nameCustomized = true;
    }
    String currentDesc = bean.getDescription() == null ? "" : bean.getDescription().trim();
    if (!descriptionCustomized
        && !currentDesc.isEmpty()
        && !currentDesc.equals(lastSuggestedDescription)) {
      descriptionCustomized = true;
    }
  }

  void refreshIfUncustomized(CreateProjectBean bean) {
    if (!nameCustomized) {
      lastSuggestedName =
          ProjectNameSuggester.suggestName(
              bean.getRoofType(), bean.getWidthMeters(), bean.getLengthMeters());
      bean.setName(lastSuggestedName);
    }
    if (!descriptionCustomized) {
      lastSuggestedDescription =
          ProjectNameSuggester.suggestDescription(
              bean.getRoofType(),
              bean.getWidthMeters(),
              bean.getLengthMeters(),
              bean.getBaseMaterial());
      bean.setDescription(lastSuggestedDescription);
    }
  }
}
