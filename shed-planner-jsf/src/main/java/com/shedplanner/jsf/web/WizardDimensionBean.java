package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectPreviewDto;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

/** View-scoped state for display units, formatted dimension inputs, hints, and summary readouts. */
@Component("wizardDimensionBean")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
@RequiredArgsConstructor
public class WizardDimensionBean {

  private static final String DEFAULT_ROOF_TYPE = "Apex Roof";
  private static final String AXIS_LENGTH = "length";
  private static final String AXIS_HEIGHT = "height";

  private final CreateProjectBean createProjectBean;
  private final ProjectPreviewBean previewBean;

  @Getter private String displayUnit = DimensionUnitConverter.UNIT_METRES;
  @Getter private String displayWidth = "";
  @Getter private String displayLength = "";
  @Getter private String displayHeight = "";

  /**
   * Switches the active display unit and refreshes the formatted dimension input fields.
   *
   * <p>Normalizes {@code unit} via {@link DimensionUnitConverter#normalizeUnit(String)}, updates
   * {@code displayUnit}, and invokes {@link #syncFromCanonical()} to re-render canonical metres in
   * the newly selected unit.
   *
   * @param unit requested display unit identifier (e.g., {@code "METRES"}, {@code "FEET_INCHES"},
   *     {@code "MILLIMETRES"})
   */
  public void selectDisplayUnit(String unit) {
    displayUnit = DimensionUnitConverter.normalizeUnit(unit);
    syncFromCanonical();
  }

  /**
   * Initializes blank canonical dimensions on {@code createProjectBean} and synchronizes the
   * formatted display input strings.
   *
   * <p>Populates any blank canonical width, length, or height on {@code createProjectBean} with
   * formatted defaults from {@link DimensionUnitConverter}, parses each canonical value within its
   * axis bounds via {@link #parseCanonical(String, boolean, boolean)}, and formats {@code
   * displayWidth}, {@code displayLength}, and {@code displayHeight} for {@code displayUnit}.
   */
  void syncFromCanonical() {
    if (isBlank(createProjectBean.getWidthMeters())) {
      createProjectBean.setWidthMeters(
          DimensionUnitConverter.formatCanonicalMeters(DimensionUnitConverter.DEFAULT_WIDTH_M));
    }
    if (isBlank(createProjectBean.getLengthMeters())) {
      createProjectBean.setLengthMeters(
          DimensionUnitConverter.formatCanonicalMeters(DimensionUnitConverter.DEFAULT_LENGTH_M));
    }
    if (isBlank(createProjectBean.getHeightMeters())) {
      createProjectBean.setHeightMeters(
          DimensionUnitConverter.formatCanonicalMeters(DimensionUnitConverter.DEFAULT_HEIGHT_M));
    }
    displayWidth =
        DimensionUnitConverter.formatForInput(
            parseCanonical(createProjectBean.getWidthMeters(), false, false), displayUnit);
    displayLength =
        DimensionUnitConverter.formatForInput(
            parseCanonical(createProjectBean.getLengthMeters(), true, false), displayUnit);
    displayHeight =
        DimensionUnitConverter.formatForInput(
            parseCanonical(createProjectBean.getHeightMeters(), false, true), displayUnit);
  }

