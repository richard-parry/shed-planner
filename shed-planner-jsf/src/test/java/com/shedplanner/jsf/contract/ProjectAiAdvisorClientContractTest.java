package com.shedplanner.jsf.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionRequest;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerRequest;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
import com.shedplanner.jsf.dto.WeekendScheduleRequest;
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
class ProjectAiAdvisorClientContractTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @StubRunnerPort("shed-planner-service")
  private int serviceStubPort;

  @Autowired private ObjectMapper objectMapper;

  @Test
  void advisorOperationsMatchPlannerServiceContract() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + serviceStubPort).build();
    ProjectAiAdvisorClient client = new ProjectAiAdvisorClient(restClient, objectMapper);

    Optional<DesignAuditReportDto> audit = client.getDesignAudit("valid-token", PROJECT_ID);
    assertThat(audit).isPresent();
    assertThat(audit.get().findings()).hasSize(1);
    assertThat(client.runDesignAudit("valid-token", PROJECT_ID).overallVerdict())
        .isEqualTo("OPTIMIZATION_OPPORTUNITIES");
    client.deleteDesignAudit("valid-token", PROJECT_ID);

    Optional<MaterialSubstitutionReportDto> subs =
        client.getMaterialSubstitutions("valid-token", PROJECT_ID);
    assertThat(subs).isPresent();
    assertThat(subs.get().providerName()).isEqualTo("LocalAI");
    assertThat(
            client
                .runMaterialSubstitutions(
                    "valid-token", PROJECT_ID, new MaterialSubstitutionRequest("LOWEST_COST"))
                .options())
        .hasSize(1);
    client.deleteMaterialSubstitutions("valid-token", PROJECT_ID);

    Optional<WeekendScheduleReportDto> schedule =
        client.getWeekendSchedule("valid-token", PROJECT_ID);
    assertThat(schedule).isPresent();
    assertThat(schedule.get().estimatedWeekends()).isEqualTo(2);
    assertThat(
            client
                .generateWeekendSchedule(
                    "valid-token",
                    PROJECT_ID,
                    new WeekendScheduleRequest("INTERMEDIATE", 2, 6, "STANDARD_DIY_POWER_TOOLS"))
                .sessions())
        .hasSize(1);
    client.deleteWeekendSchedule("valid-token", PROJECT_ID);

    Optional<PlanningExplainerReportDto> explainer =
        client.getPlanningExplainer("valid-token", PROJECT_ID);
    assertThat(explainer).isPresent();
    assertThat(
            client
                .generatePlanningExplainer(
                    "valid-token", PROJECT_ID, new PlanningExplainerRequest("Alex", "Next month"))
                .neighbourCourtesyNote())
        .contains("Alex");
    client.deletePlanningExplainer("valid-token", PROJECT_ID);
  }
}
