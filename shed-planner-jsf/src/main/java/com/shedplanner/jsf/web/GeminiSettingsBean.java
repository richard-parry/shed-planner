package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import java.util.List;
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
  private static final String PREF_AUTO = AiProviderUiSupport.PREF_AUTO;
  private static final GeminiKeyStatusDto UNCONFIGURED =
      new GeminiKeyStatusDto(false, "", null, false, "", "", PREF_AUTO);
  private static final List<ProviderOption> PROVIDER_OPTIONS =
      List.of(
          new ProviderOption(
              PREF_AUTO, "Auto (Use Gemini when key is saved, fall back to LocalAI)"),
          new ProviderOption(
              "LOCALAI",
              "Prefer LocalAI (Run dual-provider features locally even with a Gemini key)"),
          new ProviderOption("GEMINI", "Gemini Only (Disable LocalAI fallback)"));

  private final GeminiServiceClient geminiServiceClient;
  private final UserSessionBean userSession;
  private final FacesNotifier notifier;

  private boolean statusLoaded;
  private GeminiKeyStatusDto status = UNCONFIGURED;
  @Getter @Setter private String apiKey = "";
  @Getter @Setter private String aiProviderPreference = PREF_AUTO;

  /**
   * Initializes the Gemini settings view action on page load and enforces authentication.
   *
   * <p>Used as a JSF {@code viewAction} before rendering {@code gemini-settings.xhtml}.
   *
   * <p>Implementation: redirects to {@link #LOGIN_REDIRECT} if the user is not logged in; otherwise
   * loads the current {@link GeminiKeyStatusDto} via {@link #getStatus()} and initializes {@code
   * aiProviderPreference} to the stored preference or {@link #PREF_AUTO} when blank.
   *
   * @return {@link #LOGIN_REDIRECT} when unauthenticated, or {@code null} to stay on the view
   */
  public String init() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    GeminiKeyStatusDto current = getStatus();
    aiProviderPreference =
        current.aiProviderPreference() == null || current.aiProviderPreference().isBlank()
            ? PREF_AUTO
            : current.aiProviderPreference();
    return null;
  }

  public List<ProviderOption> getProviderOptions() {
    return PROVIDER_OPTIONS;
  }

  /**
   * Lazily retrieves and caches the authenticated user's Gemini key and provider status for the
   * current request.
   *
   * <p>Used by {@link #init()} and JSF bindings to avoid duplicate remote calls within one request.
   *
   * <p>Implementation: if {@code statusLoaded} is {@code false} and {@code
   * userSession.isLoggedIn()} is {@code true}, marks {@code statusLoaded = true} and populates
   * {@code status} via {@link #fetchStatus()}; otherwise returns the cached {@code status}
   * (defaulting to {@link #UNCONFIGURED}).
   *
   * @return current {@link GeminiKeyStatusDto} for the logged-in user, or {@link #UNCONFIGURED}
   */
  public GeminiKeyStatusDto getStatus() {
    if (!statusLoaded && userSession.isLoggedIn()) {
      statusLoaded = true;
      status = fetchStatus();
    }
    return status;
  }

  /**
   * Calls the backend service to retrieve the user's Gemini API key and provider configuration.
   *
   * <p>Used by {@link #getStatus()} on initial request load and by {@link #deleteKey()} to refresh
   * status after key removal.
   *
   * <p>Implementation: invokes {@link GeminiServiceClient#getKeyStatus(String)} with the session
   * token; on {@link RemoteServiceException}, posts an error via {@link
   * FacesNotifier#addError(String)} and returns {@link #UNCONFIGURED}.
   *
   * @return fetched {@link GeminiKeyStatusDto}, or {@link #UNCONFIGURED} on remote failure
   */
  private GeminiKeyStatusDto fetchStatus() {
    try {
      return geminiServiceClient.getKeyStatus(userSession.getToken());
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return UNCONFIGURED;
    }
  }

  /**
   * Validates and saves the user-supplied Gemini API key to the backend service.
   *
   * <p>Used as the JSF command action when submitting the API key form on the settings page.
   *
   * <p>Implementation: redirects to {@link #LOGIN_REDIRECT} if unauthenticated, reports an error
   * and stays on the page if {@code apiKey} is blank, otherwise calls {@link
   * GeminiServiceClient#saveApiKey(String, String)} with the trimmed key, updates {@code status}
   * and {@code statusLoaded}, clears the input {@code apiKey}, adds a confirmation notice, and
   * redirects to {@link #SETTINGS_REDIRECT}. Catches {@link RemoteServiceException} to display an
   * error message without redirecting.
   *
   * @return navigation outcome ({@link #LOGIN_REDIRECT}, {@link #SETTINGS_REDIRECT}, or {@code
   *     null} on validation/service error)
   */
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

  /**
   * Persists the user's selected AI provider preference ({@code AUTO}, {@code LOCALAI}, or {@code
   * GEMINI}).
   *
   * <p>Used as the JSF command action for the provider-preference radio/select form.
   *
   * <p>Implementation: redirects to {@link #LOGIN_REDIRECT} if unauthenticated; defaults blank
   * selection to {@link #PREF_AUTO}, calls {@link
   * GeminiServiceClient#updateProviderPreference(String, String)}, caches the returned {@code
   * status} and normalized {@code aiProviderPreference}, posts an info notification, and redirects
   * to {@link #SETTINGS_REDIRECT}. On {@link RemoteServiceException}, displays an error and returns
   * {@code null}.
   *
   * @return navigation outcome ({@link #LOGIN_REDIRECT}, {@link #SETTINGS_REDIRECT}, or {@code
   *     null} on remote error)
   */
  public String saveProviderPreference() {
    if (!userSession.isLoggedIn()) {
      return LOGIN_REDIRECT;
    }
    String selected =
        aiProviderPreference == null || aiProviderPreference.isBlank()
            ? PREF_AUTO
            : aiProviderPreference.trim();
    try {
      status = geminiServiceClient.updateProviderPreference(userSession.getToken(), selected);
      statusLoaded = true;
      aiProviderPreference =
          status.aiProviderPreference() == null ? selected : status.aiProviderPreference();
      notifier.addInfo("AI provider preference updated");
      return SETTINGS_REDIRECT;
    } catch (RemoteServiceException ex) {
      notifier.addError(ex.getMessage());
      return null;
    }
  }

  /**
   * Deletes the user's stored Gemini API key from the backend service.
   *
   * <p>Used as the JSF command action when clicking the remove-key button on the settings page.
   *
   * <p>Implementation: redirects to {@link #LOGIN_REDIRECT} if unauthenticated; otherwise calls
   * {@link GeminiServiceClient#deleteApiKey(String)}, refreshes {@code status} via {@link
   * #fetchStatus()}, sets {@code statusLoaded = true}, clears {@code apiKey}, displays an info
   * notification, and redirects to {@link #SETTINGS_REDIRECT}. Catches {@link
   * RemoteServiceException} to show an error and stay on the page.
   *
   * @return navigation outcome ({@link #LOGIN_REDIRECT}, {@link #SETTINGS_REDIRECT}, or {@code
   *     null} on remote error)
   */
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

  public record ProviderOption(String value, String label) {}
}
