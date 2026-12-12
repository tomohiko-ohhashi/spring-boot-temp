package com.example.app.cart;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class CartIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Autowired StringRedisTemplate redis;

  ApiClient alice;
  ApiClient bob;
  String mug;
  String tee;

  @BeforeEach
  void setUp() {
    alice = registeredUser();
    bob = registeredUser();
    JsonNode products = alice.get("/api/products").json();
    mug = productId(products, "MUG-001");
    tee = productId(products, "TEE-001");
  }

  @Test
  void addChangeRemoveAndClear() {
    var empty = alice.get("/api/cart").json();
    assertThat(empty.get("items").size()).isZero();
    assertThat(empty.get("expiresAt").isNull()).isTrue();

    alice.put("/api/cart/items/" + mug, Map.of("quantity", 2));
    var cart = alice.put("/api/cart/items/" + tee, Map.of("quantity", 1));
    assertThat(cart.status()).isEqualTo(200);
    assertThat(cart.json().get("items").size()).isEqualTo(2);
    assertThat(cart.json().get("itemCount").asInt()).isEqualTo(3);
    assertThat(cart.json().get("total").asLong()).isEqualTo(2 * 1200 + 2800);
    Instant expiresAt = Instant.parse(cart.json().get("expiresAt").asString());
    assertThat(expiresAt)
        .isBetween(Instant.now().plus(Duration.ofDays(6)), Instant.now().plus(Duration.ofDays(8)));

    var changed = alice.put("/api/cart/items/" + mug, Map.of("quantity", 5));
    assertThat(changed.json().get("total").asLong()).isEqualTo(5 * 1200 + 2800);

    assertThat(alice.delete("/api/cart/items/" + tee).status()).isEqualTo(204);
    assertThat(alice.get("/api/cart").json().get("items").size()).isEqualTo(1);

    assertThat(alice.delete("/api/cart").status()).isEqualTo(204);
    assertThat(alice.get("/api/cart").json().get("items").size()).isZero();
  }

  @Test
  void cartsArePerUser() {
    alice.put("/api/cart/items/" + mug, Map.of("quantity", 1));
    assertThat(bob.get("/api/cart").json().get("items").size()).isZero();
  }

  @Test
  void cartIsStoredInValkeyWithATimeToLive() {
    alice.put("/api/cart/items/" + mug, Map.of("quantity", 1));
    String userId = alice.get("/api/auth/me").json().get("id").asString();

    assertThat(redis.opsForHash().get("cart:" + userId, mug)).isEqualTo("1");
    assertThat(redis.getExpire("cart:" + userId)).isPositive();
  }

  @Test
  void rejectsUnknownProductsAndBadQuantities() {
    assertThat(alice.put("/api/cart/items/" + UUID.randomUUID(), Map.of("quantity", 1)).status())
        .isEqualTo(404);
    assertThat(alice.put("/api/cart/items/" + mug, Map.of("quantity", 0)).status()).isEqualTo(400);
    assertThat(alice.put("/api/cart/items/" + mug, Map.of("quantity", 100)).status())
        .isEqualTo(400);
  }

  @Test
  void needsLogin() {
    assertThat(new ApiClient(port).get("/api/cart").status()).isEqualTo(401);
  }

  private static String productId(JsonNode products, String sku) {
    for (JsonNode product : products) {
      if (product.get("sku").asString().equals(sku)) {
        return product.get("id").asString();
      }
    }
    throw new AssertionError("demo product " + sku + " not seeded");
  }

  private ApiClient registeredUser() {
    ApiClient client = new ApiClient(port);
    var response =
        client.post(
            "/api/auth/register",
            Map.of(
                "email",
                "cart-" + UUID.randomUUID() + "@example.com",
                "password",
                "correct-horse-battery",
                "displayName",
                "Shopper",
                "acceptTerms",
                true));
    assertThat(response.status()).isEqualTo(201);
    return client;
  }
}
