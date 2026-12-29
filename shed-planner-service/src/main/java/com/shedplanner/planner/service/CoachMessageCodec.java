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

  /**
   * Appends a user question and assistant answer turn to the conversation history and caps retained
   * messages.
   *
   * <p>Used when persisting Build Coach chat turns so stored conversation payloads remain bounded.
   * Copies {@code existing} into a new list, appends both a user message and an assistant message
   * stamped with {@code timestamp}, and if the total exceeds {@link #MAX_RETAINED_MESSAGES} (40),
   * returns a new list containing only the most recent 40 messages.
   *
   * @param existing the prior conversation messages in chronological order
   * @param question the user's question text for the new turn
   * @param answer the assistant's response text for the new turn
   * @param timestamp the timestamp applied to both messages in the turn
   * @return a new list containing the updated, size-bounded conversation history
   */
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

  /**
   * Serializes a list of Build Coach conversation messages into a JSON string for persistence.
   *
   * <p>Used when saving updated chat history onto a project entity. Delegates serialization to
   * {@code objectMapper.writeValueAsString} and wraps Jackson serialization errors in {@link
   * GeminiIntegrationException}.
   *
   * @param messages the conversation messages to serialize
   * @param objectMapper the Jackson mapper configured for {@link CoachMessageDto} serialization
   * @return the JSON array string representing {@code messages}
   * @throws GeminiIntegrationException if JSON serialization fails
   */
  static String writeMessages(List<CoachMessageDto> messages, ObjectMapper objectMapper) {
    try {
      return objectMapper.writeValueAsString(messages);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to serialize build coach conversation.", ex);
    }
  }

  /**
   * Deserializes a stored JSON string back into a chronological list of {@link CoachMessageDto}
   * entries.
   *
   * <p>Used when loading Build Coach chat history for prompt context or UI display. Returns {@link
   * List#of()} when {@code json} is {@code null} or blank; otherwise parses {@code json} using
   * {@link #MESSAGES_TYPE} via {@code objectMapper.readValue}, wrapping parse failures in {@link
   * GeminiIntegrationException}.
   *
   * @param json the serialized JSON array string from persistence, which may be {@code null} or
   *     blank
   * @param objectMapper the Jackson mapper configured for {@link CoachMessageDto} deserialization
   * @return the deserialized list of messages, or an empty list if {@code json} is {@code null} or
   *     blank
   * @throws GeminiIntegrationException if {@code json} cannot be parsed as a list of {@link
   *     CoachMessageDto}
   */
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
