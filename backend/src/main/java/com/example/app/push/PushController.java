package com.example.app.push;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.auth.DeviceSessions;
import com.example.app.common.ApiPaths;
import com.example.app.push.PushDtos.PushKeyResponse;
import com.example.app.push.PushDtos.PushSubscriptionRequest;
import com.example.app.push.PushDtos.PushTestResponse;
import com.example.app.push.PushDtos.PushUnsubscribeRequest;
import com.example.app.ratelimit.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "push")
public class PushController {

  private static final int MAX_USER_AGENT = 500;

  private final PushService service;

  PushController(PushService service) {
    this.service = service;
  }

  @Operation(summary = "The server key a browser subscribes with (null: push is not set up)")
  @GetMapping(ApiPaths.PUSH_KEY)
  public PushKeyResponse pushKey() {
    return new PushKeyResponse(service.publicKey());
  }

  @Operation(
      summary = "Save this browser's push subscription",
      description =
          "Call it after subscribing and again on later visits: it refreshes the subscription and"
              + " ties it to the current login, so logging this device out stops its pushes.")
  @PutMapping(ApiPaths.PUSH_SUBSCRIPTION)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void savePushSubscription(
      @AuthenticationPrincipal AppUserPrincipal user,
      @Valid @RequestBody PushSubscriptionRequest request,
      HttpServletRequest http,
      HttpSession session) {
    String userAgent = http.getHeader("User-Agent");
    service.subscribe(
        user.id(),
        request.endpoint(),
        request.p256dh(),
        request.auth(),
        DeviceSessions.handle(session.getId()),
        userAgent == null
            ? null
            : userAgent.substring(0, Math.min(userAgent.length(), MAX_USER_AGENT)));
  }

  @Operation(summary = "Forget this browser's push subscription")
  @PostMapping(ApiPaths.PUSH_UNSUBSCRIBE)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deletePushSubscription(
      @AuthenticationPrincipal AppUserPrincipal user,
      @Valid @RequestBody PushUnsubscribeRequest request) {
    service.unsubscribe(user.id(), request.endpoint());
  }

  @Operation(summary = "Send a test notification to every browser of the user")
  @RateLimit("push-test")
  @PostMapping(ApiPaths.PUSH_TEST)
  public PushTestResponse sendTestPush(@AuthenticationPrincipal AppUserPrincipal user) {
    return new PushTestResponse(
        service.sendToUserLater(
            user.id(),
            PushMessage.of(
                "Test notification", "Push notifications work on this device.", "/account")));
  }
}
