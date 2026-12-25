package com.shedplanner.planner.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shedplanner.planner.config.SecurityConfig;
import com.shedplanner.planner.dto.CheckPricesRequest;
import com.shedplanner.planner.dto.PriceCitationDto;
import com.shedplanner.planner.dto.ProjectPriceCheckDto;
import com.shedplanner.planner.security.AuthClient;
import com.shedplanner.planner.security.AuthTokenFilter;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.GeminiIntegrationException;
import com.shedplanner.planner.service.GeminiInvalidKeyException;
import com.shedplanner.planner.service.GeminiKeyNotConfiguredException;
import com.shedplanner.planner.service.GeminiRateLimitException;
import com.shedplanner.planner.service.ProjectPriceCheckService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {ProjectPriceCheckController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, AuthTokenFilter.class})
class ProjectPriceCheckControllerTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private AuthClient authClient;
  @MockitoBean private ProjectPriceCheckService projectPriceCheckService;

  @Test
  void handlesPriceCheckLifecycleValidationAndGeminiErrors() throws Exception {
    String url = "/api/projects/" + PROJECT_ID + "/price-check";
    mockMvc.perform(get(url)).andExpect(status().isUnauthorized());

    when(authClient.validateBearerToken("tok"))
        .thenReturn(Optional.of(new AuthenticatedUser("u1", "alice")));

    when(projectPriceCheckService.getPriceCheckForUser(PROJECT_ID, "u1"))
        .thenReturn(Optional.empty());
    mockMvc
        .perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());

    ProjectPriceCheckDto dto =
        new ProjectPriceCheckDto(
            PROJECT_ID,
            "UK",
            "gemini-helium",
            "Summary",
            new BigDecimal("100.00"),
            new BigDecimal("110.00"),
            new BigDecimal("10.00"),
            Instant.parse("2026-01-15T10:00:00Z"),
            List.of(),
            List.of(new PriceCitationDto("Wickes", "https://www.wickes.co.uk")),
            List.of("timber price uk"));
    when(projectPriceCheckService.getPriceCheckForUser(PROJECT_ID, "u1"))
        .thenReturn(Optional.of(dto));
    mockMvc
        .perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modelName").value("gemini-helium"));

    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq("u1"), any(CheckPricesRequest.class)))
        .thenReturn(dto);
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.liveTotalGbp").value(110.0));

    String tooLongRegion = "a".repeat(101);
    mockMvc
        .perform(
            post(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer tok")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"region\":\"" + tooLongRegion + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq("u1"), any(CheckPricesRequest.class)))
        .thenThrow(new IllegalArgumentException("No materials"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq("u1"), any(CheckPricesRequest.class)))
        .thenThrow(new GeminiKeyNotConfiguredException("Missing key"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("GEMINI_KEY_NOT_CONFIGURED"));

    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq("u1"), any(CheckPricesRequest.class)))
        .thenThrow(new GeminiInvalidKeyException("Invalid key"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("GEMINI_KEY_INVALID"));

    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq("u1"), any(CheckPricesRequest.class)))
        .thenThrow(new GeminiRateLimitException("Rate limited"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.error").value("GEMINI_RATE_LIMITED"));

    when(projectPriceCheckService.runPriceCheckForUser(
            eq(PROJECT_ID), eq("u1"), any(CheckPricesRequest.class)))
        .thenThrow(new GeminiIntegrationException("Upstream failed"));
    mockMvc
        .perform(post(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.error").value("GEMINI_API_ERROR"));

    mockMvc
        .perform(delete(url).header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(status().isNoContent());
    verify(projectPriceCheckService).deletePriceCheckForUser(PROJECT_ID, "u1");
  }
}
