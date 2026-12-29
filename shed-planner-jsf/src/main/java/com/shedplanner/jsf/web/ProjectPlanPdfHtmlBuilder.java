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

  /**
   * Assembles a complete, self-contained XHTML document representing the project's build plan.
   *
   * <p>Writes the XML declaration, XHTML root, escaped document title, and inlined CSS stylesheet,
   * then sequentially appends the header banner, elevation diagrams, optional concept visual, UK
   * planning assessment, structural checks, project parameters, materials table, cut list, DIY
   * checklist, and build stages before closing the body and root elements.
   *
   * @param project full project details including parameters, materials, cut list, and stages
   * @param visual optional AI concept visual to embed; may be {@code null}
   * @return well-formed XHTML string ready for OpenHTMLtoPDF conversion
   */
  public String buildXhtml(ProjectDetailDto project, ProjectVisualDto visual) {
    return buildXhtml(project, ProjectPlanAiSections.withVisualOnly(visual));
  }

  /**
   * Assembles a complete, self-contained XHTML document including any triggered AI sections.
   *
   * @param project full project details including parameters, materials, cut list, and stages
   * @param aiSections optional generated AI reports and visuals to embed
   * @return well-formed XHTML string ready for OpenHTMLtoPDF conversion
   */
  public String buildXhtml(ProjectDetailDto project, ProjectPlanAiSections aiSections) {
    ProjectPlanAiSections sections =
        aiSections == null ? ProjectPlanAiSections.empty() : aiSections;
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

    StringBuilder designTab = new StringBuilder();
    PdfVisualAndPlanningRenderer.appendElevations(designTab, project);
    PdfVisualAndPlanningRenderer.appendConceptVisual(designTab, sections.visual());
    boolean hasRenderedTab = appendTabBlock(html, designTab, false);

    StringBuilder materialsTab = new StringBuilder();
    appendMaterials(materialsTab, project);
    PdfAiPricingAndCoachRenderer.appendPriceCheck(materialsTab, sections.priceCheck());
    PdfAiPricingAndCoachRenderer.appendSubstitutions(materialsTab, sections.substitutions());
    PdfAiReportSectionsRenderer.appendDesignAudit(materialsTab, sections.designAudit());
    hasRenderedTab = appendTabBlock(html, materialsTab, hasRenderedTab) || hasRenderedTab;

    StringBuilder cutListTab = new StringBuilder();
    PdfStockNestingRenderer.appendStockCuttingBars(cutListTab, project);
    appendCutList(cutListTab, project.cutList());
    hasRenderedTab = appendTabBlock(html, cutListTab, hasRenderedTab) || hasRenderedTab;

    StringBuilder planningTab = new StringBuilder();
    PdfPlanningSectionRenderer.appendUkPlanningAssessment(
        planningTab, project.ukPlanningAssessment());
    PdfPlanningSectionRenderer.appendStructuralChecks(planningTab, project.structuralChecks());
    PdfAiReportSectionsRenderer.appendPlanningExplainer(planningTab, sections.planningExplainer());
    hasRenderedTab = appendTabBlock(html, planningTab, hasRenderedTab) || hasRenderedTab;

    StringBuilder buildTab = new StringBuilder();
    PdfStagesSectionRenderer.appendChecklist(buildTab, project.diyChecklist());
    PdfStagesSectionRenderer.appendBuildStages(buildTab, project.stages());
    PdfAiReportSectionsRenderer.appendWeekendSchedule(buildTab, sections.weekendSchedule());
    PdfAiPricingAndCoachRenderer.appendBuildCoach(buildTab, sections.coachConversation());
    appendTabBlock(html, buildTab, hasRenderedTab);

    html.append("</body></html>");
    return html.toString();
  }

  private boolean appendTabBlock(
      StringBuilder target, StringBuilder tabContent, boolean startNewPage) {
    if (tabContent.isEmpty()) {
      return false;
    }
    if (startNewPage) {
      target.append("<div class=\"pdf-tab-page\">").append(tabContent).append(DIV_CLOSE);
    } else {
      target.append(tabContent);
    }
    return true;
  }

  /**
   * Appends the top title banner containing the project name, optional description, and creation
   * date.
   *
   * <p>Escapes all dynamic text for XML safety, omits blank descriptions, and formats non-null
   * {@code createdAt} timestamps in UTC using {@code "d MMM yyyy"}.
   *
   * @param html target XHTML buffer to append into
   * @param project project metadata providing the name, description, and creation timestamp
   */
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

  /**
   * Appends the Materials Required section, including an itemized table and estimated cost footer.
   *
   * <p>When {@code project.materials()} is empty, renders an empty-state paragraph; otherwise
   * builds a five-column table showing material name, nullable quantity, unit, nullable estimated
   * cost, and suggested supplier, plus a {@code <tfoot>} row summing total cost via {@code
   * PlanInstructionParser.totalEstimatedCost}.
   *
   * @param html target XHTML buffer to append into
   * @param project project details containing the materials list and cost data
   */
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

  /**
   * Appends the Cut List section detailing timber and sheet cuts when cut-list items are present.
   *
   * <p>Skips output entirely if {@code cutList} is empty; otherwise renders a seven-column table
   * ({@code Stage}, {@code Component}, {@code Material}, {@code Qty}, {@code Cut Size}, {@code
   * Stock / Source}, {@code Notes}) with bolded component names and XML-escaped text.
   *
   * @param html target XHTML buffer to append into
   * @param cutList list of cut-list items for the project
   */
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

  /**
   * Loads the static PDF stylesheet from the classpath once at class initialization time.
   *
   * <p>Opens {@code /pdf/plan-pdf.css} as a classpath resource and reads all bytes as UTF-8,
   * failing fast if the resource is missing or cannot be read.
   *
   * @return raw CSS stylesheet text for embedding in the generated XHTML {@code <style>} tag
   * @throws IllegalStateException if the stylesheet resource is missing or fails to load
   */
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
