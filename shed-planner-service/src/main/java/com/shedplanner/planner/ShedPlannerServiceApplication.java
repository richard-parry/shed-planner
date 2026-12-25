package com.shedplanner.planner;

import com.shedplanner.planner.config.AuthServiceProperties;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.config.LookupProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
  AuthServiceProperties.class,
  GeminiProperties.class,
  LocalAiProperties.class,
  LookupProperties.class
})
public class ShedPlannerServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(ShedPlannerServiceApplication.class, args);
  }
}
