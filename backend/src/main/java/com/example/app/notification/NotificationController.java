package com.example.app.notification;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.common.ApiPaths;
import com.example.app.common.CursorPage;
import com.example.app.common.CursorQuery;
import com.example.app.notification.NotificationDtos.NotificationResponse;
import com.example.app.notification.NotificationDtos.UnreadCountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "notifications")
public class NotificationController {

  private final NotificationService service;

  NotificationController(NotificationService service) {
    this.service = service;
  }

  @Operation(summary = "The user's notifications, newest first, one cursor page at a time")
  @GetMapping(ApiPaths.NOTIFICATIONS)
  public CursorPage<NotificationResponse> listNotifications(
      @AuthenticationPrincipal AppUserPrincipal user, @ParameterObject @Valid CursorQuery page) {
    return service.list(user.id(), page);
  }

  @Operation(summary = "How many notifications are unread (the badge on the bell)")
  @GetMapping(ApiPaths.NOTIFICATIONS_UNREAD_COUNT)
  public UnreadCountResponse unreadNotificationCount(
      @AuthenticationPrincipal AppUserPrincipal user) {
    return new UnreadCountResponse(service.unreadCount(user.id()));
  }

  @Operation(summary = "Mark one notification as read")
  @PostMapping(ApiPaths.NOTIFICATION_READ)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void markNotificationRead(
      @AuthenticationPrincipal AppUserPrincipal user, @PathVariable UUID id) {
    service.markRead(user.id(), id);
  }

  @Operation(summary = "Mark every notification as read")
  @PostMapping(ApiPaths.NOTIFICATIONS_READ_ALL)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void markAllNotificationsRead(@AuthenticationPrincipal AppUserPrincipal user) {
    service.markAllRead(user.id());
  }
}
