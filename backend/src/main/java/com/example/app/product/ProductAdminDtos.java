package com.example.app.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Bodies of {@link ProductAdminController}. */
public final class ProductAdminDtos {

  private ProductAdminDtos() {}

  /**
   * @param sku the code people search by; upper-case letters, digits and hyphens
   * @param price in the smallest currency unit (yen, cents)
   * @param active false hides the product from the shop
   */
  public record ProductRequest(
      @NotBlank
          @Size(max = 64)
          @Pattern(regexp = "^[A-Z0-9][A-Z0-9-]*$", message = "use A-Z, 0-9 and hyphens")
          String sku,
      @NotBlank @Size(max = 200) String name,
      @Min(0) @Max(10_000_000) int price,
      boolean active) {}

  /** Same fields plus the version that was edited, for optimistic locking. */
  public record ProductUpdateRequest(
      @NotBlank
          @Size(max = 64)
          @Pattern(regexp = "^[A-Z0-9][A-Z0-9-]*$", message = "use A-Z, 0-9 and hyphens")
          String sku,
      @NotBlank @Size(max = 200) String name,
      @Min(0) @Max(10_000_000) int price,
      boolean active,
      @Min(0) long version) {}

  /** A product as the maintenance screen shows it, including inactive ones. */
  public record ProductAdminResponse(
      UUID id,
      String sku,
      String name,
      int price,
      boolean active,
      Instant createdAt,
      Instant updatedAt,
      long version) {

    static ProductAdminResponse from(Product product) {
      return new ProductAdminResponse(
          product.id(),
          product.sku(),
          product.name(),
          product.price(),
          product.active(),
          product.createdAt(),
          product.updatedAt(),
          product.version());
    }
  }

  /** Search box text; matches SKU or name, case-insensitively. */
  public record ProductSearch(@Nullable @Size(max = 100) String q) {}
}
