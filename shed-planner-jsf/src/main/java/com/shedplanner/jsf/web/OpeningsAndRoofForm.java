package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.Shed3dGeometryDto;
import com.shedplanner.jsf.dto.ShedOpeningDto;
import jakarta.faces.model.SelectItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Scope;
import org.springframework.context.annotation.ScopedProxyMode;
import org.springframework.stereotype.Component;

/** Form state and parameter mapping for flat-roof direction, front orientation, and openings. */
@Component("openingsAndRoofForm")
@Scope(value = "view", proxyMode = ScopedProxyMode.TARGET_CLASS)
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods", "PMD.CyclomaticComplexity"})
public class OpeningsAndRoofForm {

  static final String KEY_FLAT_ROOF_FALL_DIRECTION = "flat_roof_fall_direction";
  static final String KEY_FRONT_WALL = "front_wall";
  static final String KEY_DOOR_PLACEMENT = "door_placement";
  static final String KEY_DOOR_TYPE = "door_type";
  static final String KEY_INCLUDE_WINDOWS = "include_windows";
  static final String KEY_WINDOW_COUNT = "window_count";
  static final String KEY_WINDOW_TYPE = "window_type";
  static final String KEY_WINDOW_PLACEMENT = "window_placement";
  static final String KEY_OPENINGS_MODE = "openings_mode";

  static final String MODE_AUTO = "Auto";
  static final String MODE_MANUAL = "Manual";
  static final String DEFAULT_WINDOW_TYPE = "Fixed";
  static final int MAX_WINDOWS = 4;
  private static final String ZERO_COUNT = "0";
  private static final String VALUE_YES = "Yes";
  private static final String VALUE_NO = "No";
  private static final String WALL_FRONT = "FRONT";
  private static final String WALL_BACK = "BACK";
  private static final String WALL_LEFT_SIDE = "LEFT_SIDE";
  private static final String WALL_RIGHT_SIDE = "RIGHT_SIDE";

