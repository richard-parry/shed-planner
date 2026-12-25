package com.shedplanner.jsf.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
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
class ProjectCoachClientContractTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @StubRunnerPort("shed-planner-service")
  private int serviceStubPort;

  @Autowired private ObjectMapper objectMapper;

  @Test
  void coachOperationsMatchPlannerServiceContract() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + serviceStubPort).build();
    ProjectCoachClient client = new ProjectCoachClient(restClient, objectMapper);

    Optional<ProjectCoachConversationDto> existing =
        client.getConversation("valid-token", PROJECT_ID);
    assertThat(existing).isPresent();
    assertThat(existing.get().modelName()).isEqualTo("gemini-helium");
    assertThat(existing.get().lastInteractionId()).isEqualTo("int_coach_001");
    assertThat(existing.get().messages()).hasSize(2);

    ProjectCoachConversationDto reply =
        client.askQuestion(
            "valid-token",
            PROJECT_ID,
            new CoachQuestionRequest("Can I use 18mm OSB for the floor?"));
    assertThat(reply.projectId()).isEqualTo(PROJECT_ID);
    assertThat(reply.messages()).hasSize(2);

    client.clearConversation("valid-token", PROJECT_ID);
  }
}
