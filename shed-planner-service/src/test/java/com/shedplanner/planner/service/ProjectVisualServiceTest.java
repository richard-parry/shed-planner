package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.domain.ProjectVisual;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.repository.ProjectVisualRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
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
  private LocalAiProperties localAiEnabledProperties;
  private ProjectVisualService service;

  @BeforeEach
  void setUp() {
    projectRepository = mock(ShedProjectRepository.class);
    visualRepository = mock(ProjectVisualRepository.class);
    settingsService = mock(GeminiSettingsService.class);
    geminiImageService = mock(GeminiImageService.class);
    localAiImageService = mock(LocalAiImageService.class);
    localAiEnabledProperties =
        new LocalAiProperties(true, "http://localhost:8085", "flux.1-dev-ggml", "", 5, 10);
    service =
        new ProjectVisualService(
            projectRepository,
            visualRepository,
            settingsService,
            geminiImageService,
            localAiImageService,
            localAiEnabledProperties);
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

    when(settingsService.findDecryptedApiKey("alice")).thenReturn(Optional.of("user-gemini-key"));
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
    assertThat(generated.views())
        .extracting("viewKey")
        .containsExactly(
            "exterior_front_angle",
            "exterior_rear_side",
            "interior_from_door",
            "interior_toward_door");
    assertThat(generated.views())
        .extracting("category")
        .containsExactly("EXTERIOR", "EXTERIOR", "INTERIOR", "INTERIOR");
    assertThat(generated.views())
        .extracting("imageBase64")
        .containsExactly("heroData", "rearData", "int1Data", "int2Data");
    verify(localAiImageService, never()).generateImage(anyString(), anyString());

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
    // Legacy visual with no child rows synthesizes a single exterior view in DTO.
    assertThat(loaded.get().views()).hasSize(1);
    assertThat(loaded.get().views().get(0).imageBase64()).isEqualTo("heroData");

    // Regenerating updates existing ProjectVisual and replaces views cleanly.
    when(geminiImageService.generateImage(eq("user-gemini-key"), anyString(), eq("4:3")))
        .thenReturn(hero);
    when(geminiImageService.generateImage(eq("user-gemini-key"), anyString(), eq("4:3"), eq(hero)))
        .thenReturn(new GeneratedImage("image/png", "rear2", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "int1_2", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "int2_2", "gemini-nano-banana-2.1"));
    ProjectVisualDto regenerated =
        service.generateVisualForUser(
            PROJECT_ID, "alice", new GenerateVisualRequest("New lawn", "4:3"));
    assertThat(regenerated.views()).hasSize(4);
    assertThat(regenerated.settingNote()).isEqualTo("New lawn");

    service.deleteVisualForUser(PROJECT_ID, "alice");
    verify(visualRepository).delete(stored);
  }

  @Test
  void fallsBackToLocalAiWhenNoGeminiKeyIsConfiguredAndFallbackEnabled() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(settingsService.findDecryptedApiKey("alice")).thenReturn(Optional.empty());
    when(localAiImageService.generateImage(anyString(), eq("16:9")))
        .thenReturn(new GeneratedImage("image/png", "localBase64", "flux.1-dev-ggml"));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectVisualDto generated = service.generateVisualForUser(PROJECT_ID, "alice", null);
    assertThat(generated.aspectRatio()).isEqualTo("16:9");
    assertThat(generated.settingNote()).isEmpty();
    assertThat(generated.imageBase64()).isEqualTo("localBase64");
    assertThat(generated.modelName()).isEqualTo("flux.1-dev-ggml");
    assertThat(generated.views()).hasSize(1);
    assertThat(generated.views().get(0).category()).isEqualTo("EXTERIOR");
    verify(geminiImageService, never()).generateImage(anyString(), anyString(), anyString());
  }

  @Test
  void rejectsMissingKeyWhenLocalAiFallbackDisabledAndRejectsNonOwnerAccess() {
    LocalAiProperties disabled =
        new LocalAiProperties(false, "http://localhost:8085", "flux.1-dev-ggml", "", 5, 10);
    ProjectVisualService disabledFallbackService =
        new ProjectVisualService(
            projectRepository,
            visualRepository,
            settingsService,
            geminiImageService,
            localAiImageService,
            disabled);

    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "bob")).thenReturn(Optional.empty());
    when(settingsService.findDecryptedApiKey("alice")).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> disabledFallbackService.generateVisualForUser(PROJECT_ID, "alice", null))
        .isInstanceOf(GeminiKeyNotConfiguredException.class)
        .hasMessageContaining("LocalAI fallback");

    assertThatThrownBy(() -> service.getVisualForUser(PROJECT_ID, "bob"))
        .isInstanceOf(ProjectNotFoundException.class);
    assertThatThrownBy(() -> service.deleteVisualForUser(PROJECT_ID, "bob"))
        .isInstanceOf(ProjectNotFoundException.class);
  }
}
