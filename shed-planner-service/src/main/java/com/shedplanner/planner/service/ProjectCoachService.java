package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.ProjectCoachSession;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CoachMessageDto;
import com.shedplanner.planner.dto.CoachQuestionRequest;
import com.shedplanner.planner.dto.ProjectCoachConversationDto;
import com.shedplanner.planner.repository.ProjectCoachSessionRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import com.shedplanner.planner.service.AiTextProvider.AiChatMessage;
import com.shedplanner.planner.service.AiTextProvider.AiTextRequest;
import com.shedplanner.planner.service.AiTextProvider.AiTextResponse;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import com.shedplanner.planner.service.CoachPromptSupport.CoachTurnRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@SuppressWarnings({"PMD.CouplingBetweenObjects", "PMD.TooManyMethods"})
public class ProjectCoachService {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectCoachService.class);
  private static final int MAX_LOCALAI_HISTORY = 8;

  private final ShedProjectRepository projectRepository;
  private final ProjectCoachSessionRepository sessionRepository;
  private final GeminiSettingsService geminiSettingsService;
  private final GeminiCoachService geminiCoachService;
  private final LocalAiTextService localAiTextService;
  private final ObjectMapper objectMapper;

  /**
   * Retrieves the persisted AI build coach conversation for a user-owned shed project.
   *
   * <p>Verifies project ownership via {@code requireOwnedProject} and maps any stored {@code
   * ProjectCoachSession} through {@code toDto} inside a read-only transaction.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @return optional {@code ProjectCoachConversationDto}, or empty if no session exists yet
   */
  @Transactional(readOnly = true)
  public Optional<ProjectCoachConversationDto> getConversationForUser(
      UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return sessionRepository.findByProjectIdAndOwnerId(projectId, ownerId).map(this::toDto);
  }

  /**
   * Submits a user question to the AI Shed Build Coach, routes the turn to the active AI provider,
   * and persists the updated conversation session.
   *
   * <p>Verifies ownership via {@code requireOwnedProject}, validates that {@code request} contains
   * a non-blank question, resolves the provider via {@code geminiSettingsService.resolveProvider},
   * loads or initializes the {@code ProjectCoachSession}, builds project context via {@code
   * CoachPromptSupport.buildSystemInstruction}, calls either {@code askWithExpiryRecovery} (Gemini)
   * or {@code askLocalAi} (LocalAI), appends and trims messages via {@code CoachMessageCodec}, and
   * saves the updated session.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param request request payload containing the user's question
   * @return updated {@code ProjectCoachConversationDto} including the new question and answer
   * @throws IllegalArgumentException if {@code request} is null or its question is blank
   */
  @Transactional
  public ProjectCoachConversationDto askQuestionForUser(
      UUID projectId, String ownerId, CoachQuestionRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    if (request == null || request.question() == null || request.question().isBlank()) {
      throw new IllegalArgumentException("Question is required.");
    }
    String question = request.question().trim();
    ResolvedAiProvider resolved = resolveCoachProvider(ownerId, request.providerOverride());

    ProjectCoachSession session =
        sessionRepository
            .findByProjectIdAndOwnerId(projectId, ownerId)
            .orElseGet(() -> new ProjectCoachSession(projectId, ownerId));
    List<CoachMessageDto> existingMessages =
        CoachMessageCodec.readMessages(session.getMessagesJson(), objectMapper);
    String systemInstruction = CoachPromptSupport.buildSystemInstruction(project);

    CoachReply reply =
        resolved.isGemini()
            ? askWithExpiryRecovery(
                projectId,
                new CoachTurnRequest(
                    resolved.geminiApiKey(),
                    systemInstruction,
                    resolveGeminiInput(session, existingMessages, question),
                    session.getLastInteractionId()),
                existingMessages)
            : askLocalAi(projectId, systemInstruction, existingMessages, question);

    Instant now = Instant.now();
    List<CoachMessageDto> updatedMessages =
        CoachMessageCodec.appendAndTrimMessages(
            existingMessages, question, reply.answerText(), now);
    session.setModelName(reply.modelName());
    session.setLastInteractionId(normalizeInteractionId(reply.interactionId()));
    session.setMessagesJson(CoachMessageCodec.writeMessages(updatedMessages, objectMapper));
    session.setUpdatedAt(now);
    return toDto(sessionRepository.save(session));
  }

  private ResolvedAiProvider resolveCoachProvider(String ownerId, String providerOverride) {
    return providerOverride == null || providerOverride.isBlank()
        ? geminiSettingsService.resolveProvider(ownerId, "AI Shed Build Coach")
        : geminiSettingsService.resolveProvider(ownerId, "AI Shed Build Coach", providerOverride);
  }

  private String resolveGeminiInput(
      ProjectCoachSession session, List<CoachMessageDto> existingMessages, String question) {
    if (session.getLastInteractionId() == null && !existingMessages.isEmpty()) {
      return CoachPromptSupport.buildFallbackPromptWithHistory(existingMessages, question);
    }
    return question;
  }

  private String normalizeInteractionId(String interactionId) {
    return interactionId == null || interactionId.isBlank() ? null : interactionId.trim();
  }

  /**
   * Clears the stored AI build coach conversation session for a user-owned shed project.
   *
   * <p>Verifies project ownership via {@code requireOwnedProject} and deletes the session entity if
   * one exists in {@code sessionRepository}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   */
  @Transactional
  public void clearConversationForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    sessionRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .ifPresent(sessionRepository::delete);
  }

  /**
   * Sends a build coach question and bounded chat history to the LocalAI text service.
   *
   * <p>Logs the newline-sanitized project ID, converts prior turns via {@code toChatHistory},
   * invokes {@code localAiTextService.generateText}, and wraps the result in a {@code CoachReply}
   * with a {@code null} interaction ID.
   *
   * @param projectId unique identifier of the shed project
   * @param systemInstruction project-specific system instruction built by {@code
   *     CoachPromptSupport}
   * @param existingMessages previously persisted conversation messages
   * @param question trimmed user question for the current turn
   * @return {@code CoachReply} containing the LocalAI answer text and model name
   */
  private CoachReply askLocalAi(
      UUID projectId,
      String systemInstruction,
      List<CoachMessageDto> existingMessages,
      String question) {
    String safeProjectId = projectId.toString().replace("\r", " ").replace("\n", " ");
    LOGGER.info("Answering build coach question for project {} using LocalAI", safeProjectId);
    List<AiChatMessage> history = toChatHistory(existingMessages);
    AiTextResponse response =
        localAiTextService.generateText(
            new AiTextRequest(
                null, systemInstruction, history, question, null, "LocalAI build coach request"));
    return new CoachReply(null, response.text(), response.modelName());
  }

  /**
   * Converts stored coach conversation messages into bounded {@code AiChatMessage} entries for
   * LocalAI chat completion.
   *
   * <p>Returns an empty list when {@code existingMessages} is null or empty; otherwise takes at
   * most the trailing {@code MAX_LOCALAI_HISTORY} messages and maps {@code
   * CoachPromptSupport.ROLE_USER} to {@code "user"} and all other roles to {@code "assistant"}.
   *
   * @param existingMessages previously persisted coach messages in chronological order
   * @return bounded list of chat history messages
   */
  private List<AiChatMessage> toChatHistory(List<CoachMessageDto> existingMessages) {
    if (existingMessages == null || existingMessages.isEmpty()) {
      return List.of();
    }
    int start = Math.max(0, existingMessages.size() - MAX_LOCALAI_HISTORY);
    List<AiChatMessage> history = new ArrayList<>();
    for (int i = start; i < existingMessages.size(); i++) {
      CoachMessageDto msg = existingMessages.get(i);
      String role = CoachPromptSupport.ROLE_USER.equals(msg.role()) ? "user" : "assistant";
      history.add(new AiChatMessage(role, msg.content()));
    }
    return history;
  }

  /**
   * Sends a coach turn to Gemini and recovers transparently if the stored server-side interaction
   * ID has expired.
   *
   * <p>Attempts {@code geminiCoachService.askCoach(initialTurn)}; when {@code
   * GeminiInteractionExpiredException} is caught, logs the sanitized project ID, constructs a
   * fallback prompt embedding recent message history via {@code
   * CoachPromptSupport.buildFallbackPromptWithHistory}, and retries with a {@code null} interaction
   * ID.
   *
   * @param projectId unique identifier of the shed project
   * @param initialTurn initial Gemini request containing API key, system instruction, user input,
   *     and optional interaction ID
   * @param existingMessages previously persisted messages used to rebuild context on expiry
   * @return {@code CoachReply} from Gemini
   */
  private CoachReply askWithExpiryRecovery(
      UUID projectId, CoachTurnRequest initialTurn, List<CoachMessageDto> existingMessages) {
    try {
      return geminiCoachService.askCoach(initialTurn);
    } catch (GeminiInteractionExpiredException ex) {
      String safeProjectId = projectId.toString().replace("\r", " ").replace("\n", " ");
      LOGGER.info(
          "Stored Gemini interaction expired for project {}; retrying with recent history",
          safeProjectId);
      String fallbackInput =
          CoachPromptSupport.buildFallbackPromptWithHistory(existingMessages, initialTurn.input());
      return geminiCoachService.askCoach(
          new CoachTurnRequest(
              initialTurn.apiKey(), initialTurn.systemInstruction(), fallbackInput, null));
    }
  }

  /**
   * Fetches a shed project owned by {@code ownerId} or throws {@code ProjectNotFoundException}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the expected project owner
   * @return matching {@code ShedProject} entity
   * @throws ProjectNotFoundException if no project matches {@code projectId} and {@code ownerId}
   */
  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  /**
   * Converts a {@code ProjectCoachSession} entity into a {@code ProjectCoachConversationDto}.
   *
   * <p>Copies session metadata and deserializes {@code session.getMessagesJson()} via {@code
   * CoachMessageCodec.readMessages}.
   *
   * @param session persisted coach session entity
   * @return mapped conversation DTO
   */
  private ProjectCoachConversationDto toDto(ProjectCoachSession session) {
    return new ProjectCoachConversationDto(
        session.getProjectId(),
        session.getModelName(),
        session.getLastInteractionId(),
        session.getUpdatedAt(),
        CoachMessageCodec.readMessages(session.getMessagesJson(), objectMapper));
  }
}
