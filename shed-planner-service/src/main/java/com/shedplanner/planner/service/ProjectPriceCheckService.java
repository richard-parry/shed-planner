package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.ProjectPriceCheck;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CheckPricesRequest;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import com.shedplanner.planner.dto.ProjectPriceCheckDto;
import com.shedplanner.planner.repository.ProjectPriceCheckRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.PriceCheckPromptSupport.GroundedPriceCheckResult;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectPriceCheckService {

  private static final Logger LOGGER = LoggerFactory.getLogger(ProjectPriceCheckService.class);
  private static final String DEFAULT_REGION = "UK";
  private static final TypeReference<List<MaterialPriceComparisonDto>> ITEMS_TYPE =
      new TypeReference<>() {};
  private static final TypeReference<List<PriceCitationDto>> SOURCES_TYPE =
      new TypeReference<>() {};
  private static final TypeReference<List<String>> QUERIES_TYPE = new TypeReference<>() {};

  private final ShedProjectRepository projectRepository;
  private final ProjectPriceCheckRepository priceCheckRepository;
  private final GeminiSettingsService geminiSettingsService;
  private final GeminiPriceCheckService geminiPriceCheckService;
  private final ObjectMapper objectMapper;

  /**
   * Retrieves the stored material price-check result for a user-owned project.
   *
   * <p>Verifies project ownership via {@link #requireOwnedProject(UUID, String)} and queries the
   * price-check repository inside a read-only transaction, mapping any existing entity to a DTO.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the authenticated project owner
   * @return an {@link Optional} containing the mapped {@link ProjectPriceCheckDto}, or empty if no
   *     price check has been saved for the project
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
  @Transactional(readOnly = true)
  public Optional<ProjectPriceCheckDto> getPriceCheckForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return priceCheckRepository.findByProjectIdAndOwnerId(projectId, ownerId).map(this::toDto);
  }

  /**
   * Executes a live UK material price check via Gemini grounded search and persists the result.
   *
   * <p>Validates ownership and ensures the project has at least one material, resolves the user's
   * decrypted Gemini API key and target region, calls {@code
   * GeminiPriceCheckService.checkMaterialPrices}, serializes item comparisons, citations, and
   * search queries to JSON, and upserts the {@link ProjectPriceCheck} record before returning its
   * DTO representation.
   *
   * @param projectId unique identifier of the project to price-check
   * @param ownerId identifier of the authenticated project owner
   * @param request optional price-check request supplying a region override
   * @return the persisted {@link ProjectPriceCheckDto} containing totals, line items, sources, and
   *     search queries
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   * @throws IllegalArgumentException if the project has no materials to price-check
   * @throws GeminiIntegrationException if JSON serialization of results fails
   */
  @Transactional
  public ProjectPriceCheckDto runPriceCheckForUser(
      UUID projectId, String ownerId, CheckPricesRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    if (project.getMaterials().isEmpty()) {
      throw new IllegalArgumentException("Project has no materials to price-check.");
    }
    String apiKey = geminiSettingsService.requireDecryptedApiKey(ownerId);
    String region = resolveRegion(request);
    String safeProjectId = sanitize(projectId.toString());
    LOGGER.info(
        "Running live UK material price check for project {} (region={})",
        safeProjectId,
        sanitize(region));

    GroundedPriceCheckResult result =
        geminiPriceCheckService.checkMaterialPrices(apiKey, project, region);
    String itemsJson = writeJson(result.items());
    String sourcesJson = writeJson(result.sources());
    String queriesJson = writeJson(result.searchQueries());
    Instant now = Instant.now();

    ProjectPriceCheck entity =
        priceCheckRepository
            .findByProjectIdAndOwnerId(project.getId(), ownerId)
            .orElseGet(() -> new ProjectPriceCheck(project.getId(), ownerId, region));
    entity.setRegion(region);
    entity.setModelName(result.modelName());
    entity.setSummary(result.summary());
    entity.setStaticTotalGbp(result.staticTotalGbp());
    entity.setLiveTotalGbp(result.liveTotalGbp());
    entity.setDifferenceGbp(result.differenceGbp());
    entity.setItemsJson(itemsJson);
    entity.setSourcesJson(sourcesJson);
    entity.setSearchQueriesJson(queriesJson);
    entity.setCheckedAt(now);
    ProjectPriceCheck saved = priceCheckRepository.save(entity);
    LOGGER.info(
        "Completed live UK material price check for project {} (model={}, items={}, sources={})",
        safeProjectId,
        sanitize(saved.getModelName()),
        result.items().size(),
        result.sources().size());
    return toDto(saved);
  }

  /**
   * Deletes any saved material price check for a user-owned project.
   *
   * <p>First validates ownership via {@link #requireOwnedProject(UUID, String)}, then looks up the
   * {@link ProjectPriceCheck} record by project and owner ID and deletes it if present.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the authenticated project owner
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
  @Transactional
  public void deletePriceCheckForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    priceCheckRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .ifPresent(priceCheckRepository::delete);
  }

  /**
   * Loads a {@link ShedProject} and verifies that it belongs to the given owner.
   *
   * <p>Queries {@code projectRepository.findByIdAndOwnerId} and throws {@link
   * ProjectNotFoundException} when no matching record exists.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the expected owner
   * @return the owned {@link ShedProject} entity
   * @throws ProjectNotFoundException if no project matches both {@code projectId} and {@code
   *     ownerId}
   */
  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  /**
   * Resolves the effective pricing region from the incoming request, falling back to {@code "UK"}.
   *
   * <p>Returns {@link #DEFAULT_REGION} when {@code request} or its region string is {@code null} or
   * blank; otherwise returns the trimmed region string.
   *
   * @param request optional price-check request payload
   * @return normalized non-blank region code or name
   */
  private String resolveRegion(CheckPricesRequest request) {
    if (request == null || request.region() == null || request.region().isBlank()) {
      return DEFAULT_REGION;
    }
    return request.region().trim();
  }

  /**
   * Serializes a price-check payload component into a JSON string for database persistence.
   *
   * <p>Delegates to Jackson {@link ObjectMapper#writeValueAsString(Object)} and wraps any {@link
   * JsonProcessingException} in {@link GeminiIntegrationException}.
   *
   * @param value object or collection to serialize as JSON
   * @return JSON string representation of {@code value}
   * @throws GeminiIntegrationException if Jackson serialization fails
   */
  private String writeJson(Object value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to serialize price check results.", ex);
    }
  }

  /**
   * Deserializes a stored JSON array string into a strongly typed {@link List}.
   *
   * <p>Uses Jackson {@link ObjectMapper#readValue(String, TypeReference)} with the provided type
   * reference and translates any {@link JsonProcessingException} into {@link
   * GeminiIntegrationException}.
   *
   * @param <T> element type of the deserialized list
   * @param json serialized JSON array string
   * @param typeRef Jackson {@link TypeReference} describing {@code List<T>}
   * @return deserialized list of elements of type {@code T}
   * @throws GeminiIntegrationException if JSON parsing fails
   */
  private <T> List<T> readJsonList(String json, TypeReference<List<T>> typeRef) {
    try {
      return objectMapper.readValue(json, typeRef);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to read stored price check results.", ex);
    }
  }

  /**
   * Maps a persisted {@link ProjectPriceCheck} entity to its API-facing {@link
   * ProjectPriceCheckDto}.
   *
   * <p>Copies scalar metadata, totals, and timestamp fields and deserializes {@code itemsJson},
   * {@code sourcesJson}, and {@code searchQueriesJson} via {@link #readJsonList(String,
   * TypeReference)}.
   *
   * @param entity persisted price-check entity
   * @return populated {@link ProjectPriceCheckDto}
   * @throws GeminiIntegrationException if any stored JSON field cannot be parsed
   */
  private ProjectPriceCheckDto toDto(ProjectPriceCheck entity) {
    return new ProjectPriceCheckDto(
        entity.getProjectId(),
        entity.getRegion(),
        entity.getModelName(),
        entity.getSummary(),
        entity.getStaticTotalGbp(),
        entity.getLiveTotalGbp(),
        entity.getDifferenceGbp(),
        entity.getCheckedAt(),
        readJsonList(entity.getItemsJson(), ITEMS_TYPE),
        readJsonList(entity.getSourcesJson(), SOURCES_TYPE),
        readJsonList(entity.getSearchQueriesJson(), QUERIES_TYPE));
  }

  /**
   * Neutralizes CR and LF characters in log-bound strings to prevent log injection.
   *
   * <p>Replaces both {@code "\r"} and {@code "\n"} occurrences with single spaces.
   *
   * @param value raw string value to sanitize
   * @return single-line string safe for structured logging
   */
  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
