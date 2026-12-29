package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import org.junit.jupiter.api.Test;

class AiProviderUiSupportTest {

  @Test
  void evaluatesAvailabilityAndActiveModelLabelsAcrossPreferences() {
    GeminiKeyStatusDto autoLocal =
        new GeminiKeyStatusDto(false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO");
    assertThat(AiProviderUiSupport.isDualProviderAvailable(autoLocal)).isTrue();
    assertThat(AiProviderUiSupport.isUsingLocalAi(autoLocal)).isTrue();
    assertThat(AiProviderUiSupport.activeTextModelLabel(autoLocal)).isEqualTo("gemma-3-4b-it");
    assertThat(AiProviderUiSupport.activeImageModelLabel(autoLocal)).isEqualTo("flux.1-dev-ggml");

    GeminiKeyStatusDto preferLocalWithKey =
        new GeminiKeyStatusDto(
            true, "AIza...1234", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "LOCALAI");
    assertThat(AiProviderUiSupport.isDualProviderAvailable(preferLocalWithKey)).isTrue();
    assertThat(AiProviderUiSupport.isUsingLocalAi(preferLocalWithKey)).isTrue();

    GeminiKeyStatusDto geminiOnlyNoKey =
        new GeminiKeyStatusDto(false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "GEMINI");
    assertThat(AiProviderUiSupport.isDualProviderAvailable(geminiOnlyNoKey)).isFalse();
    assertThat(AiProviderUiSupport.isUsingLocalAi(geminiOnlyNoKey)).isFalse();

    GeminiKeyStatusDto autoGemini =
        new GeminiKeyStatusDto(
            true, "AIza...1234", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO");
    assertThat(AiProviderUiSupport.isDualProviderAvailable(autoGemini)).isTrue();
    assertThat(AiProviderUiSupport.isUsingLocalAi(autoGemini)).isFalse();
    assertThat(AiProviderUiSupport.activeTextModelLabel(autoGemini)).isEqualTo("gemini-helium");
    assertThat(AiProviderUiSupport.activeImageModelLabel(autoGemini))
        .isEqualTo("gemini-nano-banana-2.1");

    assertThat(AiProviderUiSupport.isDualProviderAvailable(null)).isFalse();
    assertThat(AiProviderUiSupport.isUsingLocalAi(null)).isFalse();

    assertThat(AiProviderUiSupport.canOverrideProvider(autoLocal)).isFalse();
    assertThat(AiProviderUiSupport.canOverrideProvider(autoGemini)).isTrue();
    assertThat(AiProviderUiSupport.canOverrideProvider(null)).isFalse();
    GeminiKeyStatusDto geminiNoLocal =
        new GeminiKeyStatusDto(true, "AIza...1234", null, false, "", "", "AUTO");
    assertThat(AiProviderUiSupport.canOverrideProvider(geminiNoLocal)).isFalse();

    assertThat(AiProviderUiSupport.providerOverrideOptions(autoGemini))
        .extracting("value", "label")
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("", "Default (Gemini)"),
            org.assertj.core.groups.Tuple.tuple("GEMINI", "Gemini"),
            org.assertj.core.groups.Tuple.tuple("LOCALAI", "LocalAI"));
    assertThat(AiProviderUiSupport.providerOverrideOptions(preferLocalWithKey))
        .extracting("value", "label")
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("", "Default (LocalAI)"),
            org.assertj.core.groups.Tuple.tuple("GEMINI", "Gemini"),
            org.assertj.core.groups.Tuple.tuple("LOCALAI", "LocalAI"));

    assertThat(AiProviderUiSupport.isUsingLocalAi(autoGemini, "LOCALAI")).isTrue();
    assertThat(AiProviderUiSupport.isUsingLocalAi(preferLocalWithKey, "GEMINI")).isFalse();
    assertThat(AiProviderUiSupport.isUsingLocalAi(geminiNoLocal, "LOCALAI")).isFalse();
    assertThat(AiProviderUiSupport.isUsingLocalAi(preferLocalWithKey, "")).isTrue();
  }
}
