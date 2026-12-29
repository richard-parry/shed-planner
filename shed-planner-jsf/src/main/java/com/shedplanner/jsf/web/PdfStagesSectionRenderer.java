package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.LI_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.P_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SPAN_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.UL_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;
import static com.shedplanner.jsf.web.PdfHtmlSupport.toPdfSvgDataUri;

import com.shedplanner.jsf.dto.BuildStageDto;
import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.StageDiagramDto;
import com.shedplanner.jsf.dto.StageMaterialDto;
import java.util.List;

/** Renders the DIY checklist and build stages sections for PDF export. */
final class PdfStagesSectionRenderer {

  private static final int SINGLE_DIAGRAM_LIMIT = 1;

  private PdfStagesSectionRenderer() {}

  /**
   * Appends the DIY Build Checklist section and completion progress pill to the PDF HTML buffer.
   *
   * <p>Returns early if {@code PlanInstructionParser.isDiyChecklistAvailable(DiyChecklistDto)} is
   * {@code false}. Otherwise formats the completion summary via {@code
   * PlanInstructionParser.checklistProgressSummary(DiyChecklistDto)} and renders a 2x2 table of
   * checklist panels for tools/PPE, base gotchas, roof gotchas, and cost tips.
   *
   * @param html target XHTML buffer
   * @param checklist DIY checklist DTO to render, or {@code null}
   */
  static void appendChecklist(StringBuilder html, DiyChecklistDto checklist) {
    if (!PlanInstructionParser.isDiyChecklistAvailable(checklist)) {
      return;
    }
    String progress = PlanInstructionParser.checklistProgressSummary(checklist);
    html.append(SECTION_OPEN)
        .append(
            "<table class=\"progress-header-table\"><tr><td class=\"progress-title\">DIY Build"
                + " Checklist")
        .append(TD_CLOSE)
        .append("<td class=\"progress-pill-cell\"><span class=\"progress-pill\">")
        .append(escapeXml(progress))
        .append(SPAN_CLOSE)
        .append(TD_CLOSE)
        .append(TR_CLOSE)
        .append(TABLE_CLOSE)
        .append("<table class=\"checklist-layout\">")
        .append(TR_OPEN);
    appendChecklistPanel(html, "Required Tools &amp; PPE", checklist.toolsAndPpe());
    appendChecklistPanel(html, "Base &amp; Foundation Gotchas", checklist.baseGotchas());
    html.append(TR_CLOSE).append(TR_OPEN);
    appendChecklistPanel(html, "Roof &amp; Weatherproofing Gotchas", checklist.roofGotchas());
    appendChecklistPanel(html, "Cost-Saving Tips", checklist.costTips());
    html.append(TR_CLOSE).append(TABLE_CLOSE).append(SECTION_CLOSE);
  }

  /**
   * Appends the Build Stages section containing ordered stage cards to the PDF HTML buffer.
   *
   * <p>Opens the {@code Build Stages} section and emits an empty-state paragraph when {@code
   * stages} is empty; otherwise iterates through each {@code BuildStageDto} to render its numbered
   * stage heading and delegates instructions, materials, and diagrams to helper methods.
   *
   * @param html target XHTML buffer
   * @param stages ordered list of build stage DTOs
   */
  static void appendBuildStages(StringBuilder html, List<BuildStageDto> stages) {
    appendSectionStart(html, "Build Stages");
    if (stages.isEmpty()) {
      html.append("<p class=\"empty-state\">No build stages listed for this project yet.</p>")
          .append(SECTION_CLOSE);
      return;
    }
    for (BuildStageDto stage : stages) {
      html.append("<div class=\"stage-card\"><h3 class=\"stage-title\">Stage ")
          .append(stage.stageOrder())
          .append(": ")
          .append(escapeXml(stage.title()))
          .append("</h3>");
      appendStageInstructions(html, stage.instructions());
      appendStageMaterials(html, stage.materials());
      appendStageDiagrams(html, stage.diagrams());
      html.append(DIV_CLOSE);
    }
    html.append(SECTION_CLOSE);
  }

