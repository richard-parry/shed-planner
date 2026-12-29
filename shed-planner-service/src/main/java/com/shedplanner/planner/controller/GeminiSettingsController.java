package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.dto.SaveGeminiKeyRequest;
import com.shedplanner.planner.dto.UpdateAiProviderRequest;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.GeminiSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gemini-settings")
@RequiredArgsConstructor
public class GeminiSettingsController {

  private final GeminiSettingsService geminiSettingsService;

  /**
   * Retrieves the current Gemini API key configuration status and AI provider preference for the
   * authenticated user.
   *
   * <p>Extracts {@code user.userId()} from the security principal, delegates to {@code
   * geminiSettingsService.getKeyStatus}, and returns HTTP 200 OK with the status DTO.
   *
   * @param user authenticated user principal injected by Spring Security
   * @return HTTP 200 response containing the user's masked key status and provider preference
   */
  @GetMapping
  public ResponseEntity<GeminiKeyStatusDto> getKeyStatus(
      @AuthenticationPrincipal AuthenticatedUser user) {
    return ResponseEntity.ok(geminiSettingsService.getKeyStatus(user.userId()));
  }

  /**
   * Stores or updates the authenticated user's Gemini API key.
   *
   * <p>Passes {@code user.userId()} and {@code request.apiKey()} to {@code
   * geminiSettingsService.saveApiKey} and returns HTTP 200 OK with the updated status DTO.
   *
   * @param user authenticated user principal injected by Spring Security
   * @param request validated payload containing the Gemini API key to save
   * @return HTTP 200 response containing the updated key status
   */
  @PutMapping
  public ResponseEntity<GeminiKeyStatusDto> saveApiKey(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody SaveGeminiKeyRequest request) {
    return ResponseEntity.ok(geminiSettingsService.saveApiKey(user.userId(), request.apiKey()));
  }

  /**
   * Updates the authenticated user's preferred AI provider setting.
   *
   * <p>Passes {@code user.userId()} and {@code request.aiProviderPreference()} to {@code
   * geminiSettingsService.saveProviderPreference} and returns HTTP 200 OK with the updated status
   * DTO.
   *
   * @param user authenticated user principal injected by Spring Security
   * @param request validated payload specifying the desired AI provider preference
   * @return HTTP 200 response containing the updated AI settings status
   */
  @PutMapping("/provider")
  public ResponseEntity<GeminiKeyStatusDto> saveProviderPreference(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody UpdateAiProviderRequest request) {
    return ResponseEntity.ok(
        geminiSettingsService.saveProviderPreference(
            user.userId(), request.aiProviderPreference()));
  }

  /**
   * Deletes the authenticated user's stored Gemini API key.
   *
   * <p>Calls {@code geminiSettingsService.deleteApiKey(user.userId())} and returns an empty HTTP
   * 204 No Content response.
   *
   * @param user authenticated user principal injected by Spring Security
   * @return empty HTTP 204 No Content response
   */
  @DeleteMapping
  public ResponseEntity<Void> deleteApiKey(@AuthenticationPrincipal AuthenticatedUser user) {
    geminiSettingsService.deleteApiKey(user.userId());
    return ResponseEntity.noContent().build();
  }
}
