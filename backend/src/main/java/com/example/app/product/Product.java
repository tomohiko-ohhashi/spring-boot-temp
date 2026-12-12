package com.example.app.product;

import java.time.Instant;
import java.util.UUID;

/** A row of the {@code products} table (see V5__create_products.sql). */
public record Product(
    UUID id,
    String sku,
    String name,
    int price,
    boolean active,
    Instant createdAt,
    Instant updatedAt,
    long version) {}
