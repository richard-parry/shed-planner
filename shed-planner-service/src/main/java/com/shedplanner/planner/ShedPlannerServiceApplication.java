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

  /**
   * Application entry point that bootstraps the Shed Planner Spring Boot service. Invoked by the
   * JVM at startup to initialize configuration properties, web controllers, persistence, and AI
   * integration beans.
   *
   * <p>Internally delegates directly to {@link SpringApplication#run(Class, String...)} with {@link
   * ShedPlannerServiceApplication} and the command-line {@code args}.
   *
   * @param args command-line arguments passed to the Spring Boot runtime
   */
  public static void main(String[] args) {
    SpringApplication.run(ShedPlannerServiceApplication.class, args);
  }
}
