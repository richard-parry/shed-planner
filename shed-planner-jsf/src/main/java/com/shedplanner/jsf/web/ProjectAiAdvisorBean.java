package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionRequest;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerRequest;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
import com.shedplanner.jsf.dto.WeekendScheduleRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectAiAdvisorBean")
@RequestScope
@RequiredArgsConstructor
@SuppressWarnings({
  "PMD.TooManyMethods",
  "PMD.CouplingBetweenObjects",
  "PMD.GodClass",
  "PMD.TooManyFields"
})
public class ProjectAiAdvisorBean {

  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";
  private static final String PROJECTS_REDIRECT = "/projects.xhtml?faces-redirect=true";
  private static final String INVALID_ID_MSG = "Invalid project identifier";
  private static final int CURRENCY_SCALE = 2;

  private static final List<SelectOption> GOAL_OPTIONS =
      List.of(
          new SelectOption("BALANCED", "Balanced (Cost & Durability)"),
          new SelectOption("LOWEST_COST", "Lowest Cost"),
          new SelectOption("DURABILITY", "Maximum Durability"),
          new SelectOption("LOW_MAINTENANCE", "Low Maintenance"));
  private static final List<SelectOption> SKILL_OPTIONS =
      List.of(
          new SelectOption("BEGINNER", "Beginner DIYer"),
          new SelectOption("INTERMEDIATE", "Intermediate DIYer"),
          new SelectOption("EXPERIENCED", "Experienced Builder"));
  private static final List<SelectOption> TOOL_OPTIONS =
      List.of(
          new SelectOption("HAND_TOOLS_ONLY", "Basic Hand Tools & Drill"),
          new SelectOption("STANDARD_DIY_POWER_TOOLS", "Standard DIY Power Tools"),
          new SelectOption("FULL_CARPENTRY_KIT", "Full Carpentry / Mitre Saw Kit"));

  private final ProjectAiAdvisorClient advisorClient;
  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;
  private final ProjectPlanBean projectPlanBean;

  @Setter private String projectId;
  @Getter @Setter private String substitutionGoal = "BALANCED";
  @Getter @Setter private String skillLevel = "INTERMEDIATE";
  @Getter @Setter private Integer buildersCount = 1;
  @Getter @Setter private Integer hoursPerWeekendDay = 6;
  @Getter @Setter private String toolLevel = "STANDARD_DIY_POWER_TOOLS";
  @Getter @Setter private String neighbourName = "";
  @Getter @Setter private String plannedStartNote = "";
  @Getter @Setter private String designAuditProviderOverride = "";
  @Getter @Setter private String substitutionsProviderOverride = "";
  @Getter @Setter private String scheduleProviderOverride = "";
  @Getter @Setter private String explainerProviderOverride = "";

  private GeminiKeyStatusDto keyStatus;
  private boolean auditLoaded;
  private Optional<DesignAuditReportDto> designAudit = Optional.empty();
  private boolean substitutionsLoaded;
  private Optional<MaterialSubstitutionReportDto> substitutions = Optional.empty();
  private boolean scheduleLoaded;
  private Optional<WeekendScheduleReportDto> weekendSchedule = Optional.empty();
  private boolean explainerLoaded;
  private Optional<PlanningExplainerReportDto> planningExplainer = Optional.empty();

  /**
   * Resolves the active project identifier for AI advisor bindings and actions.
   *
   * <p>Returns this bean's bound {@code projectId} when non-null and non-blank; otherwise falls
   * back to {@code ProjectPlanBean.getProjectId()}.
   *
   * @return active project identifier string, or {@code null} if neither source provides one
   */
  public String getProjectId() {
    return projectId != null && !projectId.isBlank() ? projectId : projectPlanBean.getProjectId();
  }

  public List<SelectOption> getGoalOptions() {
    return GOAL_OPTIONS;
  }

  public List<SelectOption> getSkillOptions() {
    return SKILL_OPTIONS;
  }

  public List<SelectOption> getToolOptions() {
    return TOOL_OPTIONS;
  }

