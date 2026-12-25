package com.shedplanner.planner.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectCoachConversationDto(
    UUID projectId,
    String modelName,
    String lastInteractionId,
    Instant updatedAt,
    List<CoachMessageDto> messages) {

  public ProjectCoachConversationDto {
    messages = messages == null ? List.of() : List.copyOf(messages);
  }
}
