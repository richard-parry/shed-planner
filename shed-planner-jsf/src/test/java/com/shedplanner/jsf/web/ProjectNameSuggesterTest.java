package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProjectNameSuggesterTest {

  @Test
  void suggestsNamesAndDescriptionsForAllRoofStyles() {
    assertThat(ProjectNameSuggester.suggestName("Apex Roof", "2.4", "3.0"))
        .isEqualTo("Apex Shed 2.4 × 3.0m");
    assertThat(ProjectNameSuggester.suggestName("Pent Roof", "1.83", "2.44"))
        .isEqualTo("Pent Shed 1.83 × 2.44m");
    assertThat(ProjectNameSuggester.suggestName("Barn (Gambrel)", "2.4", "3.6"))
        .isEqualTo("Barn Shed 2.4 × 3.6m");
    assertThat(ProjectNameSuggester.suggestName("Lean-To", "1.5", "3.0"))
        .isEqualTo("Lean-To Shed 1.5 × 3.0m");
    assertThat(ProjectNameSuggester.suggestName("Flat Roof", "3.05", "4.27"))
        .isEqualTo("Flat-Roof Shed 3.05 × 4.27m");
    assertThat(ProjectNameSuggester.suggestName("", "bad", "-1")).isEqualTo("Apex Shed 2.4 × 3.0m");

    assertThat(ProjectNameSuggester.suggestDescription("Apex Roof", "2.4", "3.0", "Paving Slabs"))
        .isEqualTo("2.4m × 3.0m Apex Roof shed on Paving Slabs");
    assertThat(ProjectNameSuggester.suggestDescription(null, null, null, ""))
        .isEqualTo("2.4m × 3.0m Apex Roof shed on Paving Slabs");
  }
}
