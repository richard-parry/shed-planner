package com.shedplanner.jsf;

import com.shedplanner.jsf.config.ServiceClientProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ServiceClientProperties.class)
public class JsfApplication {

  public static void main(String[] args) {
    SpringApplication.run(JsfApplication.class, args);
  }
}
