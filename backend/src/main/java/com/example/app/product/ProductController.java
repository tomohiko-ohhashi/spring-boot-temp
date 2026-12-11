package com.example.app.product;

import com.example.app.common.ApiPaths;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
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

    static ProductResponse from(Product product) {
      return new ProductResponse(product.id(), product.sku(), product.name(), product.price());
    }
  }

  /** Products that can be added to a cart. */
  @GetMapping
  public List<ProductResponse> list() {
    return products.findActive().stream().map(ProductResponse::from).toList();
  }
}
