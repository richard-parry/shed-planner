package com.shedplanner.planner.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

  private static final int COMMON_AUTH_CONNECT_TIMEOUT_SECONDS = 2;
  private static final int COMMON_AUTH_READ_TIMEOUT_SECONDS = 3;

  /**
   * Creates the {@code RestClient} bean used to communicate with the primary authentication
   * service.
   *
   * <p>Builds a {@code RestClient} configured with {@code properties.baseUrl()} and default HTTP
   * client settings.
   *
   * @param properties authentication service configuration properties supplying the base URL
   * @return configured {@code RestClient} targeting the primary auth service
   */
  @Bean
  @Qualifier("authRestClient")
  RestClient authRestClient(AuthServiceProperties properties) {
    return RestClient.builder().baseUrl(properties.baseUrl()).build();
  }

  /**
   * Creates the {@code RestClient} bean used to call the shared common authentication service.
   *
   * <p>Configures a {@code SimpleClientHttpRequestFactory} with a 2-second connect timeout and a
   * 3-second read timeout, then builds a {@code RestClient} pointing at {@code
   * properties.effectiveCommonBaseUrl()}.
   *
   * @param properties authentication service configuration properties supplying the common base URL
   * @return configured {@code RestClient} with short timeouts for common auth calls
   */
  @Bean
  @Qualifier("commonAuthRestClient")
  RestClient commonAuthRestClient(AuthServiceProperties properties) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofSeconds(COMMON_AUTH_CONNECT_TIMEOUT_SECONDS));
    requestFactory.setReadTimeout(Duration.ofSeconds(COMMON_AUTH_READ_TIMEOUT_SECONDS));
    return RestClient.builder()
        .baseUrl(properties.effectiveCommonBaseUrl())
        .requestFactory(requestFactory)
        .build();
  }

  /**
   * Creates the {@code RestClient} bean used for Google Gemini API requests.
   *
   * <p>Applies the connect and read timeouts from {@code GeminiProperties} via a {@code
   * SimpleClientHttpRequestFactory} and sets the base URL to {@code properties.baseUrl()}.
   *
   * @param properties Gemini API configuration properties supplying base URL and timeout durations
   * @return configured {@code RestClient} for Gemini API calls
   */
  @Bean
  @Qualifier("geminiRestClient")
  RestClient geminiRestClient(GeminiProperties properties) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofSeconds(properties.connectTimeoutSeconds()));
    requestFactory.setReadTimeout(Duration.ofSeconds(properties.readTimeoutSeconds()));
    return RestClient.builder()
        .baseUrl(properties.baseUrl())
        .requestFactory(requestFactory)
        .build();
  }

  /**
   * Creates the {@code RestClient} bean used for local AI runtime requests.
   *
   * <p>Applies the connect and read timeouts from {@code LocalAiProperties} via a {@code
   * SimpleClientHttpRequestFactory} and sets the base URL to {@code properties.baseUrl()}.
   *
   * @param properties local AI configuration properties supplying base URL and timeout durations
   * @return configured {@code RestClient} for local AI calls
   */
  @Bean
  @Qualifier("localAiRestClient")
  RestClient localAiRestClient(LocalAiProperties properties) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofSeconds(properties.connectTimeoutSeconds()));
    requestFactory.setReadTimeout(Duration.ofSeconds(properties.readTimeoutSeconds()));
    return RestClient.builder()
        .baseUrl(properties.baseUrl())
        .requestFactory(requestFactory)
        .build();
  }
}
