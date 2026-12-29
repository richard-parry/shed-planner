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

  /**
   * Translates missing project or catalog entity exceptions into HTTP 404 Not Found responses.
   *
   * <p>Handles {@code ProjectNotFoundException} and {@code CatalogNotFoundException}, returning an
   * {@code ErrorResponse} with error code {@code "NOT_FOUND"} and the exception message.
   *
   * @param ex the thrown not-found exception
   * @return HTTP 404 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler({ProjectNotFoundException.class, CatalogNotFoundException.class})
  public ResponseEntity<ErrorResponse> handleNotFound(RuntimeException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ErrorResponse("NOT_FOUND", ex.getMessage()));
  }

  /**
   * Translates catalog uniqueness or state conflicts into HTTP 409 Conflict responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code "CONFLICT"}
   * and status 409.
   *
   * @param ex the thrown {@code CatalogConflictException}
   * @return HTTP 409 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(CatalogConflictException.class)
  public ResponseEntity<ErrorResponse> handleConflict(CatalogConflictException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ErrorResponse("CONFLICT", ex.getMessage()));
  }

  /**
   * Translates invalid argument errors into HTTP 400 Bad Request responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code
   * "BAD_REQUEST"} and status 400.
   *
   * @param ex the thrown {@code IllegalArgumentException}
   * @return HTTP 400 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("BAD_REQUEST", ex.getMessage()));
  }

  /**
   * Translates missing Gemini API key errors into HTTP 400 Bad Request responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code
   * "GEMINI_KEY_NOT_CONFIGURED"} and status 400 so clients can distinguish unconfigured keys from
   * generic validation errors.
   *
   * @param ex the thrown {@code GeminiKeyNotConfiguredException}
   * @return HTTP 400 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(GeminiKeyNotConfiguredException.class)
  public ResponseEntity<ErrorResponse> handleGeminiKeyMissing(GeminiKeyNotConfiguredException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("GEMINI_KEY_NOT_CONFIGURED", ex.getMessage()));
  }

  /**
   * Translates rejected Gemini API key errors into HTTP 400 Bad Request responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code
   * "GEMINI_KEY_INVALID"} and status 400.
   *
   * @param ex the thrown {@code GeminiInvalidKeyException}
   * @return HTTP 400 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(GeminiInvalidKeyException.class)
  public ResponseEntity<ErrorResponse> handleGeminiKeyInvalid(GeminiInvalidKeyException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("GEMINI_KEY_INVALID", ex.getMessage()));
  }

  /**
   * Translates upstream Gemini quota/rate-limit errors into HTTP 429 Too Many Requests responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code
   * "GEMINI_RATE_LIMITED"} and status 429.
   *
   * @param ex the thrown {@code GeminiRateLimitException}
   * @return HTTP 429 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(GeminiRateLimitException.class)
  public ResponseEntity<ErrorResponse> handleGeminiRateLimit(GeminiRateLimitException ex) {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .body(new ErrorResponse("GEMINI_RATE_LIMITED", ex.getMessage()));
  }

  /**
   * Translates upstream Gemini API communication failures into HTTP 502 Bad Gateway responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code
   * "GEMINI_API_ERROR"} and status 502.
   *
   * @param ex the thrown {@code GeminiIntegrationException}
   * @return HTTP 502 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(GeminiIntegrationException.class)
  public ResponseEntity<ErrorResponse> handleGeminiIntegration(GeminiIntegrationException ex) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ErrorResponse("GEMINI_API_ERROR", ex.getMessage()));
  }

  /**
   * Translates upstream local AI communication failures into HTTP 502 Bad Gateway responses.
   *
   * <p>Wraps {@code ex.getMessage()} in an {@code ErrorResponse} with error code {@code
   * "LOCALAI_API_ERROR"} and status 502.
   *
   * @param ex the thrown {@code LocalAiIntegrationException}
   * @return HTTP 502 response containing the {@code ErrorResponse} body
   */
  @ExceptionHandler(LocalAiIntegrationException.class)
  public ResponseEntity<ErrorResponse> handleLocalAiIntegration(LocalAiIntegrationException ex) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ErrorResponse("LOCALAI_API_ERROR", ex.getMessage()));
  }

  /**
   * Translates Bean Validation request-body failures into HTTP 400 Bad Request responses.
   *
   * <p>Streams all {@code FieldError} messages from {@code ex.getBindingResult()}, joins them with
   * {@code "; "}, and returns an {@code ErrorResponse} with error code {@code "VALIDATION_ERROR"}
   * and status 400.
   *
   * @param ex the thrown {@code MethodArgumentNotValidException}
   * @return HTTP 400 response containing the aggregated validation error message
   */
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
