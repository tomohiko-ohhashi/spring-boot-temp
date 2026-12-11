package com.example.app.cart;

import com.example.app.cart.CartDtos.CartLineResponse;
import com.example.app.cart.CartDtos.CartResponse;
import com.example.app.common.ConflictException;
import com.example.app.common.NotFoundException;
import com.example.app.product.Product;
import com.example.app.product.ProductMapper;
import com.example.app.user.UserDeletedEvent;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Shopping carts in Valkey (Redis-compatible): short-lived data that does not belong in PostgreSQL.
 *
 * <p>One hash per user, {@code cart:<userId>}, maps product id to quantity. The key expires after
 * {@code app.cart.ttl} without changes, so abandoned carts clean themselves up. Only ids and
 * quantities are cached; names and prices are read from PostgreSQL every time.
 *
 * <p>Each call touches a single key, which keeps it working on a Valkey cluster (ElastiCache
 * Serverless) as well as on a single local server.
 */
@Service
public class CartService {

  private final StringRedisTemplate redis;
  private final HashOperations<String, String, String> hash;
  private final ProductMapper products;
  private final CartProperties properties;
  private final Clock clock;

  CartService(
      StringRedisTemplate redis, ProductMapper products, CartProperties properties, Clock clock) {
    this.redis = redis;
    this.hash = redis.opsForHash();
    this.products = products;
    this.properties = properties;
    this.clock = clock;
  }

  public CartResponse get(UUID userId) {
    String key = key(userId);
    Map<UUID, Integer> quantities = new LinkedHashMap<>();
    List<String> stale = new ArrayList<>();
    hash.entries(key)
        .forEach((field, value) -> {
          try {
            quantities.put(UUID.fromString(field), Integer.parseInt(value));
          } catch (IllegalArgumentException e) {
            stale.add(field);
          }
        });
    if (quantities.isEmpty()) {
      removeFields(key, stale);
      return CartResponse.empty();
    }

    Map<UUID, Product> found =
        products.findActiveByIds(quantities.keySet()).stream()
            .collect(Collectors.toMap(Product::id, Function.identity()));
    List<CartLineResponse> lines = new ArrayList<>();
    quantities.forEach((productId, quantity) -> {
      Product product = found.get(productId);
      if (product == null) {
        stale.add(productId.toString()); // deleted or no longer sold
      } else {
        lines.add(
            new CartLineResponse(
                product.id(),
                product.sku(),
                product.name(),
                product.price(),
                quantity,
                (long) product.price() * quantity));
      }
    });
    removeFields(key, stale);
    if (lines.isEmpty()) {
      return CartResponse.empty();
    }

    lines.sort(
        Comparator.comparing(CartLineResponse::name).thenComparing(CartLineResponse::productId));
    Long seconds = redis.getExpire(key);
    return new CartResponse(
        List.copyOf(lines),
        lines.stream().mapToInt(CartLineResponse::quantity).sum(),
        lines.stream().mapToLong(CartLineResponse::subtotal).sum(),
        seconds != null && seconds > 0 ? clock.instant().plusSeconds(seconds) : null);
  }

  /** Puts a product in the cart with this quantity, or changes the quantity if it is there. */
  public CartResponse setQuantity(UUID userId, UUID productId, int quantity) {
    if (products.findActiveById(productId).isEmpty()) {
      throw new NotFoundException("Product not found.");
    }
    String key = key(userId);
    String field = productId.toString();
    if (!hash.hasKey(key, field) && hash.size(key) >= properties.maxLines()) {
      throw new ConflictException(
          "The cart can hold up to " + properties.maxLines() + " different products.");
    }
    hash.put(key, field, Integer.toString(quantity));
    redis.expire(key, properties.ttl());
    return get(userId);
  }

  public void remove(UUID userId, UUID productId) {
    hash.delete(key(userId), productId.toString());
  }

  /** A deleted account's cart goes with it. */
  @TransactionalEventListener
  void onUserDeleted(UserDeletedEvent event) {
    clear(event.userId());
  }

  public void clear(UUID userId) {
    redis.delete(key(userId));
  }

  private void removeFields(String key, List<String> fields) {
    if (!fields.isEmpty()) {
      hash.delete(key, fields.toArray());
    }
  }

  private static String key(UUID userId) {
    return "cart:" + userId;
  }
}
