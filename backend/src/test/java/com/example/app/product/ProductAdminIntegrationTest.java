package com.example.app.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.common.ApiPaths;
import com.example.app.support.ApiClient;
import com.example.app.support.IntegrationTest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class ProductAdminIntegrationTest {

  @Value("${local.server.port}")
  int port;

  @Test
  void adminsAddProductsAndSkusAreUnique() {
    ApiClient admin = admin();
    String sku = newSku();
    var created = admin.post(ApiPaths.ADMIN_PRODUCTS, product(sku, "Blue Mug", 1200, true));
    assertThat(created.status()).isEqualTo(201);
    JsonNode body = created.json();
    assertThat(created.headers().getLocation()).isNotNull();
    assertThat(created.headers().getLocation().getPath())
        .isEqualTo(productPath(body.get("id").asString()));
    assertThat(body.get("version").asLong()).isZero();

    var again = admin.post(ApiPaths.ADMIN_PRODUCTS, product(sku, "Another Mug", 900, true));
    assertThat(again.status()).isEqualTo(409);
    assertThat(again.json().get("type").asString()).isEqualTo("urn:problem-type:conflict");
  }

  @Test
  void aBadSkuIsAFieldError() {
    var response = admin().post(ApiPaths.ADMIN_PRODUCTS, product("lower case", "Mug", 100, true));
    assertThat(response.status()).isEqualTo(400);
    assertThat(response.json().get("errors").has("sku")).isTrue();
  }

  @Test
  void aStaleVersionIsRefused() {
    ApiClient admin = admin();
    String sku = newSku();
    JsonNode created =
        admin.post(ApiPaths.ADMIN_PRODUCTS, product(sku, "Green Mug", 1000, true)).json();
    String path = productPath(created.get("id").asString());

    var first = admin.put(path, update(sku, "Green Mug L", 1100, true, 0));
    assertThat(first.status()).isEqualTo(200);
    assertThat(first.json().get("version").asLong()).isEqualTo(1);
    assertThat(first.json().get("name").asString()).isEqualTo("Green Mug L");

    var stale = admin.put(path, update(sku, "Green Mug XL", 1200, true, 0));
    assertThat(stale.status()).isEqualTo(409);
    var reloaded = admin.put(path, update(sku, "Green Mug XL", 1200, true, 1));
    assertThat(reloaded.status()).isEqualTo(200);

    var missing =
        admin.put(productPath(UUID.randomUUID().toString()), update(sku, "x", 1, true, 0));
    assertThat(missing.status()).isEqualTo(404);
  }

  @Test
  void searchMatchesSkuOrNameAndTreatsWildcardsLiterally() {
    ApiClient admin = admin();
    String marker = "Q" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(marker + "-1", "Plain plate", 500, true));
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(newSku(), "Plate " + marker, 600, false));

    JsonNode page = admin.get(ApiPaths.ADMIN_PRODUCTS + "?q=" + marker.toLowerCase()).json();
    assertThat(page.get("totalElements").asLong()).isEqualTo(2);

    JsonNode none = admin.get(ApiPaths.ADMIN_PRODUCTS + "?q=%25").json();
    assertThat(none.get("totalElements").asLong()).isZero();

    // The shop searches the same way, but only what is for sale.
    JsonNode shop = admin.get(ApiPaths.PRODUCTS + "?q=" + marker.toLowerCase()).json();
    assertThat(shop).hasSize(1);
    assertThat(shop.get(0).get("sku").asString()).isEqualTo(marker + "-1");
  }

  @Test
  void theShopForgivesATypoAndListsRealMatchesFirst() {
    ApiClient admin = admin();
    String marker = UUID.randomUUID().toString().substring(0, 6);
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(newSku(), "Kettle " + marker, 3000, true));
    admin.post(ApiPaths.ADMIN_PRODUCTS, product(newSku(), "Ketle " + marker, 2000, true));

    // One letter missing still finds "Kettle"; the name that really contains it comes first.
    JsonNode found = admin.get(ApiPaths.PRODUCTS + "?q=ketle " + marker).json();
    assertThat(found)
        .extracting(p -> p.get("name").asString())
        .containsExactly("Ketle " + marker, "Kettle " + marker);
  }

  @Test
  void stoppedProductsLeaveTheShop() {
    ApiClient admin = admin();
    String sku = newSku();
    JsonNode created =
        admin.post(ApiPaths.ADMIN_PRODUCTS, product(sku, "Red Bowl", 800, true)).json();
    assertThat(admin.get(ApiPaths.PRODUCTS).body()).contains(sku);

    var stopped =
        admin.put(
            productPath(created.get("id").asString()), update(sku, "Red Bowl", 800, false, 0));
    assertThat(stopped.status()).isEqualTo(200);
    assertThat(admin.get(ApiPaths.PRODUCTS).body()).doesNotContain(sku);
  }

  @Test
  void onlyPeopleWithProductWriteMaySeeTheMaster() {
    ApiClient user = login("user@example.com", "user-password");
    ApiClient support = login("support@example.com", "support-password");
    for (ApiClient client : new ApiClient[] {user, support}) {
      assertThat(client.get(ApiPaths.ADMIN_PRODUCTS).status()).isEqualTo(403);
      assertThat(client.post(ApiPaths.ADMIN_PRODUCTS, product(newSku(), "Nope", 1, true)).status())
          .isEqualTo(403);
    }
  }

  private static Map<String, Object> product(String sku, String name, int price, boolean active) {
    Map<String, Object> body = new HashMap<>();
    body.put("sku", sku);
    body.put("name", name);
    body.put("price", price);
    body.put("active", active);
    return body;
  }

  private static Map<String, Object> update(
      String sku, String name, int price, boolean active, long version) {
    Map<String, Object> body = product(sku, name, price, active);
    body.put("version", version);
    return body;
  }

  private ApiClient admin() {
    return login("admin@example.com", "admin-password");
  }

  private ApiClient login(String email, String password) {
    ApiClient client = new ApiClient(port);
    assertThat(client.login(email, password).status()).isEqualTo(200);
    return client;
  }

  private static String productPath(String id) {
    return ApiPaths.ADMIN_PRODUCT.replace("{id}", id);
  }

  private static String newSku() {
    return "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
  }
}
