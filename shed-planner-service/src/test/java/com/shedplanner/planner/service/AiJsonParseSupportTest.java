package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AiJsonParseSupportTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void stripsFencesAndExtractsJsonObjectFromProse() {
    String fenced =
        """
        Here is your result:
        ```json
        {"title":"Audit","count":"3","flag":"yes","cost":"£12.50","items":[" a ","","b"]}
        ```
        Hope that helps!
        """;
    JsonNode node =
        AiJsonParseSupport.parseJsonObject(fenced, objectMapper, AiProviderType.LOCALAI, "Audit");
    assertThat(AiJsonParseSupport.text(node, "title", "default")).isEqualTo("Audit");
    assertThat(AiJsonParseSupport.text(node, "missing", "fallback")).isEqualTo("fallback");
    assertThat(AiJsonParseSupport.intValue(node, "count", 0)).isEqualTo(3);
    assertThat(AiJsonParseSupport.boolValue(node, "flag", false)).isTrue();
    assertThat(AiJsonParseSupport.decimalValue(node, "cost", BigDecimal.ZERO))
        .isEqualByComparingTo("12.50");
    assertThat(AiJsonParseSupport.stringList(node, "items")).containsExactly("a", "b");
  }

  @Test
  void throwsProviderSpecificExceptionOnInvalidOrEmptyJson() {
    assertThatThrownBy(
            () ->
                AiJsonParseSupport.parseJsonObject(
                    "   ", objectMapper, AiProviderType.LOCALAI, "Op"))
        .isInstanceOf(LocalAiIntegrationException.class);
    assertThatThrownBy(
            () ->
                AiJsonParseSupport.parseJsonObject("[]", objectMapper, AiProviderType.GEMINI, "Op"))
        .isInstanceOf(GeminiIntegrationException.class);
    assertThatThrownBy(
            () ->
                AiJsonParseSupport.parseJsonObject(
                    "{not json}", objectMapper, AiProviderType.LOCALAI, "Op"))
        .isInstanceOf(LocalAiIntegrationException.class);
  }
}
