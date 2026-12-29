package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;

/** Aggregates all optional generated AI sections embedded into project plan PDF exports. */
record ProjectPlanAiSections(
    ProjectVisualDto visual,
    DesignAuditReportDto designAudit,
    ProjectPriceCheckDto priceCheck,
    MaterialSubstitutionReportDto substitutions,
    PlanningExplainerReportDto planningExplainer,
    WeekendScheduleReportDto weekendSchedule,
    ProjectCoachConversationDto coachConversation) {

  static ProjectPlanAiSections empty() {
    return new ProjectPlanAiSections(null, null, null, null, null, null, null);
  }

  static ProjectPlanAiSections withVisualOnly(ProjectVisualDto visual) {
    return new ProjectPlanAiSections(visual, null, null, null, null, null, null);
  }
}