  /**
   * Appends one category panel cell inside the 2x2 DIY checklist table.
   *
   * <p>Writes a {@code <td class="checklist-panel">} element with {@code titleHtml} verbatim inside
   * {@code <h3>}, followed by an empty-state paragraph when {@code items} is empty or each item via
   * {@code appendChecklistItem(StringBuilder, ChecklistItemDto)}.
   *
   * @param html target XHTML buffer
   * @param titleHtml pre-escaped panel heading HTML
   * @param items checklist items belonging to the category
   */
  private static void appendChecklistPanel(
      StringBuilder html, String titleHtml, List<ChecklistItemDto> items) {
    html.append("<td class=\"checklist-panel\"><h3 class=\"checklist-panel-title\">")
        .append(titleHtml)
        .append("</h3>");
    if (items.isEmpty()) {
      html.append("<p class=\"empty-state\">None listed.</p>");
    } else {
      for (ChecklistItemDto item : items) {
        appendChecklistItem(html, item);
      }
    }
    html.append(TD_CLOSE);
  }

  /**
   * Appends a single DIY checklist item card showing completion status, priority badge, and detail.
   *
   * <p>Adds {@code checklist-item-done} and {@code [DONE]} (or {@code [OPEN]}) based on {@code
   * item.completed()}, displays the XML-escaped title, selects {@code badge-essential} or {@code
   * badge-optional} from {@code item.essential()}, and renders the XML-escaped category and detail.
   *
   * @param html target XHTML buffer
   * @param item checklist item to render
   */
  private static void appendChecklistItem(StringBuilder html, ChecklistItemDto item) {
    html.append("<div class=\"checklist-item-box")
        .append(item.completed() ? " checklist-item-done" : "")
        .append("\"><div class=\"checklist-item-header\">")
        .append(
            item.completed()
                ? "<span class=\"check-done\">[DONE]</span>"
                : "<span class=\"check-open\">[OPEN]</span>")
        .append("<strong>")
        .append(escapeXml(item.title()))
        .append("</strong><span class=\"")
        .append(item.essential() ? "badge-essential" : "badge-optional")
        .append("\">")
        .append(escapeXml(item.category()))
        .append(SPAN_CLOSE)
        .append(DIV_CLOSE)
        .append("<p class=\"checklist-detail\">")
        .append(escapeXml(item.detail()))
        .append(P_CLOSE)
        .append(DIV_CLOSE);
  }

  /**
   * Parses and appends formatted build stage instruction lines into the current stage card.
   *
   * <p>Delegates line splitting and classification to {@code PlanInstructionParser.parse(String)},
   * then maps {@code HEADING}, {@code STEP}, {@code BULLET}, and fallback paragraph lines to their
   * corresponding PDF XHTML elements with XML-escaped text.
   *
   * @param html target XHTML buffer
   * @param instructions raw multi-line instruction text, or {@code null}
   */
  private static void appendStageInstructions(StringBuilder html, String instructions) {
    for (ProjectPlanBean.InstructionLine line : PlanInstructionParser.parse(instructions)) {
      switch (line.type()) {
        case "HEADING" ->
            html.append("<div class=\"instruction-heading\">")
                .append(escapeXml(line.text()))
                .append(DIV_CLOSE);
        case "STEP" ->
            html.append("<div class=\"instruction-step\">")
                .append(escapeXml(line.text()))
                .append(DIV_CLOSE);
        case "BULLET" ->
            html.append("<div class=\"instruction-bullet\">&#8226; ")
                .append(escapeXml(line.text()))
                .append(DIV_CLOSE);
        default ->
            html.append("<p class=\"instruction-paragraph\">")
                .append(escapeXml(line.text()))
                .append(P_CLOSE);
      }
    }
  }

  /**
   * Appends the stage-specific materials list inside a build stage card.
   *
   * <p>Renders the {@code Materials Required for This Stage} subheading followed by an empty-state
   * message when {@code materials} is empty, or an unordered list of XML-escaped material names,
   * null-safe quantity strings, and units.
   *
   * @param html target XHTML buffer
   * @param materials materials assigned to the build stage
   */
  private static void appendStageMaterials(StringBuilder html, List<StageMaterialDto> materials) {
    html.append(
        "<div class=\"stage-materials\"><h4 class=\"stage-materials-title\">Materials Required"
            + " for This Stage</h4>");
    if (materials.isEmpty()) {
      html.append("<p class=\"empty-state\">No specific materials assigned to this stage.</p>");
    } else {
      html.append("<ul class=\"stage-materials-list\">");
      for (StageMaterialDto mat : materials) {
        html.append("<li><strong>")
            .append(escapeXml(mat.name()))
            .append("</strong> &#8212; ")
            .append(escapeXml(mat.quantity() == null ? "" : mat.quantity().toString()))
            .append(' ')
            .append(escapeXml(mat.unit()))
            .append(LI_CLOSE);
      }
      html.append(UL_CLOSE);
    }
    html.append(DIV_CLOSE);
  }

