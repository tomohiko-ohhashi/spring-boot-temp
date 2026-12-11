package com.example.app.notification;

import com.example.app.common.Cursor;
import com.example.app.common.CursorPage;
import com.example.app.common.CursorQuery;
import com.example.app.common.NotFoundException;
import com.example.app.notification.NotificationDtos.NotificationResponse;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * In-app notifications. Other features call {@link #notify} to tell a user something; it joins the
 * caller's transaction, so it is saved only when what it talks about is.
 */
@Service
public class NotificationService {

  private final NotificationMapper notifications;
  private final Clock clock;

  NotificationService(NotificationMapper notifications, Clock clock) {
    this.notifications = notifications;
    this.clock = clock;
  }

  /**
   * Adds a notification for one user.
   *
   * @param link a path inside the app to open from it, such as {@code /account}, or null
   */
  @Transactional
  public void notify(UUID userId, String title, String body, @Nullable String link) {
    notifications.insert(userId, title, body, link);
  }

  /** Sends the same notification to every enabled user; returns how many got it. */
  @Transactional
  int notifyEveryone(String title, String body, @Nullable String link) {
    return notifications.insertForAllUsers(title, body, link);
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
      throw new NotFoundException("Notification not found.");
    }
  }

  @Transactional
  void markAllRead(UUID userId) {
    notifications.markAllRead(userId, clock.instant());
  }
}
