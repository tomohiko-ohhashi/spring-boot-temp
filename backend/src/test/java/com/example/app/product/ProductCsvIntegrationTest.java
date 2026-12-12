package com.example.app.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class ProductCsvIntegrationTest {

  private static final String IMPORT = ApiPaths.ADMIN_PRODUCTS_CSV;
  private static final String DRY_RUN = ApiPaths.ADMIN_PRODUCTS_CSV + "?dryRun=true";

  @Value("${local.server.port}")
  int port;

  @Test
  void theExportReadsBackUnchanged() {
    ApiClient admin = admin();
    String sku = newSku();
    // A name a spreadsheet would run as a formula.
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(sku, "=HYPERLINK(\"x\")", 1200, true));

    ApiClient.Download export = admin.download(ApiPaths.ADMIN_PRODUCTS_CSV);
    assertThat(export.status()).isEqualTo(200);
    assertThat(export.headers().getContentType()).hasToString("text/csv;charset=UTF-8");
    assertThat(export.headers().getContentDisposition().getFilename()).isEqualTo("products.csv");
    String text = new String(export.body(), StandardCharsets.UTF_8);
    assertThat(text).startsWith("﻿sku,name,price,active\r\n");
    assertThat(text).contains(sku + ",\"'=HYPERLINK(\"\"x\"\")\",1200,true\r\n");

    JsonNode result = admin.upload(IMPORT, "products.csv", export.body()).json();
    assertThat(result.get("errors")).isEmpty();
    assertThat(result.get("created").asInt()).isZero();
    assertThat(result.get("updated").asInt()).isZero();
    assertThat(result.get("unchanged").asInt()).isEqualTo(result.get("rows").asInt());
    assertThat(result.get("applied").asBoolean()).isTrue();
  }

  @Test
  void aDryRunPlansAndTheImportAddsAndChanges() {
    ApiClient admin = admin();
    String kept = newSku();
    String changed = newSku();
    String added = newSku();
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(kept, "Kept", 100, true));
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(changed, "Changed", 200, true));
    String csv =
        "sku,name,price,active\n"
            + kept
            + ",Kept,100,true\n"
            + changed
            + ",Changed,250,FALSE\n"
            // Spaces around a value are ignored.
            + " "
            + added
            + " , Added ,300,true\n";

    JsonNode plan = admin.upload(DRY_RUN, "products.csv", utf8(csv)).json();
    assertThat(plan.get("rows").asInt()).isEqualTo(3);
    assertThat(plan.get("created").asInt()).isEqualTo(1);
    assertThat(plan.get("updated").asInt()).isEqualTo(1);
    assertThat(plan.get("unchanged").asInt()).isEqualTo(1);
    assertThat(plan.get("applied").asBoolean()).isFalse();
    assertThat(find(admin, added)).isNull();

    String fileName = added + ".csv";
    JsonNode done = admin.upload(IMPORT, fileName, utf8(csv)).json();
    assertThat(done.get("applied").asBoolean()).isTrue();
    JsonNode after = find(admin, changed);
    assertThat(after).isNotNull();
    assertThat(after.get("price").asInt()).isEqualTo(250);
    assertThat(after.get("active").asBoolean()).isFalse();
    assertThat(after.get("version").asLong()).isEqualTo(1);
    JsonNode created = find(admin, added);
    assertThat(created).isNotNull();
    assertThat(created.get("name").asString()).isEqualTo("Added");

    JsonNode events = admin.get(ApiPaths.ADMIN_AUDIT_EVENTS + "?action=PRODUCTS_IMPORTED").json();
    assertThat(events.get("items"))
        .filteredOn(event -> event.get("details").get("file").asString().equals(fileName))
        .singleElement()
        .satisfies(event -> {
          assertThat(event.get("details").get("created").asInt()).isEqualTo(1);
          assertThat(event.get("details").get("updated").asInt()).isEqualTo(1);
        });
  }

  @Test
  void oneBadLineSavesNothingAndEveryProblemIsListed() {
    ApiClient admin = admin().acceptLanguage("en");
    String good = newSku();
    String twice = newSku();
    String csv =
        "sku,name,price,active\n"
            + good
            + ",Fine,100,true\n"
            + twice
            + ",First,100,true\n"
            + "bad sku!,No price,,maybe\n"
            + twice
            + ",Again,1200,true\n"
            + newSku()
            + ",Too dear,99999999,true\n";

    var response = admin.upload(IMPORT, "products.csv", utf8(csv));
    assertThat(response.status()).isEqualTo(200);
    JsonNode result = response.json();
    assertThat(result.get("applied").asBoolean()).isFalse();
    assertThat(result.get("errorCount").asInt()).isEqualTo(4);
    JsonNode errors = result.get("errors");
    assertThat(errors.get(0).get("line").asLong()).isEqualTo(4);
    assertThat(errors.get(0).get("field").asString()).isEqualTo("price");
    assertThat(errors.get(0).get("message").asString())
        .isEqualTo("Use a whole number without commas.");
    assertThat(errors.get(1).get("field").asString()).isEqualTo("active");
    assertThat(errors.get(2).get("line").asLong()).isEqualTo(5);
    assertThat(errors.get(2).get("message").asString())
        .isEqualTo("The SKU " + twice + " is also on line 3.");
    assertThat(errors.get(3).get("line").asLong()).isEqualTo(6);
    assertThat(errors.get(3).get("field").asString()).isEqualTo("price");
    assertThat(find(admin, good)).isNull();
  }

  @Test
  void excelsShiftJisFilesAreRead() {
    ApiClient admin = admin();
    String sku = newSku();
    String csv = "sku,name,price,active\r\n" + sku + ",青いマグカップ,1200,TRUE\r\n";
    var response = admin.upload(IMPORT, "商品.csv", csv.getBytes(Charset.forName("windows-31j")));
    assertThat(response.json().get("applied").asBoolean()).isTrue();
    JsonNode product = find(admin, sku);
    assertThat(product).isNotNull();
    assertThat(product.get("name").asString()).isEqualTo("青いマグカップ");
  }

  @Test
  void aFileThatIsNotTheMasterIsAFieldError() {
    ApiClient admin = admin().acceptLanguage("ja");
    var wrongHeader = admin.upload(IMPORT, "x.csv", utf8("code,title\nA,B\n"));
    assertThat(wrongHeader.status()).isEqualTo(400);
    assertThat(wrongHeader.json().get("errors").get("file").asString())
        .isEqualTo("1行目は列の名前にしてください：sku,name,price,active");

    var empty = admin.upload(IMPORT, "x.csv", utf8("sku,name,price,active\n"));
    assertThat(empty.status()).isEqualTo(400);

    var unclosed = admin.upload(IMPORT, "x.csv", utf8("sku,name,price,active\nA,\"B,1,true\n"));
    assertThat(unclosed.status()).isEqualTo(400);
  }

  @Test
  void onlyPeopleWithProductWriteMayExportOrImport() {
    for (ApiClient client :
        new ApiClient[] {
          login("user@example.com", "user-password"),
          login("support@example.com", "support-password")
        }) {
      assertThat(client.download(ApiPaths.ADMIN_PRODUCTS_CSV).status()).isEqualTo(403);
      assertThat(client.upload(IMPORT, "x.csv", utf8("sku,name,price,active\n")).status())
          .isEqualTo(403);
    }
  }

  /** The product with this SKU from the master's search, or null. */
  private static JsonNode find(ApiClient admin, String sku) {
    JsonNode page = admin.get(ApiPaths.ADMIN_PRODUCTS + "?q=" + sku).json();
    for (JsonNode product : page.get("content")) {
      if (product.get("sku").asString().equals(sku)) {
        return product;
      }
    }
    return null;
  }

  private static Map<String, Object> product(String sku, String name, int price, boolean active) {
    return Map.of("sku", sku, "name", name, "price", price, "active", active);
  }

  private static byte[] utf8(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }

  private ApiClient admin() {
    return login("admin@example.com", "admin-password");
  }

  private ApiClient login(String email, String password) {
    ApiClient client = new ApiClient(port);
    assertThat(client.login(email, password).status()).isEqualTo(200);
    return client;
  }

  private static String newSku() {
    return "C-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
  }
}
