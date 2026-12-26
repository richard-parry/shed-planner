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

  @Bean
  @Qualifier("authRestClient")
  RestClient authRestClient(ServiceClientProperties properties) {
    return RestClient.builder().baseUrl(properties.authBaseUrl()).build();
  }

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
