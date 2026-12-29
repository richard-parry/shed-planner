package com.shedplanner.jsf.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.GenerateVisualViewRequest;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerPort;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureStubRunner(
    ids = "com.shedplanner:shed-planner-service:+:stubs:0",
    stubsMode = StubRunnerProperties.StubsMode.LOCAL)
class GeminiServiceClientContractTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @StubRunnerPort("shed-planner-service")
  private int serviceStubPort;

  @Autowired private ObjectMapper objectMapper;

  @Test
  void geminiOperationsMatchPlannerServiceContract() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + serviceStubPort).build();
    GeminiServiceClient client = new GeminiServiceClient(restClient, objectMapper);

    GeminiKeyStatusDto status = client.getKeyStatus("valid-token");
    assertThat(status.configured()).isTrue();
    assertThat(status.maskedKey()).isEqualTo("AIza...1234");
    assertThat(status.localAiFallbackEnabled()).isTrue();
    assertThat(status.localAiModel()).isEqualTo("flux.1-dev-ggml");
    assertThat(status.localAiTextModel()).isEqualTo("gemma-3-4b-it");
    assertThat(status.aiProviderPreference()).isEqualTo("AUTO");

    GeminiKeyStatusDto saved = client.saveApiKey("valid-token", "AIzaSyTestKeyValue1234");
    assertThat(saved.configured()).isTrue();
    assertThat(saved.maskedKey()).isEqualTo("AIza...1234");
    assertThat(saved.localAiFallbackEnabled()).isTrue();
    assertThat(saved.localAiModel()).isEqualTo("flux.1-dev-ggml");
    assertThat(saved.localAiTextModel()).isEqualTo("gemma-3-4b-it");
    assertThat(saved.aiProviderPreference()).isEqualTo("AUTO");

    GeminiKeyStatusDto updatedPref = client.updateProviderPreference("valid-token", "LOCALAI");
    assertThat(updatedPref.aiProviderPreference()).isEqualTo("LOCALAI");

    client.deleteApiKey("valid-token");

    Optional<ProjectVisualDto> existing = client.getProjectVisual("valid-token", PROJECT_ID);
    assertThat(existing).isPresent();
    assertThat(existing.get().mimeType()).isEqualTo("image/png");
    assertThat(existing.get().modelName()).isEqualTo("gemini-nano-banana-2.1");
    assertThat(existing.get().views()).hasSize(4);
    assertThat(existing.get().views())
        .extracting("category")
        .containsExactly("EXTERIOR", "EXTERIOR", "INTERIOR", "INTERIOR");

    ProjectVisualDto generated =
        client.generateProjectVisual(
            "valid-token", PROJECT_ID, new GenerateVisualRequest("Sunny cottage garden", "16:9"));
    assertThat(generated.projectId()).isEqualTo(PROJECT_ID);
    assertThat(generated.imageBase64()).isEqualTo("iVBORw0KGgo=");
    assertThat(generated.views()).hasSize(4);

    ProjectVisualDto generatedView =
        client.generateProjectVisualView(
            "valid-token",
            PROJECT_ID,
            "exterior_front_angle",
            new GenerateVisualViewRequest("Sunny cottage garden", "16:9", 572662306, true));
    assertThat(generatedView.projectId()).isEqualTo(PROJECT_ID);
    assertThat(generatedView.modelName()).isEqualTo("flux.1-dev-ggml");
    assertThat(generatedView.views()).hasSize(1);
    assertThat(generatedView.views().get(0).viewKey()).isEqualTo("exterior_front_angle");

    client.deleteProjectVisual("valid-token", PROJECT_ID);

    Optional<ProjectPriceCheckDto> existingPriceCheck =
        client.getProjectPriceCheck("valid-token", PROJECT_ID);
    assertThat(existingPriceCheck).isPresent();
    assertThat(existingPriceCheck.get().modelName()).isEqualTo("gemini-helium");
    assertThat(existingPriceCheck.get().region()).isEqualTo("South East UK");
    assertThat(existingPriceCheck.get().items()).hasSize(1);
    assertThat(existingPriceCheck.get().sources()).hasSize(1);
    assertThat(existingPriceCheck.get().searchQueries())
        .containsExactly("Wickes treated C24 timber price UK");

    ProjectPriceCheckDto refreshedPriceCheck =
        client.runProjectPriceCheck(
            "valid-token", PROJECT_ID, new CheckPricesRequest("South East UK"));
    assertThat(refreshedPriceCheck.projectId()).isEqualTo(PROJECT_ID);
    assertThat(refreshedPriceCheck.liveTotalGbp()).isEqualByComparingTo("204.00");

    client.deleteProjectPriceCheck("valid-token", PROJECT_ID);
  }
}
