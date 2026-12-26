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

  public List<MaterialGroup> getMaterialsByCategory() {
    return MaterialGroupingSupport.groupByCategory(projectPlanBean.getProject());
  }

  public List<MaterialGroup> getMaterialsBySupplier() {
    return MaterialGroupingSupport.groupBySupplier(projectPlanBean.getProject());
  }

  public List<CuttingMaterialGroupView> getStockCuttingGroups() {
    return StockCuttingBarSupport.buildGroups(projectPlanBean.getProject());
  }

  public boolean isHasStockCuttingBars() {
    ProjectDetailDto project = projectPlanBean.getProject();
    return project != null && !project.stockCuttingBars().isEmpty();
  }

  public boolean isHasStructuralChecks() {
    ProjectDetailDto project = projectPlanBean.getProject();
    return project != null && !project.structuralChecks().isEmpty();
  }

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

  public String getStructuralChecksSummaryCssClass() {
    ProjectDetailDto project = projectPlanBean.getProject();
    if (project == null || project.structuralChecks().isEmpty()) {
      return "status-badge";
    }
    boolean hasAdvisory =
        project.structuralChecks().stream().anyMatch(c -> "ADVISORY".equals(c.status()));
    return hasAdvisory ? "status-badge status-advisory" : "status-badge status-pass";
  }

  public String formatStructuralSpan(double spanMeters) {
    return spanMeters <= CONTINUOUS_SPAN_EPSILON
        ? "Continuous"
        : String.format(Locale.ROOT, "%.2fm", spanMeters);
  }

  public String structuralUtilCssClass(int pct) {
    if (pct >= UTIL_HIGH_THRESHOLD) {
      return "util-high";
    }
    return pct >= UTIL_MID_THRESHOLD ? "util-mid" : "util-low";
  }
}
