package com.shedplanner.planner.dto;

import java.util.List;

/** Structured 3D geometry payload emitted by the backend as a single source of truth. */
public record Shed3dGeometryDto(
    Dimensions3d dimensions,
    Roof3d roof,
    Base3d base,
    Framing3d framing,
    Appearance3d appearance,
    List<ShedOpeningDto> openings) {

  public Shed3dGeometryDto {
    openings = openings == null ? List.of() : List.copyOf(openings);
  }

  public record Dimensions3d(
      double widthMeters,
      double lengthMeters,
      double eavesHeightMeters,
      double ridgeHeightMeters,
      boolean frontOnLengthWall) {}

  public record Roof3d(
      String roofType,
      double pitchDegrees,
      double riseMeters,
      double overhangMeters,
      boolean monoPitch,
      boolean flatRoof,
      boolean slopeAlongLength,
      boolean gambrel,
      boolean includeRoofTrim,
      boolean includeGuttering) {

    @SuppressWarnings("PMD.ExcessiveParameterList")
    public Roof3d(
        String roofType,
        double pitchDegrees,
        double riseMeters,
        double overhangMeters,
        boolean monoPitch,
        boolean flatRoof,
        boolean slopeAlongLength,
        boolean gambrel) {
      this(
          roofType,
          pitchDegrees,
          riseMeters,
          overhangMeters,
          monoPitch,
          flatRoof,
          slopeAlongLength,
          gambrel,
          false,
          false);
    }
  }

  public record Base3d(
      String baseMaterial,
      boolean solidBase,
      boolean groundScrews,
      boolean quickJack,
      int bearerRows,
      int supportsPerBearer) {}

  public record Framing3d(
      int studSpacingMm,
      int studThicknessMm,
      int studDepthMm,
      int floorJoistDepthMm,
      int rafterDepthMm,
      boolean insulated,
      String internalLining) {}

  public record Appearance3d(
      String cladding,
      String roofingMaterial,
      String finishType,
      String finishColour,
      String claddingHex,
      String roofHex,
      String trimHex,
      String claddingOrientation) {

    public Appearance3d {
      claddingOrientation =
          claddingOrientation == null || claddingOrientation.isBlank()
              ? "Horizontal"
              : claddingOrientation;
    }

    @SuppressWarnings("PMD.ExcessiveParameterList")
    public Appearance3d(
        String cladding,
        String roofingMaterial,
        String finishType,
        String finishColour,
        String claddingHex,
        String roofHex,
        String trimHex) {
      this(
          cladding,
          roofingMaterial,
          finishType,
          finishColour,
          claddingHex,
          roofHex,
          trimHex,
          "Horizontal");
    }
  }
}
