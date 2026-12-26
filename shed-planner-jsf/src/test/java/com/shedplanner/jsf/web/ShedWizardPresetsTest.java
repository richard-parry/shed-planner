package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.web.ShedWizardPresets.QuickSizePreset;
import org.junit.jupiter.api.Test;

class ShedWizardPresetsTest {

  @Test
  void exposesStarterUseCasePresetsAndQuickSizes() {
    assertThat(ShedWizardPresets.useCasePresets())
        .extracting(ShedWizardPresets.UseCasePreset::id)
        .containsExactly("garden_storage", "workshop", "bike_shed", "garden_office");
    assertThat(ShedWizardPresets.quickSizePresets())
        .extracting(QuickSizePreset::label)
        .containsExactly("6×4 ft", "7×5 ft", "8×6 ft", "10×6 ft", "10×8 ft", "12×8 ft", "14×10 ft");

    assertThat(ShedWizardPresets.findUseCasePreset("workshop")).isNotNull();
    assertThat(ShedWizardPresets.findUseCasePreset(" workshop ")).isNotNull();
    assertThat(ShedWizardPresets.findUseCasePreset("unknown")).isNull();
    assertThat(ShedWizardPresets.findUseCasePreset("")).isNull();
    assertThat(ShedWizardPresets.findUseCasePreset(null)).isNull();
  }

  @Test
  void matchesQuickSizeWithinTolerance() {
    QuickSizePreset eightBySix = ShedWizardPresets.quickSizePresets().get(2);
    assertThat(ShedWizardPresets.matchesSize(eightBySix, "1.83", "2.44")).isTrue();
    assertThat(ShedWizardPresets.matchesSize(eightBySix, "1.84", "2.43")).isTrue();
    assertThat(ShedWizardPresets.matchesSize(eightBySix, "2.4", "3.0")).isFalse();
    assertThat(ShedWizardPresets.matchesSize(null, "1.83", "2.44")).isFalse();
  }
}
