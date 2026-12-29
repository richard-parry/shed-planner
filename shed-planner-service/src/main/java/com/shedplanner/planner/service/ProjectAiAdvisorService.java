package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.ProjectAiReport;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.DesignAuditReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionRequest;
import com.shedplanner.planner.dto.PlanningExplainerReportDto;
import com.shedplanner.planner.dto.PlanningExplainerRequest;
import com.shedplanner.planner.dto.WeekendScheduleReportDto;
import com.shedplanner.planner.dto.WeekendScheduleRequest;
import com.shedplanner.planner.repository.ProjectAiReportRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import com.shedplanner.planner.service.AiTextRouterService.AiJsonResult;
import com.shedplanner.planner.service.WeekendSchedulePromptSupport.NormalizedScheduleInputs;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dual-provider (Gemini + LocalAI) AI advisory report service for shed projects. */
@Service
@RequiredArgsConstructor
@SuppressWarnings({"PMD.CouplingBetweenObjects", "PMD.TooManyMethods"})
public class ProjectAiAdvisorService {

  public static final String REPORT_DESIGN_AUDIT = "DESIGN_AUDIT";
  public static final String REPORT_MATERIAL_SUBSTITUTIONS = "MATERIAL_SUBSTITUTIONS";
  public static final String REPORT_WEEKEND_SCHEDULE = "WEEKEND_SCHEDULE";
  public static final String REPORT_PLANNING_EXPLAINER = "PLANNING_EXPLAINER";

  private final ShedProjectRepository projectRepository;
  private final ProjectAiReportRepository reportRepository;
  private final CatalogService catalogService;
  private final AiTextRouterService aiTextRouterService;
  private final ObjectMapper objectMapper;

  /**
   * Retrieves the persisted AI design audit report for a user-owned shed project.
   *
   * <p>Delegates to {@code findReport} inside a read-only transaction using {@code
   * REPORT_DESIGN_AUDIT}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @return optional stored {@code DesignAuditReportDto}, or empty if none has been generated
   */
  @Transactional(readOnly = true)
  public Optional<DesignAuditReportDto> getDesignAudit(UUID projectId, String ownerId) {
    return findReport(projectId, ownerId, REPORT_DESIGN_AUDIT, DesignAuditReportDto.class);
  }

  /**
   * Generates a new AI design audit report for a user-owned shed project, persists it, and returns
   * the resulting report.
   *
   * <p>Verifies ownership via {@code requireOwnedProject}, routes prompts and schema from {@code
   * DesignAuditPromptSupport} through {@code aiTextRouterService.generateJson}, parses the response
   * into a {@code DesignAuditReportDto}, and stores it via {@code saveReport}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @return newly generated and persisted {@code DesignAuditReportDto}
   */
  @Transactional
  public DesignAuditReportDto runDesignAudit(UUID projectId, String ownerId) {
    return runDesignAudit(projectId, ownerId, null);
  }

