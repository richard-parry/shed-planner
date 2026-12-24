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

  public byte[] render(ProjectDetailDto project, ProjectVisualDto visual) {
    String xhtml = htmlBuilder.buildXhtml(project, visual);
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

  static String resolveDataUriOnly(String baseUri, String uriRelative) {
    if (uriRelative != null
        && uriRelative.regionMatches(true, 0, DATA_URI_PREFIX, 0, DATA_URI_PREFIX.length())) {
      return uriRelative;
    }
    return null;
  }
}
