package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.GeminiKeyStatusDto;
import com.shedplanner.planner.dto.SaveGeminiKeyRequest;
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

  @GetMapping
  public ResponseEntity<GeminiKeyStatusDto> getKeyStatus(
      @AuthenticationPrincipal AuthenticatedUser user) {
    return ResponseEntity.ok(geminiSettingsService.getKeyStatus(user.userId()));
  }

  @PutMapping
  public ResponseEntity<GeminiKeyStatusDto> saveApiKey(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody SaveGeminiKeyRequest request) {
    return ResponseEntity.ok(geminiSettingsService.saveApiKey(user.userId(), request.apiKey()));
  }

  @DeleteMapping
  public ResponseEntity<Void> deleteApiKey(@AuthenticationPrincipal AuthenticatedUser user) {
    geminiSettingsService.deleteApiKey(user.userId());
    return ResponseEntity.noContent().build();
  }
}
