package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.ErrorResponse;
import com.shedplanner.planner.service.CatalogConflictException;
import com.shedplanner.planner.service.CatalogNotFoundException;
import com.shedplanner.planner.service.GeminiIntegrationException;
import com.shedplanner.planner.service.GeminiInvalidKeyException;
import com.shedplanner.planner.service.GeminiKeyNotConfiguredException;
import com.shedplanner.planner.service.GeminiRateLimitException;
import com.shedplanner.planner.service.LocalAiIntegrationException;
import com.shedplanner.planner.service.ProjectNotFoundException;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler({ProjectNotFoundException.class, CatalogNotFoundException.class})
  public ResponseEntity<ErrorResponse> handleNotFound(RuntimeException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ErrorResponse("NOT_FOUND", ex.getMessage()));
  }

  @ExceptionHandler(CatalogConflictException.class)
  public ResponseEntity<ErrorResponse> handleConflict(CatalogConflictException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ErrorResponse("CONFLICT", ex.getMessage()));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("BAD_REQUEST", ex.getMessage()));
  }

  @ExceptionHandler(GeminiKeyNotConfiguredException.class)
  public ResponseEntity<ErrorResponse> handleGeminiKeyMissing(GeminiKeyNotConfiguredException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("GEMINI_KEY_NOT_CONFIGURED", ex.getMessage()));
  }

  @ExceptionHandler(GeminiInvalidKeyException.class)
  public ResponseEntity<ErrorResponse> handleGeminiKeyInvalid(GeminiInvalidKeyException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("GEMINI_KEY_INVALID", ex.getMessage()));
  }

  @ExceptionHandler(GeminiRateLimitException.class)
  public ResponseEntity<ErrorResponse> handleGeminiRateLimit(GeminiRateLimitException ex) {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .body(new ErrorResponse("GEMINI_RATE_LIMITED", ex.getMessage()));
  }

  @ExceptionHandler(GeminiIntegrationException.class)
  public ResponseEntity<ErrorResponse> handleGeminiIntegration(GeminiIntegrationException ex) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ErrorResponse("GEMINI_API_ERROR", ex.getMessage()));
  }

  @ExceptionHandler(LocalAiIntegrationException.class)
  public ResponseEntity<ErrorResponse> handleLocalAiIntegration(LocalAiIntegrationException ex) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ErrorResponse("LOCALAI_API_ERROR", ex.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
    String message =
        ex.getBindingResult().getFieldErrors().stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.joining("; "));
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("VALIDATION_ERROR", message));
  }
}
