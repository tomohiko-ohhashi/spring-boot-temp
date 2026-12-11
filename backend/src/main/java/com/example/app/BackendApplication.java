package com.example.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BackendApplication {

  public static void main(String[] args) {
    ConfigurableApplicationContext context = SpringApplication.run(BackendApplication.class, args);
    // The batch profile runs one job and stops; the exit code (0 or 1) tells ECS how it went.
    if (context.getEnvironment().matchesProfiles("batch")) {
      System.exit(SpringApplication.exit(context));
    }
  }
}
