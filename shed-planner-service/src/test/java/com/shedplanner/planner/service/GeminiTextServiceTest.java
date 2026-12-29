package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.service.AiTextProvider.AiChatMessage;
import com.shedplanner.planner.service.AiTextProvider.AiTextRequest;
import com.shedplanner.planner.service.AiTextProvider.AiTextResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GeminiTextServiceTest {

  @Test
  void generatesTextWithOptionalSchemaAndHistory() {
    GeminiInteractionsClient client = mock(GeminiInteractionsClient.class);
    GeminiProperties props =
        new GeminiProperties("https://api.example", "img", "gemini-helium", "v1", "sec", 5, 10);
    GeminiTextService service = new GeminiTextService(client, props, new ObjectMapper());

    when(client.postInteraction(eq("key-1"), any(), eq("Design Audit"), eq(false)))
        .thenReturn(
            """
            {"id":"int_1","steps":[{"type":"model_output","content":[{"type":"text","text":"{\\"ok\\":true}"}]}]}
            """);

    AiTextResponse response =
        service.generateText(
            new AiTextRequest(
                "key-1",
                "system",
                List.of(new AiChatMessage("user", "prev")),
                "prompt",
                Map.of("type", "object"),
                "Design Audit"));
    assertThat(response.providerName()).isEqualTo("Gemini");
    assertThat(response.modelName()).isEqualTo("gemini-helium");
    assertThat(response.text()).isEqualTo("{\"ok\":true}");

    assertThatThrownBy(
            () -> service.generateText(new AiTextRequest("  ", "sys", List.of(), "p", null, "Op")))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);
  }
}
