package com.example.app.product;

import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Product changes that come from another system (the inventory webhook sample), as opposed to the
 * admin screen. The newer change wins: each carries the time it happened at the source.
 */
@Service
public class ProductFeed {

  private final ProductMapper products;

  ProductFeed(ProductMapper products) {
    this.products = products;
  }

  /** Returns false when the SKU is unknown or the product changed later than this. */
  @Transactional
  public boolean priceChanged(String sku, int price, Instant changedAt) {
    return products.updatePriceIfOlder(sku, price, changedAt) > 0;
  }

  /** Returns false when the SKU is unknown or the product changed later than this. */
  @Transactional
  public boolean discontinued(String sku, Instant changedAt) {
    return products.deactivateIfOlder(sku, changedAt) > 0;
  }
}
