package com.example.app.product;

import com.example.app.common.ApiPaths;
import com.example.app.common.LikePatterns;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.PRODUCTS)
@Tag(name = "products")
public class ProductController {

  private final ProductMapper products;

  ProductController(ProductMapper products) {
    this.products = products;
  }

  public record ProductResponse(UUID id, String sku, String name, int price) {

    public static ProductResponse from(Product product) {
      return new ProductResponse(product.id(), product.sku(), product.name(), product.price());
    }
  }

  /** Products that can be added to a cart; {@code q} matches SKU or name. */
  @GetMapping
  public List<ProductResponse> list(@ParameterObject @Valid ProductAdminDtos.ProductSearch search) {
    return products
        .findActive(LikePatterns.contains(search.q()), LikePatterns.words(search.q()))
        .stream()
        .map(ProductResponse::from)
        .toList();
  }
}
