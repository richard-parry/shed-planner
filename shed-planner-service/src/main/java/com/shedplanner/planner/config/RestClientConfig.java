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

  @Bean
  @Qualifier("authRestClient")
  RestClient authRestClient(AuthServiceProperties properties) {
    return RestClient.builder().baseUrl(properties.baseUrl()).build();
  }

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
