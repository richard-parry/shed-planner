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
    project.setFrontViewSvg("<svg id='front'/>");
    project.setSideViewSvg("<svg id='side'/>");
    project.addParameter(new ProjectParameter("width", "3.0", "m"));
    project.addMaterial(
        new MaterialItem("Timber", new BigDecimal("10"), "lengths", new BigDecimal("80.00"), "Co"));
    BuildStage stage = new BuildStage(1, "Base", "Lay base");
    stage.addMaterial(new StageMaterial("Blocks", new BigDecimal("12"), "blocks"));
    stage.addDiagram(new StageDiagram("Plan", "SVG", "<svg/>"));
    project.addStage(stage);

    ProjectSummaryDto summary = mapper.toSummary(project);
    assertThat(summary)
        .isEqualTo(
            new ProjectSummaryDto(
                id, "Workshop", "Big shed", now, "<svg id='front'/>", "<svg id='side'/>"));

    ProjectDetailDto detail = mapper.toDetail(project);
    assertThat(detail.id()).isEqualTo(id);
    assertThat(detail.ownerId()).isEqualTo("owner-1");
    assertThat(detail.frontViewSvg()).isEqualTo("<svg id='front'/>");
    assertThat(detail.sideViewSvg()).isEqualTo("<svg id='side'/>");
    assertThat(detail.parameters()).hasSize(1);
    assertThat(detail.materials()).hasSize(1);
    assertThat(detail.stages()).hasSize(1);
    assertThat(detail.stages().get(0).materials()).hasSize(1);
    assertThat(detail.stages().get(0).materials().get(0).name()).isEqualTo("Blocks");
    assertThat(detail.stages().get(0).diagrams()).hasSize(1);
    assertThat(detail.cutList()).isNotEmpty();
    assertThat(detail.cutList())
        .extracting("stage")
        .contains("Stage 2: Floor", "Stage 3: Walls", "Stage 4: Roof");

    // Legacy rows without stored elevation SVGs generate them on the fly
    ShedProject legacy = new ShedProject("owner-1", "Legacy", "Old shed", now, now);
    legacy.setId(id);
    legacy.addParameter(new ProjectParameter("width", "2.4", "m"));
    legacy.addParameter(new ProjectParameter("length", "3.0", "m"));
    ProjectSummaryDto legacySummary = mapper.toSummary(legacy);
    assertThat(legacySummary.frontViewSvg()).startsWith("<svg").contains("Front View:");
    assertThat(legacySummary.sideViewSvg()).startsWith("<svg").contains("Side View:");
    assertThat(mapper.toDetail(legacy).frontViewSvg()).startsWith("<svg");
    assertThat(mapper.toDetail(legacy).sideViewSvg()).startsWith("<svg");
  }
}
