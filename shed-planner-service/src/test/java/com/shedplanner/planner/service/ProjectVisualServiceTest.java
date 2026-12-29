package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ProjectVisualImage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.GenerateVisualViewRequest;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.repository.ProjectVisualRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectVisualServiceTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private ShedProjectRepository projectRepository;
  private ProjectVisualRepository visualRepository;
  private GeminiSettingsService settingsService;
  private GeminiImageService geminiImageService;
  private LocalAiImageService localAiImageService;
  private ProjectVisualService service;

  @BeforeEach
  void setUp() {
    projectRepository = mock(ShedProjectRepository.class);
    visualRepository = mock(ProjectVisualRepository.class);
    settingsService = mock(GeminiSettingsService.class);
    geminiImageService = mock(GeminiImageService.class);
    localAiImageService = mock(LocalAiImageService.class);
    service =
        new ProjectVisualService(
            projectRepository,
            visualRepository,
            settingsService,
            geminiImageService,
            localAiImageService);
  }

  @Test
  void getsGeneratesWithGeminiAndDeletesOwnedProjectVisual() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.empty());

    assertThat(service.getVisualForUser(PROJECT_ID, "alice")).isEmpty();

    when(settingsService.resolveProvider("alice", "Concept Visualization"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "user-gemini-key"));
    GeneratedImage hero = new GeneratedImage("image/png", "heroData", "gemini-nano-banana-2.1");
    when(geminiImageService.generateImage(eq("user-gemini-key"), anyString(), eq("4:3")))
        .thenReturn(hero);
    when(geminiImageService.generateImage(eq("user-gemini-key"), anyString(), eq("4:3"), eq(hero)))
        .thenReturn(new GeneratedImage("image/png", "rearData", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "int1Data", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "int2Data", "gemini-nano-banana-2.1"));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectVisualDto generated =
        service.generateVisualForUser(
            PROJECT_ID, "alice", new GenerateVisualRequest("  Lawn edge  ", "4:3"));
    assertThat(generated.projectId()).isEqualTo(PROJECT_ID);
    assertThat(generated.mimeType()).isEqualTo("image/png");
    assertThat(generated.imageBase64()).isEqualTo("heroData");
    assertThat(generated.settingNote()).isEqualTo("Lawn edge");
    assertThat(generated.aspectRatio()).isEqualTo("4:3");
    assertThat(generated.modelName()).isEqualTo("gemini-nano-banana-2.1");
    assertThat(generated.views()).hasSize(4);
    verify(localAiImageService, never()).generateImage(anyString(), anyString(), any());

    ProjectVisual stored =
        new ProjectVisual(
            PROJECT_ID,
            "alice",
            "image/png",
            "heroData",
            "Lawn edge",
            "4:3",
            "gemini-nano-banana-2.1",
            "prompt",
            Instant.now());
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(stored));
    Optional<ProjectVisualDto> loaded = service.getVisualForUser(PROJECT_ID, "alice");
    assertThat(loaded).isPresent();
    assertThat(loaded.get().views()).hasSize(1);

    service.deleteVisualForUser(PROJECT_ID, "alice");
    verify(visualRepository).delete(stored);
  }

  @Test
  void generatesAllFourViewsOnLocalAiWithDeterministicSeed() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(settingsService.resolveProvider("alice", "Concept Visualization"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));
    when(localAiImageService.generateImage(anyString(), eq("16:9"), anyInt()))
        .thenReturn(new GeneratedImage("image/png", "local1", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "local2", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "local3", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "local4", "flux.1-dev-ggml"));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectVisualDto generated = service.generateVisualForUser(PROJECT_ID, "alice", null);
    assertThat(generated.aspectRatio()).isEqualTo("16:9");
    assertThat(generated.imageBase64()).isEqualTo("local1");
    assertThat(generated.modelName()).isEqualTo("flux.1-dev-ggml");
    assertThat(generated.views()).hasSize(4);
    assertThat(generated.views())
        .extracting("category")
        .containsExactly("EXTERIOR", "EXTERIOR", "INTERIOR", "INTERIOR");
    verify(localAiImageService, times(4)).generateImage(anyString(), eq("16:9"), anyInt());
    verify(geminiImageService, never()).generateImage(anyString(), anyString(), anyString());
  }

  @Test
  void propagatesProviderErrorAndRejectsNonOwnerAccess() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "bob")).thenReturn(Optional.empty());
    when(settingsService.resolveProvider("alice", "Concept Visualization"))
        .thenThrow(new GeminiKeyNotConfiguredException("No key configured"));

    assertThatThrownBy(() -> service.generateVisualForUser(PROJECT_ID, "alice", null))
        .isInstanceOf(GeminiKeyNotConfiguredException.class);
    assertThatThrownBy(() -> service.getVisualForUser(PROJECT_ID, "bob"))
        .isInstanceOf(ProjectNotFoundException.class);
    assertThatThrownBy(() -> service.deleteVisualForUser(PROJECT_ID, "bob"))
        .isInstanceOf(ProjectNotFoundException.class);
  }

  @Test
  void generatesSequentialLocalAiViewsWithSharedSeedAndReset() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(settingsService.resolveProvider("alice", "Concept Visualization"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    int seed = 572662306;
    when(localAiImageService.generateImage(anyString(), eq("16:9"), eq(seed)))
        .thenReturn(new GeneratedImage("image/png", "v1", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "v2", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "v3", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "v4", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "v1-new", "flux.1-dev-ggml"));

    final ProjectVisual[] storedHolder = new ProjectVisual[1];
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenAnswer(inv -> Optional.ofNullable(storedHolder[0]));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(
            inv -> {
              storedHolder[0] = inv.getArgument(0);
              return storedHolder[0];
            });

    ProjectVisualDto after1 =
        service.generateVisualViewForUser(
            PROJECT_ID,
            "alice",
            ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
            new GenerateVisualViewRequest("Garden", "16:9", seed, true));
    assertThat(after1.views()).hasSize(1);
    assertThat(after1.imageBase64()).isEqualTo("v1");

    ProjectVisualDto after2 =
        service.generateVisualViewForUser(
            PROJECT_ID,
            "alice",
            ShedVisualPromptBuilder.VIEW_EXTERIOR_REAR,
            new GenerateVisualViewRequest("Garden", "16:9", seed, false));
    assertThat(after2.views()).hasSize(2);
    assertThat(after2.imageBase64()).isEqualTo("v1");

    service.generateVisualViewForUser(
        PROJECT_ID,
        "alice",
        ShedVisualPromptBuilder.VIEW_INTERIOR_FROM_DOOR,
        new GenerateVisualViewRequest("Garden", "16:9", seed, false));
    ProjectVisualDto after4 =
        service.generateVisualViewForUser(
            PROJECT_ID,
            "alice",
            ShedVisualPromptBuilder.VIEW_INTERIOR_TOWARD_DOOR,
            new GenerateVisualViewRequest("Garden", "16:9", seed, false));
    assertThat(after4.views())
        .extracting("viewKey")
        .containsExactly(
            ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
            ShedVisualPromptBuilder.VIEW_EXTERIOR_REAR,
            ShedVisualPromptBuilder.VIEW_INTERIOR_FROM_DOOR,
            ShedVisualPromptBuilder.VIEW_INTERIOR_TOWARD_DOOR);
    assertThat(after4.views()).extracting("imageBase64").containsExactly("v1", "v2", "v3", "v4");

    ProjectVisualDto afterReset =
        service.generateVisualViewForUser(
            PROJECT_ID,
            "alice",
            ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
            new GenerateVisualViewRequest("Garden", "16:9", seed, true));
    assertThat(afterReset.views()).hasSize(1);
    assertThat(afterReset.imageBase64()).isEqualTo("v1-new");
    verify(localAiImageService, times(5)).generateImage(anyString(), eq("16:9"), eq(seed));
  }

  @Test
  void derivesPositiveDeterministicSeedWhenOmittedAndHandlesGeminiSingleView() {
    assertThat(ProjectVisualSupport.deterministicSeedForProject(new UUID(0L, 0L))).isEqualTo(1);
    assertThat(ProjectVisualSupport.deterministicSeedForProject(PROJECT_ID))
        .isEqualTo((int) (PROJECT_ID.getMostSignificantBits() & 0x7FFFFFFFL));

    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(new UUID(0L, 0L));
    when(projectRepository.findByIdAndOwnerId(project.getId(), "alice"))
        .thenReturn(Optional.of(project));
    when(settingsService.resolveProvider("alice", "Concept Visualization"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));
    when(visualRepository.findByProjectIdAndOwnerId(project.getId(), "alice"))
        .thenReturn(Optional.empty());
    when(visualRepository.save(any(ProjectVisual.class))).thenAnswer(inv -> inv.getArgument(0));
    when(localAiImageService.generateImage(anyString(), eq("16:9"), eq(1)))
        .thenReturn(new GeneratedImage("image/png", "zeroSeedImg", "flux.1-dev-ggml"));

    ProjectVisualDto localZero =
        service.generateVisualViewForUser(
            project.getId(), "alice", ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT, null);
    assertThat(localZero.imageBase64()).isEqualTo("zeroSeedImg");
    verify(localAiImageService).generateImage(anyString(), eq("16:9"), eq(1));

    // Gemini single-view reuses stored hero reference when resetExisting=false
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    project.setId(PROJECT_ID);
    when(settingsService.resolveProvider("alice", "Concept Visualization"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "gem-key"));
    ProjectVisual existing =
        new ProjectVisual(
            PROJECT_ID,
            "alice",
            "image/png",
            "heroImg",
            "Garden",
            "16:9",
            "gemini-nano-banana-2.1",
            "heroPrompt",
            Instant.now());
    existing.addView(
        new ProjectVisualImage(
            0,
            ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
            "Front Three-Quarter Exterior",
            ShedVisualPromptBuilder.CATEGORY_EXTERIOR,
            "image/png",
            "heroImg",
            "heroPrompt"));
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(existing));
    GeneratedImage expectedRef =
        new GeneratedImage("image/png", "heroImg", "gemini-nano-banana-2.1");
    when(geminiImageService.generateImage(eq("gem-key"), anyString(), eq("16:9"), eq(expectedRef)))
        .thenReturn(new GeneratedImage("image/png", "rearImg", "gemini-nano-banana-2.1"));

    ProjectVisualDto geminiRear =
        service.generateVisualViewForUser(
            PROJECT_ID,
            "alice",
            ShedVisualPromptBuilder.VIEW_EXTERIOR_REAR,
            new GenerateVisualViewRequest("Garden", "16:9", null, false));
    assertThat(geminiRear.views()).hasSize(2);
    assertThat(geminiRear.views().get(1).imageBase64()).isEqualTo("rearImg");
    verify(geminiImageService)
        .generateImage(eq("gem-key"), anyString(), eq("16:9"), eq(expectedRef));
  }

  @Test
  void rejectsUnknownViewKeyAndNonOwnerForSingleView() {
    assertThatThrownBy(
            () ->
                service.generateVisualViewForUser(
                    PROJECT_ID,
                    "alice",
                    "unknown_angle",
                    new GenerateVisualViewRequest("Garden", "16:9", 42, true)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unknown visual view");

    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "bob")).thenReturn(Optional.empty());
    assertThatThrownBy(
            () ->
                service.generateVisualViewForUser(
                    PROJECT_ID,
                    "bob",
                    ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
                    new GenerateVisualViewRequest("Garden", "16:9", 42, true)))
        .isInstanceOf(ProjectNotFoundException.class);
  }

  @Test
  void forwardsProviderOverrideOnBulkAndSingleViewGeneration() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.empty());
    when(visualRepository.save(any(ProjectVisual.class))).thenAnswer(inv -> inv.getArgument(0));
    when(settingsService.resolveProvider("alice", "Concept Visualization", "LOCALAI"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));
    when(localAiImageService.generateImage(anyString(), eq("16:9"), anyInt()))
        .thenReturn(new GeneratedImage("image/png", "localImg", "flux.1-dev-ggml"));

    ProjectVisualDto bulk =
        service.generateVisualForUser(
            PROJECT_ID, "alice", new GenerateVisualRequest("Garden", "16:9", "LOCALAI"));
    assertThat(bulk.modelName()).isEqualTo("flux.1-dev-ggml");

    ProjectVisualDto single =
        service.generateVisualViewForUser(
            PROJECT_ID,
            "alice",
            ShedVisualPromptBuilder.VIEW_EXTERIOR_FRONT,
            new GenerateVisualViewRequest("Garden", "16:9", 99, true, "LOCALAI"));
    assertThat(single.modelName()).isEqualTo("flux.1-dev-ggml");
    verify(settingsService, times(2)).resolveProvider("alice", "Concept Visualization", "LOCALAI");
  }
}
