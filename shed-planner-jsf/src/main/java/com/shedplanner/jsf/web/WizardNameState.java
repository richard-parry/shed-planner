package com.shedplanner.jsf.web;

/** Tracks whether the user customized auto-suggested project name and description fields. */
final class WizardNameState {

  private boolean nameCustomized;
  private boolean descriptionCustomized;
  private String lastSuggestedName = "";
  private String lastSuggestedDescription = "";

  /**
   * Marks both the project name and description as user-customized so subsequent wizard updates
   * will not overwrite them with auto-generated suggestions.
   *
   * <p>Typically called during wizard initialization when opening an existing project in edit mode
   * so its saved metadata is preserved. Internally sets both {@code nameCustomized} and {@code
   * descriptionCustomized} flags to {@code true}.
   */
  void markCustomized() {
    nameCustomized = true;
    descriptionCustomized = true;
  }

  /**
   * Checks whether the user has manually edited the project name or description away from the last
   * auto-suggested values, locking customized fields against future auto-refresh.
   *
   * <p>Called when wizard form inputs change so any manual text entered by the user is detected
   * before refreshing suggestions. For each field (name and description), if not yet marked
   * customized, it normalizes a {@code null} value to {@code ""}, trims whitespace, and sets the
   * corresponding customization flag ({@code nameCustomized} or {@code descriptionCustomized}) to
   * {@code true} when the resulting string is non-empty and differs from {@code lastSuggestedName}
   * or {@code lastSuggestedDescription}.
   *
   * @param bean the project form bean holding the current name and description inputs
   */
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

  /**
   * Regenerates and applies default name and description suggestions to the project bean for any
   * field the user has not manually customized.
   *
   * <p>Called after wizard initialization (in create mode) and whenever dimensions, roof type, base
   * material, presets, or templates change so suggested metadata stays aligned with the design. If
   * {@code nameCustomized} is {@code false}, it computes a name via {@link
   * ProjectNameSuggester#suggestName(String, String, String)} from the bean's roof type, width, and
   * length, caches it in {@code lastSuggestedName}, and writes it to the bean. If {@code
   * descriptionCustomized} is {@code false}, it likewise computes a description via {@link
   * ProjectNameSuggester#suggestDescription(String, String, String, String)} using the roof type,
   * width, length, and base material, caches it in {@code lastSuggestedDescription}, and updates
   * the bean.
   *
   * @param bean the project form bean whose design attributes supply suggestion inputs and whose
   *     uncustomized name or description fields are updated
   */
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
