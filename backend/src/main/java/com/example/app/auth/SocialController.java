package com.example.app.auth;

import com.example.app.common.ApiPaths;
import com.example.app.common.NotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Which social logins there are, and linking them to the account (see {@link SocialLogin}). */
@RestController
@Tag(name = "account")
public class SocialController {

  private final SocialClients clients;
  private final SocialLoginService service;
  private final Clock clock;

  SocialController(SocialClients clients, SocialLoginService service, Clock clock) {
    this.clients = clients;
    this.service = service;
    this.clock = clock;
  }

  @Operation(
      summary = "Social logins that are turned on",
      description = "Empty when none has a client id (app.social.* in application.yaml).")
  @Tag(name = "auth")
  @GetMapping(ApiPaths.AUTH_SOCIAL)
  public List<SocialDtos.SocialProviderResponse> socialProviders() {
    return clients.enabled().stream()
        .map(provider ->
            new SocialDtos.SocialProviderResponse(provider.id(), clients.displayName(provider)))
        .toList();
  }

  @Operation(summary = "The social logins linked to the account")
  @GetMapping(ApiPaths.ACCOUNT_SOCIAL)
  public List<SocialDtos.SocialLoginResponse> socialLogins(
      @AuthenticationPrincipal AppUserPrincipal principal) {
    return service.linked(principal.id()).stream()
        .flatMap(identity ->
            SocialProvider.of(identity.provider()).stream()
                .map(provider ->
                    new SocialDtos.SocialLoginResponse(
                        provider.id(),
                        clients.displayName(provider),
                        identity.email(),
                        identity.createdAt(),
                        identity.lastUsedAt())))
        .toList();
  }

  @Operation(
      summary = "Start linking a social login",
      description =
          "Then open the returned url in the browser. A POST, so that another site cannot link"
              + " its own account at the provider to this one.")
  @PostMapping(ApiPaths.ACCOUNT_SOCIAL_PROVIDER)
  public SocialDtos.SocialLinkResponse linkSocialLogin(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @PathVariable String provider,
      HttpServletRequest request) {
    SocialProvider social = enabled(provider);
    SocialSession.startLink(request.getSession(), principal.id(), social, clock.instant());
    return new SocialDtos.SocialLinkResponse(ApiPaths.AUTH_SOCIAL_START + "/" + social.id());
  }

  @Operation(
      summary = "Unlink a social login",
      description =
          "409 when it is the only way left to log in (no password, passkey or other social"
              + " login).")
  @DeleteMapping(ApiPaths.ACCOUNT_SOCIAL_PROVIDER)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void unlinkSocialLogin(
      @AuthenticationPrincipal AppUserPrincipal principal, @PathVariable String provider) {
    service.unlink(
        principal.id(),
        SocialProvider.of(provider)
            .orElseThrow(() -> new NotFoundException("error.social.notLinked")));
  }

  private SocialProvider enabled(String id) {
    return SocialProvider.of(id)
        .filter(clients::isEnabled)
        .orElseThrow(() -> new NotFoundException("error.social.notAvailable"));
  }
}
