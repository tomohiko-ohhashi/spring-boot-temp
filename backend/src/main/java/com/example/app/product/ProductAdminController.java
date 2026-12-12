package com.example.app.product;

import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import com.example.app.product.ProductAdminDtos.ProductAdminResponse;
import com.example.app.product.ProductAdminDtos.ProductImportResponse;
import com.example.app.ratelimit.RateLimit;
import com.example.app.user.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.util.UriComponentsBuilder;

/** The product master maintenance screen. The shop itself uses {@link ProductController}. */
@RestController
@Tag(name = "admin")
@RequirePermission(Permission.PRODUCT_WRITE)
public class ProductAdminController {

  private final ProductAdminService service;
  private final ProductCsvService csv;

  ProductAdminController(ProductAdminService service, ProductCsvService csv) {
    this.service = service;
    this.csv = csv;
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

  @Operation(
      summary = "Every product as CSV",
      description =
          "Columns sku,name,price,active; UTF-8 with a byte order mark so Excel reads it. The same"
              + " file can be edited and imported back.")
  @ApiResponse(
      responseCode = "200",
      content = @Content(mediaType = "text/csv", schema = @Schema(type = "string")))
  @GetMapping(ApiPaths.ADMIN_PRODUCTS_CSV)
  public ResponseEntity<StreamingResponseBody> exportProducts() {
    csv.recordExport();
    StreamingResponseBody body =
        out -> {
          Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
          csv.export(writer);
          writer.flush();
        };
    return ResponseEntity.ok()
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .cacheControl(CacheControl.noStore())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("products.csv").build().toString())
        .body(body);
  }

  @Operation(
      summary = "Add and change products from a CSV file",
      description =
          "Multipart field file, in the export's format (UTF-8 or Shift_JIS). New SKUs are added,"
              + " changed ones updated, missing ones left alone. All or nothing: with any error"
              + " nothing is saved and the answer lists the lines to fix. dryRun=true only checks."
              + " 400 when the file as a whole cannot be read (errors.file).")
  @RateLimit("upload")
  @PostMapping(path = ApiPaths.ADMIN_PRODUCTS_CSV, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ProductImportResponse importProducts(
      @RequestPart("file") MultipartFile file, @RequestParam(defaultValue = "false") boolean dryRun)
      throws IOException {
    return csv.importCsv(file.getOriginalFilename(), file.getBytes(), dryRun);
  }
}
