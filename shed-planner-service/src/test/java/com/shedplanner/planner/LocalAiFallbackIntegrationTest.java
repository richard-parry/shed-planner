package com.shedplanner.planner;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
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
import com.shedplanner.planner.service.LocalAiImageService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "shed.localai.enabled=true")
class LocalAiFallbackIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private GeminiImageService geminiImageService;
  @MockitoBean private LocalAiImageService localAiImageService;

  @Test
  void fallsBackToLocalAiWhenNoGeminiKeyAndPrefersGeminiOnceKeySaved() throws Exception {
    when(authClient.validateBearerToken("charlie-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("charlie-localai-id", "charlie")));

    MvcResult created =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer charlie-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "Charlie Workshop",
                          "description": "3m by 4m pent shed",
                          "parameters": [{"key":"width","value":"3.0","unit":"m"}]
                        }
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode createdJson = objectMapper.readTree(created.getResponse().getContentAsString());
    String projectId = createdJson.get("id").asText();

    // No Gemini key saved, but LocalAI fallback is enabled
    mockMvc
        .perform(
            get("/api/gemini-settings").header(HttpHeaders.AUTHORIZATION, "Bearer charlie-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(false))
        .andExpect(jsonPath("$.localAiFallbackEnabled").value(true))
        .andExpect(jsonPath("$.localAiModel").value("flux.1-dev-ggml"))
        .andExpect(jsonPath("$.localAiTextModel").value("gemma-3-4b-it"))
        .andExpect(jsonPath("$.aiProviderPreference").value("AUTO"));

    when(localAiImageService.generateImage(anyString(), eq("16:9"), anyInt()))
        .thenReturn(new GeneratedImage("image/png", "bG9jYWxhaQ==", "flux.1-dev-ggml"));

    mockMvc
        .perform(
            post("/api/projects/" + projectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer charlie-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"settingNote\":\"Autumn garden\",\"aspectRatio\":\"16:9\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mimeType").value("image/png"))
        .andExpect(jsonPath("$.imageBase64").value("bG9jYWxhaQ=="))
        .andExpect(jsonPath("$.modelName").value("flux.1-dev-ggml"))
        .andExpect(jsonPath("$.views.length()").value(4));
    verifyNoInteractions(geminiImageService);

    // Once user saves a Gemini API key, Gemini is preferred over LocalAI
    mockMvc
        .perform(
            put("/api/gemini-settings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer charlie-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"apiKey\":\"AIzaSyCharlieKey5678\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.configured").value(true))
        .andExpect(jsonPath("$.localAiFallbackEnabled").value(true));

    GeneratedImage hero = new GeneratedImage("image/png", "Z2VtaW5p", "gemini-nano-banana-2.1");
    when(geminiImageService.generateImage(eq("AIzaSyCharlieKey5678"), anyString(), eq("4:3")))
        .thenReturn(hero);
    when(geminiImageService.generateImage(
            eq("AIzaSyCharlieKey5678"), anyString(), eq("4:3"), eq(hero)))
        .thenReturn(new GeneratedImage("image/png", "cmVhcg==", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "aW50MQ==", "gemini-nano-banana-2.1"))
        .thenReturn(new GeneratedImage("image/png", "aW50Mg==", "gemini-nano-banana-2.1"));

    mockMvc
        .perform(
            post("/api/projects/" + projectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer charlie-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"settingNote\":\"Sunny lawn\",\"aspectRatio\":\"4:3\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageBase64").value("Z2VtaW5p"))
        .andExpect(jsonPath("$.modelName").value("gemini-nano-banana-2.1"))
        .andExpect(jsonPath("$.views.length()").value(4));

    verify(localAiImageService, times(4)).generateImage(anyString(), eq("16:9"), anyInt());
    verify(geminiImageService).generateImage(eq("AIzaSyCharlieKey5678"), anyString(), eq("4:3"));
  }

  @Test
  void generatesFourSequentialLocalAiViewsWithSameSeedAndPersistsInOrder() throws Exception {
    when(authClient.validateBearerToken("dave-token"))
        .thenReturn(Optional.of(new AuthenticatedUser("dave-localai-id", "dave")));

    MvcResult created =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {
                          "name": "Dave Apex Shed",
                          "description": "3m by 2m apex shed",
                          "parameters": [{"key":"width","value":"3.0","unit":"m"}]
                        }
                        """))
            .andExpect(status().isCreated())
            .andReturn();
    String projectId =
        objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

    int seed = 123456789;
    when(localAiImageService.generateImage(anyString(), eq("16:9"), eq(seed)))
        .thenReturn(new GeneratedImage("image/png", "img1==", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "img2==", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "img3==", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "img4==", "flux.1-dev-ggml"))
        .thenReturn(new GeneratedImage("image/png", "reset1==", "flux.1-dev-ggml"));

    String base = "/api/projects/" + projectId + "/visual/views/";
    mockMvc
        .perform(
            post(base + "exterior_front_angle")
                .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"settingNote\":\"Morning sun\",\"aspectRatio\":\"16:9\",\"seed\":"
                        + seed
                        + ",\"resetExisting\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.views.length()").value(1));

    mockMvc
        .perform(
            post(base + "exterior_rear_side")
                .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"settingNote\":\"Morning sun\",\"aspectRatio\":\"16:9\",\"seed\":"
                        + seed
                        + ",\"resetExisting\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.views.length()").value(2));

    mockMvc
        .perform(
            post(base + "interior_from_door")
                .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"settingNote\":\"Morning sun\",\"aspectRatio\":\"16:9\",\"seed\":"
                        + seed
                        + ",\"resetExisting\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.views.length()").value(3));

    mockMvc
        .perform(
            post(base + "interior_toward_door")
                .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"settingNote\":\"Morning sun\",\"aspectRatio\":\"16:9\",\"seed\":"
                        + seed
                        + ",\"resetExisting\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.views.length()").value(4));

    mockMvc
        .perform(
            get("/api/projects/" + projectId + "/visual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageBase64").value("img1=="))
        .andExpect(jsonPath("$.views.length()").value(4))
        .andExpect(jsonPath("$.views[0].category").value("EXTERIOR"))
        .andExpect(jsonPath("$.views[1].category").value("EXTERIOR"))
        .andExpect(jsonPath("$.views[2].category").value("INTERIOR"))
        .andExpect(jsonPath("$.views[3].category").value("INTERIOR"));

    // Resetting on view 1 clears all previous views cleanly via orphanRemoval
    mockMvc
        .perform(
            post(base + "exterior_front_angle")
                .header(HttpHeaders.AUTHORIZATION, "Bearer dave-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"settingNote\":\"Morning sun\",\"aspectRatio\":\"16:9\",\"seed\":"
                        + seed
                        + ",\"resetExisting\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageBase64").value("reset1=="))
        .andExpect(jsonPath("$.views.length()").value(1));

    verify(localAiImageService, times(5)).generateImage(anyString(), eq("16:9"), eq(seed));
  }
}
