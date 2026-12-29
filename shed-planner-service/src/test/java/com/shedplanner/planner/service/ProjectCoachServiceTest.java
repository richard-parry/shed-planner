package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.shedplanner.planner.domain.ProjectCoachSession;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CoachMessageDto;
import com.shedplanner.planner.dto.CoachQuestionRequest;
import com.shedplanner.planner.dto.ProjectCoachConversationDto;
import com.shedplanner.planner.repository.ProjectCoachSessionRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import com.shedplanner.planner.service.AiTextProvider.AiTextRequest;
import com.shedplanner.planner.service.AiTextProvider.AiTextResponse;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import com.shedplanner.planner.service.CoachPromptSupport.CoachTurnRequest;
import java.time.Instant;
import java.util.ArrayList;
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
class ProjectCoachServiceTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Mock private ShedProjectRepository projectRepository;
  @Mock private ProjectCoachSessionRepository sessionRepository;
  @Mock private GeminiSettingsService geminiSettingsService;
  @Mock private GeminiCoachService geminiCoachService;
  @Mock private LocalAiTextService localAiTextService;

  private ObjectMapper objectMapper;
  private ProjectCoachService service;
  private ShedProject project;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    service =
        new ProjectCoachService(
            projectRepository,
            sessionRepository,
            geminiSettingsService,
            geminiCoachService,
            localAiTextService,
            objectMapper);
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    project = new ShedProject("u1", "Garden Shed", "3x2 timber shed", now, now);
    project.setId(PROJECT_ID);
  }

  @Test
  void getsEmptyPresentAndMissingProjectConversation() throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.getConversationForUser(PROJECT_ID, "u1"))
        .isInstanceOf(ProjectNotFoundException.class);

    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.empty());
    assertThat(service.getConversationForUser(PROJECT_ID, "u1")).isEmpty();

    ProjectCoachSession session = new ProjectCoachSession(PROJECT_ID, "u1");
    session.setModelName("gemini-helium");
    session.setLastInteractionId("int_1");
    session.setUpdatedAt(Instant.parse("2026-01-15T10:00:00Z"));
    session.setMessagesJson(
        objectMapper.writeValueAsString(
            List.of(new CoachMessageDto("USER", "Hi", Instant.parse("2026-01-15T10:00:00Z")))));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(session));

    Optional<ProjectCoachConversationDto> result = service.getConversationForUser(PROJECT_ID, "u1");
    assertThat(result).isPresent();
    assertThat(result.get().lastInteractionId()).isEqualTo("int_1");
    assertThat(result.get().messages()).hasSize(1);
  }

  @Test
  void asksFirstTurnWithGeminiAndPersistsInteractionIdAndMessages() {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(geminiSettingsService.resolveProvider("u1", "AI Shed Build Coach"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "api-key"));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.empty());
    when(geminiCoachService.askCoach(
            argThat(
                t ->
                    "api-key".equals(t.apiKey())
                        && "Best cladding?".equals(t.input())
                        && t.previousInteractionId() == null)))
        .thenReturn(new CoachReply("int_first", "Shiplap works well.", "gemini-helium"));
    when(sessionRepository.save(any(ProjectCoachSession.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectCoachConversationDto dto =
        service.askQuestionForUser(PROJECT_ID, "u1", new CoachQuestionRequest(" Best cladding? "));

    assertThat(dto.projectId()).isEqualTo(PROJECT_ID);
    assertThat(dto.modelName()).isEqualTo("gemini-helium");
    assertThat(dto.lastInteractionId()).isEqualTo("int_first");
    assertThat(dto.messages()).hasSize(2);
    verify(localAiTextService, never()).generateText(any(AiTextRequest.class));

    ArgumentCaptor<ProjectCoachSession> captor = ArgumentCaptor.forClass(ProjectCoachSession.class);
    verify(sessionRepository).save(captor.capture());
    assertThat(captor.getValue().getLastInteractionId()).isEqualTo("int_first");
  }

  @Test
  void fallsBackToLocalAiWithHistoryAndNullInteractionId() throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(geminiSettingsService.resolveProvider("u1", "AI Shed Build Coach"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.LOCALAI, null));

    ProjectCoachSession existing = new ProjectCoachSession(PROJECT_ID, "u1");
    existing.setMessagesJson(
        objectMapper.writeValueAsString(
            List.of(
                new CoachMessageDto("USER", "Old Q", Instant.parse("2026-01-15T09:00:00Z")),
                new CoachMessageDto("ASSISTANT", "Old A", Instant.parse("2026-01-15T09:00:00Z")))));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(existing));
    when(localAiTextService.generateText(
            argThat(r -> r.history().size() == 2 && "New Q?".equals(r.userPrompt()))))
        .thenReturn(new AiTextResponse("Local reply", "gemma-3-4b-it", "LocalAI"));
    when(sessionRepository.save(any(ProjectCoachSession.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectCoachConversationDto dto =
        service.askQuestionForUser(PROJECT_ID, "u1", new CoachQuestionRequest("New Q?"));

    assertThat(dto.modelName()).isEqualTo("gemma-3-4b-it");
    assertThat(dto.lastInteractionId()).isNull();
    assertThat(dto.messages()).hasSize(4);
    assertThat(dto.messages().get(3).content()).isEqualTo("Local reply");
    verify(geminiCoachService, never()).askCoach(any(CoachTurnRequest.class));
  }

  @Test
  void chainsPreviousInteractionAndRecoversWhenExpired() throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(geminiSettingsService.resolveProvider("u1", "AI Shed Build Coach"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "api-key"));

    ProjectCoachSession existing = new ProjectCoachSession(PROJECT_ID, "u1");
    existing.setModelName("gemini-helium");
    existing.setLastInteractionId("int_expired");
    existing.setMessagesJson(
        objectMapper.writeValueAsString(
            List.of(
                new CoachMessageDto("USER", "Prior Q", Instant.parse("2026-01-15T09:00:00Z")),
                new CoachMessageDto(
                    "ASSISTANT", "Prior A", Instant.parse("2026-01-15T09:00:00Z")))));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(existing));

    when(geminiCoachService.askCoach(
            argThat(
                t ->
                    t != null
                        && "Follow up?".equals(t.input())
                        && "int_expired".equals(t.previousInteractionId()))))
        .thenThrow(new GeminiInteractionExpiredException("Expired", null));
    when(geminiCoachService.askCoach(
            argThat(
                t ->
                    t != null
                        && t.input().contains("Prior Q")
                        && t.previousInteractionId() == null)))
        .thenReturn(new CoachReply("int_new", "Fresh answer.", "gemini-helium"));
    when(sessionRepository.save(any(ProjectCoachSession.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectCoachConversationDto dto =
        service.askQuestionForUser(PROJECT_ID, "u1", new CoachQuestionRequest("Follow up?"));

    assertThat(dto.lastInteractionId()).isEqualTo("int_new");
    assertThat(dto.messages()).hasSize(4);
    assertThat(dto.messages().get(3).content()).isEqualTo("Fresh answer.");
  }

  @Test
  void trimsMessageHistoryToFortyEntriesAndValidatesBlankQuestion() throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    assertThatThrownBy(
            () -> service.askQuestionForUser(PROJECT_ID, "u1", new CoachQuestionRequest("   ")))
        .isInstanceOf(IllegalArgumentException.class);

    when(geminiSettingsService.resolveProvider("u1", "AI Shed Build Coach"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "api-key"));
    List<CoachMessageDto> forty = new ArrayList<>();
    for (int i = 1; i <= 40; i++) {
      forty.add(
          new CoachMessageDto(
              i % 2 == 1 ? "USER" : "ASSISTANT",
              "Old " + i,
              Instant.parse("2026-01-15T09:00:00Z")));
    }
    ProjectCoachSession existing = new ProjectCoachSession(PROJECT_ID, "u1");
    existing.setMessagesJson(objectMapper.writeValueAsString(forty));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(existing));
    when(geminiCoachService.askCoach(any(CoachTurnRequest.class)))
        .thenReturn(new CoachReply("  ", "Latest A", "gemini-helium"));
    when(sessionRepository.save(any(ProjectCoachSession.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    ProjectCoachConversationDto dto =
        service.askQuestionForUser(PROJECT_ID, "u1", new CoachQuestionRequest("Latest Q"));

    assertThat(dto.lastInteractionId()).isNull();
    assertThat(dto.messages()).hasSize(40);
    assertThat(dto.messages().get(0).content()).isEqualTo("Old 3");
    assertThat(dto.messages().get(39).content()).isEqualTo("Latest A");
  }

  @Test
  void clearsConversationOnlyWhenPresent() {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.empty());
    service.clearConversationForUser(PROJECT_ID, "u1");
    verify(sessionRepository, never()).delete(any(ProjectCoachSession.class));

    ProjectCoachSession existing = new ProjectCoachSession(PROJECT_ID, "u1");
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(existing));
    service.clearConversationForUser(PROJECT_ID, "u1");
    verify(sessionRepository).delete(existing);
  }

  @Test
  void appliesProviderOverrideAndPreservesHistoryWhenSwitchingFromLocalAiToGemini()
      throws Exception {
    when(projectRepository.findByIdAndOwnerId(PROJECT_ID, "u1")).thenReturn(Optional.of(project));
    when(geminiSettingsService.resolveProvider("u1", "AI Shed Build Coach", "GEMINI"))
        .thenReturn(new ResolvedAiProvider(AiProviderType.GEMINI, "gem-key"));

    ProjectCoachSession existing = new ProjectCoachSession(PROJECT_ID, "u1");
    existing.setModelName("gemma-3-4b-it");
    existing.setLastInteractionId(null);
    existing.setMessagesJson(
        objectMapper.writeValueAsString(
            List.of(
                new CoachMessageDto("USER", "Local Q", Instant.parse("2026-01-15T09:00:00Z")),
                new CoachMessageDto(
                    "ASSISTANT", "Local A", Instant.parse("2026-01-15T09:00:00Z")))));
    when(sessionRepository.findByProjectIdAndOwnerId(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(existing));
    when(geminiCoachService.askCoach(
            argThat(
                t ->
                    t != null
                        && "gem-key".equals(t.apiKey())
                        && t.input().contains("Local Q")
                        && t.previousInteractionId() == null)))
        .thenReturn(new CoachReply("int_switched", "Gemini follow-up.", "gemini-helium"));
    when(sessionRepository.save(any(ProjectCoachSession.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    ProjectCoachConversationDto dto =
        service.askQuestionForUser(
            PROJECT_ID, "u1", new CoachQuestionRequest("Follow up?", "gemini"));
    assertThat(dto.modelName()).isEqualTo("gemini-helium");
    assertThat(dto.lastInteractionId()).isEqualTo("int_switched");
    assertThat(dto.messages()).hasSize(4);
    verify(geminiSettingsService).resolveProvider("u1", "AI Shed Build Coach", "GEMINI");
  }
}