  /**
   * Increments or decrements a shed dimension axis by one unit-appropriate step.
   *
   * <p>Dispatches on {@code axis} ({@code "length"}, {@code "height"}, or width otherwise), parses
   * the axis's current canonical metre value, steps it within axis limits using {@link
   * DimensionUnitConverter#stepCanonicalMeters(double, String, int, boolean, double, double)},
   * stores the updated canonical metres on {@code createProjectBean}, and refreshes display inputs
   * via {@link #syncFromCanonical()}.
   *
   * @param axis target axis name ({@code "length"}, {@code "height"}, or width by default)
   * @param direction step direction ({@code < 0} to decrement, {@code >= 0} to increment)
   */
  void stepAxis(String axis, int direction) {
    if (AXIS_LENGTH.equals(axis)) {
      double stepped =
          DimensionUnitConverter.stepCanonicalMeters(
              parseCanonical(createProjectBean.getLengthMeters(), true, false),
              displayUnit,
              direction,
              false,
              DimensionUnitConverter.MIN_DIMENSION_M,
              DimensionUnitConverter.MAX_LENGTH_M);
      createProjectBean.setLengthMeters(DimensionUnitConverter.formatCanonicalMeters(stepped));
    } else if (AXIS_HEIGHT.equals(axis)) {
      double stepped =
          DimensionUnitConverter.stepCanonicalMeters(
              parseCanonical(createProjectBean.getHeightMeters(), false, true),
              displayUnit,
              direction,
              true,
              DimensionUnitConverter.MIN_HEIGHT_M,
              DimensionUnitConverter.MAX_HEIGHT_M);
      createProjectBean.setHeightMeters(DimensionUnitConverter.formatCanonicalMeters(stepped));
    } else {
      double stepped =
          DimensionUnitConverter.stepCanonicalMeters(
              parseCanonical(createProjectBean.getWidthMeters(), false, false),
              displayUnit,
              direction,
              false,
              DimensionUnitConverter.MIN_DIMENSION_M,
              DimensionUnitConverter.MAX_WIDTH_M);
      createProjectBean.setWidthMeters(DimensionUnitConverter.formatCanonicalMeters(stepped));
    }
    syncFromCanonical();
  }

  /**
   * JSF input setter that parses user-entered width text in the active display unit and updates
   * canonical width metres.
   *
   * <p>Skips parsing when {@code raw} is {@code null} or matches the current trimmed {@code
   * displayWidth}. Otherwise parses and clamps {@code raw} to {@code [MIN_DIMENSION_M,
   * MAX_WIDTH_M]} via {@link DimensionUnitConverter#parseToCanonicalMeters(String, String, double,
   * double, double)} using the existing canonical width as fallback, saves the canonical metres on
   * {@code createProjectBean}, and reformats {@code displayWidth}.
   *
   * @param raw user-entered width string in {@code displayUnit}
   */
  public void setDisplayWidth(String raw) {
    if (raw != null && !raw.trim().equals(displayWidth.trim())) {
      double fallback = parseCanonical(createProjectBean.getWidthMeters(), false, false);
      double canonical =
          DimensionUnitConverter.parseToCanonicalMeters(
              raw,
              displayUnit,
              DimensionUnitConverter.MIN_DIMENSION_M,
              DimensionUnitConverter.MAX_WIDTH_M,
              fallback);
      createProjectBean.setWidthMeters(DimensionUnitConverter.formatCanonicalMeters(canonical));
      displayWidth = DimensionUnitConverter.formatForInput(canonical, displayUnit);
    }
  }

  /**
   * JSF input setter that parses user-entered length text in the active display unit and updates
   * canonical length metres.
   *
   * <p>Skips parsing when {@code raw} is {@code null} or matches the current trimmed {@code
   * displayLength}. Otherwise parses and clamps {@code raw} to {@code [MIN_DIMENSION_M,
   * MAX_LENGTH_M]} via {@link DimensionUnitConverter#parseToCanonicalMeters(String, String, double,
   * double, double)} using the existing canonical length as fallback, saves the canonical metres on
   * {@code createProjectBean}, and reformats {@code displayLength}.
   *
   * @param raw user-entered length string in {@code displayUnit}
   */
  public void setDisplayLength(String raw) {
    if (raw != null && !raw.trim().equals(displayLength.trim())) {
      double fallback = parseCanonical(createProjectBean.getLengthMeters(), true, false);
      double canonical =
          DimensionUnitConverter.parseToCanonicalMeters(
              raw,
              displayUnit,
              DimensionUnitConverter.MIN_DIMENSION_M,
              DimensionUnitConverter.MAX_LENGTH_M,
              fallback);
      createProjectBean.setLengthMeters(DimensionUnitConverter.formatCanonicalMeters(canonical));
      displayLength = DimensionUnitConverter.formatForInput(canonical, displayUnit);
    }
  }