  /**
   * Lazily fetches and caches the signed-in user's AI provider key status for the current request.
   *
   * <p>Returns {@code AiProviderUiSupport.EMPTY_STATUS} immediately when not logged in. Otherwise
   * queries {@code GeminiServiceClient.getKeyStatus(String)} once per request and falls back to
   * {@code EMPTY_STATUS} if a {@code RemoteServiceException} is thrown.
   *
   * @return cached or fallback {@code GeminiKeyStatusDto}
   */
  public GeminiKeyStatusDto getKeyStatus() {
    if (!userSession.isLoggedIn()) {
      return AiProviderUiSupport.EMPTY_STATUS;
    }
    if (keyStatus == null) {
      try {
        keyStatus = geminiServiceClient.getKeyStatus(userSession.getToken());
      } catch (RemoteServiceException ex) {
        keyStatus = AiProviderUiSupport.EMPTY_STATUS;
      }
    }
    return keyStatus;
  }

  /**
   * Reports whether any AI provider (cloud or local) is currently available to run advisor tools.
   *
   * <p>Delegates to {@code AiProviderUiSupport.isDualProviderAvailable(GeminiKeyStatusDto)} using
   * the request-cached {@code getKeyStatus()} state.
   *
   * @return {@code true} when at least one AI advisor provider is configured and ready
   */
  public boolean isAdvisorAvailable() {
    return AiProviderUiSupport.isDualProviderAvailable(getKeyStatus());
  }

  /**
   * Reports whether AI advisor requests are currently routed to a local AI provider.
   *
   * <p>Delegates to {@code AiProviderUiSupport.isUsingLocalAi(GeminiKeyStatusDto)} using {@code
   * getKeyStatus()}.
   *
   * @return {@code true} if local AI is active
   */
  public boolean isUsingLocalAi() {
    return AiProviderUiSupport.isUsingLocalAi(getKeyStatus());
  }

  /**
   * Reports whether the user can override the default AI provider on advisor sections.
   *
   * @return {@code true} when both a Gemini API key is configured and LocalAI fallback is enabled
   */
  public boolean isCanOverrideProvider() {
    return AiProviderUiSupport.canOverrideProvider(getKeyStatus());
  }

  /**
   * Returns provider override dropdown options shared across AI advisor cards.
   *
   * @return ordered list of provider override options
   */
  public List<AiProviderUiSupport.ProviderOverrideOption> getProviderOverrideOptions() {
    return AiProviderUiSupport.providerOverrideOptions(getKeyStatus());
  }

  /**
   * Returns the display label of the active AI text generation model for the advisor UI.
   *
   * <p>Delegates to {@code AiProviderUiSupport.activeTextModelLabel(GeminiKeyStatusDto)} using
   * {@code getKeyStatus()}.
   *
   * @return human-readable active model label
   */
  public String getActiveModelLabel() {
    return AiProviderUiSupport.activeTextModelLabel(getKeyStatus());
  }

  /**
   * Lazily loads and returns the saved AI design audit report for the current project.
   *
   * <p>On first invocation in the request ({@code !auditLoaded}), marks {@code auditLoaded = true}
   * and, if logged in with a valid project UUID, fetches the report via {@code
   * ProjectAiAdvisorClient.getDesignAudit(String, UUID)} wrapped in {@code safeGet}.
   *
   * @return saved {@code DesignAuditReportDto}, or {@code null} if unavailable or unauthenticated
   */
  public DesignAuditReportDto getDesignAudit() {
    if (!auditLoaded) {
      auditLoaded = true;
      UUID parsedId = parseId();
      if (userSession.isLoggedIn() && parsedId != null) {
        designAudit = safeGet(() -> advisorClient.getDesignAudit(userSession.getToken(), parsedId));
      }
    }
    return designAudit.orElse(null);
  }

  /**
   * Indicates whether a design audit report is available for rendering in the JSF view.
   *
   * <p>Evaluates {@code getDesignAudit() != null}, triggering lazy loading on first access.
   *
   * @return {@code true} if a design audit report exists
   */
  public boolean isHasDesignAudit() {
    return getDesignAudit() != null;
  }

  /**
   * Lazily loads and returns the saved material substitution report for the current project.
   *
   * <p>On first invocation in the request ({@code !substitutionsLoaded}), marks {@code
   * substitutionsLoaded = true} and, if logged in with a valid project UUID, queries {@code
   * ProjectAiAdvisorClient.getMaterialSubstitutions(String, UUID)} via {@code safeGet}.
   *
   * @return saved {@code MaterialSubstitutionReportDto}, or {@code null} if unavailable
   */
  public MaterialSubstitutionReportDto getSubstitutions() {
    if (!substitutionsLoaded) {
      substitutionsLoaded = true;
      UUID parsedId = parseId();
      if (userSession.isLoggedIn() && parsedId != null) {
        substitutions =
            safeGet(() -> advisorClient.getMaterialSubstitutions(userSession.getToken(), parsedId));
      }
    }
    return substitutions.orElse(null);
  }

