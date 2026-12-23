package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.service.domain.BuildStage;
import com.shedplanner.service.domain.MaterialItem;
import com.shedplanner.service.domain.ProjectParameter;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.domain.StageDiagram;
import com.shedplanner.service.domain.StageMaterial;
import com.shedplanner.service.dto.ProjectDetailDto;
import com.shedplanner.service.dto.ProjectSummaryDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectMapperTest {

  private final ProjectMapper mapper = new ProjectMapper();

  @Test
  void mapsSummaryAndDetailCorrectly() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.parse("2026-02-01T12:00:00Z");
    ShedProject project = new ShedProject("owner-1", "Workshop", "Big shed", now, now);
    project.setId(id);
    project.addParameter(new ProjectParameter("width", "3.0", "m"));
    project.addMaterial(
        new MaterialItem("Timber", new BigDecimal("10"), "lengths", new BigDecimal("80.00"), "Co"));
    BuildStage stage = new BuildStage(1, "Base", "Lay base");
    stage.addMaterial(new StageMaterial("Blocks", new BigDecimal("12"), "blocks"));
    stage.addDiagram(new StageDiagram("Plan", "SVG", "<svg/>"));
    project.addStage(stage);

    ProjectSummaryDto summary = mapper.toSummary(project);
    assertThat(summary).isEqualTo(new ProjectSummaryDto(id, "Workshop", "Big shed", now));

    ProjectDetailDto detail = mapper.toDetail(project);
    assertThat(detail.id()).isEqualTo(id);
    assertThat(detail.ownerId()).isEqualTo("owner-1");
    assertThat(detail.parameters()).hasSize(1);
    assertThat(detail.materials()).hasSize(1);
    assertThat(detail.stages()).hasSize(1);
    assertThat(detail.stages().get(0).materials()).hasSize(1);
    assertThat(detail.stages().get(0).materials().get(0).name()).isEqualTo("Blocks");
    assertThat(detail.stages().get(0).diagrams()).hasSize(1);
  }
}
