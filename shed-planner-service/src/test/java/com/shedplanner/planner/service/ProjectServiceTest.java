package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.ProjectChecklistState;
import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ProjectPriceCheck;
import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.CreateProjectRequest;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.MaterialItemDto;
import com.shedplanner.planner.dto.PreviewCostCategoryDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectParameterDto;
import com.shedplanner.planner.dto.ProjectPreviewDto;
import com.shedplanner.planner.dto.ProjectPreviewRequest;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import com.shedplanner.planner.repository.ProjectAiReportRepository;
import com.shedplanner.planner.repository.ProjectChecklistStateRepository;
import com.shedplanner.planner.repository.ProjectPriceCheckRepository;
import com.shedplanner.planner.repository.ProjectVisualRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock private ShedProjectRepository projectRepository;
  @Mock private ProjectChecklistStateRepository checklistStateRepository;
  @Mock private ProjectVisualRepository projectVisualRepository;
  @Mock private ProjectPriceCheckRepository projectPriceCheckRepository;
  @Mock private ProjectAiReportRepository projectAiReportRepository;
  @Mock private CatalogMaterialRepository catalogMaterialRepository;

  private ProjectService projectService;

  @BeforeEach
  void setUp() {
    projectService =
        new ProjectService(
            projectRepository,
            checklistStateRepository,
            projectVisualRepository,
            projectPriceCheckRepository,
            projectAiReportRepository,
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

  @Test
  void updateProjectRecalculatesInvalidatesStaleArtifactsAndPrunesChecklist() {
    UUID id = UUID.randomUUID();
    Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");
    ShedProject existing = new ShedProject("u1", "Old Shed", "Old Desc", createdAt, createdAt);
    existing.setId(id);
    existing.addParameter(new ProjectParameter("width", "2.0", "m"));
    existing.addParameter(new ProjectParameter("length", "3.0", "m"));
    existing.addParameter(new ProjectParameter("base_material", "Paving Slabs", ""));

    ProjectVisual cachedVisual = new ProjectVisual();
    cachedVisual.setProjectId(id);
    ProjectPriceCheck cachedPriceCheck = new ProjectPriceCheck(id, "u1", "UK");

    ProjectChecklistState compatible =
        new ProjectChecklistState(id, "u1", "ppe_eyes_ears", createdAt);
    ProjectChecklistState obsolete =
        new ProjectChecklistState(id, "u1", "base_slabs_full_bed", createdAt);

    when(projectRepository.findByIdAndOwnerId(id, "u1")).thenReturn(Optional.of(existing));
    when(projectRepository.save(any(ShedProject.class))).thenAnswer(inv -> inv.getArgument(0));
    when(projectVisualRepository.findByProjectIdAndOwnerId(id, "u1"))
        .thenReturn(Optional.of(cachedVisual));
    when(projectPriceCheckRepository.findByProjectIdAndOwnerId(id, "u1"))
        .thenReturn(Optional.of(cachedPriceCheck));
    when(checklistStateRepository.findByProjectIdAndOwnerId(id, "u1"))
        .thenReturn(List.of(compatible, obsolete));

    CreateProjectRequest request =
        new CreateProjectRequest(
            " New Shed ",
            " New Desc ",
            List.of(
                new ProjectParameterDto("width", "3.0", "m"),
                new ProjectParameterDto("length", "4.0", "m"),
                new ProjectParameterDto("base_material", "Poured Concrete", "")));

    ProjectDetailDto updated = projectService.updateProject(id, "u1", request);

    assertThat(updated.id()).isEqualTo(id);
    assertThat(updated.ownerId()).isEqualTo("u1");
    assertThat(updated.createdAt()).isEqualTo(createdAt);
    assertThat(existing.getUpdatedAt()).isAfter(createdAt);
    assertThat(updated.name()).isEqualTo("New Shed");
    assertThat(updated.description()).isEqualTo("New Desc");
    assertThat(updated.parameters())
        .containsExactly(
            new ProjectParameterDto("width", "3.0", "m"),
            new ProjectParameterDto("length", "4.0", "m"),
            new ProjectParameterDto("base_material", "Poured Concrete", ""));
    assertThat(updated.materials()).isNotEmpty();
    assertThat(updated.stages()).isNotEmpty();
    assertThat(updated.cutList()).isNotEmpty();
    assertThat(updated.diyChecklist().toolsAndPpe())
        .filteredOn(ChecklistItemDto::completed)
        .extracting(ChecklistItemDto::itemKey)
        .containsExactly("ppe_eyes_ears");

    verify(projectVisualRepository).delete(cachedVisual);
    verify(projectPriceCheckRepository).delete(cachedPriceCheck);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<ProjectChecklistState>> prunedCaptor = ArgumentCaptor.forClass(List.class);
    verify(checklistStateRepository).deleteAll(prunedCaptor.capture());
    assertThat(prunedCaptor.getValue())
        .extracting(ProjectChecklistState::getItemKey)
        .containsExactly("base_slabs_full_bed");
  }

  @Test
  void updateProjectPreservesCachedArtifactsWhenOnlyMetadataOrPlanningChanges() {
    UUID id = UUID.randomUUID();
    Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");
    ShedProject existing = new ShedProject("u1", "Old Shed", "Old Desc", createdAt, createdAt);
    existing.setId(id);
    existing.addParameter(new ProjectParameter("width", "2.4", "m"));
    existing.addParameter(new ProjectParameter("length", "3.0", "m"));

    ProjectChecklistState compatible =
        new ProjectChecklistState(id, "u1", "ppe_eyes_ears", createdAt);

    when(projectRepository.findByIdAndOwnerId(id, "u1")).thenReturn(Optional.of(existing));
    when(projectRepository.save(any(ShedProject.class))).thenAnswer(inv -> inv.getArgument(0));
    when(checklistStateRepository.findByProjectIdAndOwnerId(id, "u1"))
        .thenReturn(List.of(compatible));

    CreateProjectRequest request =
        new CreateProjectRequest(
            "Renamed Shed",
            "Updated description",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.0", "m"),
                new ProjectParameterDto("uk_planning_check", "true", ""),
                new ProjectParameterDto("uk_planning_boundary", "within_2m", "")));

    ProjectDetailDto updated = projectService.updateProject(id, "u1", request);

    assertThat(updated.name()).isEqualTo("Renamed Shed");
    assertThat(updated.ukPlanningAssessment().enabled()).isTrue();
    verify(projectVisualRepository, never()).delete(any());
    verify(projectPriceCheckRepository, never()).delete(any());
    verify(checklistStateRepository, never()).deleteAll(any());
  }

  @Test
  void updateProjectThrowsNotFoundForNonOwner() {
    UUID id = UUID.randomUUID();
    when(projectRepository.findByIdAndOwnerId(id, "u2")).thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                projectService.updateProject(
                    id, "u2", new CreateProjectRequest("X", "Y", List.of())))
        .isInstanceOf(ProjectNotFoundException.class);
  }

  @Test
  void previewProjectComputesSvgsAndCostMatchingCreateWithoutPersisting() {
    List<ProjectParameterDto> params =
        List.of(
            new ProjectParameterDto("width", "2.4", "m"),
            new ProjectParameterDto("length", "3.0", "m"),
            new ProjectParameterDto("height", "2.2", "m"),
            new ProjectParameterDto("roof_type", "Apex Roof", ""),
            new ProjectParameterDto("base_material", "Paving Slabs", ""),
            new ProjectParameterDto("uk_planning_check", "true", ""),
            new ProjectParameterDto("uk_planning_boundary", "within_2m", ""));

    ProjectPreviewDto preview = projectService.previewProject(new ProjectPreviewRequest(params));

    verify(projectRepository, never()).save(any());
    assertThat(preview.frontViewSvg()).startsWith("<svg");
    assertThat(preview.sideViewSvg()).startsWith("<svg");
    assertThat(preview.floorFramingSvg()).startsWith("<svg");
    assertThat(preview.footprintAreaM2()).isEqualTo(7.2);
    assertThat(preview.costBreakdown()).hasSize(5);
    BigDecimal breakdownSum =
        preview.costBreakdown().stream()
            .map(PreviewCostCategoryDto::estimatedCost)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    assertThat(breakdownSum).isEqualByComparingTo(preview.estimatedTotalCost());
    assertThat(preview.planningStatus().enabled()).isTrue();
    assertThat(preview.planningStatus().level()).isEqualTo("FAIL");

    when(projectRepository.save(any(ShedProject.class))).thenAnswer(inv -> inv.getArgument(0));
    ProjectDetailDto created =
        projectService.createProject("u1", new CreateProjectRequest("Test", "Desc", params));
    BigDecimal createdTotal =
        created.materials().stream()
            .map(MaterialItemDto::estimatedCost)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    assertThat(preview.estimatedTotalCost()).isEqualByComparingTo(createdTotal);
  }

  @Test
  void rejectsInvalidManualOpeningsAndDefaultsLegacyProjectsCleanly() {
    CreateProjectRequest invalidManual =
        new CreateProjectRequest(
            "Bad Manual Shed",
            "Corner violation",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.0", "m"),
                new ProjectParameterDto("openings_mode", "Manual", ""),
                new ProjectParameterDto("opening_d1", "FRONT|10|850|1900|0", "")));

    assertThatThrownBy(() -> projectService.createProject("u1", invalidManual))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("150mm");

    ProjectPreviewDto preview =
        projectService.previewProject(new ProjectPreviewRequest(invalidManual.parameters()));
    assertThat(preview.openingValidationIssues()).isNotEmpty();

    // Legacy project lacking all Priority 4 parameters keeps 5 stages and valid 3D geometry
    when(projectRepository.save(any(ShedProject.class))).thenAnswer(inv -> inv.getArgument(0));
    ProjectDetailDto legacy =
        projectService.createProject(
            "u1",
            new CreateProjectRequest(
                "Legacy Shed",
                "Only width & length",
                List.of(
                    new ProjectParameterDto("width", "2.4", "m"),
                    new ProjectParameterDto("length", "3.0", "m"))));
    assertThat(legacy.stages()).hasSize(5);
    assertThat(legacy.geometry3d()).isNotNull();
    assertThat(legacy.geometry3d().appearance().finishType()).isEqualTo("Clear Preservative");
    assertThat(legacy.geometry3d().appearance().claddingHex()).isEqualTo("#d6ab7c");
  }
}
