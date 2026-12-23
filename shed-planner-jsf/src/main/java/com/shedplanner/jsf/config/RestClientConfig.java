package com.shedplanner.jsf.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

  @Bean
  @Qualifier("authRestClient")
  RestClient authRestClient(ServiceClientProperties properties) {
    return RestClient.builder().baseUrl(properties.authBaseUrl()).build();
  }

  @Bean
  @Qualifier("plannerRestClient")
  RestClient plannerRestClient(ServiceClientProperties properties) {
    return RestClient.builder().baseUrl(properties.plannerBaseUrl()).build();
  }
}
