package com.example.app.product;

import com.example.app.common.ConflictException;
import com.example.app.common.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Catalog maintenance. Products are never deleted: stopping sales ({@code active = false}) keeps
 * old carts and orders pointing at a real row.
 */
@Service
class ProductAdminService {

  private final ProductMapper products;
  private final Clock clock;

  ProductAdminService(ProductMapper products, Clock clock) {
    this.products = products;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  List<Product> search(@Nullable String query, int limit, long offset) {
    return products.findPage(likePattern(query), limit, offset);
  }

  @Transactional(readOnly = true)
  long count(@Nullable String query) {
    return products.count(likePattern(query));
  }

  @Transactional
  Product create(ProductAdminDtos.ProductRequest request) {
    try {
      return products.insert(
          request.sku(), request.name().trim(), request.price(), request.active());
    } catch (DuplicateKeyException e) {
      throw skuTaken(request.sku());
    }
  }

  @Transactional
  Product update(UUID id, ProductAdminDtos.ProductUpdateRequest request) {
    try {
      return products
          .update(
              id,
              request.sku(),
              request.name().trim(),
              request.price(),
              request.active(),
              request.version(),
              clock.instant())
          .orElseThrow(() -> {
            if (products.findById(id).isEmpty()) {
              return new NotFoundException("Product not found.");
            }
            return new ConflictException(
                "Someone else changed this product. Reload it and try again.");
          });
    } catch (DuplicateKeyException e) {
      throw skuTaken(request.sku());
    }
  }

  private static ConflictException skuTaken(String sku) {
    return new ConflictException("The SKU " + sku + " is already used.");
  }

  /** The search text as a LIKE pattern part, with LIKE's own wildcards taken literally. */
  private static @Nullable String likePattern(@Nullable String query) {
    if (!StringUtils.hasText(query)) {
      return null;
    }
    return query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
