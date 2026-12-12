package com.example.app.common;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions into RFC 9457 problems with a {@code type} from {@link Problems}. Internal
 * details are never returned to the client; unexpected errors are logged and answered with a bare
 * 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final URI ABOUT_BLANK = URI.create("about:blank");

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  private final Messages messages;

  GlobalExceptionHandler(Messages messages) {
    this.messages = messages;
  }

  @ExceptionHandler(NotFoundException.class)
  ProblemDetail handleNotFound(NotFoundException ex) {
    return Problems.of(HttpStatus.NOT_FOUND, Problems.NOT_FOUND, messages.get(ex));
  }

  @ExceptionHandler(ConflictException.class)
  ProblemDetail handleConflict(ConflictException ex) {
    return Problems.of(HttpStatus.CONFLICT, Problems.CONFLICT, messages.get(ex));
  }

  @ExceptionHandler(InvalidLinkException.class)
  ProblemDetail handleInvalidLink(InvalidLinkException ex) {
    return Problems.of(HttpStatus.BAD_REQUEST, Problems.INVALID_LINK, messages.get(ex));
  }

  @ExceptionHandler(InvalidFieldException.class)
  ProblemDetail handleInvalidField(InvalidFieldException ex) {
    ProblemDetail body =
        Problems.of(
            HttpStatus.BAD_REQUEST,
            Problems.VALIDATION_FAILED,
            messages.get("error.validationFailed"));
    body.setProperty("errors", Map.of(ex.field(), messages.get(ex)));
    return body;
  }

  @ExceptionHandler(InvalidCursorException.class)
  ProblemDetail handleInvalidCursor(InvalidCursorException ex) {
    return Problems.of(HttpStatus.BAD_REQUEST, Problems.INVALID_CURSOR, messages.get(ex));
  }

  @ExceptionHandler(InvalidSignatureException.class)
  ProblemDetail handleInvalidSignature(InvalidSignatureException ex) {
    return Problems.of(HttpStatus.UNAUTHORIZED, Problems.INVALID_SIGNATURE, messages.get(ex));
  }

  @ExceptionHandler(TooManyRequestsException.class)
  ResponseEntity<ProblemDetail> handleTooManyRequests(TooManyRequestsException ex) {
    ProblemDetail body =
        Problems.of(HttpStatus.TOO_MANY_REQUESTS, Problems.TOO_MANY_REQUESTS, messages.get(ex));
    ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS);
    Duration retryAfter = ex.retryAfter();
    if (retryAfter != null) {
      // RFC 9110: whole seconds. Rounded up, so a client that waits exactly this long gets in.
      long seconds = Math.max(1, (retryAfter.toMillis() + 999) / 1000);
      response.header(HttpHeaders.RETRY_AFTER, Long.toString(seconds));
      body.setProperty("retryAfter", seconds);
    }
    return response.body(body);
  }

  @ExceptionHandler(ForbiddenException.class)
  ProblemDetail handleForbidden(ForbiddenException ex) {
    return Problems.of(HttpStatus.FORBIDDEN, Problems.FORBIDDEN, messages.get(ex));
  }

  /** {@code @PreAuthorize} and friends, thrown inside a controller. */
  @ExceptionHandler(AccessDeniedException.class)
  ProblemDetail handleAccessDenied() {
    return Problems.of(HttpStatus.FORBIDDEN, Problems.FORBIDDEN, messages.get("error.forbidden"));
  }

  /** Anything not handled above: log it, tell the client nothing about it. */
  @ExceptionHandler(Exception.class)
  ProblemDetail handleUnexpected(Exception ex) {
    log.error("Unhandled exception", ex);
    return Problems.of(
        HttpStatus.INTERNAL_SERVER_ERROR, Problems.INTERNAL_ERROR, messages.get("error.internal"));
  }

  @Override
  protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    ProblemDetail body =
        Problems.of(
            HttpStatus.BAD_REQUEST,
            Problems.VALIDATION_FAILED,
            messages.get("error.validationFailed"));
    Map<String, String> errors = new LinkedHashMap<>();
    ex.getBindingResult()
        .getFieldErrors()
        .forEach(error ->
            errors.putIfAbsent(
                error.getField(),
                Objects.requireNonNullElseGet(
                    error.getDefaultMessage(), () -> messages.get("error.invalidValue"))));
    body.setProperty("errors", errors);
    return handleExceptionInternal(ex, body, headers, status, request);
  }

  /** Problems Spring MVC raises itself (405, 415, bad parameters...) get a type too. */
  @Override
  protected @Nullable ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      @Nullable Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    // Spring fills in the body for its own exceptions inside super, so look at the result.
    ResponseEntity<Object> response =
        super.handleExceptionInternal(ex, body, headers, statusCode, request);
    if (response != null
        && response.getBody() instanceof ProblemDetail problem
        && (problem.getType() == null || ABOUT_BLANK.equals(problem.getType()))) {
      problem.setType(URI.create(Problems.TYPE_PREFIX + Problems.typeForStatus(statusCode)));
    }
    return response;
  }
}
