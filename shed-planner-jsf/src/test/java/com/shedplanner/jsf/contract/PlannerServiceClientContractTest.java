package com.shedplanner.jsf.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shedplanner.jsf.client.AdminCatalogClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CatalogMaterialDto;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import com.shedplanner.jsf.dto.SupplierDto;
import com.shedplanner.jsf.dto.UpdateChecklistItemRequest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerPort;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureStubRunner(
    ids = "com.shedplanner:shed-planner-service:+:stubs:0",
    stubsMode = StubRunnerProperties.StubsMode.LOCAL)
class PlannerServiceClientContractTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @StubRunnerPort("shed-planner-service")
  private int serviceStubPort;

  @Test
  void projectOperationsMatchPlannerServiceContract() {
    RestClient restClient =
        RestClient.builder().baseUrl("http://localhost:" + serviceStubPort).build();
    PlannerServiceClient client = new PlannerServiceClient(restClient);
    AdminCatalogClient adminClient = new AdminCatalogClient(restClient);

    List<ProjectSummaryDto> projects = client.listProjects("valid-token");
    assertThat(projects).hasSize(1);
    assertThat(projects.get(0).id()).isEqualTo(PROJECT_ID);
    assertThat(projects.get(0).name()).isEqualTo("Garden Tool Shed");
    assertThat(projects.get(0).frontViewSvg()).isEqualTo("<svg/>");
    assertThat(projects.get(0).sideViewSvg()).isEqualTo("<svg/>");

    ProjectPreviewDto preview =
        client.previewProject(
            "valid-token",
            new ProjectPreviewRequest(
                List.of(
                    new ProjectParameterDto("width", "2.4", "m"),
                    new ProjectParameterDto("length", "3.0", "m"),
                    new ProjectParameterDto("height", "2.2", "m"),
                    new ProjectParameterDto("roof_type", "Apex Roof", ""),
                    new ProjectParameterDto("base_material", "Paving Slabs", ""),
                    new ProjectParameterDto("uk_planning_check", "true", ""),
                    new ProjectParameterDto("uk_planning_boundary", "over_2m", ""))));
    assertThat(preview.frontViewSvg()).isEqualTo("<svg/>");
    assertThat(preview.sideViewSvg()).isEqualTo("<svg/>");
    assertThat(preview.floorFramingSvg()).isEqualTo("<svg/>");
    assertThat(preview.footprintAreaM2()).isEqualTo(7.2);
    assertThat(preview.eavesHeightMeters()).isEqualTo(2.2);
    assertThat(preview.ridgeHeightMeters()).isEqualTo(2.69);
    assertThat(preview.estimatedTotalCost()).isEqualByComparingTo("1120.50");
    assertThat(preview.costBreakdown()).hasSize(5);
    assertThat(preview.planningStatus().enabled()).isTrue();
    assertThat(preview.planningStatus().level()).isEqualTo("PASS");
    assertThat(preview.geometry3d()).isNotNull();
    assertThat(preview.geometry3d().appearance().claddingHex()).isEqualTo("#d6ab7c");
    assertThat(preview.geometry3d().openings()).hasSize(1);
    assertThat(preview.openingValidationIssues()).isEmpty();

    CreateProjectRequest request =
        new CreateProjectRequest(
            "Garden Tool Shed",
            "Compact 2m by 3m timber shed",
            List.of(
                new ProjectParameterDto("width", "2.0", "m"),
                new ProjectParameterDto("length", "3.0", "m")));
    ProjectDetailDto created = client.createProject("valid-token", request);
    assertThat(created.id()).isEqualTo(PROJECT_ID);
    assertThat(created.frontViewSvg()).isEqualTo("<svg/>");
    assertThat(created.sideViewSvg()).isEqualTo("<svg/>");
    assertThat(created.materials()).isNotEmpty();
    assertThat(created.materials().get(0).category()).isEqualTo("Wall Framing");
    assertThat(created.structuralChecks()).isNotEmpty();
    assertThat(created.stockCuttingBars()).isNotEmpty();
    assertThat(created.stages()).isNotEmpty();
    assertThat(created.cutList()).isNotEmpty();
    assertThat(created.ukPlanningAssessment()).isNotNull();
    assertThat(created.ukPlanningAssessment().status()).isEqualTo("NOT_CHECKED");
    assertThat(created.diyChecklist()).isNotNull();
    assertThat(created.diyChecklist().toolsAndPpe()).isNotEmpty();
    assertThat(created.geometry3d()).isNotNull();
    assertThat(created.geometry3d().dimensions().widthMeters()).isEqualTo(2.0);

    ProjectDetailDto fetched = client.getProject("valid-token", PROJECT_ID);
    assertThat(fetched.id()).isEqualTo(PROJECT_ID);
    assertThat(fetched.stages().get(0).materials())
        .extracting("name")
        .containsExactly("Concrete Foundation Blocks");
    assertThat(fetched.stages().get(0).diagrams()).isNotEmpty();
    assertThat(fetched.cutList()).isNotEmpty();
    assertThat(fetched.cutList().get(0).component()).isEqualTo("Internal Floor Joists");
    assertThat(fetched.materials().get(0).category()).isEqualTo("Wall Framing");
    assertThat(fetched.structuralChecks().get(0).member()).isEqualTo("Floor Joists");
    assertThat(fetched.structuralChecks().get(0).status()).isEqualTo("PASS");
    assertThat(fetched.stockCuttingBars().get(0).stockLengthMm()).isEqualTo(3600);
    assertThat(fetched.ukPlanningAssessment()).isNotNull();
    assertThat(fetched.ukPlanningAssessment().enabled()).isFalse();
    assertThat(fetched.diyChecklist()).isNotNull();
    assertThat(fetched.diyChecklist().baseGotchas()).isNotEmpty();
    assertThat(fetched.diyChecklist().roofGotchas()).isNotEmpty();
    assertThat(fetched.diyChecklist().costTips()).isNotEmpty();
    assertThat(fetched.diyChecklist().toolsAndPpe().get(0).itemKey()).isEqualTo("ppe_eyes_ears");
    assertThat(fetched.diyChecklist().toolsAndPpe().get(0).completed()).isFalse();
    assertThat(fetched.geometry3d()).isNotNull();
    assertThat(fetched.geometry3d().openings().get(0).id()).isEqualTo("D1");

    CreateProjectRequest updateRequest =
        new CreateProjectRequest(
            "Updated Garden Tool Shed",
            "Expanded 3m by 4m timber shed",
            List.of(
                new ProjectParameterDto("width", "3.0", "m"),
                new ProjectParameterDto("length", "4.0", "m")));
    ProjectDetailDto updated = client.updateProject("valid-token", PROJECT_ID, updateRequest);
    assertThat(updated.id()).isEqualTo(PROJECT_ID);
    assertThat(updated.name()).isEqualTo("Updated Garden Tool Shed");
    assertThat(updated.description()).isEqualTo("Expanded 3m by 4m timber shed");
    assertThat(updated.ukPlanningAssessment().floorAreaM2()).isEqualTo(12.0);
    assertThat(updated.materials().get(0).category()).isEqualTo("Wall Framing");
    assertThat(updated.structuralChecks()).hasSize(1);
    assertThat(updated.stockCuttingBars()).hasSize(1);
    assertThat(updated.diyChecklist().toolsAndPpe().get(0).completed()).isTrue();
    assertThat(updated.geometry3d()).isNotNull();
    assertThat(updated.geometry3d().dimensions().widthMeters()).isEqualTo(3.0);

    DiyChecklistDto updatedChecklist =
        client.updateChecklistItem(
            "valid-token", PROJECT_ID, new UpdateChecklistItemRequest("ppe_eyes_ears", true));
    assertThat(updatedChecklist.toolsAndPpe().get(0).itemKey()).isEqualTo("ppe_eyes_ears");
    assertThat(updatedChecklist.toolsAndPpe().get(0).completed()).isTrue();
    assertThat(updatedChecklist.baseGotchas().get(0).completed()).isFalse();

    assertThatThrownBy(() -> client.listProjects(""))
        .isInstanceOf(RemoteServiceException.class)
        .extracting("statusCode")
        .isEqualTo(401);

    List<SupplierDto> suppliers = adminClient.listSuppliers("admin-token");
    assertThat(suppliers).hasSize(1);
    assertThat(suppliers.get(0).name()).isEqualTo("Travis Perkins");

    List<CatalogMaterialDto> materials = adminClient.listMaterials("admin-token");
    assertThat(materials).hasSize(1);
    assertThat(materials.get(0).materialKey()).isEqualTo("osb3_18mm");

    assertThatThrownBy(() -> adminClient.listSuppliers("valid-token"))
        .isInstanceOf(RemoteServiceException.class)
        .extracting("statusCode")
        .isEqualTo(403);
  }
}
