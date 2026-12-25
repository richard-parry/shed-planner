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

  public static void main(String[] args) {
    SpringApplication.run(JsfApplication.class, args);
  }
}
