package com.shedplanner.jsf.web;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.svgsupport.BatikSVGDrawer;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Renders a shed project build plan as a self-contained PDF byte array. */
@Component
@RequiredArgsConstructor
public class ProjectPlanPdfRenderer {

  private static final String DATA_URI_PREFIX = "data:";

  private final ProjectPlanPdfHtmlBuilder htmlBuilder;

  /**
   * Converts a shed project build plan and optional concept visual into PDF binary bytes.
   *
   * <p>Builds the XHTML markup via {@code ProjectPlanPdfHtmlBuilder}, configures OpenHTMLtoPDF's
   * {@code PdfRendererBuilder} in fast mode with {@code BatikSVGDrawer} for inline SVG support and
   * a restricted {@code data:} URI resolver, and writes the rendered PDF into an in-memory byte
   * stream.
   *
   * @param project full project details to include in the PDF build plan
   * @param visual optional AI-generated concept visual; may be {@code null}
   * @return generated PDF document bytes
   * @throws PdfGenerationException if rendering fails due to an {@code IOException}
   */
  public byte[] render(ProjectDetailDto project, ProjectVisualDto visual) {
    return render(project, ProjectPlanAiSections.withVisualOnly(visual));
  }

  /**
   * Converts a shed project build plan and any triggered AI sections into PDF binary bytes.
   *
   * @param project full project details to include in the PDF build plan
   * @param aiSections optional generated AI visuals, advisor reports, price check, and coach thread
   * @return generated PDF document bytes
   * @throws PdfGenerationException if rendering fails due to an {@code IOException}
   */
  public byte[] render(ProjectDetailDto project, ProjectPlanAiSections aiSections) {
    String xhtml = htmlBuilder.buildXhtml(project, aiSections);
    try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
      new PdfRendererBuilder()
          .useFastMode()
          .useSVGDrawer(new BatikSVGDrawer())
          .useUriResolver(ProjectPlanPdfRenderer::resolveDataUriOnly)
          .withHtmlContent(xhtml, null)
          .toStream(outputStream)
          .run();
      return outputStream.toByteArray();
    } catch (IOException ex) {
      throw new PdfGenerationException("Unable to render project plan PDF", ex);
    }
  }

  /**
   * Restricts OpenHTMLtoPDF URI resolution exclusively to inline {@code data:} URIs.
   *
   * <p>Checks whether {@code uriRelative} is non-null and begins with {@code "data:"}
   * (case-insensitively via {@code regionMatches}), returning it unchanged if so and returning
   * {@code null} for all external or relative URLs to prevent SSRF or unexpected network fetches.
   *
   * @param baseUri base URI supplied by the PDF renderer (unused)
   * @param uriRelative candidate resource URI referenced inside the XHTML
   * @return {@code uriRelative} when it is a {@code data:} URI, or {@code null} otherwise
   */
  static String resolveDataUriOnly(String baseUri, String uriRelative) {
    if (uriRelative != null
        && uriRelative.regionMatches(true, 0, DATA_URI_PREFIX, 0, DATA_URI_PREFIX.length())) {
      return uriRelative;
    }
    return null;
  }
}
