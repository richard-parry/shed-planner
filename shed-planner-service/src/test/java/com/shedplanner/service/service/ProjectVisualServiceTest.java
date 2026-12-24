package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.service.domain.ProjectVisual;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.dto.GenerateVisualRequest;
import com.shedplanner.service.dto.ProjectVisualDto;
import com.shedplanner.service.repository.ProjectVisualRepository;
import com.shedplanner.service.repository.ShedProjectRepository;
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
  private GeminiImageService imageService;
  private ProjectVisualService service;

  @BeforeEach
  void setUp() {
    projectRepository = mock(ShedProjectRepository.class);
    visualRepository = mock(ProjectVisualRepository.class);
    settingsService = mock(GeminiSettingsService.class);
    imageService = mock(GeminiImageService.class);
    service =
        new ProjectVisualService(
            projectRepository, visualRepository, settingsService, imageService);
  }

  @Test
  void getsGeneratesAndDeletesOwnedProjectVisual() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.empty());

    assertThat(service.getVisualForUser(PROJECT_ID, "alice")).isEmpty();

    when(settingsService.requireDecryptedApiKey("alice")).thenReturn("user-gemini-key");
    when(imageService.generateImage(eq("user-gemini-key"), anyString(), eq("4:3")))
        .thenReturn(
            new GeminiImageService.GeneratedImage(
                "image/png", "base64data", "gemini-nano-banana-2.1"));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectVisualDto generated =
        service.generateVisualForUser(
            PROJECT_ID, "alice", new GenerateVisualRequest("  Lawn edge  ", "4:3"));
    assertThat(generated.projectId()).isEqualTo(PROJECT_ID);
    assertThat(generated.mimeType()).isEqualTo("image/png");
    assertThat(generated.imageBase64()).isEqualTo("base64data");
    assertThat(generated.settingNote()).isEqualTo("Lawn edge");
    assertThat(generated.aspectRatio()).isEqualTo("4:3");
    assertThat(generated.modelName()).isEqualTo("gemini-nano-banana-2.1");

    ProjectVisual stored =
        new ProjectVisual(
            PROJECT_ID,
            "alice",
            "image/png",
            "base64data",
            "Lawn edge",
            "4:3",
            "gemini-nano-banana-2.1",
            "prompt",
            Instant.now());
    when(visualRepository.findByProjectIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(stored));
    assertThat(service.getVisualForUser(PROJECT_ID, "alice")).isPresent();

    service.deleteVisualForUser(PROJECT_ID, "alice");
    verify(visualRepository).delete(stored);
  }

  @Test
  void usesDefaultsAndRejectsNonOwnerAccess() {
    ShedProject project =
        new ShedProject("alice", "Garden Shed", "Desc", Instant.now(), Instant.now());
    project.setId(PROJECT_ID);
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "alice"))
        .thenReturn(Optional.of(project));
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "bob")).thenReturn(Optional.empty());
    when(settingsService.requireDecryptedApiKey("alice")).thenReturn("user-gemini-key");
    when(imageService.generateImage(eq("user-gemini-key"), anyString(), eq("16:9")))
        .thenReturn(
            new GeminiImageService.GeneratedImage("image/png", "img", "gemini-nano-banana-2.1"));
    when(visualRepository.save(any(ProjectVisual.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectVisualDto generated = service.generateVisualForUser(PROJECT_ID, "alice", null);
    assertThat(generated.aspectRatio()).isEqualTo("16:9");
    assertThat(generated.settingNote()).isEmpty();

    assertThatThrownBy(() -> service.getVisualForUser(PROJECT_ID, "bob"))
        .isInstanceOf(ProjectNotFoundException.class);
    assertThatThrownBy(() -> service.deleteVisualForUser(PROJECT_ID, "bob"))
        .isInstanceOf(ProjectNotFoundException.class);
  }
}
