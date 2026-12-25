package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shedplanner.jsf.config.JsfLookupProperties;
import com.shedplanner.jsf.config.YamlLookupLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.DefaultResourceLoader;

class FormOptionsStartupLoaderTest {

  private static final DefaultResourceLoader LOADER = new DefaultResourceLoader();

  @AfterEach
  void restoreDefaults() {
    new FormOptionsStartupLoader(LOADER, new JsfLookupProperties(null));
  }

  @Test
  void loadsDefaultFormOptionsAndSupportsExternalOverride(@TempDir Path tempDir)
      throws IOException {
    JsfLookupProperties defaults = new JsfLookupProperties("  ");
    assertThat(defaults.formOptions()).isEqualTo(JsfLookupProperties.DEFAULT_FORM_OPTIONS);

    new FormOptionsStartupLoader(LOADER, defaults);
    assertThat(ShedFormOptions.options().baseMaterials()).hasSize(7);
    assertThat(ShedFormOptions.options().roofTypes()).hasSize(5);
    assertThat(ShedFormOptions.options().windowPlacements()).hasSize(7);

    Path override = tempDir.resolve("custom-form-options.yml");
    Files.writeString(
        override,
        """
        baseMaterials:
          - name: Custom Base
            primaryDetail: Test
            secondaryDetail: Good
            tertiaryDetail: Easy
        roofTypes:
          - name: Custom Roof
            primaryDetail: Flat
            secondaryDetail: Drains
            tertiaryDetail: Garden
        flatRoofFallDirections: [Width]
        frontWalls: [Width]
        doorPlacements: [Front Center]
        includeWindows: ["Yes", "No"]
        windowPlacements: [Front]
        claddings: [Timber]
        roofingMaterials: [EPDM]
        studSpacings: ["400"]
        floorDeckings: [18mm OSB]
        floorSupportStrategies: [Deeper Timber Joists]
        """);
    new FormOptionsStartupLoader(LOADER, new JsfLookupProperties(override.toUri().toString()));
    assertThat(ShedFormOptions.options().baseMaterials())
        .extracting(ShedOptionInfo::name)
        .containsExactly("Custom Base");
    assertThat(ShedFormOptions.options().claddings()).containsExactly("Timber");
  }

  @Test
  void handlesMissingEmptyAndNullListsSafely() {
    assertThatThrownBy(
            () ->
                YamlLookupLoader.load(
                    LOADER.getResource("classpath:lookups/missing.yml"), FormOptionsData.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("does not exist");
    assertThatThrownBy(() -> YamlLookupLoader.load(null, FormOptionsData.class))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(
            () ->
                YamlLookupLoader.load(
                    new ByteArrayResource(new byte[0]) {
                      @Override
                      public boolean exists() {
                        return true;
                      }
                    },
                    FormOptionsData.class))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("empty");

    FormOptionsData empty =
        new FormOptionsData(null, null, null, null, null, null, null, null, null, null, null, null);
    assertThat(empty.baseMaterials()).isEmpty();
    assertThat(empty.claddings()).isEmpty();
  }
}
