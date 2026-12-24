package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.service.domain.ShedProject;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ShedVisualPromptBuilderTest {

  @Test
  void buildsPromptWithCustomSettingAndDefaultSetting() {
    ShedProject project =
        new ShedProject(
            "owner-1", "Workshop Shed", "Compact timber workshop", Instant.now(), Instant.now());
    ShedParameters params =
        new ShedParameters(
            3.0,
            4.5,
            2.4,
            "Poured Concrete",
            "Apex Roof",
            "Feather Board",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");

    String customPrompt =
        ShedVisualPromptBuilder.buildPrompt(project, params, "Gravel courtyard beside brick wall");
    assertThat(customPrompt)
        .contains("Workshop Shed")
        .contains("3.0m wide by 4.5m deep by 2.4m high")
        .contains("Compact timber workshop")
        .contains("Apex Roof")
        .contains("Feather Board")
        .contains("EPDM")
        .contains("Poured Concrete")
        .contains("Gravel courtyard beside brick wall")
        .contains("no watermarks");

    String defaultPrompt = ShedVisualPromptBuilder.buildPrompt(project, params, "   ");
    assertThat(defaultPrompt).contains("neat British back garden");
    assertThat(defaultPrompt.length()).isLessThan(2000);
  }
}
