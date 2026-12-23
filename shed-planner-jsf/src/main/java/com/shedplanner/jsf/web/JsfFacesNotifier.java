package com.shedplanner.jsf.web;

import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class JsfFacesNotifier implements FacesNotifier {

  private final boolean cookieSecure;

  public JsfFacesNotifier(@Value("${shed.h2.cookie-secure:false}") boolean cookieSecure) {
    this.cookieSecure = cookieSecure;
  }

  @Override
  public void addError(String summary) {
    addMessage(FacesMessage.SEVERITY_ERROR, summary);
  }

  @Override
  public void addInfo(String summary) {
    addMessage(FacesMessage.SEVERITY_INFO, summary);
  }

  @Override
  public void clearCookie(String name, String path) {
    FacesContext context = FacesContext.getCurrentInstance();
    if (context == null || context.getExternalContext() == null) {
      return;
    }
    ExternalContext externalContext = context.getExternalContext();
    Object rawResponse = externalContext.getResponse();
    if (rawResponse instanceof HttpServletResponse response) {
      ResponseCookie expired =
          ResponseCookie.from(name, "")
              .httpOnly(true)
              .secure(cookieSecure)
              .sameSite("Lax")
              .path(path)
              .maxAge(0)
              .build();
      response.addHeader(HttpHeaders.SET_COOKIE, expired.toString());
    }
  }

  private void addMessage(FacesMessage.Severity severity, String summary) {
    FacesContext context = FacesContext.getCurrentInstance();
    if (context != null) {
      context.addMessage(null, new FacesMessage(severity, summary, null));
      if (context.getExternalContext() != null) {
        context.getExternalContext().getFlash().setKeepMessages(true);
      }
    }
  }
}
