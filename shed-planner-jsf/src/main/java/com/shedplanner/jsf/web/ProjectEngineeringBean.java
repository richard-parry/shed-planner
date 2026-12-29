package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StructuralCheckDto;
import com.shedplanner.jsf.web.MaterialGroupingSupport.MaterialGroup;
import com.shedplanner.jsf.web.StockCuttingBarSupport.CuttingMaterialGroupView;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/** Exposes grouped shopping lists, stock-cutting bar models, and structural span screening. */
@Component("projectEngineeringBean")
@RequestScope
@RequiredArgsConstructor
public class ProjectEngineeringBean {

  private static final double CONTINUOUS_SPAN_EPSILON = 0.001;
  private static final int UTIL_HIGH_THRESHOLD = 90;
  private static final int UTIL_MID_THRESHOLD = 75;

  private final ProjectPlanBean projectPlanBean;

  /**
   * Returns the project's materials grouped by material category. Used by the shopping list view
   * when the user selects category-based grouping.
   *
   * <p>Delegates to {@code MaterialGroupingSupport.groupByCategory} with the currently loaded
   * project from {@code projectPlanBean}.
   *
   * @return list of {@code MaterialGroup} views organized by category
   */
  public List<MaterialGroup> getMaterialsByCategory() {
    return MaterialGroupingSupport.groupByCategory(projectPlanBean.getProject());
  }

  /**
   * Returns the project's materials grouped by suggested supplier. Used by the shopping list view
   * when the user sorts or shops by supplier.
   *
   * <p>Delegates to {@code MaterialGroupingSupport.groupBySupplier} with the currently loaded
   * project from {@code projectPlanBean}.
   *
   * @return list of {@code MaterialGroup} views organized by supplier
   */
  public List<MaterialGroup> getMaterialsBySupplier() {
    return MaterialGroupingSupport.groupBySupplier(projectPlanBean.getProject());
  }

  /**
   * Builds grouped stock-cutting bar optimization views for the current project. Used by the
   * cut-list optimization section of the project plan page.
   *
   * <p>Delegates to {@code StockCuttingBarSupport.buildGroups} using the current project from
   * {@code projectPlanBean}.
   *
   * @return list of {@code CuttingMaterialGroupView} models for rendering cutting layouts
   */
  public List<CuttingMaterialGroupView> getStockCuttingGroups() {
    return StockCuttingBarSupport.buildGroups(projectPlanBean.getProject());
  }

  /**
   * Indicates whether the current project includes stock-cutting bar data. Used to conditionally
   * render the stock-cutting optimization panel.
   *
   * <p>Fetches {@code projectPlanBean.getProject()} and checks that it is non-null with a non-empty
   * {@code stockCuttingBars()} list.
   *
   * @return {@code true} if stock-cutting bars are present on the project
   */
  public boolean isHasStockCuttingBars() {
    ProjectDetailDto project = projectPlanBean.getProject();
    return project != null && !project.stockCuttingBars().isEmpty();
  }

  /**
   * Indicates whether the current project includes structural screening check results. Used to
   * toggle visibility of the structural engineering tab or panel.
   *
   * <p>Fetches {@code projectPlanBean.getProject()} and checks that it is non-null with a non-empty
   * {@code structuralChecks()} list.
   *
   * @return {@code true} if structural checks are present on the project
   */
  public boolean isHasStructuralChecks() {
    ProjectDetailDto project = projectPlanBean.getProject();
    return project != null && !project.structuralChecks().isEmpty();
  }

  /**
   * Builds a summary label describing the overall structural screening status. Used in the
   * structural summary pill on the project plan view.
   *
   * <p>Returns an empty string when no project or structural checks are present; otherwise counts
   * checks with status {@code "ADVISORY"}, returning {@code "All <n> checks passed"} when none are
   * advisory or singular/plural {@code "<count> advisory check(s)"} otherwise.
   *
   * @return human-readable summary label, or {@code ""} if no checks exist
   */
  public String getStructuralChecksSummaryLabel() {
    ProjectDetailDto project = projectPlanBean.getProject();
    if (project == null || project.structuralChecks().isEmpty()) {
      return "";
    }
    List<StructuralCheckDto> checks = project.structuralChecks();
    long advisoryCount = checks.stream().filter(c -> "ADVISORY".equals(c.status())).count();
    if (advisoryCount == 0) {
      return "All " + checks.size() + " checks passed";
    }
    return advisoryCount + (advisoryCount == 1 ? " advisory check" : " advisory checks");
  }

  /**
   * Returns the CSS class string for the structural checks summary badge. Used to style the
   * structural status pill as passing, advisory, or neutral.
   *
   * <p>Returns {@code "status-badge"} when no structural checks exist, {@code "status-badge
   * status-advisory"} if any check has status {@code "ADVISORY"}, or {@code "status-badge
   * status-pass"} when all checks pass.
   *
   * @return CSS class string for the structural summary badge
   */
  public String getStructuralChecksSummaryCssClass() {
    ProjectDetailDto project = projectPlanBean.getProject();
    if (project == null || project.structuralChecks().isEmpty()) {
      return "status-badge";
    }
    boolean hasAdvisory =
        project.structuralChecks().stream().anyMatch(c -> "ADVISORY".equals(c.status()));
    return hasAdvisory ? "status-badge status-advisory" : "status-badge status-pass";
  }

  /**
   * Formats a structural span measurement in meters for display in engineering check tables. Used
   * to distinguish continuous members from discrete clear spans.
   *
   * <p>Returns {@code "Continuous"} when {@code spanMeters <= CONTINUOUS_SPAN_EPSILON} ({@code
   * 0.001}); otherwise formats the value to two decimal places with an {@code "m"} suffix using
   * {@link Locale#ROOT}.
   *
   * @param spanMeters span length in meters
   * @return {@code "Continuous"} or a formatted span string such as {@code "2.40m"}
   */
  public String formatStructuralSpan(double spanMeters) {
    return spanMeters <= CONTINUOUS_SPAN_EPSILON
        ? "Continuous"
        : String.format(Locale.ROOT, "%.2fm", spanMeters);
  }

  /**
   * Maps a structural utilization percentage to a CSS severity class. Used to color-code
   * utilization progress bars and values in the structural screening table.
   *
   * <p>Returns {@code "util-high"} when {@code pct >= UTIL_HIGH_THRESHOLD} (90), {@code "util-mid"}
   * when {@code pct >= UTIL_MID_THRESHOLD} (75), and {@code "util-low"} otherwise.
   *
   * @param pct structural utilization percentage
   * @return CSS class name ({@code "util-high"}, {@code "util-mid"}, or {@code "util-low"})
   */
  public String structuralUtilCssClass(int pct) {
    if (pct >= UTIL_HIGH_THRESHOLD) {
      return "util-high";
    }
    return pct >= UTIL_MID_THRESHOLD ? "util-mid" : "util-low";
  }
}
