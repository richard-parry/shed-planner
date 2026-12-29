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

  /**
   * Adds a JSF error message to the active faces context.
   *
   * <p>Used by backing beans to surface validation or remote API failures to the user.
   *
   * <p>Implementation: delegates to {@link #addMessage(FacesMessage.Severity, String)} with {@link
   * FacesMessage#SEVERITY_ERROR}.
   *
   * @param summary error message text to display
   */
  @Override
  public void addError(String summary) {
    addMessage(FacesMessage.SEVERITY_ERROR, summary);
  }

  /**
   * Adds a JSF informational message to the active faces context.
   *
   * <p>Used by backing beans to report completed operations such as saving settings or signing out.
   *
   * <p>Implementation: delegates to {@link #addMessage(FacesMessage.Severity, String)} with {@link
   * FacesMessage#SEVERITY_INFO}.
   *
   * @param summary informational message text to display
   */
  @Override
  public void addInfo(String summary) {
    addMessage(FacesMessage.SEVERITY_INFO, summary);
  }

  /**
   * Clears an HTTP cookie by writing an immediately expired {@code Set-Cookie} header.
   *
   * <p>Used during logout to remove session or authentication cookies from the browser.
   *
   * <p>Implementation: inspects {@link FacesContext#getCurrentInstance()} and its external
   * response; when the response is an {@link HttpServletResponse}, builds a {@link ResponseCookie}
   * with an empty value, {@code httpOnly(true)}, {@code secure(cookieSecure)}, {@code
   * sameSite("Lax")}, the given {@code path}, and {@code maxAge(0)}, and appends it as an {@link
   * HttpHeaders#SET_COOKIE} header. Safely no-ops if no faces context or servlet response is
   * active.
   *
   * @param name name of the cookie to clear
   * @param path path attribute matching the cookie to expire
   */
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

  /**
   * Appends a global {@link FacesMessage} and enables flash-scope message retention when available.
   *
   * <p>Used internally by {@link #addError(String)} and {@link #addInfo(String)} so messages
   * survive post-redirect-get navigation.
   *
   * <p>Implementation: obtains {@link FacesContext#getCurrentInstance()}; if non-null, adds a
   * global ({@code clientId = null}) {@link FacesMessage} with the requested severity and summary,
   * and sets {@code keepMessages = true} on the flash scope if the external context is present.
   *
   * @param severity JSF message severity level
   * @param summary message summary text
   */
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