  /**
   * Generates a new AI design audit report for a user-owned shed project using an optional
   * per-request AI provider override.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param providerOverride optional provider override ({@code GEMINI}, {@code LOCALAI}, or {@code
   *     AUTO})
   * @return newly generated and persisted {@code DesignAuditReportDto}
   */
  @Transactional
  public DesignAuditReportDto runDesignAudit(
      UUID projectId, String ownerId, String providerOverride) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    AiJsonResult result =
        executeRouter(
            ownerId,
            DesignAuditPromptSupport.buildSystemInstruction(),
            DesignAuditPromptSupport.buildUserPrompt(project),
            DesignAuditPromptSupport.buildResponseSchema(),
            DesignAuditPromptSupport.OPERATION_NAME,
            providerOverride);
    Instant now = Instant.now();
    DesignAuditReportDto dto =
        DesignAuditPromptSupport.parseReport(
            projectId, result.providerName(), result.modelName(), now, result.root());
    saveReport(projectId, ownerId, REPORT_DESIGN_AUDIT, result, dto, now);
    return dto;
  }

  /**
   * Deletes any persisted AI design audit report for the specified user-owned shed project.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   */
  @Transactional
  public void deleteDesignAudit(UUID projectId, String ownerId) {
    deleteReport(projectId, ownerId, REPORT_DESIGN_AUDIT);
  }

  /**
   * Retrieves the persisted AI material substitution report for a user-owned shed project.
   *
   * <p>Delegates to {@code findReport} inside a read-only transaction using {@code
   * REPORT_MATERIAL_SUBSTITUTIONS}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @return optional stored {@code MaterialSubstitutionReportDto}, or empty if none exists
   */
  @Transactional(readOnly = true)
  public Optional<MaterialSubstitutionReportDto> getMaterialSubstitutions(
      UUID projectId, String ownerId) {
    return findReport(
        projectId, ownerId, REPORT_MATERIAL_SUBSTITUTIONS, MaterialSubstitutionReportDto.class);
  }

  /**
   * Generates and persists AI material substitution recommendations for a user-owned shed project.
   *
   * <p>Validates ownership via {@code requireOwnedProject}, rejects projects with no materials,
   * normalizes the optimization goal and calculates the current material cost via {@code
   * MaterialSubstitutionPromptSupport}, loads catalog options from {@code
   * catalogService.listMaterials()}, invokes {@code aiTextRouterService.generateJson}, parses the
   * report DTO, and saves it via {@code saveReport}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param request optional request specifying the substitution optimization goal; may be {@code
   *     null}
   * @return newly generated and persisted {@code MaterialSubstitutionReportDto}
   * @throws IllegalArgumentException if the project has no materials to analyze
   */
  @Transactional
  public MaterialSubstitutionReportDto runMaterialSubstitutions(
      UUID projectId, String ownerId, MaterialSubstitutionRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    if (project.getMaterials().isEmpty()) {
      throw new IllegalArgumentException("Project has no materials to analyze.");
    }
    String goal =
        MaterialSubstitutionPromptSupport.normalizeGoal(request == null ? null : request.goal());
    List<CatalogMaterialDto> catalogMaterials = catalogService.listMaterials();
    BigDecimal currentTotal =
        MaterialSubstitutionPromptSupport.calculateCurrentTotal(project.getMaterials());
    AiJsonResult result =
        executeRouter(
            ownerId,
            MaterialSubstitutionPromptSupport.buildSystemInstruction(),
            MaterialSubstitutionPromptSupport.buildUserPrompt(project, goal, catalogMaterials),
            MaterialSubstitutionPromptSupport.buildResponseSchema(),
            MaterialSubstitutionPromptSupport.OPERATION_NAME,
            request == null ? null : request.providerOverride());
    Instant now = Instant.now();
    MaterialSubstitutionReportDto dto =
        MaterialSubstitutionPromptSupport.parseReport(
            projectId,
            goal,
            result.providerName(),
            result.modelName(),
            now,
            currentTotal,
            result.root());
    saveReport(projectId, ownerId, REPORT_MATERIAL_SUBSTITUTIONS, result, dto, now);
    return dto;
  }

  /**
   * Deletes any persisted AI material substitution report for the specified user-owned project.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   */
  @Transactional
  public void deleteMaterialSubstitutions(UUID projectId, String ownerId) {
    deleteReport(projectId, ownerId, REPORT_MATERIAL_SUBSTITUTIONS);
  }

  /**
   * Retrieves the persisted AI weekend build schedule report for a user-owned shed project.
   *
   * <p>Delegates to {@code findReport} inside a read-only transaction using {@code
   * REPORT_WEEKEND_SCHEDULE}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @return optional stored {@code WeekendScheduleReportDto}, or empty if none has been generated
   */
  @Transactional(readOnly = true)
  public Optional<WeekendScheduleReportDto> getWeekendSchedule(UUID projectId, String ownerId) {
    return findReport(projectId, ownerId, REPORT_WEEKEND_SCHEDULE, WeekendScheduleReportDto.class);
  }

  /**
   * Generates and persists an AI weekend-by-weekend DIY build schedule for a user-owned project.
   *
   * <p>Verifies ownership via {@code requireOwnedProject}, normalizes helper count and session
   * preferences via {@code WeekendSchedulePromptSupport.normalize}, calls {@code
   * aiTextRouterService.generateJson}, parses the response into a {@code WeekendScheduleReportDto},
   * and persists it via {@code saveReport}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param request optional schedule preferences (such as crew size or hours per weekend); may be
   *     {@code null}
   * @return newly generated and persisted {@code WeekendScheduleReportDto}
   */
  @Transactional
  public WeekendScheduleReportDto generateWeekendSchedule(
      UUID projectId, String ownerId, WeekendScheduleRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    NormalizedScheduleInputs inputs = WeekendSchedulePromptSupport.normalize(request);
    AiJsonResult result =
        executeRouter(
            ownerId,
            WeekendSchedulePromptSupport.buildSystemInstruction(),
            WeekendSchedulePromptSupport.buildUserPrompt(project, inputs),
            WeekendSchedulePromptSupport.buildResponseSchema(),
            WeekendSchedulePromptSupport.OPERATION_NAME,
            request == null ? null : request.providerOverride());
    Instant now = Instant.now();
    WeekendScheduleReportDto dto =
        WeekendSchedulePromptSupport.parseReport(
            projectId, inputs, result.providerName(), result.modelName(), now, result.root());
    saveReport(projectId, ownerId, REPORT_WEEKEND_SCHEDULE, result, dto, now);
    return dto;
  }

  /**
   * Deletes any persisted AI weekend build schedule report for the specified user-owned project.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   */
  @Transactional
  public void deleteWeekendSchedule(UUID projectId, String ownerId) {
    deleteReport(projectId, ownerId, REPORT_WEEKEND_SCHEDULE);
  }

  /**
   * Retrieves the persisted AI plain-English planning and structural explainer report for a
   * user-owned shed project.
   *
   * <p>Delegates to {@code findReport} inside a read-only transaction using {@code
   * REPORT_PLANNING_EXPLAINER}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @return optional stored {@code PlanningExplainerReportDto}, or empty if none exists
   */
  @Transactional(readOnly = true)
  public Optional<PlanningExplainerReportDto> getPlanningExplainer(UUID projectId, String ownerId) {
    return findReport(
        projectId, ownerId, REPORT_PLANNING_EXPLAINER, PlanningExplainerReportDto.class);
  }

  /**
   * Generates and persists a plain-English UK planning and structural explainer report for a
   * user-owned shed project.
   *
   * <p>Verifies ownership via {@code requireOwnedProject}, delegates prompt/schema construction and
   * response parsing to {@code PlanningExplainerPromptSupport}, calls {@code
   * aiTextRouterService.generateJson}, and saves the resulting {@code PlanningExplainerReportDto}
   * via {@code saveReport}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param request optional customization inputs such as neighbour greeting name and planned start
   *     note; may be {@code null}
   * @return newly generated and persisted {@code PlanningExplainerReportDto}
   */
  @Transactional
  public PlanningExplainerReportDto generatePlanningExplainer(
      UUID projectId, String ownerId, PlanningExplainerRequest request) {
    ShedProject project = requireOwnedProject(projectId, ownerId);
    AiJsonResult result =
        executeRouter(
            ownerId,
            PlanningExplainerPromptSupport.buildSystemInstruction(),
            PlanningExplainerPromptSupport.buildUserPrompt(project, request),
            PlanningExplainerPromptSupport.buildResponseSchema(),
            PlanningExplainerPromptSupport.OPERATION_NAME,
            request == null ? null : request.providerOverride());
    Instant now = Instant.now();
    PlanningExplainerReportDto dto =
        PlanningExplainerPromptSupport.parseReport(
            projectId, result.providerName(), result.modelName(), now, result.root());
    saveReport(projectId, ownerId, REPORT_PLANNING_EXPLAINER, result, dto, now);
    return dto;
  }

  /**
   * Deletes any persisted AI planning explainer report for the specified user-owned shed project.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   */
  @Transactional
  public void deletePlanningExplainer(UUID projectId, String ownerId) {
    deleteReport(projectId, ownerId, REPORT_PLANNING_EXPLAINER);
  }

  /**
   * Loads and deserializes a stored AI advisor report of the given type after verifying project
   * ownership.
   *
   * @param <T> target report DTO type
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param reportType discriminator identifying the advisor report type
   * @param dtoClass target DTO class for JSON deserialization
   * @return optional deserialized report DTO, or empty if no record is stored
   */
  private <T> Optional<T> findReport(
      UUID projectId, String ownerId, String reportType, Class<T> dtoClass) {
    requireOwnedProject(projectId, ownerId);
    return reportRepository
        .findByProjectIdAndOwnerIdAndReportType(projectId, ownerId, reportType)
        .map(entity -> readJson(entity.getPayloadJson(), dtoClass));
  }

  /**
   * Persists a generated AI advisor report, updating an existing record for the same project,
   * owner, and report type or inserting a new one.
   *
   * <p>Serializes {@code dto} via {@code writeJson}, looks up an existing {@code ProjectAiReport}
   * to refresh provider, model, payload JSON, and generation timestamp in place (or creates a new
   * entity when absent), and saves it via {@code reportRepository.save}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param reportType discriminator identifying the advisor report type
   * @param aiResult provider metadata result returned by {@code aiTextRouterService}
   * @param dto report DTO to serialize and persist
   * @param generatedAt timestamp when the report was generated
   */
  private void saveReport(
      UUID projectId,
      String ownerId,
      String reportType,
      AiJsonResult aiResult,
      Object dto,
      Instant generatedAt) {
    String json = writeJson(dto);
    ProjectAiReport report =
        reportRepository
            .findByProjectIdAndOwnerIdAndReportType(projectId, ownerId, reportType)
            .map(
                existing -> {
                  existing.setProviderName(aiResult.providerName());
                  existing.setModelName(aiResult.modelName());
                  existing.setPayloadJson(json);
                  existing.setGeneratedAt(generatedAt);
                  return existing;
                })
            .orElseGet(
                () ->
                    new ProjectAiReport(
                        projectId,
                        ownerId,
                        reportType,
                        aiResult.providerName(),
                        aiResult.modelName(),
                        json,
                        generatedAt));
    reportRepository.save(report);
  }

  /**
   * Deletes a stored AI advisor report of the given type after verifying project ownership.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the authenticated project owner
   * @param reportType discriminator identifying the advisor report type
   */
  private void deleteReport(UUID projectId, String ownerId, String reportType) {
    requireOwnedProject(projectId, ownerId);
    reportRepository.deleteByProjectIdAndOwnerIdAndReportType(projectId, ownerId, reportType);
  }

  /**
   * Fetches a shed project owned by {@code ownerId} or throws {@code ProjectNotFoundException}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the expected project owner
   * @return matching {@code ShedProject} entity
   * @throws ProjectNotFoundException if no project matches {@code projectId} and {@code ownerId}
   */
  @SuppressWarnings("PMD.ExcessiveParameterList")
  private AiJsonResult executeRouter(
      String ownerId,
      String systemInstruction,
      String userPrompt,
      java.util.Map<String, Object> schema,
      String operationName,
      String providerOverride) {
    return providerOverride == null || providerOverride.isBlank()
        ? aiTextRouterService.generateJson(
            ownerId, systemInstruction, userPrompt, schema, operationName)
        : aiTextRouterService.generateJson(
            ownerId, systemInstruction, userPrompt, schema, operationName, providerOverride);
  }

  private ShedProject requireOwnedProject(UUID projectId, String ownerId) {
    return projectRepository
        .findByIdAndOwnerId(projectId, ownerId)
        .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
  }

  /**
   * Serializes an AI advisor report DTO into JSON using {@code objectMapper}.
   *
   * @param dto report DTO instance to serialize
   * @return JSON string representation of {@code dto}
   * @throws IllegalStateException if Jackson fails to serialize {@code dto}
   */
  private String writeJson(Object dto) {
    try {
      return objectMapper.writeValueAsString(dto);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Unable to serialize AI advisor report.", ex);
    }
  }

  /**
   * Deserializes a stored AI advisor report JSON payload into the requested DTO class.
   *
   * @param <T> target report DTO type
   * @param json stored JSON payload string
   * @param dtoClass target DTO class
   * @return deserialized report DTO instance
   * @throws IllegalStateException if Jackson fails to deserialize {@code json}
   */
  private <T> T readJson(String json, Class<T> dtoClass) {
    try {
      return objectMapper.readValue(json, dtoClass);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Unable to deserialize stored AI advisor report.", ex);
    }
  }
}
