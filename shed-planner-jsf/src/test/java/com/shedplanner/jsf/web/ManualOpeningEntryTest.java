package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.ShedOpeningDto;
import org.junit.jupiter.api.Test;

class ManualOpeningEntryTest {

  @Test
  void convertsBetweenDtoParametersAndMutableFormEntry() {
    ShedOpeningDto doorDto =
        new ShedOpeningDto("D1", "DOOR", "FRONT", 775, 850, 1900, 0, "Single Door");
    ManualOpeningEntry door = ManualOpeningEntry.fromDto(doorDto);
    assertThat(door.isDoor()).isTrue();
    assertThat(door.isWindow()).isFalse();
    assertThat(door.getBadgeLabel()).isEqualTo("D1 · Door");
    assertThat(door.getParameterKey()).isEqualTo("opening_d1");
    assertThat(door.toParameterValue()).isEqualTo("FRONT|775|850|1900|0");

    ManualOpeningEntry parsed =
        ManualOpeningEntry.fromParameter("opening_w2", "RIGHT_SIDE|900|600|600|1050");
    assertThat(parsed).isNotNull();
    assertThat(parsed.isWindow()).isTrue();
    assertThat(parsed.getBadgeLabel()).isEqualTo("W2 · Window");
    assertThat(parsed.getParameterKey()).isEqualTo("opening_w2");
    assertThat(parsed.toParameterValue()).isEqualTo("RIGHT_SIDE|900|600|600|1050");

    assertThat(ManualOpeningEntry.fromParameter("bad", "FRONT|1|2|3|4")).isNull();
    assertThat(ManualOpeningEntry.fromParameter("opening_w1", "SHORT")).isNull();

    // Invalid numeric inputs fall back safely
    parsed.setOffsetMm("abc");
    parsed.setWidthMm("");
    assertThat(parsed.toParameterValue()).isEqualTo("RIGHT_SIDE|150|600|600|1050");
  }
}
