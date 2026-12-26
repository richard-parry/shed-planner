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

  public boolean isDoor() {
    return DoorOptionSupport.equalsAsciiIgnoreCase("DOOR", kind);
  }

  public boolean isWindow() {
    return !isDoor();
  }

  public String getBadgeLabel() {
    return isDoor() ? id + " · Door" : id + " · Window";
  }

  public String getParameterKey() {
    return "opening_" + DoorOptionSupport.toAsciiLower(id);
  }

  public String toParameterValue() {
    String safeWall =
        wall == null || wall.isBlank() ? "FRONT" : DoorOptionSupport.toAsciiUpper(wall);
    int offset = parseIntSafe(offsetMm, 150);
    int width = parseIntSafe(widthMm, isDoor() ? 850 : 600);
    int height = parseIntSafe(heightMm, isDoor() ? 1900 : 600);
    int sill = isDoor() ? 0 : parseIntSafe(sillHeightMm, 1050);
    return safeWall + "|" + offset + "|" + width + "|" + height + "|" + sill;
  }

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
