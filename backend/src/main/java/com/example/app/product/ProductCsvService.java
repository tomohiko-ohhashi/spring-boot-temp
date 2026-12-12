package com.example.app.product;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ConflictException;
import com.example.app.common.Messages;
import com.example.app.product.ProductAdminDtos.ProductImportError;
import com.example.app.product.ProductAdminDtos.ProductImportResponse;
import com.example.app.product.ProductAdminDtos.ProductRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.Writer;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.ibatis.cursor.Cursor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exports the product master as CSV and imports it back (see {@link ProductCsv} for the format).
 *
 * <p>An import adds the SKUs that are new and changes the ones that differ; SKUs missing from the
 * file are left alone (stop selling with {@code active = false}; products are never deleted). It is
 * all or nothing: one bad line and nothing is saved, and the answer lists the lines to fix. Every
 * line is checked with the same annotations as the form ({@link ProductRequest}).
 */
@Service
class ProductCsvService {

  /** Enough to fix a file; a file that is wrong everywhere is probably the wrong file. */
  static final int MAX_ERRORS = 100;

  private static final List<String> FIELD_ORDER = ProductCsv.HEADER;

  private final ProductMapper products;
  private final Validator validator;
  private final Messages messages;
  private final AuditLog audit;
  private final Clock clock;

  ProductCsvService(
      ProductMapper products, Validator validator, Messages messages, AuditLog audit, Clock clock) {
    this.products = products;
    this.validator = validator;
    this.messages = messages;
    this.audit = audit;
    this.clock = clock;
  }

  /** Recorded on the request thread; the file itself is written afterwards by {@link #export}. */
  @Transactional
  void recordExport() {
    audit.event(AuditAction.PRODUCTS_EXPORTED).detail("products", products.count(null)).record();
  }

  /** Streams every product from the database without holding them all in memory. */
  @Transactional(readOnly = true)
  void export(Writer out) throws IOException {
    try (Cursor<Product> cursor = products.streamAll()) {
      ProductCsv.write(out, cursor);
    }
  }

  @Transactional
  ProductImportResponse importCsv(@Nullable String fileName, byte[] content, boolean dryRun) {
    List<ProductCsv.Row> rows = ProductCsv.read(content);
    List<ProductImportError> errors = new ArrayList<>();
    Map<String, Long> firstLine = new HashMap<>();
    List<ProductRequest> lines = new ArrayList<>();
    for (ProductCsv.Row row : rows) {
      ProductRequest request = check(row, errors);
      if (request == null) {
        continue;
      }
      Long earlier = firstLine.putIfAbsent(request.sku(), row.line());
      if (earlier != null) {
        errors.add(
            error(row, "sku", messages.get("error.csv.duplicateSku", request.sku(), earlier)));
        continue;
      }
      lines.add(request);
    }

    Map<String, Product> existing =
        lines.isEmpty()
            ? Map.of()
            : products.findBySkus(firstLine.keySet()).stream()
                .collect(Collectors.toMap(Product::sku, Function.identity()));
    List<ProductRequest> toCreate = new ArrayList<>();
    List<Change> toUpdate = new ArrayList<>();
    int unchanged = 0;
    for (ProductRequest request : lines) {
      Product before = existing.get(request.sku());
      if (before == null) {
        toCreate.add(request);
      } else if (before.name().equals(request.name())
          && before.price() == request.price()
          && before.active() == request.active()) {
        unchanged++;
      } else {
        toUpdate.add(new Change(before, request));
      }
    }

    errors.sort(Comparator.comparingLong(ProductImportError::line));
    boolean apply = errors.isEmpty() && !dryRun;
    if (apply) {
      save(toCreate, toUpdate);
      audit
          .event(AuditAction.PRODUCTS_IMPORTED)
          .detail("file", fileName)
          .detail("created", toCreate.size())
          .detail("updated", toUpdate.size())
          .detail("unchanged", unchanged)
          .record();
    }
    return new ProductImportResponse(
        rows.size(),
        toCreate.size(),
        toUpdate.size(),
        unchanged,
        errors.size(),
        errors.subList(0, Math.min(errors.size(), MAX_ERRORS)),
        apply);
  }

  /** The line as a request, or null after adding what is wrong with it to {@code errors}. */
  private @Nullable ProductRequest check(ProductCsv.Row row, List<ProductImportError> errors) {
    int before = errors.size();
    Integer price = parsePrice(row.price());
    if (price == null) {
      errors.add(error(row, "price", messages.get("error.csv.notANumber")));
    }
    Boolean active = parseActive(row.active());
    if (active == null) {
      errors.add(error(row, "active", messages.get("error.csv.notABoolean")));
    }
    if (price == null || active == null) {
      return null;
    }
    // SKUs are taken as written (not upper-cased like the form does): "a-1" must not quietly
    // become a second product next to an existing "a-1" that another system created.
    ProductRequest request =
        new ProductRequest(row.sku().strip(), row.name().strip(), price, active);
    validator.validate(request).stream()
        .sorted(
            Comparator.comparingInt((ConstraintViolation<ProductRequest> v) ->
                FIELD_ORDER.indexOf(v.getPropertyPath().toString())))
        .forEach(v -> errors.add(error(row, v.getPropertyPath().toString(), v.getMessage())));
    return errors.size() == before ? request : null;
  }

  private void save(List<ProductRequest> toCreate, List<Change> toUpdate) {
    for (ProductRequest request : toCreate) {
      try {
        products.insert(request.sku(), request.name(), request.price(), request.active());
      } catch (DuplicateKeyException e) {
        // Someone added the same SKU since the file was read.
        throw new ConflictException("error.product.skuTaken", request.sku());
      }
    }
    for (Change change : toUpdate) {
      ProductRequest request = change.after();
      products
          .update(
              change.before().id(),
              request.sku(),
              request.name(),
              request.price(),
              request.active(),
              change.before().version(),
              clock.instant())
          .orElseThrow(() -> new ConflictException("error.product.changed"));
    }
  }

  /** Digits only, like the form's number box: no "1,200", no "¥", no decimals. */
  private static @Nullable Integer parsePrice(String value) {
    String digits = value.strip();
    if (digits.isEmpty() || digits.length() > 9 || !digits.chars().allMatch(Character::isDigit)) {
      return null;
    }
    return Integer.valueOf(digits);
  }

  /** {@code true} / {@code false} as exported; Excel writes them as TRUE / FALSE. */
  private static @Nullable Boolean parseActive(String value) {
    return switch (value.strip().toLowerCase(Locale.ROOT)) {
      case "true" -> true;
      case "false" -> false;
      default -> null;
    };
  }

  private static ProductImportError error(ProductCsv.Row row, String field, String message) {
    return new ProductImportError(row.line(), row.sku().strip(), field, message);
  }

  private record Change(Product before, ProductRequest after) {}
}
