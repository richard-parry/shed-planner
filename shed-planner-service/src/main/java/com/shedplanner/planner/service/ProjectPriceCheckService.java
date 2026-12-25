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

  @Transactional(readOnly = true)
  public Optional<ProjectPriceCheckDto> getPriceCheckForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    return priceCheckRepository.findByProjectIdAndOwnerId(projectId, ownerId).map(this::toDto);
  }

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

  @Transactional
  public void deletePriceCheckForUser(UUID projectId, String ownerId) {
    requireOwnedProject(projectId, ownerId);
    priceCheckRepository
        .findByProjectIdAndOwnerId(projectId, ownerId)
        .ifPresent(priceCheckRepository::delete);
  }

  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  private String resolveRegion(CheckPricesRequest request) {
    if (request == null || request.region() == null || request.region().isBlank()) {
      return DEFAULT_REGION;
    }
    return request.region().trim();
  }

  private String writeJson(Object value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to serialize price check results.", ex);
    }
  }

  private <T> List<T> readJsonList(String json, TypeReference<List<T>> typeRef) {
    try {
      return objectMapper.readValue(json, typeRef);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to read stored price check results.", ex);
    }
  }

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

  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }
}
