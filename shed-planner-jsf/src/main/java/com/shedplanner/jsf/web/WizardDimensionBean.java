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

  public void selectDisplayUnit(String unit) {
    displayUnit = DimensionUnitConverter.normalizeUnit(unit);
    syncFromCanonical();
  }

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

  public String getUnitSuffix() {
    return DimensionFormatSupport.unitSuffix(displayUnit);
  }

  public String getWidthRangeHint() {
    return DimensionFormatSupport.formatRangeHint(
        displayUnit, DimensionUnitConverter.MIN_DIMENSION_M, DimensionUnitConverter.MAX_WIDTH_M);
  }

  public String getLengthRangeHint() {
    return DimensionFormatSupport.formatRangeHint(
        displayUnit, DimensionUnitConverter.MIN_DIMENSION_M, DimensionUnitConverter.MAX_LENGTH_M);
  }

  public String getHeightRangeHint() {
    return DimensionFormatSupport.formatRangeHint(
        displayUnit, DimensionUnitConverter.MIN_HEIGHT_M, DimensionUnitConverter.MAX_HEIGHT_M);
  }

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

  public String getSummaryArea() {
    ProjectPreviewDto preview = previewBean.getPreview();
    return preview == null
        ? "—"
        : DimensionFormatSupport.formatAreaReadout(preview.footprintAreaM2(), displayUnit);
  }

  public String getSummaryEaves() {
    ProjectPreviewDto preview = previewBean.getPreview();
    return preview == null
        ? "—"
        : DimensionFormatSupport.formatReadout(preview.eavesHeightMeters(), displayUnit);
  }

  public String getSummaryRidge() {
    ProjectPreviewDto preview = previewBean.getPreview();
    return preview == null
        ? "—"
        : DimensionFormatSupport.formatReadout(preview.ridgeHeightMeters(), displayUnit);
  }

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

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