  /**
   * JSF input setter that parses user-entered height text in the active display unit and updates
   * canonical height metres.
   *
   * <p>Skips parsing when {@code raw} is {@code null} or matches the current trimmed {@code
   * displayHeight}. Otherwise parses and clamps {@code raw} to {@code [MIN_HEIGHT_M, MAX_HEIGHT_M]}
   * via {@link DimensionUnitConverter#parseToCanonicalMeters(String, String, double, double,
   * double)} using the existing canonical height as fallback, saves the canonical metres on {@code
   * createProjectBean}, and reformats {@code displayHeight}.
   *
   * @param raw user-entered height string in {@code displayUnit}
   */
  public void setDisplayHeight(String raw) {
    if (raw != null && !raw.trim().equals(displayHeight.trim())) {
      double fallback = parseCanonical(createProjectBean.getHeightMeters(), false, true);
      double canonical =
          DimensionUnitConverter.parseToCanonicalMeters(
              raw,
              displayUnit,
              DimensionUnitConverter.MIN_HEIGHT_M,
              DimensionUnitConverter.MAX_HEIGHT_M,
              fallback);
      createProjectBean.setHeightMeters(DimensionUnitConverter.formatCanonicalMeters(canonical));
      displayHeight = DimensionUnitConverter.formatForInput(canonical, displayUnit);
    }
  }

  /**
   * Returns the short unit suffix label for the active display unit.
   *
   * <p>Delegates to {@link DimensionFormatSupport#unitSuffix(String)} using {@code displayUnit}.
   *
   * @return short suffix such as {@code "m"}, {@code "mm"}, or {@code "ft/in"}
   */
  public String getUnitSuffix() {
    return DimensionFormatSupport.unitSuffix(displayUnit);
  }

  /**
   * Formats the valid width range hint in the active display unit for form helper text.
   *
   * <p>Delegates to {@link DimensionFormatSupport#formatRangeHint(String, double, double)} with
   * {@code MIN_DIMENSION_M} and {@code MAX_WIDTH_M}.
   *
   * @return formatted minimum-to-maximum width range string
   */
  public String getWidthRangeHint() {
    return DimensionFormatSupport.formatRangeHint(
        displayUnit, DimensionUnitConverter.MIN_DIMENSION_M, DimensionUnitConverter.MAX_WIDTH_M);
  }

  /**
   * Formats the valid length range hint in the active display unit for form helper text.
   *
   * <p>Delegates to {@link DimensionFormatSupport#formatRangeHint(String, double, double)} with
   * {@code MIN_DIMENSION_M} and {@code MAX_LENGTH_M}.
   *
   * @return formatted minimum-to-maximum length range string
   */
  public String getLengthRangeHint() {
    return DimensionFormatSupport.formatRangeHint(
        displayUnit, DimensionUnitConverter.MIN_DIMENSION_M, DimensionUnitConverter.MAX_LENGTH_M);
  }

  /**
   * Formats the valid height range hint in the active display unit for form helper text.
   *
   * <p>Delegates to {@link DimensionFormatSupport#formatRangeHint(String, double, double)} with
   * {@code MIN_HEIGHT_M} and {@code MAX_HEIGHT_M}.
   *
   * @return formatted minimum-to-maximum height range string
   */
  public String getHeightRangeHint() {
    return DimensionFormatSupport.formatRangeHint(
        displayUnit, DimensionUnitConverter.MIN_HEIGHT_M, DimensionUnitConverter.MAX_HEIGHT_M);
  }

  /**
   * Builds the wizard summary header combining the roof style and formatted footprint dimensions.
   *
   * <p>Resolves the roof style from {@code createProjectBean.getRoofType()} (defaulting to {@code
   * "Apex Roof"} when blank). Returns only the roof style when {@code previewBean.getPreview()} is
   * {@code null}; otherwise appends {@code " · <width> × <length>"} formatted in {@code
   * displayUnit} via {@link DimensionFormatSupport#formatReadout(double, String)}.
   *
   * @return formatted roof-style and footprint summary string
   */
  public String getSummaryDimensions() {
    String style =
        isBlank(createProjectBean.getRoofType())
            ? DEFAULT_ROOF_TYPE
            : createProjectBean.getRoofType();
    ProjectPreviewDto preview = previewBean.getPreview();
    if (preview == null) {
      return style;
    }
    return style
        + " · "
        + DimensionFormatSupport.formatReadout(preview.widthMeters(), displayUnit)
        + " × "
        + DimensionFormatSupport.formatReadout(preview.lengthMeters(), displayUnit);
  }

