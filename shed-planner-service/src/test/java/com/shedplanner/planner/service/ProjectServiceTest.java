package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.ProjectChecklistState;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.CreateProjectRequest;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectParameterDto;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import com.shedplanner.planner.repository.ProjectChecklistStateRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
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
  @Mock private ProjectChecklistStateRepository checklistStateRepository;
  @Mock private CatalogMaterialRepository catalogMaterialRepository;

  private ProjectService projectService;

  @BeforeEach
  void setUp() {
    projectService =
        new ProjectService(
            projectRepository,
            checklistStateRepository,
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
    when(checklistStateRepository.findByProjectIdAndOwnerId(id, "u1"))
        .thenReturn(List.of(new ProjectChecklistState(id, "u1", "ppe_eyes_ears", now)));

    ProjectDetailDto detail = projectService.getProjectForUser(id, "u1");
    assertThat(detail.id()).isEqualTo(id);
    assertThat(detail.diyChecklist().toolsAndPpe())
        .filteredOn(ChecklistItemDto::completed)
        .extracting(ChecklistItemDto::itemKey)
        .containsExactly("ppe_eyes_ears");
    assertThatThrownBy(() -> projectService.getProjectForUser(id, "u2"))
        .isInstanceOf(ProjectNotFoundException.class);
  }

  @Test
  void updateChecklistItemChecksUpdatesUnchecksAndChecksOwnership() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Shed A", "Desc", now, now);
    project.setId(id);
    when(projectRepository.findByIdAndOwnerId(id, "u1")).thenReturn(Optional.of(project));
    when(projectRepository.findByIdAndOwnerId(id, "u2")).thenReturn(Optional.empty());

    // Insert new checked state
    when(checklistStateRepository.findByProjectIdAndOwnerIdAndItemKey(id, "u1", "ppe_eyes_ears"))
        .thenReturn(Optional.empty());
    when(checklistStateRepository.findByProjectIdAndOwnerId(id, "u1"))
        .thenReturn(List.of(new ProjectChecklistState(id, "u1", "ppe_eyes_ears", now)));
    DiyChecklistDto checked =
        projectService.updateChecklistItem(
            id, "u1", new UpdateChecklistItemRequest(" ppe_eyes_ears ", true));
    assertThat(checked.toolsAndPpe())
        .filteredOn(ChecklistItemDto::completed)
        .extracting(ChecklistItemDto::itemKey)
        .containsExactly("ppe_eyes_ears");
    verify(checklistStateRepository).save(any(ProjectChecklistState.class));

    // Idempotent update of existing checked state
    ProjectChecklistState existing = new ProjectChecklistState(id, "u1", "ppe_eyes_ears", now);
    when(checklistStateRepository.findByProjectIdAndOwnerIdAndItemKey(id, "u1", "ppe_eyes_ears"))
        .thenReturn(Optional.of(existing));
    projectService.updateChecklistItem(
        id, "u1", new UpdateChecklistItemRequest("ppe_eyes_ears", true));
    assertThat(existing.getUpdatedAt()).isNotNull();

    // Uncheck deletes persisted state
    when(checklistStateRepository.findByProjectIdAndOwnerId(id, "u1")).thenReturn(List.of());
    DiyChecklistDto unchecked =
        projectService.updateChecklistItem(
            id, "u1", new UpdateChecklistItemRequest("ppe_eyes_ears", false));
    assertThat(unchecked.toolsAndPpe()).noneMatch(ChecklistItemDto::completed);
    verify(checklistStateRepository)
        .deleteByProjectIdAndOwnerIdAndItemKey(id, "u1", "ppe_eyes_ears");

    // Non-owner throws not found
    assertThatThrownBy(
            () ->
                projectService.updateChecklistItem(
                    id, "u2", new UpdateChecklistItemRequest("ppe_eyes_ears", true)))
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
