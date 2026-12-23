package com.shedplanner.service.contract;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.shedplanner.service.config.SecurityConfig;
import com.shedplanner.service.controller.AdminCatalogController;
import com.shedplanner.service.controller.GlobalExceptionHandler;
import com.shedplanner.service.controller.ProjectController;
import com.shedplanner.service.dto.BuildStageDto;
import com.shedplanner.service.dto.CatalogMaterialDto;
import com.shedplanner.service.dto.CreateProjectRequest;
import com.shedplanner.service.dto.CutListItemDto;
import com.shedplanner.service.dto.MaterialItemDto;
import com.shedplanner.service.dto.ProjectDetailDto;
import com.shedplanner.service.dto.ProjectParameterDto;
import com.shedplanner.service.dto.ProjectSummaryDto;
import com.shedplanner.service.dto.StageDiagramDto;
import com.shedplanner.service.dto.StageMaterialDto;
import com.shedplanner.service.dto.SupplierDto;
import com.shedplanner.service.security.AuthClient;
import com.shedplanner.service.security.AuthTokenFilter;
import com.shedplanner.service.security.AuthenticatedUser;
import com.shedplanner.service.service.CatalogService;
import com.shedplanner.service.service.ProjectService;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
    controllers = {
      ProjectController.class,
      AdminCatalogController.class,
      GlobalExceptionHandler.class
    })
@Import({SecurityConfig.class, AuthTokenFilter.class})
public abstract class BaseContractTest {

  private static final String USER_ID = "11111111-1111-1111-1111-111111111111";
  private static final String ADMIN_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final UUID SUPPLIER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final UUID MATERIAL_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
  private static final Instant CREATED_AT = Instant.parse("2026-01-15T10:00:00Z");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectService projectService;
  @MockitoBean private CatalogService catalogService;

  @BeforeEach
  void setUp() {
    when(authClient.validateBearerToken("valid-token"))
        .thenReturn(Optional.of(new AuthenticatedUser(USER_ID, "alice")));
    when(authClient.validateBearerToken("admin-token"))
        .thenReturn(Optional.of(new AuthenticatedUser(ADMIN_ID, "admin")));

    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            USER_ID,
            "Garden Tool Shed",
            "Compact 2m by 3m timber shed",
            CREATED_AT,
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.0", "m"),
                new ProjectParameterDto("length", "3.0", "m")),
            List.of(
                new MaterialItemDto(
                    "Pressure-Treated Timber Frame",
                    new BigDecimal("24"),
                    "lengths",
                    new BigDecimal("192.00"),
                    "TimberCraft Supplies")),
            List.of(
                new BuildStageDto(
                    1,
                    "Foundation & Base",
                    "Clear and level the site, lay compacted gravel, and position concrete blocks.",
                    List.of(
                        new StageMaterialDto(
                            "Concrete Foundation Blocks", new BigDecimal("12"), "blocks")),
                    List.of(new StageDiagramDto("Foundation Layout", "SVG", "<svg/>")))),
            List.of(
                new CutListItemDto(
                    "Stage 2: Floor",
                    "Internal Floor Joists",
                    "47x100mm (2x4) C24",
                    9,
                    "1906mm",
                    "Standard stock lengths",
                    "Fix flush on joist hangers.")));

    when(projectService.listProjectsForUser(USER_ID))
        .thenReturn(
            List.of(
                new ProjectSummaryDto(
                    PROJECT_ID,
                    "Garden Tool Shed",
                    "Compact 2m by 3m timber shed",
                    CREATED_AT,
                    "<svg/>",
                    "<svg/>")));
    when(projectService.createProject(eq(USER_ID), any(CreateProjectRequest.class)))
        .thenReturn(detail);
    when(projectService.getProjectForUser(PROJECT_ID, USER_ID)).thenReturn(detail);

    when(catalogService.listSuppliers())
        .thenReturn(
            List.of(
                new SupplierDto(
                    SUPPLIER_ID,
                    "Travis Perkins",
                    "BUILDING_MATERIAL",
                    "https://www.travisperkins.co.uk",
                    "UK structural timber and OSB3 sheets")));
    when(catalogService.listMaterials())
        .thenReturn(
            List.of(
                new CatalogMaterialDto(
                    MATERIAL_ID,
                    "osb3_18mm",
                    "18mm OSB3 Structural Sheet (2440x1220mm)",
                    "BUILDING_MATERIAL",
                    "sheets",
                    new BigDecimal("28.50"),
                    SUPPLIER_ID,
                    "Travis Perkins")));

    RestAssuredMockMvc.mockMvc(mockMvc);
  }
}
