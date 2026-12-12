package com.example.app.notification;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.Cursor;
import com.example.app.common.CursorPage;
import com.example.app.common.CursorQuery;
import com.example.app.common.NotFoundException;
import com.example.app.notification.NotificationDtos.NotificationResponse;
import com.example.app.push.PushMessage;
import com.example.app.push.PushService;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * In-app notifications. Other features call {@link #notify} to tell a user something; it joins the
 * caller's transaction, so it is saved only when what it talks about is. Each one is also pushed to
 * the browsers where the user turned on push notifications (Web Push), after the commit.
 */
@Service
public class NotificationService {

  private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

  /** Where a pushed notification without a link of its own takes the user. */
  private static final String DEFAULT_PUSH_LINK = "/notifications";

  private final NotificationMapper notifications;
  private final PushService push;
  private final Clock clock;
  private final Duration readRetention;
  private final AuditLog audit;

  NotificationService(
      NotificationMapper notifications,
      PushService push,
      Clock clock,
      @Value("${app.notifications.read-retention}") Duration readRetention,
      AuditLog audit) {
    this.notifications = notifications;
    this.push = push;
    this.clock = clock;
    this.readRetention = readRetention;
    this.audit = audit;
  }

  /**
   * Adds a notification for one user.
   *
   * @param link a path inside the app to open from it, such as {@code /account}, or null
   */
  @Transactional
  public void notify(UUID userId, String title, String body, @Nullable String link) {
    notifications.insert(userId, title, body, link);
    push.sendToUserLater(userId, pushMessage(title, body, link));
  }

  /** Sends the same notification to every enabled user; returns how many got it. */
  @Transactional
  int notifyEveryone(String title, String body, @Nullable String link) {
    int count = notifications.insertForAllUsers(title, body, link);
    push.sendToEveryoneLater(pushMessage(title, body, link));
    audit
        .event(AuditAction.NOTICE_SENT)
        .detail("title", title)
        .detail("recipients", count)
        .record();
    return count;
  }

  private static PushMessage pushMessage(String title, String body, @Nullable String link) {
    return PushMessage.of(title, body, link == null ? DEFAULT_PUSH_LINK : link);
  }

  @Transactional(readOnly = true)
  CursorPage<NotificationResponse> list(UUID userId, CursorQuery page) {
    Cursor.Position after = Cursor.decode(page.cursor());
    List<Notification> rows =
        notifications.findPage(
            userId,
            after == null ? null : after.timestamp(),
            after == null ? null : after.id(),
            page.pageSize() + 1);
    return CursorPage.of(rows, page.pageSize(), n -> CursorPage.at(n.createdAt(), n.id()))
        .map(NotificationResponse::from);
  }

  @Transactional(readOnly = true)
  long unreadCount(UUID userId) {
    return notifications.countUnread(userId);
  }

  @Transactional
  void markRead(UUID userId, UUID id) {
    if (notifications.markRead(id, userId, clock.instant()) == 0) {
      throw new NotFoundException("error.notFound.notification");
    }
  }

  @Transactional
  void markAllRead(UUID userId) {
    notifications.markAllRead(userId, clock.instant());
  }

  /** Read notifications are dropped after a while (unread ones stay). Once a day, one instance. */
  @Scheduled(cron = "0 37 3 * * *")
  @SchedulerLock(name = "notification-cleanup")
  @Transactional
  public void deleteOldReadNotifications() {
    int deleted = notifications.deleteReadBefore(clock.instant().minus(readRetention));
    if (deleted > 0) {
      log.info("Deleted {} notifications read more than {} ago", deleted, readRetention);
    }
  }
}