  /**
   * Returns the formatted shed footprint area readout for the wizard summary panel.
   *
   * <p>Reads {@code previewBean.getPreview()}, returning {@code "—"} if {@code null} or formatting
   * {@code footprintAreaM2()} in {@code displayUnit} via {@link
   * DimensionFormatSupport#formatAreaReadout(double, String)}.
   *
   * @return formatted area readout, or {@code "—"} when no preview is available
   */
  public String getSummaryArea() {
    ProjectPreviewDto preview = previewBean.getPreview();
    return preview == null
        ? "—"
        : DimensionFormatSupport.formatAreaReadout(preview.footprintAreaM2(), displayUnit);
  }

  /**
   * Returns the formatted eaves height readout for the wizard summary panel.
   *
   * <p>Reads {@code previewBean.getPreview()}, returning {@code "—"} if {@code null} or formatting
   * {@code eavesHeightMeters()} in {@code displayUnit} via {@link
   * DimensionFormatSupport#formatReadout(double, String)}.
   *
   * @return formatted eaves height readout, or {@code "—"} when no preview is available
   */
  public String getSummaryEaves() {
    ProjectPreviewDto preview = previewBean.getPreview();
    return preview == null
        ? "—"
        : DimensionFormatSupport.formatReadout(preview.eavesHeightMeters(), displayUnit);
  }

  /**
   * Returns the formatted ridge height readout for the wizard summary panel.
   *
   * <p>Reads {@code previewBean.getPreview()}, returning {@code "—"} if {@code null} or formatting
   * {@code ridgeHeightMeters()} in {@code displayUnit} via {@link
   * DimensionFormatSupport#formatReadout(double, String)}.
   *
   * @return formatted ridge height readout, or {@code "—"} when no preview is available
   */
  public String getSummaryRidge() {
    ProjectPreviewDto preview = previewBean.getPreview();
    return preview == null
        ? "—"
        : DimensionFormatSupport.formatReadout(preview.ridgeHeightMeters(), displayUnit);
  }

  /**
   * Parses a canonical metre string using the default and min/max bounds for the selected axis.
   *
   * <p>Selects height bounds when {@code isHeight} is {@code true}, length bounds when {@code
   * isLength} is {@code true}, or width bounds otherwise, and delegates parsing and clamping to
   * {@code ShedFormOptions.parseDimension}.
   *
   * @param raw canonical metre string to parse
   * @param isLength {@code true} to apply length defaults and maximum bounds
   * @param isHeight {@code true} to apply height defaults and min/max bounds (takes precedence over
   *     {@code isLength})
   * @return parsed and clamped dimension value in metres
   */
  private static double parseCanonical(String raw, boolean isLength, boolean isHeight) {
    if (isHeight) {
      return ShedFormOptions.parseDimension(
          raw,
          DimensionUnitConverter.DEFAULT_HEIGHT_M,
          DimensionUnitConverter.MIN_HEIGHT_M,
          DimensionUnitConverter.MAX_HEIGHT_M);
    }
    if (isLength) {
      return ShedFormOptions.parseDimension(
          raw,
          DimensionUnitConverter.DEFAULT_LENGTH_M,
          DimensionUnitConverter.MIN_DIMENSION_M,
          DimensionUnitConverter.MAX_LENGTH_M);
    }
    return ShedFormOptions.parseDimension(
        raw,
        DimensionUnitConverter.DEFAULT_WIDTH_M,
        DimensionUnitConverter.MIN_DIMENSION_M,
        DimensionUnitConverter.MAX_WIDTH_M);
  }

  /**
   * Checks whether a string is {@code null} or contains only whitespace.
   *
   * <p>Evaluates {@code value == null || value.isBlank()}.
   *
   * @param value candidate string, may be {@code null}
   * @return {@code true} if {@code value} is {@code null} or blank
   */
  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
