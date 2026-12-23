package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.dto.CreateProjectRequest;
import com.shedplanner.service.dto.ProjectDetailDto;
import com.shedplanner.service.dto.ProjectParameterDto;
import com.shedplanner.service.dto.ProjectSummaryDto;
import com.shedplanner.service.repository.CatalogMaterialRepository;
import com.shedplanner.service.repository.ShedProjectRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock private ShedProjectRepository projectRepository;
  @Mock private CatalogMaterialRepository catalogMaterialRepository;

  private ProjectService projectService;

  @BeforeEach
  void setUp() {
    projectService =
        new ProjectService(
            projectRepository,
            new BasePlanGenerator(catalogMaterialRepository),
            new ProjectMapper());
  }

  @Test
  void listProjectsForUserReturnsMappedSummaries() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Shed A", "Desc", now, now);
    project.setId(id);
    project.setFrontViewSvg("<svg id='f'/>");
    project.setSideViewSvg("<svg id='s'/>");
    when(projectRepository.findByOwnerIdOrderByCreatedAtDesc("u1")).thenReturn(List.of(project));

    List<ProjectSummaryDto> result = projectService.listProjectsForUser("u1");

    assertThat(result)
        .containsExactly(
            new ProjectSummaryDto(id, "Shed A", "Desc", now, "<svg id='f'/>", "<svg id='s'/>"));
  }

  @Test
  void getProjectForUserReturnsDetailOrThrowsNotFound() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Shed A", "Desc", now, now);
    project.setId(id);
    when(projectRepository.findByIdAndOwnerId(id, "u1")).thenReturn(Optional.of(project));
    when(projectRepository.findByIdAndOwnerId(id, "u2")).thenReturn(Optional.empty());

    assertThat(projectService.getProjectForUser(id, "u1").id()).isEqualTo(id);
    assertThatThrownBy(() -> projectService.getProjectForUser(id, "u2"))
        .isInstanceOf(ProjectNotFoundException.class);
  }

  @Test
  void createProjectTrimsFieldsAddsParametersAndPopulatesStarterPlan() {
    UUID savedId = UUID.randomUUID();
    when(projectRepository.save(any(ShedProject.class)))
        .thenAnswer(
            inv -> {
              ShedProject p = inv.getArgument(0);
              p.setId(savedId);
              return p;
            });

    CreateProjectRequest request =
        new CreateProjectRequest(
            " Garden Shed ",
            " A small shed ",
            List.of(
                new ProjectParameterDto(" width ", " 2.4 ", " m "),
                new ProjectParameterDto("roof", "apex", null)));

    ProjectDetailDto detail = projectService.createProject("u1", request);

    assertThat(detail.id()).isEqualTo(savedId);
    assertThat(detail.ownerId()).isEqualTo("u1");
    assertThat(detail.name()).isEqualTo("Garden Shed");
    assertThat(detail.description()).isEqualTo("A small shed");
    assertThat(detail.parameters())
        .containsExactly(
            new ProjectParameterDto("width", "2.4", "m"),
            new ProjectParameterDto("roof", "apex", ""));
    assertThat(detail.materials()).isNotEmpty();
    assertThat(detail.stages()).isNotEmpty();
    verify(projectRepository).save(any(ShedProject.class));
  }
}
