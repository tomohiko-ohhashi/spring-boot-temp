package com.example.app.integration.webhook;

import com.example.app.common.InvalidFieldException;
import com.example.app.common.InvalidSignatureException;
import com.example.app.common.NotFoundException;
import com.example.app.product.ProductFeed;
import com.example.app.queue.TaskHandler;
import com.example.app.queue.TaskQueue;
import java.time.Clock;
import java.time.Instant;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A sample webhook: an inventory system tells the shop about price changes and products it stopped
 * selling. The steps are the same for any sender:
 *
 * <ol>
 *   <li>check the signature over the exact bytes received, and that the message is recent;
 *   <li>record the event id, and treat a repeat as done (senders retry until they get a 2xx);
 *   <li>put the work on the task queue in that same transaction and answer 204 at once, so a slow
 *       step never makes the sender time out and retry.
 * </ol>
 *
 * <p>Messages ({@code Content-Type: application/json}):
 *
 * <pre>
 * {"type": "product.price-changed", "timestamp": "2026-12-11T10:00:00Z",
 *  "data": {"sku": "MUG-001", "price": 1500}}
 * {"type": "product.discontinued", "timestamp": "...", "data": {"sku": "MUG-001"}}
 * </pre>
 */
@Service
public class InventoryWebhook {

  static final String SOURCE = "inventory";
  static final String TASK = "webhook.inventory";

  /** Far more than these messages need; a larger body is refused before any work. */
  static final int MAX_BODY = 64 * 1024;

  private static final Logger log = LoggerFactory.getLogger(InventoryWebhook.class);

  private final WebhookProperties properties;
  private final @Nullable WebhookSignature signature;
  private final WebhookEventMapper events;
  private final TaskQueue queue;
  private final JsonMapper json;
  private final Clock clock;

  InventoryWebhook(
      WebhookProperties properties,
      WebhookEventMapper events,
      TaskQueue queue,
      JsonMapper json,
      Clock clock) {
    this.properties = properties;
    String secret = properties.inventorySecret();
    this.signature = secret == null || secret.isBlank() ? null : new WebhookSignature(secret);
    this.events = events;
    this.queue = queue;
    this.json = json;
    this.clock = clock;
  }

  /**
   * Checks and accepts one message.
   *
   * @return false when it was a repeat (already accepted earlier)
   * @throws NotFoundException when this webhook is not configured
   * @throws InvalidSignatureException when the signature or timestamp does not check out
   * @throws InvalidFieldException when the body is not a message
   */
  @Transactional
  public boolean receive(String id, String timestamp, String signatures, byte[] body) {
    if (signature == null) {
      throw new NotFoundException("Not found.");
    }
    try {
      signature.verify(id, timestamp, body, signatures, clock.instant(), properties.tolerance());
    } catch (IllegalArgumentException e) {
      log.warn("Inventory webhook refused: {}", e.getMessage());
      throw new InvalidSignatureException("The webhook signature does not check out.");
    }
    Received received = parse(id, body);
    if (events.insertIfNew(SOURCE, id, received.type()) == 0) {
      return false;
    }
    queue.add(TASK, received);
    return true;
  }

  private Received parse(String id, byte[] body) {
    Message message;
    try {
      message = json.readValue(body, Message.class);
    } catch (JacksonException e) {
      throw new InvalidFieldException("body", "Not a JSON webhook message.");
    }
    String type = message.type();
    Instant timestamp = message.timestamp();
    JsonNode data = message.data();
    if (type == null
        || type.isBlank()
        || type.length() > 100
        || timestamp == null
        || data == null) {
      throw new InvalidFieldException("body", "Needs type, timestamp and data.");
    }
    return new Received(id, type, timestamp, data);
  }

  /** Once a day, one instance: event ids older than the retention are no longer needed. */
  @Scheduled(cron = "0 47 3 * * *")
  @SchedulerLock(name = "webhook-event-cleanup")
  @Transactional
  public void deleteOldEvents() {
    int deleted = events.deleteReceivedBefore(clock.instant().minus(properties.retention()));
    if (deleted > 0) {
      log.info("Deleted {} webhook event ids older than {}", deleted, properties.retention());
    }
  }

  /** The body of a message (Standard Webhooks' recommended shape); fields may be missing. */
  record Message(@Nullable String type, @Nullable Instant timestamp, @Nullable JsonNode data) {}

  /** Payload of {@value #TASK}. */
  public record Received(String eventId, String type, Instant timestamp, JsonNode data) {}

  /** Applies the changes. Bad data is logged and dropped: the sender already got its 204. */
  @Component
  static class Handler implements TaskHandler<Received> {

    private final ProductFeed products;

    Handler(ProductFeed products) {
      this.products = products;
    }

    @Override
    public String type() {
      return TASK;
    }

    @Override
    public Class<Received> payloadType() {
      return Received.class;
    }

    @Override
    public void handle(Received event) {
      String sku = event.data().path("sku").asString("");
      if (sku.isBlank() || sku.length() > 64) {
        log.warn("Inventory event {} has no valid sku", event.eventId());
        return;
      }
      boolean applied =
          switch (event.type()) {
            case "product.price-changed" -> {
              JsonNode price = event.data().path("price");
              if (!price.canConvertToInt() || price.asInt() < 0 || !price.isIntegralNumber()) {
                log.warn("Inventory event {} has no valid price", event.eventId());
                yield false;
              }
              yield products.priceChanged(sku, price.asInt(), event.timestamp());
            }
            case "product.discontinued" -> products.discontinued(sku, event.timestamp());
            default -> {
              log.info("Inventory event {} of type {} ignored", event.eventId(), event.type());
              yield false;
            }
          };
      log.info(
          "Inventory event {} ({} {}): {}",
          event.eventId(),
          event.type(),
          sku,
          applied ? "applied" : "not applied (unknown SKU, or a newer change exists)");
    }
  }
}
