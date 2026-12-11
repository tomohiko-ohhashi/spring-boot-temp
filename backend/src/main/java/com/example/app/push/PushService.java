package com.example.app.push;

import com.example.app.auth.SessionsEndedEvent;
import com.example.app.common.ConflictException;
import com.example.app.common.InvalidFieldException;
import com.example.app.queue.TaskHandler;
import com.example.app.queue.TaskQueue;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Web Push for the rest of the app: {@link #sendToUserLater} and {@link #sendToEveryoneLater}.
 *
 * <p>Sending goes through the task queue, one task per browser: the request that causes a push does
 * not wait for push services, a busy service is retried, and one slow browser does not hold up the
 * others. Each task is saved in the caller's transaction, so nothing is sent for a change that
 * rolled back.
 */
@Service
public class PushService {

  static final String SEND = "push.send";
  static final String BROADCAST = "push.broadcast";

  /** Broadcast tasks are added this many at a time (one task adds the next page). */
  static final int BROADCAST_PAGE = 500;

  /** Browsers made for an older server key are dropped once unseen for this long. */
  private static final Duration OLD_KEY_RETENTION = Duration.ofDays(30);

  private static final Logger log = LoggerFactory.getLogger(PushService.class);

  private final PushSubscriptionMapper subscriptions;
  private final PushSender sender;
  private final ServerKeys keys;
  private final TaskQueue queue;
  private final Clock clock;

  PushService(
      PushSubscriptionMapper subscriptions,
      PushSender sender,
      ServerKeys keys,
      TaskQueue queue,
      Clock clock) {
    this.subscriptions = subscriptions;
    this.sender = sender;
    this.keys = keys;
    this.queue = queue;
    this.clock = clock;
  }

  /** Pushes a message to every browser of the user, after the current transaction commits. */
  @Transactional
  public int sendToUserLater(UUID userId, PushMessage message) {
    String key = keys.publicKeyText();
    if (key == null) {
      return 0;
    }
    List<UUID> ids = subscriptions.findIdsByUser(userId, key);
    ids.forEach(id -> queue.add(SEND, new Send(id, message)));
    return ids.size();
  }

  /** Pushes a message to every enabled user's browsers, after the current transaction commits. */
  @Transactional
  public void sendToEveryoneLater(PushMessage message) {
    if (keys.publicKeyText() != null) {
      queue.add(BROADCAST, new Broadcast(message, null));
    }
  }

  /** The key browsers subscribe with, or null when Web Push is off. */
  @Nullable String publicKey() {
    return keys.publicKeyText();
  }

  /**
   * Saves this browser for the user (or refreshes it: the frontend calls this on every visit).
   *
   * @throws InvalidFieldException for an endpoint outside the push services or a bad key
   * @throws ConflictException when Web Push is off
   */
  @Transactional
  void subscribe(
      UUID userId,
      String endpoint,
      String p256dh,
      String auth,
      @Nullable String sessionHandle,
      @Nullable String userAgent) {
    String key = keys.publicKeyText();
    if (key == null) {
      throw new ConflictException("Push notifications are not set up on this server.");
    }
    try {
      sender.checkEndpoint(endpoint);
    } catch (IllegalArgumentException e) {
      throw new InvalidFieldException("endpoint", "Not a supported push service.");
    }
    try {
      VapidKeys.publicKey(p256dh); // a real point on P-256
    } catch (IllegalArgumentException e) {
      throw new InvalidFieldException("p256dh", "Not a P-256 public key.");
    }
    if (decodedLength(auth) != 16) {
      throw new InvalidFieldException("auth", "Not a 16-byte secret.");
    }
    subscriptions.upsert(userId, endpoint, p256dh, auth, key, sessionHandle, userAgent);
  }

  private static int decodedLength(String base64Url) {
    try {
      return VapidKeys.decode(base64Url).length;
    } catch (IllegalArgumentException e) {
      return -1;
    }
  }

  @Transactional
  void unsubscribe(UUID userId, String endpoint) {
    subscriptions.deleteByEndpoint(userId, endpoint);
  }

  /** A browser that was logged out of on purpose stops getting the user's notifications. */
  @EventListener
  @Transactional
  public void forgetEndedSessions(SessionsEndedEvent event) {
    if (!event.handles().isEmpty()) {
      subscriptions.deleteBySessionHandles(event.handles());
    }
  }

  /** Once a day, one instance: drops browsers left behind by a key change. */
  @Scheduled(cron = "0 43 3 * * *")
  @SchedulerLock(name = "push-subscription-cleanup")
  @Transactional
  public void deleteSubscriptionsForOldKeys() {
    String key = keys.publicKeyText();
    if (key == null) {
      return;
    }
    int deleted =
        subscriptions.deleteOtherKeysSeenBefore(key, clock.instant().minus(OLD_KEY_RETENTION));
    if (deleted > 0) {
      log.info("Deleted {} push subscriptions made for an older VAPID key", deleted);
    }
  }

  /** Payload of {@value #SEND}: one message for one browser. */
  public record Send(UUID subscriptionId, PushMessage message) {}

  /** Payload of {@value #BROADCAST}: the next page of browsers after {@code afterId}. */
  public record Broadcast(PushMessage message, @Nullable UUID afterId) {}

  @Component
  static class SendHandler implements TaskHandler<Send> {

    private final PushSubscriptionMapper subscriptions;
    private final PushSender sender;
    private final ServerKeys keys;

    SendHandler(PushSubscriptionMapper subscriptions, PushSender sender, ServerKeys keys) {
      this.subscriptions = subscriptions;
      this.sender = sender;
      this.keys = keys;
    }

    @Override
    public String type() {
      return SEND;
    }

    @Override
    public Class<Send> payloadType() {
      return Send.class;
    }

    @Override
    public void handle(Send payload) {
      String key = keys.publicKeyText();
      PushSubscription subscription =
          key == null ? null : subscriptions.findSendable(payload.subscriptionId(), key);
      if (subscription == null) {
        return; // unsubscribed since, user disabled, or the key changed
      }
      // Throws PushUnavailableException when the service is busy: the queue retries the task.
      switch (sender.send(subscription, payload.message())) {
        case ACCEPTED -> {}
        case GONE -> subscriptions.delete(subscription.id());
        case REJECTED ->
            log.warn("Push service refused a message for subscription {}", subscription.id());
      }
    }
  }

  @Component
  static class BroadcastHandler implements TaskHandler<Broadcast> {

    private final PushSubscriptionMapper subscriptions;
    private final ServerKeys keys;
    private final TaskQueue queue;

    BroadcastHandler(PushSubscriptionMapper subscriptions, ServerKeys keys, TaskQueue queue) {
      this.subscriptions = subscriptions;
      this.keys = keys;
      this.queue = queue;
    }

    @Override
    public String type() {
      return BROADCAST;
    }

    @Override
    public Class<Broadcast> payloadType() {
      return Broadcast.class;
    }

    /** Adds a send task per browser for one page, and a broadcast task for the next page. */
    @Override
    public void handle(Broadcast payload) {
      String key = keys.publicKeyText();
      if (key == null) {
        return;
      }
      List<UUID> ids = subscriptions.findIdsPage(key, payload.afterId(), BROADCAST_PAGE);
      ids.forEach(id -> queue.add(SEND, new Send(id, payload.message())));
      if (ids.size() == BROADCAST_PAGE) {
        queue.add(BROADCAST, new Broadcast(payload.message(), ids.getLast()));
      }
    }
  }
}
