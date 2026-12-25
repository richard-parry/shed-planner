package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.ProjectCoachSession;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CoachMessageDto;
import com.shedplanner.planner.dto.CoachQuestionRequest;
import com.shedplanner.planner.dto.ProjectCoachConversationDto;
import com.shedplanner.planner.repository.ProjectCoachSessionRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import com.shedplanner.planner.service.CoachPromptSupport.CoachTurnRequest;
import java.time.Instant;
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
public class ProjectCoachService {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectCoachService.class);

  private final ShedProjectRepository projectRepository;
  private final ProjectCoachSessionRepository sessionRepository;
  private final GeminiSettingsService geminiSettingsService;
  private final GeminiCoachService geminiCoachService;
  private final ObjectMapper objectMapper;

  @Transactional(readOnly = true)
  public Optional<ProjectCoachConversationDto> getConversationForUser(
      UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return sessionRepository.findByProjectIdAndOwnerId(projectId, ownerId).map(this::toDto);
  }

  @Transactional
  public ProjectCoachConversationDto askQuestionForUser(
      UUID projectId, String ownerId, CoachQuestionRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    if (request == null || request.question() == null || request.question().isBlank()) {
      throw new IllegalArgumentException("Question is required.");
    }
    String question = request.question().trim();
    String apiKey = geminiSettingsService.requireDecryptedApiKey(ownerId);

    ProjectCoachSession session =
        sessionRepository
            .findByProjectIdAndOwnerId(projectId, ownerId)
            .orElseGet(() -> new ProjectCoachSession(projectId, ownerId));
    List<CoachMessageDto> existingMessages =
        CoachMessageCodec.readMessages(session.getMessagesJson(), objectMapper);
    String systemInstruction = CoachPromptSupport.buildSystemInstruction(project);

    CoachReply reply =
        askWithExpiryRecovery(
            projectId,
            new CoachTurnRequest(
                apiKey, systemInstruction, question, session.getLastInteractionId()),
            existingMessages);

    Instant now = Instant.now();
    List<CoachMessageDto> updatedMessages =
        CoachMessageCodec.appendAndTrimMessages(
            existingMessages, question, reply.answerText(), now);
    String nextInteractionId =
        reply.interactionId() == null || reply.interactionId().isBlank()
            ? null
            : reply.interactionId().trim();

    session.setModelName(reply.modelName());
    session.setLastInteractionId(nextInteractionId);
    session.setMessagesJson(CoachMessageCodec.writeMessages(updatedMessages, objectMapper));
    session.setUpdatedAt(now);
    return toDto(sessionRepository.save(session));
  }

  @Transactional
  public void clearConversationForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    sessionRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .ifPresent(sessionRepository::delete);
  }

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

  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  private ProjectCoachConversationDto toDto(ProjectCoachSession session) {
    return new ProjectCoachConversationDto(
        session.getProjectId(),
        session.getModelName(),
        session.getLastInteractionId(),
        session.getUpdatedAt(),
        CoachMessageCodec.readMessages(session.getMessagesJson(), objectMapper));
  }
}
