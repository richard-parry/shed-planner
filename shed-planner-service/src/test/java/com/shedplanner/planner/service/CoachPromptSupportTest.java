package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CoachMessageDto;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CoachPromptSupportTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void buildsGroundedSystemInstructionWithParametersMaterialsAndStages() {
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    ShedProject project = new ShedProject("u1", "Garden Shed", "3x2m timber shed", now, now);
    project.addParameter(new ProjectParameter("width", "2.0", "m"));
    project.addParameter(new ProjectParameter("roof_type", "Pent", ""));
    project.addMaterial(
        new MaterialItem(
            "18mm OSB3 Sheet", new BigDecimal("6"), "sheets", new BigDecimal("165.00"), "Wickes"));
    project.addStage(new BuildStage(1, "Foundation & Base", "Lay blocks"));

    String instruction = CoachPromptSupport.buildSystemInstruction(project);

    assertThat(instruction)
        .contains("Garden Shed")
        .contains("3x2m timber shed")
        .contains("width = 2.0 m")
        .contains("roof_type = Pent\n")
        .contains("18mm OSB3 Sheet: 6 sheets, £165.00")
        .contains("Stage 1: Foundation & Base")
        .contains("GPDO Class E");
  }

  @Test
  void buildsSystemInstructionWithoutOptionalSectionsWhenEmpty() {
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    ShedProject project = new ShedProject("u1", "Minimal Shed", "Empty plan", now, now);

    String instruction = CoachPromptSupport.buildSystemInstruction(project);

    assertThat(instruction)
        .contains("Minimal Shed")
        .doesNotContain("Parameters:")
        .doesNotContain("Materials:")
        .doesNotContain("Build stages:");
  }

  @Test
  void buildsFallbackPromptKeepingOnlyLastEightMessages() {
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    List<CoachMessageDto> history = new ArrayList<>();
    for (int i = 1; i <= 10; i++) {
      String role = i % 2 == 1 ? CoachPromptSupport.ROLE_USER : CoachPromptSupport.ROLE_ASSISTANT;
      history.add(new CoachMessageDto(role, "Message " + i, now));
    }

    String prompt = CoachPromptSupport.buildFallbackPromptWithHistory(history, "New question?");

    assertThat(prompt)
        .doesNotContain("Message 1\n")
        .doesNotContain("Message 2\n")
        .contains("User: Message 3")
        .contains("Coach: Message 10")
        .contains("Current question: New question?");

    assertThat(CoachPromptSupport.buildFallbackPromptWithHistory(List.of(), "Solo?"))
        .isEqualTo("Current question: Solo?");
    assertThat(CoachPromptSupport.buildFallbackPromptWithHistory(null, "Solo?"))
        .isEqualTo("Current question: Solo?");
  }

  @Test
  void parsesMultiPartModelOutputAndRejectsInvalidPayloads() {
    String json =
        """
        {
          "id": "int_123",
          "steps": [
            {"type": "thought", "summary": "Thinking..."},
            {
              "type": "model_output",
              "content": [
                {"type": "text", "text": "Use C24 timber "},
                {"type": "image", "data": "ignored"},
                {"type": "text", "text": "with exterior screws."}
              ]
            }
          ]
        }
        """;

    CoachReply reply = CoachPromptSupport.parseReply(json, "gemini-helium", objectMapper);
    assertThat(reply.interactionId()).isEqualTo("int_123");
    assertThat(reply.answerText()).isEqualTo("Use C24 timber with exterior screws.");
    assertThat(reply.modelName()).isEqualTo("gemini-helium");

    assertThatThrownBy(() -> CoachPromptSupport.parseReply("", "gemini-helium", objectMapper))
        .isInstanceOf(GeminiIntegrationException.class);
    assertThatThrownBy(
            () -> CoachPromptSupport.parseReply("not-json", "gemini-helium", objectMapper))
        .isInstanceOf(GeminiIntegrationException.class);
    assertThatThrownBy(() -> CoachPromptSupport.parseReply("{}", "gemini-helium", objectMapper))
        .isInstanceOf(GeminiIntegrationException.class);
    assertThatThrownBy(
            () ->
                CoachPromptSupport.parseReply(
                    "{\"steps\":[{\"type\":\"model_output\",\"content\":[{\"type\":\"text\",\"text\":\"   \"}]}]}",
                    "gemini-helium",
                    objectMapper))
        .isInstanceOf(GeminiIntegrationException.class);
  }
}
