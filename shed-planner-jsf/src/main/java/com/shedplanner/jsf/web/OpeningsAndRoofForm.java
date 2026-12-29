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

  /**
   * Sets the selected door type after normalizing legacy or free-text labels.
   *
   * <p>Used by JSF model updates and programmatic state changes to ensure {@code doorType} always
   * holds a canonical constant.
   *
   * <p>Implementation: normalizes {@code doorType} via {@link
   * DoorOptionSupport#normalizeDoorType(String)} and falls back to {@link
   * DoorOptionSupport#SINGLE_DOOR} when normalization produces an empty string.
   *
   * @param doorType raw or canonical door-type label
   */
  public void setDoorType(String doorType) {
    this.doorType = DoorOptionSupport.normalizeDoorType(doorType);
    if (this.doorType.isEmpty()) {
      this.doorType = DoorOptionSupport.SINGLE_DOOR;
    }
  }

  /**
   * Checks whether double-width doors fit on the currently selected door wall.
   *
   * <p>Used by JSF views to enable or annotate double-door options for the given shed dimensions.
   *
   * <p>Implementation: delegates to {@link DoorOptionSupport#isDoubleDoorAllowed(String, String,
   * String, String)} with the form's {@code frontWall} and {@code doorPlacement}.
   *
   * @param widthMeters shed width dimension text in metres or current unit
   * @param lengthMeters shed length dimension text in metres or current unit
   * @return {@code true} if double doors fit on the target door wall
   */
  public boolean isDoubleDoorAllowed(String widthMeters, String lengthMeters) {
    return DoorOptionSupport.isDoubleDoorAllowed(
        widthMeters, lengthMeters, frontWall, doorPlacement);
  }

  /**
   * Returns the list of door types compatible with the current shed dimensions and door placement.
   *
   * <p>Used to populate the door-type dropdown in the JSF form.
   *
   * <p>Implementation: delegates to {@link DoorOptionSupport#availableDoorTypes(String, String,
   * String, String)} using the form's {@code frontWall} and {@code doorPlacement}.
   *
   * @param widthMeters shed width dimension text
   * @param lengthMeters shed length dimension text
   * @return immutable list of eligible door-type labels
   */
  public List<String> getAvailableDoorTypes(String widthMeters, String lengthMeters) {
    return DoorOptionSupport.availableDoorTypes(
        widthMeters, lengthMeters, frontWall, doorPlacement);
  }

  /**
   * Returns the user-facing sizing hint explaining which door types fit the active door wall.
   *
   * <p>Used to display contextual guidance beneath the door-type field.
   *
   * <p>Implementation: delegates to {@link DoorOptionSupport#formatDoorWallHint(String, String,
   * String, String)} using the form's {@code frontWall} and {@code doorPlacement}.
   *
   * @param widthMeters shed width dimension text
   * @param lengthMeters shed length dimension text
   * @return formatted wall-compatibility hint message
   */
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

  /**
   * Returns the configured window count string, inferring a sensible default when unset.
   *
   * <p>Used by JSF bindings so projects loaded with only {@code include_windows} still display a
   * concrete count.
   *
   * <p>Implementation: returns {@code windowCount} directly when non-blank; otherwise returns
   * {@code "2"} if {@link #isWindowsSelected()} is {@code true} or {@code "0"} if not.
   *
   * @return window count string (typically {@code "0"} through {@code "4"})
   */
  public String getWindowCount() {
    if (windowCount == null || windowCount.isBlank()) {
      return isWindowsSelected() ? "2" : "0";
    }
    return windowCount;
  }

  /**
   * Sets the window count and synchronizes {@code includeWindows} accordingly.
   *
   * <p>Used by JSF form updates so changing the count automatically toggles window inclusion.
   *
   * <p>Implementation: trims {@code windowCount} (defaulting {@code null} to {@code ""}); sets
   * {@code includeWindows} to {@code "No"} when the trimmed value equals {@code "0"}, or {@code
   * "Yes"} when non-blank and non-zero.
   *
   * @param windowCount selected window count string (may be {@code null})
   */
  public void setWindowCount(String windowCount) {
    this.windowCount = windowCount == null ? "" : windowCount.trim();
    if (ZERO_COUNT.equals(this.windowCount)) {
      includeWindows = VALUE_NO;
    } else if (!this.windowCount.isBlank()) {
      includeWindows = VALUE_YES;
    }
  }

  /**
   * Returns the selected window type, falling back to {@link #DEFAULT_WINDOW_TYPE} when unset.
   *
   * <p>Used by JSF selectors and parameter serialization so window type is never blank.
   *
   * <p>Implementation: checks {@code windowType == null || windowType.isBlank()} and returns {@link
   * #DEFAULT_WINDOW_TYPE} when true, or {@code windowType} otherwise.
   *
   * @return active window-type label
   */
  public String getWindowType() {
    return windowType == null || windowType.isBlank() ? DEFAULT_WINDOW_TYPE : windowType;
  }

  /**
   * Sets the selected window type, trimming whitespace or resetting to {@link #DEFAULT_WINDOW_TYPE}
   * when blank.
   *
   * <p>Used by JSF model binding when the user picks a window style.
   *
   * <p>Implementation: stores {@link #DEFAULT_WINDOW_TYPE} if {@code windowType} is {@code null} or
   * blank, and {@code windowType.trim()} otherwise.
   *
   * @param windowType selected window-type label (may be {@code null})
   */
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

  /**
   * Returns the normalized openings placement mode ({@link #MODE_AUTO} or {@link #MODE_MANUAL}).
   *
   * <p>Used by JSF conditional rendering and parameter serialization.
   *
   * <p>Implementation: compares {@code openingsMode} against {@link #MODE_MANUAL} using {@link
   * DoorOptionSupport#equalsAsciiIgnoreCase(String, String)} and returns {@link #MODE_MANUAL} if
   * matched or {@link #MODE_AUTO} otherwise.
   *
   * @return {@link #MODE_MANUAL} or {@link #MODE_AUTO}
   */
  public String getOpeningsMode() {
    return DoorOptionSupport.equalsAsciiIgnoreCase(MODE_MANUAL, openingsMode)
        ? MODE_MANUAL
        : MODE_AUTO;
  }

  /**
   * Sets the openings placement mode, normalizing any unrecognized or blank value to {@link
   * #MODE_AUTO}.
   *
   * <p>Used when binding mode switches from the UI or restoring state.
   *
   * <p>Implementation: assigns {@link #MODE_MANUAL} when {@code openingsMode} matches {@code
   * "Manual"} (case-insensitive ASCII), and {@link #MODE_AUTO} otherwise.
   *
   * @param openingsMode requested openings mode string
   */
  public void setOpeningsMode(String openingsMode) {
    this.openingsMode =
        DoorOptionSupport.equalsAsciiIgnoreCase(MODE_MANUAL, openingsMode)
            ? MODE_MANUAL
            : MODE_AUTO;
  }

  /**
   * Indicates whether manual per-opening positioning mode is currently active.
   *
   * <p>Used by JSF templates and parameter serialization to switch between auto placement options
   * and manual opening cards.
   *
   * <p>Implementation: checks whether {@link #getOpeningsMode()} equals {@link #MODE_MANUAL}.
   *
   * @return {@code true} when in Manual mode
   */
  public boolean isManualMode() {
    return MODE_MANUAL.equals(getOpeningsMode());
  }

  /**
   * Returns an unmodifiable view of the manual opening entries (door and windows).
   *
   * <p>Used by JSF repeaters to render manual opening cards safely without exposing internal list
   * mutation.
   *
   * <p>Implementation: wraps {@code manualOpenings} via {@link
   * java.util.Collections#unmodifiableList(List)}.
   *
   * @return unmodifiable list of {@link ManualOpeningEntry} cards
   */
  public List<ManualOpeningEntry> getManualOpenings() {
    return java.util.Collections.unmodifiableList(manualOpenings);
  }

  /**
   * Checks whether another manual window card can be added under the maximum window limit.
   *
   * <p>Used by the UI to disable the "Add Window" button once {@link #MAX_WINDOWS} windows exist.
   *
   * <p>Implementation: compares {@link #countManualWindows()} against {@link #MAX_WINDOWS} ({@code
   * 4}).
   *
   * @return {@code true} if fewer than {@link #MAX_WINDOWS} manual windows are present
   */
  public boolean isCanAddManualWindow() {
    return countManualWindows() < MAX_WINDOWS;
  }

  /**
   * Determines whether windows are currently enabled in Auto mode.
   *
   * <p>Used by {@link #getWindowCount()}, {@link #appendAutoWindows(List)}, and {@link #apply(Map)}
   * to keep {@code windowCount} and legacy {@code includeWindows} consistent.
   *
   * <p>Implementation: when {@code windowCount} is non-blank, returns {@code true} if its trimmed
   * value is not {@code "0"}; otherwise checks whether {@code includeWindows} equals {@code "Yes"}.
   *
   * @return {@code true} if one or more windows are selected
   */
  public boolean isWindowsSelected() {
    if (windowCount != null && !windowCount.isBlank()) {
      return !ZERO_COUNT.equals(windowCount.trim());
    }
    return VALUE_YES.equals(includeWindows);
  }

  /**
   * Returns the configured front-wall orientation options.
   *
   * <p>Used to populate the front-wall selector in the JSF form.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * frontWalls()}.
   *
   * @return immutable list of front-wall labels
   */
  public List<String> getFrontWallOptions() {
    return ShedFormOptions.options().frontWalls();
  }

  /**
   * Returns the configured window-count options.
   *
   * <p>Used to populate the window-count selector in Auto mode.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * windowCounts()}.
   *
   * @return immutable list of window-count labels
   */
  public List<String> getWindowCountOptions() {
    return ShedFormOptions.options().windowCounts();
  }

  /**
   * Returns the configured window-type options.
   *
   * <p>Used to populate the window-style selector in both Auto and Manual modes.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * windowTypes()}.
   *
   * @return immutable list of window-type labels
   */
  public List<String> getWindowTypeOptions() {
    return ShedFormOptions.options().windowTypes();
  }

  /**
   * Returns the unfiltered list of window-placement options.
   *
   * <p>Used when no roof-type restriction applies or as a base option list.
   *
   * <p>Implementation: delegates to {@link ShedFormOptions#options()} and reads {@code
   * windowPlacements()}.
   *
   * @return immutable list of window-placement labels
   */
  public List<String> getWindowPlacementOptions() {
    return ShedFormOptions.options().windowPlacements();
  }

  /**
   * Identifies the wall code blocked by an attached Lean-To host wall for the given roof type.
   *
   * <p>Used to prevent placing doors or windows on the wall abutting an existing building when a
   * Lean-To roof is selected.
   *
   * <p>Implementation: returns {@code ""} if {@code roofType} is {@code null} or does not contain
   * {@code "lean"} (case-insensitive ASCII); otherwise returns {@link #WALL_BACK} when {@code
   * frontWall} equals {@code "Length"} (case-insensitive) or {@link #WALL_LEFT_SIDE} otherwise.
   *
   * @param roofType selected roof type label
   * @return blocked wall code ({@code "BACK"}, {@code "LEFT_SIDE"}), or {@code ""} if none
   */
  public String getLeanToBlockedWall(String roofType) {
    if (roofType == null || !DoorOptionSupport.toAsciiLower(roofType).contains("lean")) {
      return "";
    }
    return DoorOptionSupport.equalsAsciiIgnoreCase("Length", frontWall)
        ? WALL_BACK
        : WALL_LEFT_SIDE;
  }

  /**
   * Returns a human-readable label for the wall blocked by a Lean-To roof, if any.
   *
   * <p>Used in JSF warning banners to tell the user which wall cannot contain openings.
   *
   * <p>Implementation: resolves {@link #getLeanToBlockedWall(String)} and maps {@link #WALL_BACK}
   * to {@code "Back"}, {@link #WALL_LEFT_SIDE} to {@code "Left Side"}, and any other result to
   * {@code ""}.
   *
   * @param roofType selected roof type label
   * @return human-readable blocked wall name, or {@code ""} when no wall is blocked
   */
  public String getLeanToBlockedWallLabel(String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    if (WALL_BACK.equals(blocked)) {
      return "Back";
    }
    return WALL_LEFT_SIDE.equals(blocked) ? "Left Side" : "";
  }

  /**
   * Filters available Auto-mode door placement options to exclude any wall blocked by a Lean-To
   * roof.
   *
   * <p>Used to populate the door-placement dropdown in the JSF form.
   *
   * <p>Implementation: resolves {@link #getLeanToBlockedWall(String)}; returns the full {@link
   * ShedFormOptions#options()}{@code .doorPlacements()} list when empty, or filters out entries
   * matching {@link #isDoorPlacementBlocked(String, String)} and returns an immutable copy.
   *
   * @param roofType selected roof type label
   * @return immutable list of permitted door-placement labels
   */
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

  /**
   * Filters available Auto-mode window placement options to exclude any wall blocked by a Lean-To
   * roof.
   *
   * <p>Used to populate the window-placement dropdown in the JSF form.
   *
   * <p>Implementation: resolves {@link #getLeanToBlockedWall(String)}; returns all {@code
   * windowPlacements()} when empty, or excludes entries matched by {@link
   * #isWindowPlacementBlocked(String, String)} and returns an immutable copy.
   *
   * @param roofType selected roof type label
   * @return immutable list of permitted window-placement labels
   */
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

  /**
   * Checks whether a manual opening wall code is allowed for the given roof type.
   *
   * <p>Used when building manual wall dropdowns and choosing default walls for newly added manual
   * windows.
   *
   * <p>Implementation: resolves {@link #getLeanToBlockedWall(String)} and returns {@code true} when
   * no wall is blocked or {@code wallCode} does not match the blocked wall (case-insensitive
   * ASCII).
   *
   * @param wallCode canonical wall code (for example {@code "FRONT"}, {@code "BACK"})
   * @param roofType selected roof type label
   * @return {@code true} if openings may be placed on {@code wallCode}
   */
  public boolean isManualWallAllowed(String wallCode, String roofType) {
    String blocked = getLeanToBlockedWall(roofType);
    return blocked.isEmpty() || !DoorOptionSupport.equalsAsciiIgnoreCase(blocked, wallCode);
  }

  /**
   * Builds the list of JSF {@link SelectItem} wall choices allowed in Manual mode for the given
   * roof type.
   *
   * <p>Used to populate each manual opening card's wall selector.
   *
   * <p>Implementation: invokes {@link #addWallIfAllowed(List, String, String, String)} for Front,
   * Back, Left Side, and Right Side in order and returns an immutable copy of the resulting list.
   *
   * @param roofType selected roof type label
   * @return immutable list of {@link SelectItem} wall options
   */
  public List<SelectItem> getAvailableManualWallOptions(String roofType) {
    List<SelectItem> items = new ArrayList<>();
    addWallIfAllowed(items, WALL_FRONT, "Front", roofType);
    addWallIfAllowed(items, WALL_BACK, "Back", roofType);
    addWallIfAllowed(items, WALL_LEFT_SIDE, "Left Side", roofType);
    addWallIfAllowed(items, WALL_RIGHT_SIDE, "Right Side", roofType);
    return List.copyOf(items);
  }

  /**
   * Appends a wall {@link SelectItem} to {@code items} if that wall is permitted under {@code
   * roofType}.
   *
   * <p>Used by {@link #getAvailableManualWallOptions(String)} to construct filtered wall options
   * without duplicating guard checks.
   *
   * <p>Implementation: checks {@link #isManualWallAllowed(String, String)} and, if allowed, adds
   * {@code new SelectItem(code, label)} to {@code items}.
   *
   * @param items mutable target list of select items
   * @param code canonical wall code
   * @param label user-facing wall label
   * @param roofType selected roof type label
   */
  private void addWallIfAllowed(
      List<SelectItem> items, String code, String label, String roofType) {
    if (isManualWallAllowed(code, roofType)) {
      items.add(new SelectItem(code, label));
    }
  }

  /**
   * Clears or reassigns any Auto or Manual opening placements that fall on a wall blocked by the
   * current roof type.
   *
   * <p>Used when roof type or front-wall orientation changes so invalid Lean-To wall selections do
   * not persist.
   *
   * <p>Implementation: resolves {@link #getLeanToBlockedWall(String)}; if non-empty, resets {@code
   * doorPlacement} or {@code windowPlacement} to {@code ""} when blocked, and updates any {@link
   * ManualOpeningEntry} assigned to the blocked wall to {@link #WALL_FRONT} (for doors) or {@link
   * #WALL_RIGHT_SIDE} (for windows).
   *
   * @param roofType selected roof type label
   */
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

  /**
   * Checks whether an Auto-mode door-placement string targets the specified Lean-To blocked wall.
   *
   * <p>Used by {@link #getAvailableDoorPlacements(String)} and {@link
   * #sanitizeForRoofType(String)}.
   *
   * <p>Implementation: lowercases {@code placement} via {@link
   * DoorOptionSupport#toAsciiLower(String)} and checks for {@code "left side"} when {@code
   * blockedWall} is {@link #WALL_LEFT_SIDE}, or {@code "back"} when {@code blockedWall} is {@link
   * #WALL_BACK}.
   *
   * @param placement door-placement label
   * @param blockedWall blocked wall code ({@link #WALL_LEFT_SIDE} or {@link #WALL_BACK})
   * @return {@code true} if {@code placement} refers to {@code blockedWall}
   */
  private static boolean isDoorPlacementBlocked(String placement, String blockedWall) {
    String lower = DoorOptionSupport.toAsciiLower(placement);
    if (WALL_LEFT_SIDE.equals(blockedWall)) {
      return lower.contains("left side");
    }
    return WALL_BACK.equals(blockedWall) && lower.contains("back");
  }

  /**
   * Checks whether an Auto-mode window-placement string targets or includes the specified Lean-To
   * blocked wall.
   *
   * <p>Used by {@link #getAvailableWindowPlacements(String)} and {@link
   * #sanitizeForRoofType(String)}.
   *
   * <p>Implementation: lowercases {@code placement} via {@link
   * DoorOptionSupport#toAsciiLower(String)}; blocks {@code "left side"} and {@code "both sides"}
   * when {@code blockedWall} is {@link #WALL_LEFT_SIDE}, or {@code "back"} when {@code blockedWall}
   * is {@link #WALL_BACK}.
   *
   * @param placement window-placement label
   * @param blockedWall blocked wall code ({@link #WALL_LEFT_SIDE} or {@link #WALL_BACK})
   * @return {@code true} if {@code placement} includes {@code blockedWall}
   */
  private static boolean isWindowPlacementBlocked(String placement, String blockedWall) {
    String lower = DoorOptionSupport.toAsciiLower(placement);
    if (WALL_LEFT_SIDE.equals(blockedWall)) {
      return lower.contains("left side") || lower.contains("both sides");
    }
    return WALL_BACK.equals(blockedWall) && lower.contains("back");
  }

  /**
   * Transitions the form to Manual openings mode and populates initial opening cards.
   *
   * <p>Used when the user switches from Auto to Manual placement so existing geometry openings
   * become directly editable.
   *
   * <p>Implementation: sets {@code openingsMode} to {@link #MODE_MANUAL} and resets {@code
   * manualOpenings}. If {@code currentGeometry} has computed openings, converts each via {@link
   * ManualOpeningEntry#fromDto(ShedOpeningDto)}; otherwise seeds a single default front door {@code
   * "D1"} using {@link DoorOptionSupport#defaultRoughWidthMm(String)} and {@link
   * DoorOptionSupport#defaultRoughHeightMm(String)} centered within a 2400mm span (minimum 150mm
   * offset).
   *
   * @param currentGeometry latest computed 3D geometry DTO (may be {@code null})
   */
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

  /**
   * Transitions the form back to Auto openings mode and discards manual opening cards.
   *
   * <p>Used when the user switches from Manual back to automatic opening placement.
   *
   * <p>Implementation: sets {@code openingsMode} to {@link #MODE_AUTO} and replaces {@code
   * manualOpenings} with a fresh empty {@link ArrayList}.
   */
  void switchToAutoMode() {
    openingsMode = MODE_AUTO;
    manualOpenings = new ArrayList<>();
  }

  /**
   * Adds a new manual window card with no roof-type wall restrictions.
   *
   * <p>Used as a convenience overload for callers without an active roof-type context.
   *
   * <p>Implementation: delegates to {@link #addManualWindow(String)} with an empty roof type.
   */
  void addManualWindow() {
    addManualWindow("");
  }

  /**
   * Adds a new manual window card placed on the next permitted wall, respecting {@link
   * #MAX_WINDOWS}.
   *
   * <p>Used by the Manual-mode "Add Window" action.
   *
   * <p>Implementation: returns immediately if {@link #isCanAddManualWindow()} is {@code false}.
   * Finds the next available window number via {@link #nextWindowNumber()}, filters the candidate
   * wall sequence ({@code RIGHT_SIDE}, {@code LEFT_SIDE}, {@code BACK}, {@code FRONT}) with {@link
   * #isManualWallAllowed(String, String)}, selects a wall by round-robin index {@code (nextIndex -
   * 1) % candidateWalls.size()}, and appends a {@code 600x600mm} window at offset {@code 600mm} and
   * sill height {@code 1050mm}.
   *
   * @param roofType selected roof type label used to exclude Lean-To blocked walls
   */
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

  /**
   * Removes a manual window card matching the given opening identifier.
   *
   * <p>Used by the Manual-mode remove button on window cards while preserving door entries.
   *
   * <p>Implementation: returns immediately when {@code id} is {@code null} or blank; otherwise
   * removes entries from {@code manualOpenings} where {@link ManualOpeningEntry#isWindow()} is
   * {@code true} and {@code id} matches {@code entry.getId()} (case-insensitive ASCII).
   *
   * @param id window identifier to remove (for example {@code "W1"})
   */
  void removeManualWindow(String id) {
    if (id == null || id.isBlank()) {
      return;
    }
    manualOpenings.removeIf(
        entry -> entry.isWindow() && DoorOptionSupport.equalsAsciiIgnoreCase(id, entry.getId()));
  }

  /**
   * Appends roof-fall, front-wall, door, and window parameters to {@code parameters}.
   *
   * <p>Used when building the project save/preview payload from Step 3 form state.
   *
   * <p>Implementation: adds {@link #KEY_FLAT_ROOF_FALL_DIRECTION} (defaulting blank to {@link
   * CreateProjectBean#DEFAULT_FLAT_ROOF_FALL_DIRECTION}) when {@code flatRoofSelected} is {@code
   * true}, adds {@code frontWall} and {@code doorPlacement} if present, degrades {@code doorType}
   * to fit the current shed dimensions via {@link DoorOptionSupport#degradeDoorTypeIfNeeded(String,
   * String, String, String, String)}, and emits either {@link #appendManualOpenings(List)} (when
   * Manual mode has entries) or {@link #appendAutoWindows(List)}.
   *
   * @param parameters mutable list of project parameters to append to
   * @param flatRoofSelected {@code true} when a flat/pent roof requiring fall direction is selected
   * @param widthMeters shed width dimension text
   * @param lengthMeters shed length dimension text
   */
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

  /**
   * Appends Manual-mode opening parameters and serialized {@code opening_*} cards to {@code
   * parameters}.
   *
   * <p>Used by {@link #appendTo(List, boolean, String, String)} when Manual mode is active with at
   * least one opening card.
   *
   * <p>Implementation: counts manual windows via {@link #countManualWindows()}, adds {@link
   * #KEY_OPENINGS_MODE} ({@code "Manual"}), {@link #KEY_WINDOW_COUNT}, {@link #KEY_WINDOW_TYPE} (if
   * present), and {@link #KEY_INCLUDE_WINDOWS} ({@code "Yes"} or {@code "No"}), followed by each
   * entry's {@link ManualOpeningEntry#getParameterKey()} and {@link
   * ManualOpeningEntry#toParameterValue()}.
   *
   * @param parameters mutable list of project parameters to append to
   */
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

  /**
   * Appends Auto-mode window parameters to {@code parameters}.
   *
   * <p>Used by {@link #appendTo(List, boolean, String, String)} when Manual mode is not active or
   * has no entries.
   *
   * <p>Implementation: when {@code windowCount} is non-blank, emits {@link #KEY_WINDOW_COUNT} and
   * derives {@link #KEY_INCLUDE_WINDOWS} ({@code "Yes"} unless count is {@code "0"}), adding {@link
   * #KEY_WINDOW_TYPE} and {@link #KEY_WINDOW_PLACEMENT} only when windows are included. When {@code
   * windowCount} is blank, falls back to emitting {@link #KEY_INCLUDE_WINDOWS} and conditionally
   * adding window type/placement if {@link #isWindowsSelected()} is {@code true}.
   *
   * @param parameters mutable list of project parameters to append to
   */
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

  /**
   * Restores Step 3 roof-direction, orientation, door, and window state from a persisted parameter
   * map.
   *
   * <p>Used when loading an existing project or resetting form state from saved parameters.
   *
   * <p>Implementation: populates {@code flatRoofFallDirection} (defaulting blank values), {@code
   * frontWall}, and {@code doorPlacement}; normalizes {@code doorType} via {@link
   * DoorOptionSupport#normalizeDoorType(String)} (defaulting to {@code Single Door}); normalizes
   * {@code includeWindows} via {@link ShedFormOptions#normalizeWindowsOption(String)}; sets {@code
   * windowCount}, {@code windowType} (default {@link #DEFAULT_WINDOW_TYPE}), and {@code
   * windowPlacement} (only if {@link #isWindowsSelected()} is {@code true}); and restores {@code
   * manualOpenings} for {@code opening_d1} and {@code opening_w1..opening_w4} via {@link
   * #addManualFromMap(Map, String)} when {@code openings_mode} is {@code "Manual"}, or resets to
   * Auto mode otherwise.
   *
   * @param values map of persisted project parameter keys to string values
   */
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

  /**
   * Parses a single {@code opening_*} parameter entry from {@code values} and appends it to {@code
   * manualOpenings} if valid.
   *
   * <p>Used by {@link #apply(Map)} while restoring Manual-mode door and window cards.
   *
   * <p>Implementation: delegates parsing to {@link ManualOpeningEntry#fromParameter(String,
   * String)} and adds the returned entry to {@code manualOpenings} when non-null.
   *
   * @param values map of persisted project parameters
   * @param key opening parameter key (for example {@code "opening_d1"} or {@code "opening_w1"})
   */
  private void addManualFromMap(Map<String, String> values, String key) {
    ManualOpeningEntry entry = ManualOpeningEntry.fromParameter(key, values.get(key));
    if (entry != null) {
      manualOpenings.add(entry);
    }
  }

  /**
   * Counts the number of window entries currently in {@code manualOpenings}.
   *
   * <p>Used by {@link #isCanAddManualWindow()} and {@link #appendManualOpenings(List)}.
   *
   * <p>Implementation: streams {@code manualOpenings}, filters by {@link
   * ManualOpeningEntry#isWindow()}, and casts the count to {@code int}.
   *
   * @return number of manual window cards currently present
   */
  private int countManualWindows() {
    return (int) manualOpenings.stream().filter(ManualOpeningEntry::isWindow).count();
  }

  /**
   * Finds the lowest unused window slot number in the range {@code 1..MAX_WINDOWS}.
   *
   * <p>Used by {@link #addManualWindow(String)} so removing and re-adding windows reuses freed
   * identifiers such as {@code W1..W4}.
   *
   * <p>Implementation: iterates {@code i} from {@code 1} to {@link #MAX_WINDOWS} and returns the
   * first index whose {@code "W" + i} identifier is absent from {@code manualOpenings}
   * (case-insensitive ASCII), falling back to {@link #MAX_WINDOWS} if all slots are taken.
   *
   * @return next available 1-based window index
   */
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
