package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ShedOpeningDto;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Mutable JSF view-state model representing one manually positioned opening card (D1, W1..W4). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ManualOpeningEntry implements Serializable {

  private static final long serialVersionUID = 1L;
  private static final int WINDOW_KEY_LENGTH = 10;
  private static final int MIN_PARTS = 5;

  private String id;
  private String kind;
  private String wall;
  private String offsetMm;
  private String widthMm;
  private String heightMm;
  private String sillHeightMm;

  /**
   * Indicates whether this opening entry represents a door.
   *
   * <p>Used by UI templates, parameter serialization, and manual-opening manipulation logic to
   * distinguish doors from windows.
   *
   * <p>Implementation: performs a case-insensitive ASCII comparison between {@code "DOOR"} and
   * {@code kind} via {@link DoorOptionSupport#equalsAsciiIgnoreCase(String, String)}.
   *
   * @return {@code true} if {@code kind} is {@code "DOOR"} (case-insensitive)
   */
  public boolean isDoor() {
    return DoorOptionSupport.equalsAsciiIgnoreCase("DOOR", kind);
  }

  /**
   * Indicates whether this opening entry represents a window.
   *
   * <p>Used when counting, filtering, or rendering manual window cards separately from doors.
   *
   * <p>Implementation: returns the logical negation of {@link #isDoor()}.
   *
   * @return {@code true} when this entry is not a door
   */
  public boolean isWindow() {
    return !isDoor();
  }

  /**
   * Builds the display badge label shown on the manual opening card header.
   *
   * <p>Used in the JSF UI to label each opening card (for example {@code "D1 · Door"} or {@code "W1
   * · Window"}).
   *
   * <p>Implementation: branches on {@link #isDoor()} and concatenates {@code id} with either {@code
   * " · Door"} or {@code " · Window"}.
   *
   * @return formatted opening badge text
   */
  public String getBadgeLabel() {
    return isDoor() ? id + " · Door" : id + " · Window";
  }

  /**
   * Computes the project-parameter key corresponding to this opening's identifier.
   *
   * <p>Used when serializing manual openings into {@code ProjectParameterDto} entries.
   *
   * <p>Implementation: prefixes {@code "opening_"} to the trimmed lowercase ASCII form of {@code
   * id} via {@link DoorOptionSupport#toAsciiLower(String)} (for example {@code "opening_d1"}).
   *
   * @return canonical parameter key for this opening
   */
  public String getParameterKey() {
    return "opening_" + DoorOptionSupport.toAsciiLower(id);
  }

  /**
   * Serializes this opening entry into a pipe-delimited project-parameter value string.
   *
   * <p>Used when persisting manual openings as {@code WALL|offset|width|height|sill} parameter
   * values.
   *
   * <p>Implementation: normalizes {@code wall} to uppercase ASCII (defaulting blank values to
   * {@code "FRONT"}), parses {@code offsetMm}, {@code widthMm}, {@code heightMm}, and {@code
   * sillHeightMm} via {@link #parseIntSafe(String, int)} with door/window-specific defaults (offset
   * {@code 150}, width {@code 850}/{@code 600}, height {@code 1900}/{@code 600}, sill {@code 0} for
   * doors or {@code 1050} for windows), and joins them with {@code "|"}.
   *
   * @return pipe-delimited opening specification string
   */
  public String toParameterValue() {
    String safeWall =
        wall == null || wall.isBlank() ? "FRONT" : DoorOptionSupport.toAsciiUpper(wall);
    int offset = parseIntSafe(offsetMm, 150);
    int width = parseIntSafe(widthMm, isDoor() ? 850 : 600);
    int height = parseIntSafe(heightMm, isDoor() ? 1900 : 600);
    int sill = isDoor() ? 0 : parseIntSafe(sillHeightMm, 1050);
    return safeWall + "|" + offset + "|" + width + "|" + height + "|" + sill;
  }

  /**
   * Creates a mutable {@link ManualOpeningEntry} from a backend 3D-geometry opening DTO.
   *
   * <p>Used when switching from Auto to Manual openings mode to seed editable cards from the
   * currently computed shed geometry.
   *
   * <p>Implementation: copies {@code id}, {@code kind}, and {@code wall} directly and converts
   * {@code offsetFromLeftMm}, {@code widthMm}, {@code heightMm}, and {@code sillHeightMm} to
   * decimal strings via {@link Integer#toString(int)}.
   *
   * @param dto backend opening geometry descriptor
   * @return new mutable {@link ManualOpeningEntry} populated from {@code dto}
   */
  public static ManualOpeningEntry fromDto(ShedOpeningDto dto) {
    return new ManualOpeningEntry(
        dto.id(),
        dto.kind(),
        dto.wall(),
        Integer.toString(dto.offsetFromLeftMm()),
        Integer.toString(dto.widthMm()),
        Integer.toString(dto.heightMm()),
        Integer.toString(dto.sillHeightMm()));
  }

  /**
   * Parses a persisted {@code opening_*} project parameter key/value pair into a {@link
   * ManualOpeningEntry}.
   *
   * <p>Used when loading saved projects in manual openings mode.
   *
   * <p>Implementation: returns {@code null} if {@code key} or {@code value} is {@code null} or
   * blank. Lowercases {@code key} to validate that it equals {@code "opening_d1"} or matches {@code
   * "opening_w<digit>"} (length {@link #WINDOW_KEY_LENGTH}), splits {@code value} on {@code "|"}
   * requiring at least {@link #MIN_PARTS} fields, derives the opening ID ({@code "D1"} or {@code
   * "W<n>"}) and kind ({@code "DOOR"} or {@code "WINDOW"}), uppercases the wall code, and trims the
   * four numeric millimetre fields.
   *
   * @param key project parameter key (for example {@code "opening_d1"} or {@code "opening_w1"})
   * @param value pipe-delimited parameter value ({@code WALL|offset|width|height|sill})
   * @return parsed {@link ManualOpeningEntry}, or {@code null} if the key or value format is
   *     invalid
   */
  public static ManualOpeningEntry fromParameter(String key, String value) {
    if (key == null || value == null || value.isBlank()) {
      return null;
    }
    String lowerKey = DoorOptionSupport.toAsciiLower(key);
    boolean isDoor = "opening_d1".equals(lowerKey);
    boolean isWindow = lowerKey.startsWith("opening_w") && lowerKey.length() == WINDOW_KEY_LENGTH;
    if (!isDoor && !isWindow) {
      return null;
    }
    String[] parts = value.trim().split("\\|");
    if (parts.length < MIN_PARTS) {
      return null;
    }
    String id = isDoor ? "D1" : "W" + lowerKey.charAt(9);
    return new ManualOpeningEntry(
        id,
        isDoor ? "DOOR" : "WINDOW",
        DoorOptionSupport.toAsciiUpper(parts[0]),
        parts[1].trim(),
        parts[2].trim(),
        parts[3].trim(),
        parts[4].trim());
  }

  /**
   * Parses a numeric string into a rounded integer, returning a default value on missing or
   * malformed input.
   *
   * <p>Used by {@link #toParameterValue()} so partially edited or invalid text inputs still
   * serialize cleanly.
   *
   * <p>Implementation: returns {@code fallback} if {@code raw} is {@code null} or blank; otherwise
   * parses {@code raw.trim()} with {@link Double#parseDouble(String)}, rounds via {@link
   * Math#round(double)}, and returns {@code fallback} if a {@link NumberFormatException} is caught.
   *
   * @param raw raw numeric string from form input
   * @param fallback default integer value when {@code raw} is blank or non-numeric
   * @return rounded integer value or {@code fallback}
   */
  private static int parseIntSafe(String raw, int fallback) {
    if (raw == null || raw.isBlank()) {
      return fallback;
    }
    try {
      return (int) Math.round(Double.parseDouble(raw.trim()));
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }
}
