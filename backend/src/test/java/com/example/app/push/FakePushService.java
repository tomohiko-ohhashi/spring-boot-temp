package com.example.app.push;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A push service on localhost, standing in for FCM or Mozilla's: it keeps what it is sent and
 * answers 201, or the status set for an endpoint.
 */
final class FakePushService implements AutoCloseable {

  /** One request as the push service saw it. */
  record Received(String path, Map<String, List<String>> headers, byte[] body) {

    String header(String name) {
      return headers.entrySet().stream()
          .filter(entry -> entry.getKey().equalsIgnoreCase(name))
          .map(entry -> entry.getValue().getFirst())
          .findFirst()
          .orElse(null);
    }
  }

  private final HttpServer server;
  private final List<Received> received = new CopyOnWriteArrayList<>();
  private final Map<String, Integer> statuses = new ConcurrentHashMap<>();

  FakePushService() {
    try {
      server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    server.createContext(
        "/",
        exchange -> {
          String path = exchange.getRequestURI().getPath();
          received.add(
              new Received(
                  path,
                  Map.copyOf(exchange.getRequestHeaders()),
                  exchange.getRequestBody().readAllBytes()));
          exchange.sendResponseHeaders(statuses.getOrDefault(path, 201), -1);
          exchange.close();
        });
    server.start();
  }

  /** A new endpoint URL, as a browser would get from its push service. */
  String newEndpoint() {
    return "http://localhost:" + server.getAddress().getPort() + "/push/" + UUID.randomUUID();
  }

  /** Answers {@code status} for this endpoint from now on. */
  void answer(String endpoint, int status) {
    statuses.put(pathOf(endpoint), status);
  }

  List<Received> receivedAt(String endpoint) {
    String path = pathOf(endpoint);
    return received.stream().filter(request -> request.path().equals(path)).toList();
  }

  private static String pathOf(String endpoint) {
    return endpoint.substring(endpoint.indexOf("/push/"));
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
