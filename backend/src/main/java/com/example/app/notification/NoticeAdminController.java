package com.example.app.notification;

import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.notification.NotificationDtos.NoticeRequest;
import com.example.app.notification.NotificationDtos.NoticeResponse;
import com.example.app.ratelimit.RateLimit;
import com.example.app.user.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Notices from the operators, such as planned maintenance, to every user. */
@RestController
@Tag(name = "admin")
@RequirePermission(Permission.NOTICE_SEND)
public class NoticeAdminController {

  private final NotificationService service;

  NoticeAdminController(NotificationService service) {
    this.service = service;
  }

  @Operation(
      summary = "Send a notice to every enabled user",
      description = "It appears under each user's bell. The link, if any, is a path in the app.")
  @RateLimit("broadcast")
  @PostMapping(ApiPaths.ADMIN_NOTICES)
  public NoticeResponse sendNotice(@Valid @RequestBody NoticeRequest body) {
    return new NoticeResponse(
        service.notifyEveryone(body.title().trim(), body.body().trim(), body.link()));
  }
}
