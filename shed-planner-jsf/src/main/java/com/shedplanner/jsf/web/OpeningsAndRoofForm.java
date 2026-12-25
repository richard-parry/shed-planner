package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/** Form state and parameter mapping for flat-roof direction, front orientation, and openings. */
@Component("openingsAndRoofForm")
@RequestScope
public class OpeningsAndRoofForm {

  static final String KEY_FLAT_ROOF_FALL_DIRECTION = "flat_roof_fall_direction";
  static final String KEY_FRONT_WALL = "front_wall";
  static final String KEY_DOOR_PLACEMENT = "door_placement";
  static final String KEY_INCLUDE_WINDOWS = "include_windows";
  static final String KEY_WINDOW_PLACEMENT = "window_placement";

  String flatRoofFallDirection = CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION;
  String frontWall = "";
  String doorPlacement = "";
  String includeWindows = "";
  String windowPlacement = "";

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

  void appendTo(List<ProjectParameterDto> parameters, boolean flatRoofSelected) {
    if (flatRoofSelected) {
      String fallDir =
          flatRoofFallDirection == null || flatRoofFallDirection.isBlank()
              ? CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION
              : flatRoofFallDirection.trim();
      parameters.add(new ProjectParameterDto(KEY_FLAT_ROOF_FALL_DIRECTION, fallDir, ""));
    }
    ShedFormOptions.addParameterIfPresent(parameters, KEY_FRONT_WALL, frontWall, "");
    ShedFormOptions.addParameterIfPresent(parameters, KEY_DOOR_PLACEMENT, doorPlacement, "");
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
    includeWindows =
        ShedFormOptions.normalizeWindowsOption(values.getOrDefault(KEY_INCLUDE_WINDOWS, ""));
    windowPlacement = isWindowsSelected() ? values.getOrDefault(KEY_WINDOW_PLACEMENT, "") : "";
  }
}