  /**
   * Indicates whether a material substitution report is available for rendering in the JSF view.
   *
   * <p>Evaluates {@code getSubstitutions() != null}, triggering lazy loading on first access.
   *
   * @return {@code true} if a material substitution report exists
   */
  public boolean isHasSubstitutions() {
    return getSubstitutions() != null;
  }

  /**
   * Lazily loads and returns the saved weekend DIY build schedule report for the current project.
   *
   * <p>On first invocation in the request ({@code !scheduleLoaded}), marks {@code scheduleLoaded =
   * true} and, if logged in with a valid project UUID, queries {@code
   * ProjectAiAdvisorClient.getWeekendSchedule(String, UUID)} via {@code safeGet}.
   *
   * @return saved {@code WeekendScheduleReportDto}, or {@code null} if unavailable
   */
  public WeekendScheduleReportDto getWeekendSchedule() {
    if (!scheduleLoaded) {
      scheduleLoaded = true;
      UUID parsedId = parseId();
      if (userSession.isLoggedIn() && parsedId != null) {
        weekendSchedule =
            safeGet(() -> advisorClient.getWeekendSchedule(userSession.getToken(), parsedId));
      }
    }
    return weekendSchedule.orElse(null);
  }

  /**
   * Indicates whether a weekend build schedule report is available for rendering in the JSF view.
   *
   * <p>Evaluates {@code getWeekendSchedule() != null}, triggering lazy loading on first access.
   *
   * @return {@code true} if a weekend build schedule exists
   */
  public boolean isHasWeekendSchedule() {
    return getWeekendSchedule() != null;
  }

  /**
   * Lazily loads and returns the saved planning and structural explainer report for the project.
   *
   * <p>On first invocation in the request ({@code !explainerLoaded}), marks {@code explainerLoaded
   * = true} and, if logged in with a valid project UUID, queries {@code
   * ProjectAiAdvisorClient.getPlanningExplainer(String, UUID)} via {@code safeGet}.
   *
   * @return saved {@code PlanningExplainerReportDto}, or {@code null} if unavailable
   */
  public PlanningExplainerReportDto getPlanningExplainer() {
    if (!explainerLoaded) {
      explainerLoaded = true;
      UUID parsedId = parseId();
      if (userSession.isLoggedIn() && parsedId != null) {
        planningExplainer =
            safeGet(() -> advisorClient.getPlanningExplainer(userSession.getToken(), parsedId));
      }
    }
    return planningExplainer.orElse(null);
  }

  /**
   * Indicates whether a planning and structural explainer report is available for rendering.
   *
   * <p>Evaluates {@code getPlanningExplainer() != null}, triggering lazy loading on first access.
   *
   * @return {@code true} if a planning explainer report exists
   */
  public boolean isHasPlanningExplainer() {
    return getPlanningExplainer() != null;
  }

