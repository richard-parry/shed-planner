package com.shedplanner.service;

import com.shedplanner.service.config.AuthServiceProperties;
import com.shedplanner.service.config.GeminiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({AuthServiceProperties.class, GeminiProperties.class})
public class ShedPlannerServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(ShedPlannerServiceApplication.class, args);
  }
}
