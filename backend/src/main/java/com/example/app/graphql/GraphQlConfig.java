package com.example.app.graphql;

import com.example.app.common.ConflictException;
import com.example.app.common.InvalidCursorException;
import com.example.app.common.Messages;
import com.example.app.common.NotFoundException;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.analysis.MaxQueryComplexityInstrumentation;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.schema.DataFetchingEnvironment;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;

/**
 * Limits and error handling for the GraphQL endpoint.
 *
 * <p>One request can ask for a lot, so the shape of a query is limited before it runs: how deep it
 * nests and how many fields it selects. Introspection (the schema browsing GraphQL tools use) is
 * turned off in production by application-prod.yaml.
 */
@Configuration(proxyBeanMethods = false)
class GraphQlConfig {

  /** Deeper queries are rejected; the schema itself needs 5 levels at most. */
  static final int MAX_DEPTH = 8;

  /** At most this many fields in one query (each selected field counts 1). */
  static final int MAX_COMPLEXITY = 200;

  @Bean
  MaxQueryDepthInstrumentation maxQueryDepthInstrumentation() {
    return new MaxQueryDepthInstrumentation(MAX_DEPTH);
  }

  @Bean
  MaxQueryComplexityInstrumentation maxQueryComplexityInstrumentation() {
    return new MaxQueryComplexityInstrumentation(MAX_COMPLEXITY);
  }

  /**
   * Turns the exceptions the REST API maps to 400/404/409 into GraphQL errors with a {@code
   * classification}. GraphQL answers 200 with an {@code errors} list even then. Anything not listed
   * here becomes INTERNAL_ERROR without details, like a 500 in REST. Messages are in the request's
   * language, as in REST.
   */
  @Bean
  DataFetcherExceptionResolverAdapter graphQlExceptionResolver(Messages messages) {
    return new DataFetcherExceptionResolverAdapter() {
      @Override
      protected @Nullable GraphQLError resolveToSingleError(
          Throwable ex, DataFetchingEnvironment env) {
        return switch (ex) {
          case ConstraintViolationException e -> error(env, ErrorType.BAD_REQUEST, describe(e));
          case InvalidCursorException e -> error(env, ErrorType.BAD_REQUEST, messages.get(e));
          case NotFoundException e -> error(env, ErrorType.NOT_FOUND, messages.get(e));
          case ConflictException e -> error(env, ErrorType.BAD_REQUEST, messages.get(e));
          default -> null;
        };
      }
    };
  }

  private static GraphQLError error(
      DataFetchingEnvironment env, ErrorType type, @Nullable String message) {
    return GraphqlErrorBuilder.newError(env).errorType(type).message(message).build();
  }

  /** "input.title: must not be blank; ..." — the argument path and the reason, sorted. */
  private static String describe(ConstraintViolationException e) {
    return e.getConstraintViolations().stream()
        .sorted(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
        .map(GraphQlConfig::describe)
        .reduce((a, b) -> a + "; " + b)
        .orElse("Invalid input.");
  }

  private static String describe(ConstraintViolation<?> violation) {
    String path = violation.getPropertyPath().toString();
    // "createNote.input.title" -> "input.title": drop the Java method name.
    int dot = path.indexOf('.');
    return (dot < 0 ? path : path.substring(dot + 1)) + ": " + violation.getMessage();
  }
}