  /**
   * Formats a monetary delta in pounds sterling with an explicit {@code +} or {@code -} sign.
   *
   * <p>Returns {@code "£0.00"} when {@code value} is {@code null} or compares equal to zero after
   * scaling to 2 decimal places ({@code RoundingMode.HALF_UP}); otherwise formats positive amounts
   * as {@code "+£<amount>"} and negative amounts as {@code "-£<abs>"}.
   *
   * @param value cost difference to format, or {@code null}
   * @return signed GBP string such as {@code "+£12.50"}, {@code "-£5.00"}, or {@code "£0.00"}
   */
  public String formatSignedGbp(BigDecimal value) {
    if (value == null) {
      return "£0.00";
    }
    BigDecimal scaled = value.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);
    int cmp = scaled.compareTo(BigDecimal.ZERO);
    if (cmp > 0) {
      return "+£" + scaled.toPlainString();
    }
    if (cmp < 0) {
      return "-£" + scaled.abs().toPlainString();
    }
    return "£0.00";
  }

  /**
   * Maps a material substitution cost difference to a CSS class for visual emphasis in the JSF UI.
   *
   * <p>Returns {@code "price-diff-even"} when {@code value} is {@code null} or zero, {@code
   * "price-diff-up"} when positive, and {@code "price-diff-down"} when negative.
   *
   * @param value cost difference to classify, or {@code null}
   * @return CSS class name reflecting the sign of the price difference
   */
  public String deltaCssClass(BigDecimal value) {
    if (value == null) {
      return "price-diff-even";
    }
    int cmp = value.compareTo(BigDecimal.ZERO);
    if (cmp > 0) {
      return "price-diff-up";
    }
    if (cmp < 0) {
      return "price-diff-down";
    }
    return "price-diff-even";
  }

  /**
   * JSF action that runs a synchronous AI design audit and redirects back to the project plan.
   *
   * <p>Delegates to {@code executeAction}, invoking {@code ProjectAiAdvisorClient.runDesignAudit},
   * caching the optional report, marking {@code auditLoaded = true}, and showing {@code "Design
   * audit complete"}.
   *
   * @return JSF navigation outcome string
   */
  public String runDesignAudit() {
    return executeAction(
        id -> {
          DesignAuditReportDto report =
              designAuditProviderOverride == null || designAuditProviderOverride.isBlank()
                  ? advisorClient.runDesignAudit(userSession.getToken(), id)
                  : advisorClient.runDesignAudit(
                      userSession.getToken(), id, designAuditProviderOverride);
          designAudit = Optional.ofNullable(report);
          auditLoaded = true;
        },
        "Design audit complete");
  }

  /**
   * JSF action that deletes the saved AI design audit report and refreshes the project plan page.
   *
   * <p>Delegates to {@code executeAction}, invoking {@code
   * ProjectAiAdvisorClient.deleteDesignAudit}, resetting {@code designAudit} to {@code
   * Optional.empty()}, marking {@code auditLoaded = true}, and showing {@code "Design audit
   * cleared"}.
   *
   * @return JSF navigation outcome string
   */
  public String deleteDesignAudit() {
    return executeAction(
        id -> {
          advisorClient.deleteDesignAudit(userSession.getToken(), id);
          designAudit = Optional.empty();
          auditLoaded = true;
        },
        "Design audit cleared");
  }

  /**
   * JSF action that generates AI material substitution recommendations for the chosen goal.
   *
   * <p>Delegates to {@code executeAction}, builds a {@code MaterialSubstitutionRequest} from {@code
   * substitutionGoal}, calls {@code ProjectAiAdvisorClient.runMaterialSubstitutions}, caches the
   * result, sets {@code substitutionsLoaded = true}, and shows a completion info message.
   *
   * @return JSF navigation outcome string
   */
  public String runSubstitutions() {
    return executeAction(
        id -> {
          MaterialSubstitutionRequest req =
              new MaterialSubstitutionRequest(substitutionGoal, substitutionsProviderOverride);
          substitutions =
              Optional.ofNullable(
                  advisorClient.runMaterialSubstitutions(userSession.getToken(), id, req));
          substitutionsLoaded = true;
        },
        "Material substitution advice ready");
  }

  /**
   * JSF action that clears the saved material substitution report for the current project.
   *
   * <p>Delegates to {@code executeAction}, invokes {@code
   * ProjectAiAdvisorClient.deleteMaterialSubstitutions}, clears {@code substitutions}, sets {@code
   * substitutionsLoaded = true}, and posts a confirmation message.
   *
   * @return JSF navigation outcome string
   */
  public String deleteSubstitutions() {
    return executeAction(
        id -> {
          advisorClient.deleteMaterialSubstitutions(userSession.getToken(), id);
          substitutions = Optional.empty();
          substitutionsLoaded = true;
        },
        "Material substitution advice cleared");
  }

  /**
   * JSF action that generates a weekend DIY build schedule from the configured builder parameters.
   *
   * <p>Delegates to {@code executeAction}, constructs a {@code WeekendScheduleRequest} from {@code
   * skillLevel}, {@code buildersCount}, {@code hoursPerWeekendDay}, and {@code toolLevel}, invokes
   * {@code ProjectAiAdvisorClient.generateWeekendSchedule}, caches the result, sets {@code
   * scheduleLoaded = true}, and posts a completion notice.
   *
   * @return JSF navigation outcome string
   */
  public String generateSchedule() {
    return executeAction(
        id -> {
          WeekendScheduleRequest req =
              new WeekendScheduleRequest(
                  skillLevel,
                  buildersCount,
                  hoursPerWeekendDay,
                  toolLevel,
                  scheduleProviderOverride);
          weekendSchedule =
              Optional.ofNullable(
                  advisorClient.generateWeekendSchedule(userSession.getToken(), id, req));
          scheduleLoaded = true;
        },
        "Weekend build schedule generated");
  }

  /**
   * JSF action that deletes the saved weekend build schedule for the current project.
   *
   * <p>Delegates to {@code executeAction}, invokes {@code
   * ProjectAiAdvisorClient.deleteWeekendSchedule}, clears {@code weekendSchedule}, sets {@code
   * scheduleLoaded = true}, and posts a confirmation notice.
   *
   * @return JSF navigation outcome string
   */
  public String deleteSchedule() {
    return executeAction(
        id -> {
          advisorClient.deleteWeekendSchedule(userSession.getToken(), id);
          weekendSchedule = Optional.empty();
          scheduleLoaded = true;
        },
        "Weekend build schedule cleared");
  }

  /**
   * JSF action that generates a planning and structural explainer report for the current project.
   *
   * <p>Delegates to {@code executeAction}, builds a {@code PlanningExplainerRequest} from {@code
   * neighbourName} and {@code plannedStartNote}, calls {@code
   * ProjectAiAdvisorClient.generatePlanningExplainer}, caches the result, sets {@code
   * explainerLoaded = true}, and posts a completion notice.
   *
   * @return JSF navigation outcome string
   */
  public String generatePlanningExplainer() {
    return executeAction(
        id -> {
          PlanningExplainerRequest req =
              new PlanningExplainerRequest(
                  neighbourName, plannedStartNote, explainerProviderOverride);
          planningExplainer =
              Optional.ofNullable(
                  advisorClient.generatePlanningExplainer(userSession.getToken(), id, req));
          explainerLoaded = true;
        },
        "Planning & structural explainer generated");
  }

  /**
   * JSF action that deletes the saved planning and structural explainer report for the project.
   *
   * <p>Delegates to {@code executeAction}, invokes {@code
   * ProjectAiAdvisorClient.deletePlanningExplainer}, clears {@code planningExplainer}, sets {@code
   * explainerLoaded = true}, and posts a confirmation notice.
   *
   * @return JSF navigation outcome string
   */
  public String deletePlanningExplainer() {
    return executeAction(
        id -> {
          advisorClient.deletePlanningExplainer(userSession.getToken(), id);
          planningExplainer = Optional.empty();
          explainerLoaded = true;
        },
        "Planning & structural explainer cleared");
  }

  /**
   * Executes an AI advisor mutation action with authentication, project ID validation, and Faces
   * feedback.
   *
   * <p>Redirects to the login view when unauthenticated, or adds an error notice and redirects to
   * the projects list if {@code parseId()} is {@code null}. Otherwise runs {@code action}, displays
   * {@code successMessage} (or catches {@code RemoteServiceException} to display its error
   * message), and redirects to {@code /project-plan.xhtml?id=<parsedId>&faces-redirect=true}.
   *
   * @param action consumer executing the backend client call for the parsed project UUID
   * @param successMessage info notification shown upon completion
   * @return JSF navigation outcome string
   */
  private String executeAction(java.util.function.Consumer<UUID> action, String successMessage) {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = parseId();
    if (parsedId == null) {
      notifier.addError(INVALID_ID_MSG);
      return PROJECTS_REDIRECT;
    }
    try {
      action.accept(parsedId);
      notifier.addInfo(successMessage);
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
    }
    return "/project-plan.xhtml?id=" + parsedId + "&faces-redirect=true";
  }

  /**
   * Executes an optional-returning remote call and suppresses {@code RemoteServiceException}
   * failures.
   *
   * <p>Invokes {@code call.get()} and returns {@code Optional.empty()} if a {@code
   * RemoteServiceException} occurs so missing or temporarily unavailable reports do not break page
   * rendering.
   *
   * @param <T> report DTO type
   * @param call supplier invoking the remote advisor client
   * @return optional report returned by the client, or {@code Optional.empty()} on remote failure
   */
  private <T> Optional<T> safeGet(java.util.function.Supplier<Optional<T>> call) {
    try {
      return call.get();
    } catch (RemoteServiceException ex) {
      return Optional.empty();
    }
  }

  /**
   * Parses the current project identifier string into a {@code UUID}.
   *
   * <p>Passes {@code getProjectId()} to {@code VisualGallerySupport.parseProjectIdOrNull(String)},
   * returning {@code null} when absent or invalid.
   *
   * @return parsed project {@code UUID}, or {@code null} if missing or malformed
   */
  private UUID parseId() {
    return VisualGallerySupport.parseProjectIdOrNull(getProjectId());
  }

  public record SelectOption(String value, String label) {}
}
