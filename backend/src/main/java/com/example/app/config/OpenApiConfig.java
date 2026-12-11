package com.example.app.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import java.util.ArrayList;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI document at /v3/api-docs (Swagger UI at /swagger-ui.html). The frontend generates its
 * TypeScript types from it with {@code npm run gen:api}.
 */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(
    info =
        @Info(
            title = "App API",
            version = "v1",
            description = "Session-cookie authenticated JSON API. Send X-XSRF-TOKEN on writes."))
class OpenApiConfig {

  /**
   * Response records contain no nulls (unless a property's schema allows "null"), so mark every
   * property of a {@code *Response} schema as required. The generated TypeScript types then need no
   * optional chaining everywhere.
   */
  @Bean
  @SuppressWarnings({"rawtypes", "unchecked"}) // swagger-core's Schema API is raw
  OpenApiCustomizer requiredResponseProperties() {
    return openApi -> {
      for (Map.Entry<String, Schema> entry : openApi.getComponents().getSchemas().entrySet()) {
        Schema schema = entry.getValue();
        if (entry.getKey().endsWith("Response") && schema.getProperties() != null) {
          schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
        }
      }
    };
  }
}
