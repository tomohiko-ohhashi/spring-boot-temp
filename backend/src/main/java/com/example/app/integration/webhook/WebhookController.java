package com.example.app.integration.webhook;

import com.example.app.common.ApiPaths;
import com.example.app.common.InvalidFieldException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints other systems call. No session and no CSRF token (SecurityConfig opens {@link
 * ApiPaths#WEBHOOKS}); the signature is what authenticates each request.
 */
@RestController
@Tag(name = "webhooks")
public class WebhookController {

  private final InventoryWebhook inventory;

  WebhookController(InventoryWebhook inventory) {
    this.inventory = inventory;
  }

  @Operation(
      summary = "Inventory system: price changes and discontinued products",
      description =
          "Signed as Standard Webhooks (webhook-id, webhook-timestamp, webhook-signature). 204"
              + " also for a repeat of an event already received; 401 for a bad signature or a"
              + " timestamp more than 5 minutes off.")
  @PostMapping(path = ApiPaths.WEBHOOK_INVENTORY, consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void receiveInventoryWebhook(
      @RequestHeader("webhook-id") String id,
      @RequestHeader("webhook-timestamp") String timestamp,
      @RequestHeader("webhook-signature") String signature,
      @RequestBody byte[] body) {
    if (id.isBlank() || id.length() > 200) {
      throw new InvalidFieldException("webhook-id", "Must be 1 to 200 characters.");
    }
    if (body.length > InventoryWebhook.MAX_BODY) {
      throw new InvalidFieldException("body", "Larger than 64 KB.");
    }
    inventory.receive(id, timestamp, signature, body);
  }
}
