package com.example.app.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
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
          @Pattern(regexp = "^[A-Z0-9][A-Z0-9-]*$", message = "{validation.sku}")
          String sku,
      @NotBlank @Size(max = 200) String name,
      @Min(0) @Max(10_000_000) int price,
      boolean active) {}

  /** Same fields plus the version that was edited, for optimistic locking. */
  public record ProductUpdateRequest(
      @NotBlank
          @Size(max = 64)
          @Pattern(regexp = "^[A-Z0-9][A-Z0-9-]*$", message = "{validation.sku}")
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

  /**
   * What a CSV import did, or would do: {@code applied} is true only when it saved, which needs a
   * file without errors and {@code dryRun=false}. The counts are the plan either way.
   *
   * @param rows data lines in the file
   * @param created new SKUs
   * @param updated SKUs whose name, price or selling flag differ
   * @param unchanged SKUs already exactly as in the file
   * @param errorCount every error; {@code errors} lists the first {@value
   *     ProductCsvService#MAX_ERRORS}
   */
  public record ProductImportResponse(
      int rows,
      int created,
      int updated,
      int unchanged,
      int errorCount,
      List<ProductImportError> errors,
      boolean applied) {}

  /**
   * One thing to fix in the file.
   *
   * @param line the spreadsheet row (the header is row 1)
   * @param sku the SKU as typed on that line, to find it
   * @param field the CSV column
   */
  public record ProductImportError(long line, String sku, String field, String message) {}

  /** Search box text; matches SKU or name, case-insensitively. */
  public record ProductSearch(@Nullable @Size(max = 100) String q) {}
}
