package com.example.app;

import org.springframework.boot.SpringApplication;

/** Runs the app against a throwaway Testcontainers database: {@code ./gradlew bootTestRun}. */
public class TestBackendApplication {

  public static void main(String[] args) {
    SpringApplication.from(BackendApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
