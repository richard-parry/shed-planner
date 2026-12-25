package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.dto.CoachMessageDto;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Serializes, deserializes, and caps AI Shed Build Coach conversation messages. */
final class CoachMessageCodec {

  private static final int MAX_RETAINED_MESSAGES = 40;
  private static final TypeReference<List<CoachMessageDto>> MESSAGES_TYPE =
      new TypeReference<>() {};

  private CoachMessageCodec() {}

  static List<CoachMessageDto> appendAndTrimMessages(
      List<CoachMessageDto> existing, String question, String answer, Instant timestamp) {
    List<CoachMessageDto> updated = new ArrayList<>(existing);
    updated.add(new CoachMessageDto(CoachPromptSupport.ROLE_USER, question, timestamp));
    updated.add(new CoachMessageDto(CoachPromptSupport.ROLE_ASSISTANT, answer, timestamp));
    if (updated.size() > MAX_RETAINED_MESSAGES) {
      return new ArrayList<>(
          updated.subList(updated.size() - MAX_RETAINED_MESSAGES, updated.size()));
    }
    return updated;
  }

  static String writeMessages(List<CoachMessageDto> messages, ObjectMapper objectMapper) {
    try {
      return objectMapper.writeValueAsString(messages);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to serialize build coach conversation.", ex);
    }
  }

  static List<CoachMessageDto> readMessages(String json, ObjectMapper objectMapper) {
    if (json == null || json.isBlank()) {
      return List.of();
    }
    try {
      return objectMapper.readValue(json, MESSAGES_TYPE);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to read stored build coach conversation.", ex);
    }
  }
}
