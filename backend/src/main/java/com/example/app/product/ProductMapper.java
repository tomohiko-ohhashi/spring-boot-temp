package com.example.app.product;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.cursor.Cursor;
import org.jspecify.annotations.Nullable;

/** SQL lives in resources/mapper/ProductMapper.xml. */
@Mapper
public interface ProductMapper {

  /**
   * Products that can be bought, by name. With a search, {@code query} (a LIKE pattern) matches SKU
   * or name and {@code words} (the same text as typed) also finds names with a similar word.
   */
  List<Product> findActive(
      @Param("query") @Nullable String query, @Param("words") @Nullable String words);

  Optional<Product> findActiveById(UUID id);

  /** Active products among {@code ids}; missing or inactive ones are left out. */
  List<Product> findActiveByIds(@Param("ids") Collection<UUID> ids);

  /** Every product, sold or not, newest first; {@code query} matches SKU or name. */
  List<Product> findPage(
      @Param("query") @Nullable String query,
      @Param("limit") int limit,
      @Param("offset") long offset);

  long count(@Param("query") @Nullable String query);

  /** Every product, oldest first, read in chunks; use inside a transaction and close it. */
  Cursor<Product> streamAll();

  /** The products among these SKUs; ones that do not exist are left out. */
  List<Product> findBySkus(@Param("skus") Collection<String> skus);

  Optional<Product> findById(UUID id);

  Product insert(
      @Param("sku") String sku,
      @Param("name") String name,
      @Param("price") int price,
      @Param("active") boolean active);

  /** Updates if {@code version} is still current; empty when someone else saved first. */
  Optional<Product> update(
      @Param("id") UUID id,
      @Param("sku") String sku,
      @Param("name") String name,
      @Param("price") int price,
      @Param("active") boolean active,
      @Param("version") long version,
      @Param("now") Instant now);

  /**
   * Sets a price from another system, unless the product changed after {@code changedAt} (an older
   * message that arrived late must not undo a newer change). Returns 0 when it did not.
   */
  int updatePriceIfOlder(
      @Param("sku") String sku, @Param("price") int price, @Param("changedAt") Instant changedAt);

  /** Takes a product off sale from another system, with the same rule; returns 0 when not. */
  int deactivateIfOlder(@Param("sku") String sku, @Param("changedAt") Instant changedAt);
}
