package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import com.shedplanner.planner.service.AiTextProvider.AiTextResponse;
import com.shedplanner.planner.service.AiTextRouterService.AiJsonResult;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AiTextRouterServiceTest {

  @Test
  void routesStructuredJsonRequestsToResolvedProvider() {
    GeminiSettingsService settings = mock(GeminiSettingsService.class);
    GeminiTextService gemini = mock(GeminiTextService.class);
    LocalAiTextService localAi = mock(LocalAiTextService.class);
    AiTextRouterService router =
        new AiTextRouterService(settings, gemini, localAi, new ObjectMapper());

    when(settings.resolveProvider("u1", "Op"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));
    when(localAi.generateText(any()))
        .thenReturn(new AiTextResponse("```json\n{\"k\":\"v\"}\n```", "gemma-3-4b-it", "LocalAI"));

    AiJsonResult localResult = router.generateJson("u1", "sys", "usr", Map.of(), "Op");
    assertThat(localResult.providerName()).isEqualTo("LocalAI");
    assertThat(localResult.root().path("k").asText()).isEqualTo("v");
    verify(gemini, never()).generateText(any());

    when(settings.resolveProvider("u2", "Op"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "gem-key"));
    when(gemini.generateText(any()))
        .thenReturn(new AiTextResponse("{\"k\":\"g\"}", "gemini-helium", "Gemini"));

    AiJsonResult geminiResult = router.generateJson("u2", "sys", "usr", Map.of(), "Op");
    assertThat(geminiResult.providerName()).isEqualTo("Gemini");
    assertThat(geminiResult.root().path("k").asText()).isEqualTo("g");

    when(settings.resolveProvider("u2", "Op", "LOCALAI"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));
    AiJsonResult overrideResult =
        router.generateJson("u2", "sys", "usr", Map.of(), "Op", "LOCALAI");
    assertThat(overrideResult.providerName()).isEqualTo("LocalAI");
    verify(settings).resolveProvider("u2", "Op", "LOCALAI");
  }
}