  private String flatRoofFallDirection = CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION;
  private String frontWall = "";
  private String doorPlacement = "";
  private String doorType = DoorOptionSupport.SINGLE_DOOR;
  private String includeWindows = "";
  private String windowCount = "";
  private String windowType = DEFAULT_WINDOW_TYPE;
  private String windowPlacement = "";
  private String openingsMode = MODE_AUTO;
  private List<ManualOpeningEntry> manualOpenings = new ArrayList<>();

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
    this.doorType = DoorOptionSupport.normalizeDoorType(doorType);
    if (this.doorType.isEmpty()) {
      this.doorType = DoorOptionSupport.SINGLE_DOOR;
    }
  }

  public boolean isDoubleDoorAllowed(String widthMeters, String lengthMeters) {
    return DoorOptionSupport.isDoubleDoorAllowed(
        widthMeters, lengthMeters, frontWall, doorPlacement);
  }

  public List<String> getAvailableDoorTypes(String widthMeters, String lengthMeters) {
    return DoorOptionSupport.availableDoorTypes(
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

  public String getWindowCount() {
    if (windowCount == null || windowCount.isBlank()) {
      return isWindowsSelected() ? "2" : "0";
    }
    return windowCount;
  }

  public void setWindowCount(String windowCount) {
    this.windowCount = windowCount == null ? "" : windowCount.trim();
    if (ZERO_COUNT.equals(this.windowCount)) {
      includeWindows = VALUE_NO;
    } else if (!this.windowCount.isBlank()) {
      includeWindows = VALUE_YES;
    }
  }

  public String getWindowType() {
    return windowType == null || windowType.isBlank() ? DEFAULT_WINDOW_TYPE : windowType;
  }

  public void setWindowType(String windowType) {
    this.windowType =
        windowType == null || windowType.isBlank() ? DEFAULT_WINDOW_TYPE : windowType.trim();
  }

  public String getWindowPlacement() {
    return windowPlacement;
  }

  public void setWindowPlacement(String windowPlacement) {
    this.windowPlacement = windowPlacement;
  }

  public String getOpeningsMode() {
    return DoorOptionSupport.equalsAsciiIgnoreCase(MODE_MANUAL, openingsMode)
        ? MODE_MANUAL
        : MODE_AUTO;
  }

  public void setOpeningsMode(String openingsMode) {
    this.openingsMode =
        DoorOptionSupport.equalsAsciiIgnoreCase(MODE_MANUAL, openingsMode)
            ? MODE_MANUAL
            : MODE_AUTO;
  }

  public boolean isManualMode() {
    return MODE_MANUAL.equals(getOpeningsMode());
  }

  public List<ManualOpeningEntry> getManualOpenings() {
    return java.util.Collections.unmodifiableList(manualOpenings);
  }

  public boolean isCanAddManualWindow() {
    return countManualWindows() < MAX_WINDOWS;
  }

  public boolean isWindowsSelected() {
    if (windowCount != null && !windowCount.isBlank()) {
      return !ZERO_COUNT.equals(windowCount.trim());
    }
    return VALUE_YES.equals(includeWindows);
  }

  public List<String> getFrontWallOptions() {
    return ShedFormOptions.options().frontWalls();
  }

  public List<String> getWindowCountOptions() {
    return ShedFormOptions.options().windowCounts();
  }

  public List<String> getWindowTypeOptions() {
    return ShedFormOptions.options().windowTypes();
  }

  public List<String> getWindowPlacementOptions() {
    return ShedFormOptions.options().windowPlacements();
  }

  public String getLeanToBlockedWall(String roofType) {
    if (roofType == null || !DoorOptionSupport.toAsciiLower(roofType).contains("lean")) {
      return "";
    }
    return DoorOptionSupport.equalsAsciiIgnoreCase("Length", frontWall)
        ? WALL_BACK
        : WALL_LEFT_SIDE;
  }

  public String getLeanToBlockedWallLabel(String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    if (WALL_BACK.equals(blocked)) {
      return "Back";
    }
    return WALL_LEFT_SIDE.equals(blocked) ? "Left Side" : "";
  }

  public List<String> getAvailableDoorPlacements(String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    if (blocked.isEmpty()) {
      return ShedFormOptions.options().doorPlacements();
    }
    List<String> filtered = new ArrayList<>();
    for (String option : ShedFormOptions.options().doorPlacements()) {
      if (!isDoorPlacementBlocked(option, blocked)) {
        filtered.add(option);
      }
    }
    return List.copyOf(filtered);
  }

  public List<String> getAvailableWindowPlacements(String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    if (blocked.isEmpty()) {
      return ShedFormOptions.options().windowPlacements();
    }
    List<String> filtered = new ArrayList<>();
    for (String option : ShedFormOptions.options().windowPlacements()) {
      if (!isWindowPlacementBlocked(option, blocked)) {
        filtered.add(option);
      }
    }
    return List.copyOf(filtered);
  }

  public boolean isManualWallAllowed(String wallCode, String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    return blocked.isEmpty() || !DoorOptionSupport.equalsAsciiIgnoreCase(blocked, wallCode);
  }

  public List<SelectItem> getAvailableManualWallOptions(String roofType) {
    List<SelectItem> items = new ArrayList<>();
    addWallIfAllowed(items, WALL_FRONT, "Front", roofType);
    addWallIfAllowed(items, WALL_BACK, "Back", roofType);
    addWallIfAllowed(items, WALL_LEFT_SIDE, "Left Side", roofType);
    addWallIfAllowed(items, WALL_RIGHT_SIDE, "Right Side", roofType);
    return List.copyOf(items);
  }

  private void addWallIfAllowed(
      List<SelectItem> items, String code, String label, String roofType) {
    if (isManualWallAllowed(code, roofType)) {
      items.add(new SelectItem(code, label));
    }
  }

  void sanitizeForRoofType(String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    if (blocked.isEmpty()) {
      return;
    }
    if (isDoorPlacementBlocked(doorPlacement, blocked)) {
      doorPlacement = "";
    }
    if (isWindowPlacementBlocked(windowPlacement, blocked)) {
      windowPlacement = "";
    }
    for (ManualOpeningEntry entry : manualOpenings) {
      if (DoorOptionSupport.equalsAsciiIgnoreCase(blocked, entry.getWall())) {
        entry.setWall(entry.isDoor() ? WALL_FRONT : WALL_RIGHT_SIDE);
      }
    }
  }

  private static boolean isDoorPlacementBlocked(String placement, String blockedWall) {
    String lower = DoorOptionSupport.toAsciiLower(placement);
    if (WALL_LEFT_SIDE.equals(blockedWall)) {
      return lower.contains("left side");
    }
    return WALL_BACK.equals(blockedWall) && lower.contains("back");
  }

  private static boolean isWindowPlacementBlocked(String placement, String blockedWall) {
    String lower = DoorOptionSupport.toAsciiLower(placement);
    if (WALL_LEFT_SIDE.equals(blockedWall)) {
      return lower.contains("left side") || lower.contains("both sides");
    }
    return WALL_BACK.equals(blockedWall) && lower.contains("back");
  }

  void switchToManualMode(Shed3dGeometryDto currentGeometry) {
    openingsMode = MODE_MANUAL;
    manualOpenings = new ArrayList<>();
    if (currentGeometry != null && !currentGeometry.openings().isEmpty()) {
      for (ShedOpeningDto dto : currentGeometry.openings()) {
        manualOpenings.add(ManualOpeningEntry.fromDto(dto));
      }
      return;
    }
    int doorW = DoorOptionSupport.defaultRoughWidthMm(doorType);
    int doorH = DoorOptionSupport.defaultRoughHeightMm(doorType);
    int offset = Math.max(150, (2400 - doorW) / 2);
    manualOpenings.add(
        new ManualOpeningEntry(
            "D1",
            "DOOR",
            WALL_FRONT,
            Integer.toString(offset),
            Integer.toString(doorW),
            Integer.toString(doorH),
            "0"));
  }

  void switchToAutoMode() {
    openingsMode = MODE_AUTO;
    manualOpenings = new ArrayList<>();
  }

  void addManualWindow() {
    addManualWindow("");
  }

  void addManualWindow(String roofType) {
    if (!isCanAddManualWindow()) {
      return;
    }
    int nextIndex = nextWindowNumber();
    List<String> candidateWalls = new ArrayList<>();
    for (String wall : List.of(WALL_RIGHT_SIDE, WALL_LEFT_SIDE, WALL_BACK, WALL_FRONT)) {
      if (isManualWallAllowed(wall, roofType)) {
        candidateWalls.add(wall);
      }
    }
    String wall = candidateWalls.get((nextIndex - 1) % candidateWalls.size());
    manualOpenings.add(
        new ManualOpeningEntry("W" + nextIndex, "WINDOW", wall, "600", "600", "600", "1050"));
  }

  void removeManualWindow(String id) {
    if (id == null || id.isBlank()) {
      return;
    }
    manualOpenings.removeIf(
        entry -> entry.isWindow() && DoorOptionSupport.equalsAsciiIgnoreCase(id, entry.getId()));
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
    doorType =
        DoorOptionSupport.degradeDoorTypeIfNeeded(
            doorType, widthMeters, lengthMeters, frontWall, doorPlacement);
    ShedFormOptions.addParameterIfPresent(parameters, KEY_DOOR_TYPE, doorType, "");
    if (isManualMode() && !manualOpenings.isEmpty()) {
      appendManualOpenings(parameters);
      return;
    }
    appendAutoWindows(parameters);
  }

  private void appendManualOpenings(List<ProjectParameterDto> parameters) {
    int winCount = countManualWindows();
    parameters.add(new ProjectParameterDto(KEY_OPENINGS_MODE, MODE_MANUAL, ""));
    parameters.add(new ProjectParameterDto(KEY_WINDOW_COUNT, Integer.toString(winCount), ""));
    ShedFormOptions.addParameterIfPresent(parameters, KEY_WINDOW_TYPE, getWindowType(), "");
    parameters.add(
        new ProjectParameterDto(KEY_INCLUDE_WINDOWS, winCount > 0 ? VALUE_YES : VALUE_NO, ""));
    for (ManualOpeningEntry entry : manualOpenings) {
      parameters.add(
          new ProjectParameterDto(entry.getParameterKey(), entry.toParameterValue(), ""));
    }
  }

  private void appendAutoWindows(List<ProjectParameterDto> parameters) {
    if (windowCount != null && !windowCount.isBlank()) {
      String trimmed = windowCount.trim();
      boolean hasWin = !ZERO_COUNT.equals(trimmed);
      parameters.add(new ProjectParameterDto(KEY_WINDOW_COUNT, trimmed, ""));
      parameters.add(
          new ProjectParameterDto(KEY_INCLUDE_WINDOWS, hasWin ? VALUE_YES : VALUE_NO, ""));
      if (hasWin) {
        ShedFormOptions.addParameterIfPresent(parameters, KEY_WINDOW_TYPE, getWindowType(), "");
        ShedFormOptions.addParameterIfPresent(
            parameters, KEY_WINDOW_PLACEMENT, windowPlacement, "");
      }
      return;
    }
    ShedFormOptions.addParameterIfPresent(parameters, KEY_INCLUDE_WINDOWS, includeWindows, "");
    if (isWindowsSelected()) {
      ShedFormOptions.addParameterIfPresent(parameters, KEY_WINDOW_TYPE, getWindowType(), "");
      ShedFormOptions.addParameterIfPresent(parameters, KEY_WINDOW_PLACEMENT, windowPlacement, "");
    }
  }

  void apply(Map<String, String> values) {
    String rawFall = values.getOrDefault(KEY_FLAT_ROOF_FALL_DIRECTION, "");
    flatRoofFallDirection =
        rawFall.isBlank() ? CreateProjectBean.DEFAULT_FLAT_ROOF_FALL_DIRECTION : rawFall;
    frontWall = values.getOrDefault(KEY_FRONT_WALL, "");
    doorPlacement = values.getOrDefault(KEY_DOOR_PLACEMENT, "");
    String normalizedDoor =
        DoorOptionSupport.normalizeDoorType(values.getOrDefault(KEY_DOOR_TYPE, ""));
    doorType = normalizedDoor.isEmpty() ? DoorOptionSupport.SINGLE_DOOR : normalizedDoor;
    includeWindows =
        ShedFormOptions.normalizeWindowsOption(values.getOrDefault(KEY_INCLUDE_WINDOWS, ""));
    windowCount = values.getOrDefault(KEY_WINDOW_COUNT, "");
    String wt = values.getOrDefault(KEY_WINDOW_TYPE, "");
    windowType = wt.isBlank() ? DEFAULT_WINDOW_TYPE : wt;
    windowPlacement = isWindowsSelected() ? values.getOrDefault(KEY_WINDOW_PLACEMENT, "") : "";
    String mode = values.getOrDefault(KEY_OPENINGS_MODE, MODE_AUTO);
    if (DoorOptionSupport.equalsAsciiIgnoreCase(MODE_MANUAL, mode)) {
      openingsMode = MODE_MANUAL;
      manualOpenings = new ArrayList<>();
      addManualFromMap(values, "opening_d1");
      for (int i = 1; i <= MAX_WINDOWS; i++) {
        addManualFromMap(values, "opening_w" + i);
      }
    } else {
      openingsMode = MODE_AUTO;
      manualOpenings = new ArrayList<>();
    }
  }

  private void addManualFromMap(Map<String, String> values, String key) {
    ManualOpeningEntry entry = ManualOpeningEntry.fromParameter(key, values.get(key));
    if (entry != null) {
      manualOpenings.add(entry);
    }
  }

  private int countManualWindows() {
    return (int) manualOpenings.stream().filter(ManualOpeningEntry::isWindow).count();
  }

  private int nextWindowNumber() {
    for (int i = 1; i <= MAX_WINDOWS; i++) {
      String candidate = "W" + i;
      boolean used =
          manualOpenings.stream()
              .anyMatch(e -> DoorOptionSupport.equalsAsciiIgnoreCase(candidate, e.getId()));
      if (!used) {
        return i;
      }
    }
    return MAX_WINDOWS;
  }
}
