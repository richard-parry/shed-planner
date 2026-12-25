package com.shedplanner.planner;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.GeminiImageService;
import com.shedplanner.planner.service.GeneratedImage;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GeminiVisualIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private GeminiImageService geminiImageService;

  @Test
  void isolatesGeminiApiKeysAndVisualsPerUser() throws Exception {
    when(authClient.validateBearerToken("alice-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("alice-gemini-id", "alice")));
    when(authClient.validateBearerToken("bob-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("bob-gemini-id", "bob")));

    // Alice creates a shed project and saves her personal Gemini API key
    MvcResult created =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "Alice Studio Shed",
                          "description": "3m by 4m apex shed",
                          "parameters": [{"key":"width","value":"3.0","unit":"m"}]
                        }
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode createdJson = objectMapper.readTree(created.getResponse().getContentAsString());
    String aliceProjectId = createdJson.get("id").asText();

    // Initially neither user has a key configured
    mockMvc
        .perform(
            get("/api/gemini-settings").header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(false));

    mockMvc
        .perform(
            post("/api/projects/" + aliceProjectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aspectRatio\":\"16:9\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("GEMINI_KEY_NOT_CONFIGURED"));

    // Alice configures her own key; Bob still has no key
    mockMvc
        .perform(
            put("/api/gemini-settings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"apiKey\":\"AIzaSyAlicePersonalKey9876\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(true))
        .andExpect(jsonPath("$.maskedKey").value("AIza...9876"));

    mockMvc
        .perform(get("/api/gemini-settings").header(HttpHeaders.AUTHORIZATION, "Bearer bob-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(false));

    // Alice generates a multi-angle & interior visual set using her decrypted key
    GeneratedImage hero = new GeneratedImage("image/png", "iVBORw0KGgo=", "gemini-nano-banana-2.1");
    when(geminiImageService.generateImage(
            eq("AIzaSyAlicePersonalKey9876"), anyString(), eq("16:9")))
        .thenReturn(hero);
    when(geminiImageService.generateImage(
            eq("AIzaSyAlicePersonalKey9876"), anyString(), eq("16:9"), eq(hero)))
        .thenReturn(new GeneratedImage("image/png", "cmVhcg==", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "aW50MQ==", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "aW50Mg==", "gemini-nano-banana-2.1"));

    mockMvc
        .perform(
            post("/api/projects/" + aliceProjectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"settingNote\":\"Sunny lawn\",\"aspectRatio\":\"16:9\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mimeType").value("image/png"))
        .andExpect(jsonPath("$.imageBase64").value("iVBORw0KGgo="))
        .andExpect(jsonPath("$.views.length()").value(4))
        .andExpect(jsonPath("$.views[0].category").value("EXTERIOR"))
        .andExpect(jsonPath("$.views[1].category").value("EXTERIOR"))
        .andExpect(jsonPath("$.views[2].category").value("INTERIOR"))
        .andExpect(jsonPath("$.views[3].category").value("INTERIOR"));

    mockMvc
        .perform(
            get("/api/projects/" + aliceProjectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.settingNote").value("Sunny lawn"))
        .andExpect(jsonPath("$.views.length()").value(4));

    // Bob cannot view or delete Alice's visual
    mockMvc
        .perform(
            get("/api/projects/" + aliceProjectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer bob-token"))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            delete("/api/projects/" + aliceProjectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            get("/api/projects/" + aliceProjectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer alice-token"))
        .andExpect(status().isNoContent());
  }
}
