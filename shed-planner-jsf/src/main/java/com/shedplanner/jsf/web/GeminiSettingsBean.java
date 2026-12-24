package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component("geminiSettingsBean")
@RequestScope
@RequiredArgsConstructor
public class GeminiSettingsBean {

  private static final String LOGIN_REDIRECT = "/login.xhtml?faces-redirect=true";
  private static final String SETTINGS_REDIRECT = "/gemini-settings.xhtml?faces-redirect=true";
  private static final GeminiKeyStatusDto UNCONFIGURED =
      new GeminiKeyStatusDto(false, "", null, false, "");

  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private boolean statusLoaded;
  private GeminiKeyStatusDto status = UNCONFIGURED;
  @Getter @Setter private String apiKey = "";

  public String init() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    getStatus();
    return null;
  }

  public GeminiKeyStatusDto getStatus() {
    if (!statusLoaded && userSession.isLoggedIn()) {
      statusLoaded = true;
      status = fetchStatus();
    }
    return status;
  }

  private GeminiKeyStatusDto fetchStatus() {
    try {
      return geminiServiceClient.getKeyStatus(userSession.getToken());
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return UNCONFIGURED;
    }
  }

  public String saveKey() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    if (apiKey == null || apiKey.isBlank()) {
      notifier.addError("Please enter your Gemini API key");
      return null;
    }
    try {
      status = geminiServiceClient.saveApiKey(userSession.getToken(), apiKey.trim());
      statusLoaded = true;
      apiKey = "";
      notifier.addInfo("Gemini API key saved for your account");
      return SETTINGS_REDIRECT;
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }

  public String deleteKey() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    try {
      geminiServiceClient.deleteApiKey(userSession.getToken());
      status = fetchStatus();
      statusLoaded = true;
      apiKey = "";
      notifier.addInfo("Gemini API key removed");
      return SETTINGS_REDIRECT;
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }
}
