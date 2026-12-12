package com.example.app.config;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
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
   * Declares the error format on every operation: any 4xx or 5xx response is a {@code Problem}
   * ({@code application/problem+json}, see {@code Problems}). The generated TypeScript types then
   * know the shape of {@code error} in every openapi-fetch result.
   */
  @Bean
  @SuppressWarnings({"rawtypes", "unchecked"})
  OpenApiCustomizer problemResponses() {
    return openApi -> {
      Schema problem =
          new ObjectSchema()
              .description("RFC 9457 problem details. Switch on `type`, show `detail`.")
              .addProperty(
                  "type",
                  new StringSchema()
                      .format("uri")
                      .description("urn:problem-type:<name>, e.g. urn:problem-type:not-found"))
              .addProperty("title", new StringSchema())
              .addProperty("status", new IntegerSchema())
              .addProperty("detail", new StringSchema())
              .addProperty("instance", new StringSchema().format("uri"))
              .addProperty(
                  "errors",
                  new MapSchema()
                      .additionalProperties(new StringSchema())
                      .description("validation-failed only: field name -> reason"));
      problem.setRequired(List.of("type", "title", "status"));
      openApi.getComponents().addSchemas("Problem", problem);
      Content content =
          new Content()
              .addMediaType(
                  "application/problem+json",
                  new MediaType().schema(new Schema<>().$ref("#/components/schemas/Problem")));
      openApi
          .getPaths()
          .values()
          .forEach(path ->
              path.readOperations()
                  .forEach(operation -> {
                    ApiResponses responses = operation.getResponses();
                    responses.addApiResponse(
                        "4XX", new ApiResponse().description("Client error").content(content));
                    responses.addApiResponse(
                        "5XX", new ApiResponse().description("Server error").content(content));
                  }));
    };
  }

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

  /**
   * {@code @NotBlank} next to {@code @Size(max = ...)} comes out as {@code minLength: 0}, which
   * would let the frontend's generated Zod schemas accept an empty string. Raise it to 1 so the
   * browser catches an empty field before sending it (the backend still rejects blanks).
   */
  @Bean
  ModelConverter notBlankMeansMinLengthOne() {
    return new NotBlankMinLength();
  }

  private static final class NotBlankMinLength implements ModelConverter {

    @Override
    @SuppressWarnings("rawtypes") // swagger-core's Schema API is raw
    public @Nullable Schema resolve(
        AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
      Schema resolved = chain.hasNext() ? chain.next().resolve(type, context, chain) : null;
      Class<?> raw = Json.mapper().constructType(type.getType()).getRawClass();
      if (resolved == null || !raw.isRecord()) {
        return resolved;
      }
      Schema model =
          resolved.get$ref() == null
              ? resolved
              : context.getDefinedModels().get(resolved.get$ref().replace(REF_PREFIX, ""));
      if (model == null || model.getProperties() == null) {
        return resolved;
      }
      for (RecordComponent component : raw.getRecordComponents()) {
        Schema property = (Schema) model.getProperties().get(component.getName());
        Integer minLength = property == null ? null : property.getMinLength();
        if (property != null && notBlank(component) && (minLength == null || minLength < 1)) {
          property.setMinLength(1);
        }
      }
      return resolved;
    }

    private static boolean notBlank(RecordComponent component) {
      return component.getAccessor().isAnnotationPresent(NotBlank.class)
          || component.getAccessor().isAnnotationPresent(NotEmpty.class);
    }
  }

  private static final String REF_PREFIX = "#/components/schemas/";
}
