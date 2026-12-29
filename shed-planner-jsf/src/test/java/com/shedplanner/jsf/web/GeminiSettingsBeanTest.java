package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GeminiSettingsBeanTest {

  private GeminiServiceClient client;
  private UserSessionBean session;
  private FacesNotifier notifier;
  private GeminiSettingsBean bean;

  @BeforeEach
  void setUp() {
    client = mock(GeminiServiceClient.class);
    session = new UserSessionBean("admin");
    notifier = mock(FacesNotifier.class);
    bean = new GeminiSettingsBean(client, session, notifier);
  }

  @Test
  void redirectsWhenLoggedOut() {
    assertThat(bean.init()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(bean.saveKey()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(bean.saveProviderPreference()).isEqualTo("/login.xhtml?faces-redirect=true");
    assertThat(bean.deleteKey()).isEqualTo("/login.xhtml?faces-redirect=true");
  }

  @Test
  void lazilyLoadsStatusWithoutInitForPostbacks() {
    assertThat(bean.getStatus().configured()).isFalse();

    session.login(new AuthResponse("tok", "u1", "alice"));
    GeminiKeyStatusDto configured =
        new GeminiKeyStatusDto(
            true,
            "AIza...5678",
            Instant.parse("2026-01-15T10:00:00Z"),
            true,
            "flux.1-dev-ggml",
            "gemma-3-4b-it",
            "AUTO");
    when(client.getKeyStatus("tok")).thenReturn(configured);

    assertThat(bean.getStatus()).isEqualTo(configured);
    assertThat(bean.getStatus()).isEqualTo(configured);
    verify(client, times(1)).getKeyStatus("tok");
  }

  @Test
  void loadsSavesAndRemovesApiKey() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    GeminiKeyStatusDto configured =
        new GeminiKeyStatusDto(
            true,
            "AIza...1234",
            Instant.parse("2026-01-15T10:00:00Z"),
            true,
            "flux.1-dev-ggml",
            "gemma-3-4b-it",
            "AUTO");
    GeminiKeyStatusDto fallbackOnly =
        new GeminiKeyStatusDto(false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO");
    when(client.getKeyStatus("tok")).thenReturn(configured).thenReturn(fallbackOnly);

    assertThat(bean.init()).isNull();
    assertThat(bean.getStatus()).isEqualTo(configured);

    bean.setApiKey("   ");
    assertThat(bean.saveKey()).isNull();
    verify(notifier).addError("Please enter your Gemini API key");

    bean.setApiKey("  AIzaSyValidKey1234  ");
    when(client.saveApiKey("tok", "AIzaSyValidKey1234")).thenReturn(configured);
    assertThat(bean.saveKey()).isEqualTo("/gemini-settings.xhtml?faces-redirect=true");
    assertThat(bean.getApiKey()).isEmpty();
    verify(notifier).addInfo("Gemini API key saved for your account");

    assertThat(bean.deleteKey()).isEqualTo("/gemini-settings.xhtml?faces-redirect=true");
    assertThat(bean.getStatus().configured()).isFalse();
    assertThat(bean.getStatus().localAiFallbackEnabled()).isTrue();
    assertThat(bean.getStatus().localAiModel()).isEqualTo("flux.1-dev-ggml");
    verify(notifier).addInfo("Gemini API key removed");

    GeminiKeyStatusDto localPref =
        new GeminiKeyStatusDto(
            false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "LOCALAI");
    when(client.updateProviderPreference("tok", "LOCALAI")).thenReturn(localPref);
    bean.setAiProviderPreference("LOCALAI");
    assertThat(bean.saveProviderPreference())
        .isEqualTo("/gemini-settings.xhtml?faces-redirect=true");
    assertThat(bean.getAiProviderPreference()).isEqualTo("LOCALAI");
    verify(notifier).addInfo("AI provider preference updated");
  }

  @Test
  void notifiesOnClientErrors() {
    session.login(new AuthResponse("tok", "u1", "alice"));
    when(client.getKeyStatus("tok"))
        .thenThrow(new RemoteServiceException(503, "Unavailable", null));
    assertThat(bean.init()).isNull();
    assertThat(bean.getStatus().configured()).isFalse();
    verify(notifier).addError("Unavailable");

    bean.setApiKey("AIzaSyBadKey1234");
    when(client.saveApiKey("tok", "AIzaSyBadKey1234"))
        .thenThrow(new RemoteServiceException(400, "Invalid key", null));
    assertThat(bean.saveKey()).isNull();
    verify(notifier).addError("Invalid key");

    doThrow(new RemoteServiceException(503, "Delete failed", null))
        .when(client)
        .deleteApiKey("tok");
    assertThat(bean.deleteKey()).isNull();
    verify(notifier).addError("Delete failed");
  }
}
