package com.example.app.product;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ConflictException;
import com.example.app.common.LikePatterns;
import com.example.app.common.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catalog maintenance. Products are never deleted: stopping sales ({@code active = false}) keeps
 * old carts and orders pointing at a real row.
 */
@Service
class ProductAdminService {

  private final ProductMapper products;
  private final Clock clock;
  private final AuditLog audit;

  ProductAdminService(ProductMapper products, Clock clock, AuditLog audit) {
    this.products = products;
    this.clock = clock;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  List<Product> search(@Nullable String query, int limit, long offset) {
    return products.findPage(LikePatterns.contains(query), limit, offset);
  }

  @Transactional(readOnly = true)
  long count(@Nullable String query) {
    return products.count(LikePatterns.contains(query));
  }

  @Transactional
  Product create(ProductAdminDtos.ProductRequest request) {
    Product product;
    try {
      product =
          products.insert(request.sku(), request.name().trim(), request.price(), request.active());
    } catch (DuplicateKeyException e) {
      throw skuTaken(request.sku());
    }
    audit
        .event(AuditAction.PRODUCT_CREATED)
        .target("product", product.id())
        .detail("sku", product.sku())
        .detail("name", product.name())
        .detail("price", product.price())
        .detail("active", product.active())
        .record();
    return product;
  }

  @Transactional
  Product update(UUID id, ProductAdminDtos.ProductUpdateRequest request) {
    Product before = products.findById(id).orElseThrow(ProductAdminService::notFound);
    Product after = save(id, request);
    AuditLog.Event event = audit.event(AuditAction.PRODUCT_UPDATED).target("product", id);
    changed(event, "sku", before.sku(), after.sku());
    changed(event, "name", before.name(), after.name());
    changed(event, "price", before.price(), after.price());
    changed(event, "active", before.active(), after.active());
    event.record();
    return after;
  }

  /** Puts "price": {"from": 1200, "to": 1500} in the event when the value changed. */
  private static void changed(AuditLog.Event event, String field, Object from, Object to) {
    if (!from.equals(to)) {
      event.detail(field, Map.of("from", from, "to", to));
    }
  }

  private Product save(UUID id, ProductAdminDtos.ProductUpdateRequest request) {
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
              return notFound();
            }
            return new ConflictException(
                "Someone else changed this product. Reload it and try again.");
          });
    } catch (DuplicateKeyException e) {
      throw skuTaken(request.sku());
    }
  }

  private static NotFoundException notFound() {
    return new NotFoundException("Product not found.");
  }

  private static ConflictException skuTaken(String sku) {
    return new ConflictException("The SKU " + sku + " is already used.");
  }
}
