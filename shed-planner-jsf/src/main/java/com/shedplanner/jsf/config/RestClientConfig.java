package com.shedplanner.jsf.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

  private static final int CONNECT_TIMEOUT_SECONDS = 15;
  private static final int COMMON_AUTH_CONNECT_TIMEOUT_SECONDS = 3;
  private static final int COMMON_AUTH_READ_TIMEOUT_SECONDS = 5;

  /**
   * Creates the {@link RestClient} bean used for legacy authentication service requests.
   *
   * <p>Configures a {@link RestClient} instance with its base URL set to {@code
   * properties.authBaseUrl()} using default HTTP request factory timeouts.
   *
   * @param properties external service URL and timeout configuration properties
   * @return configured {@link RestClient} targeting the legacy authentication service
   */
  @Bean
  @Qualifier("authRestClient")
  RestClient authRestClient(ServiceClientProperties properties) {
    return RestClient.builder().baseUrl(properties.authBaseUrl()).build();
  }

  /**
   * Creates the {@link RestClient} bean used for common authentication and SSO requests.
   *
   * <p>Configures a {@link SimpleClientHttpRequestFactory} with a 3-second connect timeout and a
   * 5-second read timeout so auth fallback triggers promptly on unreachable hosts, and sets the
   * base URL from {@code properties.effectiveCommonAuthBaseUrl()}.
   *
   * @param properties external service URL and timeout configuration properties
   * @return configured {@link RestClient} targeting the common authentication service
   */
  @Bean
  @Qualifier("commonAuthRestClient")
  RestClient commonAuthRestClient(ServiceClientProperties properties) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofSeconds(COMMON_AUTH_CONNECT_TIMEOUT_SECONDS));
    requestFactory.setReadTimeout(Duration.ofSeconds(COMMON_AUTH_READ_TIMEOUT_SECONDS));
    return RestClient.builder()
        .baseUrl(properties.effectiveCommonAuthBaseUrl())
        .requestFactory(requestFactory)
        .build();
  }

  /**
   * Creates the {@link RestClient} bean used for planner, catalog, and AI service requests.
   *
   * <p>Configures a {@link SimpleClientHttpRequestFactory} with a 15-second connect timeout and a
   * read timeout resolved via {@code properties.effectivePlannerReadTimeoutSeconds()} to
   * accommodate long-running AI calls, and sets the base URL to {@code
   * properties.plannerBaseUrl()}.
   *
   * @param properties external service URL and timeout configuration properties
   * @return configured {@link RestClient} targeting {@code shed-planner-service}
   */
  @Bean
  @Qualifier("plannerRestClient")
  RestClient plannerRestClient(ServiceClientProperties properties) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS));
    requestFactory.setReadTimeout(
        Duration.ofSeconds(properties.effectivePlannerReadTimeoutSeconds()));
    return RestClient.builder()
        .baseUrl(properties.plannerBaseUrl())
        .requestFactory(requestFactory)
        .build();
  }
}