  /**
   * Appends all diagrams associated with a build stage using single-card or two-column grid layout.
   *
   * <p>When {@code diagrams.size() <= 1}, renders each diagram inside a {@code diagram-box} with
   * CSS class {@code "diagram-svg"}; when multiple diagrams are present, lays them out two per row
   * inside {@code <table class="stage-diagram-grid">} with class {@code "diagram-svg-grid"},
   * leaving the second cell empty if the count is odd.
   *
   * @param html target XHTML buffer
   * @param diagrams diagrams attached to the build stage
   */
  private static void appendStageDiagrams(StringBuilder html, List<StageDiagramDto> diagrams) {
    if (diagrams.size() <= SINGLE_DIAGRAM_LIMIT) {
      for (StageDiagramDto diagram : diagrams) {
        html.append("<div class=\"diagram-box\">");
        appendDiagramContent(html, diagram, "diagram-svg");
        html.append(DIV_CLOSE);
      }
      return;
    }
    html.append("<table class=\"stage-diagram-grid\">");
    for (int i = 0; i < diagrams.size(); i += 2) {
      html.append(TR_OPEN).append("<td class=\"stage-diagram-cell\">");
      appendDiagramContent(html, diagrams.get(i), "diagram-svg-grid");
      html.append(TD_CLOSE).append("<td class=\"stage-diagram-cell\">");
      if (i + 1 < diagrams.size()) {
        appendDiagramContent(html, diagrams.get(i + 1), "diagram-svg-grid");
      }
      html.append(TD_CLOSE).append(TR_CLOSE);
    }
    html.append(TABLE_CLOSE);
  }

  /**
   * Appends the title and body of a single stage diagram as either an SVG image or escaped text.
   *
   * <p>Writes an XML-escaped title and format suffix, then embeds a Base64 data URI {@code <img>}
   * via {@code PdfHtmlSupport.toPdfSvgDataUri(String)} when {@code isSvgDiagram(StageDiagramDto)}
   * returns {@code true}, or falls back to an XML-escaped {@code <div class="diagram-text">}.
   *
   * @param html target XHTML buffer
   * @param diagram stage diagram DTO to render
   * @param svgCssClass CSS class applied to the {@code <img>} element when rendering SVG content
   */
  private static void appendDiagramContent(
      StringBuilder html, StageDiagramDto diagram, String svgCssClass) {
    html.append("<span class=\"diagram-title\">")
        .append(escapeXml(diagram.title()))
        .append(" (")
        .append(escapeXml(diagram.format()))
        .append(")</span>");
    if (isSvgDiagram(diagram)) {
      html.append("<img class=\"")
          .append(svgCssClass)
          .append("\" src=\"")
          .append(toPdfSvgDataUri(diagram.contentRef()))
          .append("\" alt=\"")
          .append(escapeXml(diagram.title()))
          .append("\"/>");
    } else {
      html.append("<div class=\"diagram-text\">")
          .append(escapeXml(diagram.contentRef()))
          .append(DIV_CLOSE);
    }
  }

  /**
   * Checks whether a stage diagram declares SVG format and contains valid inline SVG markup.
   *
   * <p>Returns {@code false} if {@code diagram}, its format, or its content reference is {@code
   * null}; otherwise trims the format to match {@code "SVG"} or {@code "svg"} and verifies the
   * content with {@code SvgDataUriHelper.isSvgContent(String)}.
   *
   * @param diagram stage diagram DTO to inspect, or {@code null}
   * @return {@code true} if the diagram should be embedded as an SVG data URI image
   */
  private static boolean isSvgDiagram(StageDiagramDto diagram) {
    if (diagram == null || diagram.format() == null || diagram.contentRef() == null) {
      return false;
    }
    String fmt = diagram.format().trim();
    return ("SVG".equals(fmt) || "svg".equals(fmt))
        && SvgDataUriHelper.isSvgContent(diagram.contentRef());
  }
}
