package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CreateProjectBeanTest {

  private static final UUID PROJECT_ID = UUID.randomUUID();

  private PlannerServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private CreateProjectBean bean;

  @BeforeEach
  void setUp() {
    client = mock(PlannerServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    bean = new CreateProjectBean(client, session, notifier);
  }

  @Test
  void exposesExpectedOptionsDefaultsAndTooltips() {
    assertThat(bean.getBaseMaterial()).isEqualTo("Paving Slabs");
    assertThat(bean.getBaseMaterialOptions())
        .extracting(ShedOptionInfo::name)
        .containsExactly(
            "Poured Concrete",
            "Paving Slabs",
            "Plastic Grids",
            "Elevated Timber Frame",
            "Gravel Base",
            "Ground Screws");
    assertThat(bean.getRoofTypeOptions())
        .extracting(ShedOptionInfo::name)
        .containsExactly("Pent Roof", "Apex Roof", "Barn (Gambrel)", "Lean-To");
    assertThat(bean.getCladdingOptions())
        .containsExactly("Metal", "Feather Board", "Tongue and Groove", "Log");
    assertThat(bean.getRoofingMaterialOptions())
        .containsExactly("Metal", "EPDM", "Felt", "Felt Shingles", "Liquid Roof");

    ShedOptionInfo defaultBase = bean.getSelectedBaseMaterialInfo();
    assertThat(defaultBase).isNotNull();
    assertThat(defaultBase.primaryDetail()).isEqualTo("Standard wooden or metal sheds");
    assertThat(defaultBase.secondaryDetail()).isEqualTo("Slow (through joints)");
    assertThat(defaultBase.tertiaryDetail()).isEqualTo("Moderate");
    assertThat(defaultBase.toTooltipText("Best for", "Drainage", "DIY difficulty"))
        .isEqualTo(
            "Best for: Standard wooden or metal sheds"
                + " | Drainage: Slow (through joints)"
                + " | DIY difficulty: Moderate");

    assertThat(bean.getSelectedRoofTypeInfo()).isNull();
    bean.setRoofType("Apex Roof");
    assertThat(bean.getSelectedRoofTypeInfo())
        .isNotNull()
        .extracting(ShedOptionInfo::tertiaryDetail)
        .isEqualTo("Workshops, general storage, standing height");
    bean.setRoofType("Unknown");
    assertThat(bean.getSelectedRoofTypeInfo()).isNull();
  }

  @Test
  void initRedirectsWhenLoggedOutAndAllowsLoggedInUser() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");

    session.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(bean.init()).isNull();
  }

  @Test
  void createProjectSubmitsAllOptionalParametersAndRedirects() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setName("Workshop Shed");
    bean.setDescription("Heavy duty workshop");
    bean.setWidthMeters(" 3.0 ");
    bean.setLengthMeters(" 4.0 ");
    bean.setHeightMeters(" 2.4 ");
    bean.setBaseMaterial("Poured Concrete");
    bean.setRoofType("Apex Roof");
    bean.setCladding("Tongue and Groove");
    bean.setRoofingMaterial("EPDM");
    bean.setStudSpacing("600");
    bean.setFloorDecking("22mm Flooring Boards");
    bean.setFloorSupportStrategy("More Ground Supports");

    ProjectDetailDto detail =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Workshop Shed",
            "Heavy duty workshop",
            Instant.now(),
            List.of(),
            List.of(),
            List.of());
    when(client.createProject(eq("tok"), any(CreateProjectRequest.class))).thenReturn(detail);

    String outcome = bean.createProject();

    assertThat(outcome).isEqualTo("/projects.xhtml?faces-redirect=true");
    verify(notifier).addInfo("Project created: Workshop Shed");

    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(eq("tok"), captor.capture());
    assertThat(captor.getValue().name()).isEqualTo("Workshop Shed");
    assertThat(captor.getValue().description()).isEqualTo("Heavy duty workshop");
    assertThat(captor.getValue().parameters())
        .containsExactly(
            new ProjectParameterDto("width", "3.0", "m"),
            new ProjectParameterDto("length", "4.0", "m"),
            new ProjectParameterDto("height", "2.4", "m"),
            new ProjectParameterDto("base_material", "Poured Concrete", ""),
            new ProjectParameterDto("roof_type", "Apex Roof", ""),
            new ProjectParameterDto("cladding", "Tongue and Groove", ""),
            new ProjectParameterDto("roofing_material", "EPDM", ""),
            new ProjectParameterDto("stud_spacing", "600", "mm"),
            new ProjectParameterDto("floor_decking", "22mm Flooring Boards", ""),
            new ProjectParameterDto("floor_support_strategy", "More Ground Supports", ""));
  }

  @Test
  void createProjectOmitsBlankParametersAndHandlesErrors() {
    assertThat(bean.createProject()).isEqualTo("/login.xhtml?faces-redirect=true");
    verify(notifier).addError("Please log in to create a project");

    session.login(new AuthResponse("tok", "u1", "alice"));
    bean.setName("Simple Shed");
    bean.setDescription("Default base only");
    bean.setWidthMeters(" ");
    bean.setHeightMeters(null);
    when(client.createProject(eq("tok"), any(CreateProjectRequest.class)))
        .thenThrow(new RemoteServiceException(500, "Server error", null));

    assertThat(bean.createProject()).isNull();
    verify(notifier).addError("Server error");

    ArgumentCaptor<CreateProjectRequest> captor =
        ArgumentCaptor.forClass(CreateProjectRequest.class);
    verify(client).createProject(eq("tok"), captor.capture());
    assertThat(captor.getValue().parameters())
        .containsExactly(new ProjectParameterDto("base_material", "Paving Slabs", ""));
  }
}
