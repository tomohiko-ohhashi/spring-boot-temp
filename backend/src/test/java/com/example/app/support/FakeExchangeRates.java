package com.example.app.support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Stands in for the exchange rate API (api.frankfurter.dev) in tests: answers with rates, or with
 * the statuses queued by {@link #failNext}, and remembers each request's query.
 */
public final class FakeExchangeRates implements AutoCloseable {

  /** What the real API answers (with an extra field, which the client must ignore). */
  public static final String RATES =
      """
      {"amount":1.0,"base":"JPY","date":"2026-12-11","rates":{"EUR":0.0057,"USD":0.0062}}\
      """;

  private final HttpServer server;
  private final Deque<Integer> failures = new ArrayDeque<>();
  private final List<String> queries = new CopyOnWriteArrayList<>();

  public FakeExchangeRates() {
    try {
      server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    server.createContext(
        "/latest",
        exchange -> {
          queries.add(exchange.getRequestURI().getQuery());
          Integer failure;
          synchronized (failures) {
            failure = failures.poll();
          }
          if (failure != null) {
            exchange.sendResponseHeaders(failure, -1);
          } else {
            byte[] body = RATES.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
          }
          exchange.close();
        });
    server.start();
  }

  public String baseUrl() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  /** The next requests answer these statuses, one each, before rates again. */
  public void failNext(int... statuses) {
    synchronized (failures) {
      for (int status : statuses) {
        failures.add(status);
      }
    }
  }

  public List<String> queries() {
    return queries;
  }

  public void reset() {
    synchronized (failures) {
      failures.clear();
    }
    queries.clear();
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
