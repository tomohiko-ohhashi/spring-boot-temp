package com.example.app.product;

import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import com.example.app.product.ProductAdminDtos.ProductAdminResponse;
import com.example.app.user.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/** The product master maintenance screen. The shop itself uses {@link ProductController}. */
@RestController
@Tag(name = "admin")
@RequirePermission(Permission.PRODUCT_WRITE)
public class ProductAdminController {

  private final ProductAdminService service;

  ProductAdminController(ProductAdminService service) {
    this.service = service;
  }

  @Operation(summary = "Every product, sold or not, newest first; q matches SKU or name")
  @GetMapping(ApiPaths.ADMIN_PRODUCTS)
  public PageResponse<ProductAdminResponse> list(
      @ParameterObject @Valid PageQuery page,
      @ParameterObject @Valid ProductAdminDtos.ProductSearch search) {
    return PageResponse.of(
            service.search(search.q(), page.pageSize(), page.offset()),
            page,
            service.count(search.q()))
        .map(ProductAdminResponse::from);
  }

  @Operation(summary = "Add a product", description = "409 when the SKU is already used.")
  @PostMapping(ApiPaths.ADMIN_PRODUCTS)
  public ResponseEntity<ProductAdminResponse> create(
      @Valid @RequestBody ProductAdminDtos.ProductRequest body) {
    Product product = service.create(body);
    return ResponseEntity.created(
            UriComponentsBuilder.fromPath(ApiPaths.ADMIN_PRODUCT).build(product.id()))
        .body(ProductAdminResponse.from(product));
  }

  @Operation(
      summary = "Change a product",
      description =
          "Send the version you edited; 409 when someone else saved first or the SKU is used."
              + " Set active to false to stop selling it.")
  @PutMapping(ApiPaths.ADMIN_PRODUCT)
  public ProductAdminResponse update(
      @PathVariable UUID id, @Valid @RequestBody ProductAdminDtos.ProductUpdateRequest body) {
    return ProductAdminResponse.from(service.update(id, body));
  }
}
