package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.P_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TBODY_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TBODY_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendHeaderRow;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendTd;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;

import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Builds strictly escaped XHTML suitable for server-side PDF rendering via OpenHTMLtoPDF. */
@Component
public class ProjectPlanPdfHtmlBuilder {

  private static final String CSS_RESOURCE_PATH = "/pdf/plan-pdf.css";
  private static final DateTimeFormatter CREATED_DATE_FORMAT =
      DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).withZone(ZoneOffset.UTC);
  private static final String STYLESHEET = loadStylesheet();

  public String buildXhtml(ProjectDetailDto project, ProjectVisualDto visual) {
    StringBuilder html = new StringBuilder(8192);
    html.append(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"en\">"
                + "<head><meta charset=\"UTF-8\"/><title>")
        .append(escapeXml(project.name()))
        .append(" - Build Plan</title><style>")
        .append(STYLESHEET)
        .append("</style></head><body>");

    appendHeaderBanner(html, project);
    PdfVisualAndPlanningRenderer.appendElevations(html, project);
    PdfVisualAndPlanningRenderer.appendConceptVisual(html, visual);
    PdfPlanningSectionRenderer.appendUkPlanningAssessment(html, project.ukPlanningAssessment());
    PdfPlanningSectionRenderer.appendStructuralChecks(html, project.structuralChecks());
    appendParameters(html, project.parameters());
    appendMaterials(html, project);
    appendCutList(html, project.cutList());
    PdfStagesSectionRenderer.appendChecklist(html, project.diyChecklist());
    PdfStagesSectionRenderer.appendBuildStages(html, project.stages());

    html.append("</body></html>");
    return html.toString();
  }

  private void appendHeaderBanner(StringBuilder html, ProjectDetailDto project) {
    html.append(
            "<div class=\"pdf-banner\"><p class=\"pdf-brand\">Shed Planner &#8212; Build"
                + " Plan</p><h1 class=\"pdf-title\">")
        .append(escapeXml(project.name()))
        .append("</h1>");
    if (project.description() != null && !project.description().isBlank()) {
      html.append("<p class=\"pdf-description\">")
          .append(escapeXml(project.description()))
          .append(P_CLOSE);
    }
    if (project.createdAt() != null) {
      html.append("<p class=\"pdf-meta\">Created: ")
          .append(escapeXml(CREATED_DATE_FORMAT.format(project.createdAt())))
          .append(P_CLOSE);
    }
    html.append(DIV_CLOSE);
  }

  private void appendParameters(StringBuilder html, List<ProjectParameterDto> parameters) {
    if (parameters.isEmpty()) {
      return;
    }
    appendSectionStart(html, "Project Parameters");
    html.append("<table class=\"detail-table\">");
    appendHeaderRow(html, "Parameter", "Value", "Unit");
    html.append(TBODY_OPEN);
    for (ProjectParameterDto param : parameters) {
      html.append(TR_OPEN);
      appendTd(html, param.key());
      appendTd(html, param.value());
      appendTd(html, param.unit());
      html.append(TR_CLOSE);
    }
    html.append(TBODY_CLOSE).append(TABLE_CLOSE).append(SECTION_CLOSE);
  }

  private void appendMaterials(StringBuilder html, ProjectDetailDto project) {
    appendSectionStart(html, "Materials Required");
    if (project.materials().isEmpty()) {
      html.append("<p class=\"empty-state\">No materials listed for this project yet.</p>")
          .append(SECTION_CLOSE);
      return;
    }
    html.append("<table class=\"detail-table\">");
    appendHeaderRow(html, "Material", "Quantity", "Unit", "Est. Cost", "Suggested Supplier");
    html.append(TBODY_OPEN);
    for (MaterialItemDto mat : project.materials()) {
      html.append(TR_OPEN);
      appendTd(html, mat.name());
      appendTd(html, mat.quantity() == null ? "" : mat.quantity().toString());
      appendTd(html, mat.unit());
      appendTd(html, mat.estimatedCost() == null ? "" : mat.estimatedCost().toString());
      appendTd(html, mat.suggestedSupplier());
      html.append(TR_CLOSE);
    }
    html.append(TBODY_CLOSE)
        .append("<tfoot><tr><td colspan=\"3\">Total Estimated Cost</td><td colspan=\"2\">")
        .append(escapeXml(PlanInstructionParser.totalEstimatedCost(project).toString()))
        .append("</td></tr></tfoot>")
        .append(TABLE_CLOSE)
        .append(SECTION_CLOSE);
  }

  private void appendCutList(StringBuilder html, List<CutListItemDto> cutList) {
    if (cutList.isEmpty()) {
      return;
    }
    appendSectionStart(html, "Cut List");
    html.append("<table class=\"detail-table cut-list-table\">");
    appendHeaderRow(
        html, "Stage", "Component", "Material", "Qty", "Cut Size", "Stock / Source", "Notes");
    html.append(TBODY_OPEN);
    for (CutListItemDto cut : cutList) {
      html.append(TR_OPEN);
      appendTd(html, cut.stage());
      html.append("<td><strong>")
          .append(escapeXml(cut.component()))
          .append("</strong>")
          .append(TD_CLOSE);
      appendTd(html, cut.material());
      appendTd(html, Integer.toString(cut.quantity()));
      appendTd(html, cut.cutDimensions());
      appendTd(html, cut.stockSource());
      appendTd(html, cut.notes());
      html.append(TR_CLOSE);
    }
    html.append(TBODY_CLOSE).append(TABLE_CLOSE).append(SECTION_CLOSE);
  }

  private static String loadStylesheet() {
    try (InputStream stream =
        ProjectPlanPdfHtmlBuilder.class.getResourceAsStream(CSS_RESOURCE_PATH)) {
      if (stream == null) {
        throw new IllegalStateException("Missing PDF stylesheet resource: " + CSS_RESOURCE_PATH);
      }
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException ex) {
      throw new IllegalStateException("Unable to load PDF stylesheet: " + CSS_RESOURCE_PATH, ex);
    }
  }
}
