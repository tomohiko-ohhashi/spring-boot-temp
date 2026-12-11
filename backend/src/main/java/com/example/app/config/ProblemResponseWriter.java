package com.example.app.config;

import com.example.app.common.Problems;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the 401 and 403 that Spring Security sends before a request reaches a controller, in the
 * same problem format as {@code GlobalExceptionHandler}.
 */
@Component
class ProblemResponseWriter implements AuthenticationEntryPoint, AccessDeniedHandler {

  private final JsonMapper json;

  ProblemResponseWriter(JsonMapper json) {
    this.json = json;
  }

  /** No session (or it expired). */
  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {
    write(
        request,
        response,
        Problems.of(HttpStatus.UNAUTHORIZED, Problems.UNAUTHENTICATED, "Log in to continue."));
  }

  /** Logged in but not allowed, or the CSRF token is missing or wrong. */
  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    ProblemDetail problem =
        accessDeniedException instanceof CsrfException
            ? Problems.of(
                HttpStatus.FORBIDDEN,
                Problems.CSRF_TOKEN_INVALID,
                "Missing or invalid CSRF token. Read the XSRF-TOKEN cookie and send it as"
                    + " X-XSRF-TOKEN.")
            : Problems.of(
                HttpStatus.FORBIDDEN, Problems.FORBIDDEN, "You are not allowed to do this.");
    write(request, response, problem);
  }

  private void write(
      HttpServletRequest request, HttpServletResponse response, ProblemDetail problem)
      throws IOException {
    problem.setInstance(URI.create(request.getRequestURI()));
    response.setStatus(problem.getStatus());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    json.writeValue(response.getOutputStream(), problem);
  }
}
