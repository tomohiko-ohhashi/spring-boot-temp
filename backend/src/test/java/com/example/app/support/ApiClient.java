package com.example.app.support;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A browser-like HTTP client for tests: keeps cookies (session + XSRF-TOKEN) and sends the CSRF
 * header on writes, exactly like the Next.js frontend does.
 */
public final class ApiClient {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final CookieManager cookies = new CookieManager();
  private final RestClient rest;
  private final String baseUrl;
  private @Nullable String acceptLanguage;

  public ApiClient(int port) {
    this(port, null);
  }

  /**
   * A client that appears to come from {@code clientIp}, the way the load balancer reports it in
   * X-Forwarded-For (the test connects from localhost, which the backend trusts as a proxy).
   */
  public ApiClient(int port, String clientIp) {
    this.baseUrl = "http://localhost:" + port;
    HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
    this.rest =
        RestClient.builder()
            .baseUrl(baseUrl)
            .defaultHeaders(headers -> {
              if (clientIp != null) {
                headers.set("X-Forwarded-For", clientIp);
              }
            })
            .requestInterceptor((request, body, execution) -> {
              if (acceptLanguage != null) {
                request.getHeaders().set(HttpHeaders.ACCEPT_LANGUAGE, acceptLanguage);
              }
              return execution.execute(request, body);
            })
            .requestFactory(new JdkClientHttpRequestFactory(http))
            .defaultStatusHandler(status -> true, (request, response) -> {})
            .build();
  }

  /** Sends this Accept-Language from now on, as the frontend does with the page's language. */
  public ApiClient acceptLanguage(String value) {
    this.acceptLanguage = value;
    return this;
  }

  public Response get(String path) {
    return send(HttpMethod.GET, path, null, false);
  }

  public Response post(String path, Object body) {
    return send(HttpMethod.POST, path, body, true);
  }

  public Response put(String path, Object body) {
    return send(HttpMethod.PUT, path, body, true);
  }

  public Response delete(String path) {
    return send(HttpMethod.DELETE, path, null, true);
  }

  /** Posts one file as the multipart field {@code file}, like a browser form. */
  public Response upload(String path, String fileName, byte[] content) {
    MultipartBodyBuilder parts = new MultipartBodyBuilder();
    parts.part("file", new ByteArrayResource(content)).filename(fileName);
    if (cookie("XSRF-TOKEN") == null) {
      get("/api/auth/csrf");
    }
    return rest.post()
        .uri(path)
        .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(parts.build())
        .exchange((req, res) -> {
          String text = new String(res.getBody().readAllBytes());
          return new Response(res.getStatusCode().value(), res.getHeaders(), text);
        });
  }

  /** A GET whose body is kept as bytes (files). */
  public Download download(String path) {
    return rest.get()
        .uri(path)
        .exchange((req, res) ->
            new Download(
                res.getStatusCode().value(), res.getHeaders(), res.getBody().readAllBytes()));
  }

  /** Sends a write without the CSRF header, to prove it is rejected. */
  public Response postWithoutCsrf(String path, Object body) {
    return send(HttpMethod.POST, path, body, false);
  }

  public Response login(String email, String password) {
    return post("/api/auth/login", new Credentials(email, password));
  }

  public String cookie(String name) {
    return cookies.getCookieStore().get(URI.create(baseUrl)).stream()
        .filter(cookie -> cookie.getName().equals(name))
        .map(HttpCookie::getValue)
        .findFirst()
        .orElse(null);
  }

  private Response send(HttpMethod method, String path, Object body, boolean withCsrf) {
    RestClient.RequestBodySpec request = rest.method(method).uri(path);
    if (withCsrf) {
      if (cookie("XSRF-TOKEN") == null) {
        get("/api/auth/csrf");
      }
      request.header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"));
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).body(body);
    }
    return request.exchange((req, res) -> {
      String text = new String(res.getBody().readAllBytes());
      return new Response(res.getStatusCode().value(), res.getHeaders(), text);
    });
  }

  public record Credentials(String email, String password) {}

  public record Download(int status, HttpHeaders headers, byte[] body) {}

  public record Response(int status, HttpHeaders headers, String body) {
    public JsonNode json() {
      return JSON.readTree(body);
    }
  }
}
