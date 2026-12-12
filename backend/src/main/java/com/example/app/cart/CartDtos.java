package com.example.app.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link CartController}. */
public final class CartDtos {

  private CartDtos() {}

  public record SetQuantityRequest(@Min(1) @Max(99) int quantity) {}

  /** Prices come from the database at read time, never from the client or the cache. */
  public record CartLineResponse(
      UUID productId, String sku, String name, int unitPrice, int quantity, long subtotal) {}

  /**
   * @param expiresAt when the cart is dropped if nobody touches it; null for an empty cart
   */
  public record CartResponse(
      List<CartLineResponse> items,
      int itemCount,
      long total,
      @Schema(
              types = {"string", "null"},
              format = "date-time")
          @Nullable Instant expiresAt) {

    static CartResponse empty() {
      return new CartResponse(List.of(), 0, 0, null);
    }
  }
}
