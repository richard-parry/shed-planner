package com.shedplanner.jsf;

import com.shedplanner.jsf.config.H2ConsoleProperties;
import com.shedplanner.jsf.config.JsfLookupProperties;
import com.shedplanner.jsf.config.ServiceClientProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
  ServiceClientProperties.class,
  JsfLookupProperties.class,
  H2ConsoleProperties.class
})
public class JsfApplication {

  /**
   * Bootstraps and launches the JSF Spring Boot web application.
   *
   * <p>Serves as the JVM entry point when starting the frontend server. Internally delegates to
   * {@link SpringApplication#run(Class, String...)} with {@link JsfApplication} so Spring Boot
   * auto-configuration, JoinFaces JSF integration, and the configured property classes are
   * initialized.
   *
   * @param args command-line arguments passed through to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(JsfApplication.class, args);
  }
}
