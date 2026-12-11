package com.example.app.graphql;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class GraphQlIntegrationTest {

  private static final String PASSWORD = "correct-horse-battery";

  @Value("${local.server.port}")
  int port;

  @Test
  void oneRequestReadsTheUserTheirNotesAndTheirCart() {
    ApiClient client = register();
    client.post(ApiPaths.NOTES, Map.of("title", "First", "body", "a"));
    client.post(ApiPaths.NOTES, Map.of("title", "Second", "body", "b"));
    JsonNode product = client.get(ApiPaths.PRODUCTS).json().get(0);
    String productId = product.get("id").asString();
    client.put(ApiPaths.CART + "/items/" + productId, Map.of("quantity", 2));

    JsonNode data =
        query(
                client,
                """
                {
                  me {
                    displayName
                    notes(first: 1) { nodes { title } endCursor hasNextPage }
                    cart { itemCount total lines { quantity subtotal product { id name price } } }
                  }
                }
                """,
                null)
            .get("data")
            .get("me");

    assertThat(data.get("displayName").asString()).isEqualTo("Graph Test");
    JsonNode notes = data.get("notes");
    assertThat(notes.get("nodes")).hasSize(1);
    assertThat(notes.get("nodes").get(0).get("title").asString()).isEqualTo("Second");
    assertThat(notes.get("hasNextPage").asBoolean()).isTrue();

    JsonNode line = data.get("cart").get("lines").get(0);
    assertThat(line.get("product").get("id").asString()).isEqualTo(productId);
    assertThat(line.get("quantity").asInt()).isEqualTo(2);
    assertThat(line.get("subtotal").asInt()).isEqualTo(product.get("price").asInt() * 2);
    assertThat(data.get("cart").get("itemCount").asInt()).isEqualTo(2);
  }

  @Test
  void theNextPageFollowsEndCursor() {
    ApiClient client = register();
    for (String title : new String[] {"One", "Two", "Three"}) {
      client.post(ApiPaths.NOTES, Map.of("title", title, "body", ""));
    }
    String page =
        "query Page($after: String) { me { notes(first: 2, after: $after) {"
            + " nodes { title } endCursor hasNextPage } } }";
    JsonNode first = query(client, page, null).get("data").get("me").get("notes");
    JsonNode second =
        query(client, page, Map.of("after", first.get("endCursor").asString()))
            .get("data")
            .get("me")
            .get("notes");
    assertThat(second.get("nodes")).hasSize(1);
    assertThat(second.get("nodes").get(0).get("title").asString()).isEqualTo("One");
    assertThat(second.get("hasNextPage").asBoolean()).isFalse();
    assertThat(second.get("endCursor").isNull()).isTrue();
  }

  @Test
  void productsCanBeSearched() {
    ApiClient client = register();
    JsonNode all = client.get(ApiPaths.PRODUCTS).json();
    String sku = all.get(0).get("sku").asString();
    JsonNode found =
        query(
                client,
                "query Find($q: String) { products(query: $q) { sku } }",
                Map.of("q", sku.toLowerCase()))
            .get("data")
            .get("products");
    assertThat(found).hasSize(1);
    assertThat(found.get(0).get("sku").asString()).isEqualTo(sku);
  }

  @Test
  void createNoteUsesTheSameRulesAsRest() {
    ApiClient client = register();
    String mutation =
        "mutation Create($input: CreateNoteInput!) { createNote(input: $input) { id title } }";

    JsonNode created =
        query(client, mutation, Map.of("input", Map.of("title", "  Via GraphQL ", "body", "x")));
    assertThat(created.get("data").get("createNote").get("title").asString())
        .isEqualTo("Via GraphQL");
    String id = created.get("data").get("createNote").get("id").asString();
    assertThat(client.get(ApiPaths.NOTES + "/" + id).status()).isEqualTo(200);

    JsonNode rejected = query(client, mutation, Map.of("input", Map.of("title", " ", "body", "x")));
    JsonNode error = rejected.get("errors").get(0);
    assertThat(error.get("extensions").get("classification").asString()).isEqualTo("BAD_REQUEST");
    assertThat(error.get("message").asString()).startsWith("input.title:");
    assertThat(rejected.get("data").isNull()).isTrue();
  }

  @Test
  void aBadCursorIsABadRequest() {
    JsonNode response =
        query(register(), "{ me { notes(after: \"nonsense\") { hasNextPage } } }", null);
    assertThat(response.get("errors").get(0).get("extensions").get("classification").asString())
        .isEqualTo("BAD_REQUEST");
  }

  @Test
  void itNeedsALoginAndACsrfToken() {
    ApiClient anonymous = new ApiClient(port);
    assertThat(anonymous.post(ApiPaths.GRAPHQL, body("{ me { id } }", null)).status())
        .isEqualTo(401);
    ApiClient user = register();
    assertThat(user.postWithoutCsrf(ApiPaths.GRAPHQL, body("{ me { id } }", null)).status())
        .isEqualTo(403);
  }

  @Test
  void deeplyNestedQueriesAreRejectedBeforeTheyRun() {
    // Introspection types refer to each other, so a query can nest as deep as it likes.
    String deep =
        "{ __schema { types { fields { type { ofType { ofType { ofType { ofType { name }"
            + " } } } } } } } }";
    JsonNode response = query(register(), deep, null);
    assertThat(response.get("errors").get(0).get("message").asString())
        .contains("maximum query depth");
    assertThat(response.has("data")).isFalse();
  }

  private ApiClient register() {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            ApiPaths.AUTH_REGISTER,
            Map.of(
                "email",
                "graph-" + UUID.randomUUID() + "@example.com",
                "password",
                PASSWORD,
                "displayName",
                "Graph Test",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }

  /** GraphQL over HTTP: always POST {query, variables}, and the answer is 200 even for errors. */
  private static JsonNode query(
      ApiClient client, String query, @Nullable Map<String, Object> variables) {
    var response = client.post(ApiPaths.GRAPHQL, body(query, variables));
    assertThat(response.status()).as(response.body()).isEqualTo(200);
    return response.json();
  }

  private static Map<String, Object> body(String query, @Nullable Map<String, Object> variables) {
    Map<String, Object> body = new HashMap<>();
    body.put("query", query);
    if (variables != null) {
      body.put("variables", variables);
    }
    return body;
  }
}
