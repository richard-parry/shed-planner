package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

/** Form state and parameter mapping for flat-roof direction, front orientation, and openings. */
@Component("openingsAndRoofForm")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
public class OpeningsAndRoofForm {

  static final String KEY_FLAT_ROOF_FALL_DIRECTION = "flat_roof_fall_direction";
  static final String KEY_FRONT_WALL = "front_wall";
  static final String KEY_DOOR_PLACEMENT = "door_placement";
  static final String KEY_DOOR_TYPE = "door_type";
  static final String KEY_INCLUDE_WINDOWS = "include_windows";
  static final String KEY_WINDOW_PLACEMENT = "window_placement";

  private String flatRoofFallDirection = CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION;
  private String frontWall = "";
  private String doorPlacement = "";
  private String doorType = "";
  private String includeWindows = "";
  private String windowPlacement = "";

  public String getFlatRoofFallDirection() {
    return flatRoofFallDirection;
  }

  public void setFlatRoofFallDirection(String flatRoofFallDirection) {
    this.flatRoofFallDirection = flatRoofFallDirection;
  }

  public String getFrontWall() {
    return frontWall;
  }

  public void setFrontWall(String frontWall) {
    this.frontWall = frontWall;
  }

  public String getDoorPlacement() {
    return doorPlacement;
  }

  public void setDoorPlacement(String doorPlacement) {
    this.doorPlacement = doorPlacement;
  }

  public String getDoorType() {
    return doorType;
  }

  public void setDoorType(String doorType) {
    this.doorType = doorType;
  }

  public boolean isDoubleDoorAllowed(String widthMeters, String lengthMeters) {
    return DoorOptionSupport.isDoubleDoorAllowed(
        widthMeters, lengthMeters, frontWall, doorPlacement);
  }

  public String getDoorWallHint(String widthMeters, String lengthMeters) {
    return DoorOptionSupport.formatDoorWallHint(
        widthMeters, lengthMeters, frontWall, doorPlacement);
  }

  public String getIncludeWindows() {
    return includeWindows;
  }

  public void setIncludeWindows(String includeWindows) {
    this.includeWindows = includeWindows;
  }

  public String getWindowPlacement() {
    return windowPlacement;
  }

  public void setWindowPlacement(String windowPlacement) {
    this.windowPlacement = windowPlacement;
  }

  public boolean isWindowsSelected() {
    return "Yes".equals(includeWindows);
  }

  public List<String> getFrontWallOptions() {
    return ShedFormOptions.options().frontWalls();
  }

  public List<String> getWindowPlacementOptions() {
    return ShedFormOptions.options().windowPlacements();
  }

  void appendTo(
      List<ProjectParameterDto> parameters,
      boolean flatRoofSelected,
      String widthMeters,
      String lengthMeters) {
    if (flatRoofSelected) {
      String fallDir =
          flatRoofFallDirection == null || flatRoofFallDirection.isBlank()
              ? CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION
              : flatRoofFallDirection.trim();
      parameters.add(new ProjectParameterDto(KEY_FLAT_ROOF_FALL_DIRECTION, fallDir, ""));
    }
    ShedFormOptions.addParameterIfPresent(parameters, KEY_FRONT_WALL, frontWall, "");
    ShedFormOptions.addParameterIfPresent(parameters, KEY_DOOR_PLACEMENT, doorPlacement, "");
    if (DoorOptionSupport.DOUBLE_DOOR.equals(doorType)
        && !isDoubleDoorAllowed(widthMeters, lengthMeters)) {
      doorType = DoorOptionSupport.SINGLE_DOOR;
    }
    ShedFormOptions.addParameterIfPresent(parameters, KEY_DOOR_TYPE, doorType, "");
    ShedFormOptions.addParameterIfPresent(parameters, KEY_INCLUDE_WINDOWS, includeWindows, "");
    if (isWindowsSelected()) {
      ShedFormOptions.addParameterIfPresent(parameters, KEY_WINDOW_PLACEMENT, windowPlacement, "");
    }
  }

  void apply(Map<String, String> values) {
    String rawFall = values.getOrDefault(KEY_FLAT_ROOF_FALL_DIRECTION, "");
    flatRoofFallDirection =
        rawFall.isBlank() ? CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION : rawFall;
    frontWall = values.getOrDefault(KEY_FRONT_WALL, "");
    doorPlacement = values.getOrDefault(KEY_DOOR_PLACEMENT, "");
    doorType = DoorOptionSupport.normalizeDoorType(values.getOrDefault(KEY_DOOR_TYPE, ""));
    includeWindows =
        ShedFormOptions.normalizeWindowsOption(values.getOrDefault(KEY_INCLUDE_WINDOWS, ""));
    windowPlacement = isWindowsSelected() ? values.getOrDefault(KEY_WINDOW_PLACEMENT, "") : "";
  }
}
