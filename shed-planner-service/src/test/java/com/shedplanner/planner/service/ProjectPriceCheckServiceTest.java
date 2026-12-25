package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ProjectPriceCheck;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CheckPricesRequest;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import com.shedplanner.planner.dto.ProjectPriceCheckDto;
import com.shedplanner.planner.repository.ProjectPriceCheckRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.PriceCheckPromptSupport.GroundedPriceCheckResult;
import java.math.BigDecimal;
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
class ProjectPriceCheckServiceTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Mock private ShedProjectRepository projectRepository;
  @Mock private ProjectPriceCheckRepository priceCheckRepository;
  @Mock private GeminiSettingsService geminiSettingsService;
  @Mock private GeminiPriceCheckService geminiPriceCheckService;

  private ProjectPriceCheckService service;
  private ShedProject project;

  @BeforeEach
  void setUp() {
    service =
        new ProjectPriceCheckService(
            projectRepository,
            priceCheckRepository,
            geminiSettingsService,
            geminiPriceCheckService,
            new ObjectMapper());
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    project = new ShedProject("u1", "Garden Shed", "3x2 timber shed", now, now);
    project.setId(PROJECT_ID);
    project.addMaterial(
        new MaterialItem(
            "Timber Frame", new BigDecimal("10"), "lengths", new BigDecimal("100.00"), "Local"));
  }

  @Test
  void runsSavesRetrievesUpdatesAndDeletesPriceCheck() {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(priceCheckRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.empty());
    assertThat(service.getPriceCheckForUser(PROJECT_ID, "u1")).isEmpty();

    when(geminiSettingsService.requireDecryptedApiKey("u1")).thenReturn("api-key");
    GroundedPriceCheckResult result =
        new GroundedPriceCheckResult(
            "gemini-helium",
            "Prices slightly up",
            new BigDecimal("100.00"),
            new BigDecimal("112.00"),
            new BigDecimal("12.00"),
            List.of(
                new MaterialPriceComparisonDto(
                    "Timber Frame",
                    new BigDecimal("10"),
                    "lengths",
                    new BigDecimal("100.00"),
                    "Local",
                    new BigDecimal("11.20"),
                    new BigDecimal("112.00"),
                    new BigDecimal("12.00"),
                    "Wickes",
                    "https://www.wickes.co.uk/timber",
                    "Inc VAT")),
            List.of(new PriceCitationDto("Wickes", "https://www.wickes.co.uk/timber")),
            List.of("Wickes timber UK"));
    when(geminiPriceCheckService.checkMaterialPrices("api-key", project, "UK")).thenReturn(result);
    when(priceCheckRepository.save(any(ProjectPriceCheck.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    ProjectPriceCheckDto created =
        service.runPriceCheckForUser(PROJECT_ID, "u1", new CheckPricesRequest("  "));
    assertThat(created.projectId()).isEqualTo(PROJECT_ID);
    assertThat(created.region()).isEqualTo("UK");
    assertThat(created.modelName()).isEqualTo("gemini-helium");
    assertThat(created.liveTotalGbp()).isEqualByComparingTo("112.00");
    assertThat(created.items()).hasSize(1);
    assertThat(created.sources()).hasSize(1);
    assertThat(created.searchQueries()).containsExactly("Wickes timber UK");

    ProjectPriceCheck existing = new ProjectPriceCheck(PROJECT_ID, "u1", "UK");
    existing.setModelName("old-model");
    existing.setSummary("old");
    existing.setStaticTotalGbp(new BigDecimal("100.00"));
    existing.setLiveTotalGbp(new BigDecimal("100.00"));
    existing.setDifferenceGbp(BigDecimal.ZERO);
    existing.setItemsJson("[]");
    existing.setSourcesJson("[]");
    existing.setSearchQueriesJson("[]");
    existing.setCheckedAt(Instant.parse("2026-01-10T10:00:00Z"));
    when(priceCheckRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(existing));
    when(geminiPriceCheckService.checkMaterialPrices("api-key", project, "Midlands"))
        .thenReturn(result);

    ProjectPriceCheckDto updated =
        service.runPriceCheckForUser(PROJECT_ID, "u1", new CheckPricesRequest(" Midlands "));
    assertThat(updated.region()).isEqualTo("Midlands");
    assertThat(updated.summary()).isEqualTo("Prices slightly up");
    assertThat(service.getPriceCheckForUser(PROJECT_ID, "u1")).isPresent();

    service.deletePriceCheckForUser(PROJECT_ID, "u1");
    verify(priceCheckRepository).delete(existing);
  }

  @Test
  void rejectsMissingProjectEmptyMaterialsOrMissingKey() {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "other")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.getPriceCheckForUser(PROJECT_ID, "other"))
        .isInstanceOf(ProjectNotFoundException.class);

    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    ShedProject emptyProject = new ShedProject("u1", "Empty", "No mats", now, now);
    emptyProject.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(emptyProject));
    assertThatThrownBy(() -> service.runPriceCheckForUser(PROJECT_ID, "u1", null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("no materials");
    verifyNoInteractions(geminiPriceCheckService);

    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(geminiSettingsService.requireDecryptedApiKey("u1"))
        .thenThrow(new GeminiKeyNotConfiguredException("Missing key"));
    assertThatThrownBy(() -> service.runPriceCheckForUser(PROJECT_ID, "u1", null))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);
  }
}
