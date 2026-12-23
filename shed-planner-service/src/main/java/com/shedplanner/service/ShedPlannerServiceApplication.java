package com.shedplanner.service;

import com.shedplanner.service.config.AuthServiceProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AuthServiceProperties.class)
public class ShedPlannerServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(ShedPlannerServiceApplication.class, args);
  }
}
