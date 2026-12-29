package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import com.shedplanner.jsf.web.ProjectComparisonSupport.ComparedProject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("projectsBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectsBean {

  private static final int MIN_COMPARE_PROJECTS = 2;
  private static final int MAX_COMPARE_PROJECTS = 3;
  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";

  private final PlannerServiceClient plannerServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private List<ProjectSummaryDto> projects = List.of();
  private List<ComparedProject> comparedProjects = List.of();

  @Getter @Setter private String selectedCompareIds = "";
  @Getter @Setter private String duplicateProjectId = "";

  /**
   * Returns an unmodifiable view of the authenticated user's project summaries.
   *
   * <p>Wraps the backing {@code projects} list with {@code Collections.unmodifiableList} so view
   * components cannot mutate bean state.
   *
   * @return unmodifiable list of project summaries
   */
  public List<ProjectSummaryDto> getProjects() {
    return Collections.unmodifiableList(projects);
  }

  /**
   * Returns an unmodifiable view of the side-by-side project comparison entries.
   *
   * <p>Wraps {@code comparedProjects} with {@code Collections.unmodifiableList}.
   *
   * @return unmodifiable list of compared projects
   */
  public List<ComparedProject> getComparedProjects() {
    return Collections.unmodifiableList(comparedProjects);
  }

  /**
   * Indicates whether a side-by-side comparison is currently active on the projects page.
   *
   * <p>Returns {@code !comparedProjects.isEmpty()}.
   *
   * @return {@code true} when compared projects have been loaded
   */
  public boolean isHasComparison() {
    return !comparedProjects.isEmpty();
  }

  /**
   * Initializes the projects overview page on view load by verifying login and loading projects.
   *
   * <p>Redirects to the login page when unauthenticated; otherwise calls {@code loadProjects()} and
   * returns {@code null} to remain on the current view.
   *
   * @return login redirect outcome if unauthenticated, or {@code null} to render the page
   */
  public String init() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    loadProjects();
    return null;
  }

  /**
   * Loads full details for 2 or 3 selected projects and builds the side-by-side comparison table.
   *
   * <p>Redirects to login if unauthenticated. Parses {@code selectedCompareIds} via {@code
   * ProjectComparisonSupport.parseSelectedIds}; if fewer than 2 or more than 3 IDs are selected,
   * clears {@code comparedProjects} and reports an error. Otherwise fetches each {@code
   * ProjectDetailDto} from {@code PlannerServiceClient.getProject}, builds comparison rows with
   * {@code ProjectComparisonSupport.buildComparison} (clearing and notifying on {@code
   * RemoteServiceException}), reloads the project list, and stays on the page.
   *
   * @return login redirect outcome if unauthenticated, or {@code null} to stay on the projects page
   */
  public String compareSelected() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    List<UUID> ids = ProjectComparisonSupport.parseSelectedIds(selectedCompareIds);
    if (ids.size() < MIN_COMPARE_PROJECTS || ids.size() > MAX_COMPARE_PROJECTS) {
      notifier.addError("Select 2 or 3 projects to compare");
      comparedProjects = List.of();
      loadProjects();
      return null;
    }
    try {
      List<ProjectDetailDto> details = new ArrayList<>(ids.size());
      for (UUID id : ids) {
        details.add(plannerServiceClient.getProject(userSession.getToken(), id));
      }
      comparedProjects = ProjectComparisonSupport.buildComparison(details);
    } catch (RemoteServiceException ex) {
      comparedProjects = List.of();
      notifier.addError(ex.getMessage());
    }
    loadProjects();
    return null;
  }

  /**
   * Clears the active project comparison selection and results.
   *
   * <p>Resets {@code selectedCompareIds} and {@code comparedProjects}, reloads the project list if
   * the user is logged in, and returns {@code null} to re-render the current view.
   *
   * @return {@code null} to stay on the current page
   */
  public String clearComparison() {
    selectedCompareIds = "";
    comparedProjects = List.of();
    if (userSession.isLoggedIn()) {
      loadProjects();
    }
    return null;
  }

  /**
   * Duplicates an existing project with a derived copy name and redirects to refresh the list.
   *
   * <p>Redirects to login if unauthenticated. Parses {@code duplicateProjectId} via {@code
   * parseUuidOrNull} (adding an error and reloading on invalid input), fetches the source {@code
   * ProjectDetailDto}, generates a copy name via {@code
   * ProjectComparisonSupport.buildDuplicateName}, defaults blank descriptions to {@code "Copy of
   * <name>"}, creates the new project via {@code PlannerServiceClient.createProject}, notifies the
   * user, and redirects to {@code /projects.xhtml}. On {@code RemoteServiceException}, reports the
   * error, reloads projects, and returns {@code null}.
   *
   * @return redirect to login or {@code /projects.xhtml}, or {@code null} if validation/creation
   *     fails
   */
  public String duplicateProject() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    UUID parsedId = parseUuidOrNull(duplicateProjectId);
    if (parsedId == null) {
      notifier.addError("Invalid project identifier");
      loadProjects();
      return null;
    }
    try {
      ProjectDetailDto original = plannerServiceClient.getProject(userSession.getToken(), parsedId);
      String copyName = ProjectComparisonSupport.buildDuplicateName(original.name());
      String copyDesc =
          original.description() == null || original.description().isBlank()
              ? "Copy of " + original.name()
              : original.description();
      plannerServiceClient.createProject(
          userSession.getToken(),
          new CreateProjectRequest(copyName, copyDesc, original.parameters()));
      notifier.addInfo("Duplicated project as \"" + copyName + "\"");
      return "/projects.xhtml?faces-redirect=true";
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      loadProjects();
      return null;
    }
  }

  /**
   * Checks whether a raw SVG thumbnail string contains valid SVG content.
   *
   * <p>Delegates to {@code SvgDataUriHelper.isSvgContent(svg)}.
   *
   * @param svg raw SVG markup string; may be {@code null}
   * @return {@code true} if {@code svg} is valid SVG content
   */
  public boolean hasSvg(String svg) {
    return SvgDataUriHelper.isSvgContent(svg);
  }

  /**
   * Converts a raw SVG thumbnail string into a data URI for display in JSF {@code <img>} tags.
   *
   * <p>Delegates to {@code SvgDataUriHelper.toDataUri(svg)}.
   *
   * @param svg raw SVG markup string; may be {@code null}
   * @return encoded SVG data URI, or {@code ""} when invalid or empty
   */
  public String toSvgDataUri(String svg) {
    return SvgDataUriHelper.toDataUri(svg);
  }

  /**
   * Fetches the authenticated user's project summaries from {@code PlannerServiceClient}.
   *
   * <p>Populates {@code projects} with the returned list, or resets it to an empty list and
   * displays an error message via {@code FacesNotifier} if a {@code RemoteServiceException} is
   * thrown.
   */
  private void loadProjects() {
    try {
      projects = plannerServiceClient.listProjects(userSession.getToken());
    } catch (RemoteServiceException ex) {
      projects = List.of();
      notifier.addError(ex.getMessage());
    }
  }

  /**
   * Parses a raw UUID string, returning {@code null} if blank or malformed.
   *
   * <p>Checks for {@code null} or blank input, trims whitespace, and delegates to {@code
   * UUID.fromString}, catching {@code IllegalArgumentException}.
   *
   * @param raw raw string candidate UUID
   * @return parsed {@code UUID}, or {@code null} if blank or invalid
   */
  private static UUID parseUuidOrNull(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(raw.trim());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
