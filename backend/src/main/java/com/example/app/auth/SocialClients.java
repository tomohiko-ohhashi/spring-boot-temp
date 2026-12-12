package com.example.app.auth;

import com.example.app.common.ApiPaths;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;
import org.springframework.stereotype.Component;

/**
 * The OAuth 2.0 clients of the social logins that have a client id. The OpenID Connect provider is
 * looked up on first use rather than at startup, so the app still starts while it is down.
 */
@Component
class SocialClients implements ClientRegistrationRepository {

  private static final Logger log = LoggerFactory.getLogger(SocialClients.class);

  private final SocialProperties properties;

  /**
   * Back to the address the browser started from ({baseUrl}: the frontend's, which passes /api on
   * to here, as the X-Forwarded-* headers tell), so its session cookie comes along.
   */
  private static final String REDIRECT_URI =
      "{baseUrl}" + ApiPaths.AUTH_SOCIAL_CALLBACK + "/{registrationId}";

  private volatile @Nullable ClientRegistration oidc;

  SocialClients(SocialProperties properties) {
    this.properties = properties;
  }

  /** The providers to show buttons for, in a fixed order. */
  List<SocialProvider> enabled() {
    return Arrays.stream(SocialProvider.values()).filter(this::isEnabled).toList();
  }

  boolean isEnabled(SocialProvider provider) {
    return switch (provider) {
      case GOOGLE -> properties.google().configured();
      case GITHUB -> properties.github().configured();
      case OIDC -> properties.oidc().configured();
    };
  }

  /** What the button says after "Log in with". */
  String displayName(SocialProvider provider) {
    return switch (provider) {
      case GOOGLE -> "Google";
      case GITHUB -> "GitHub";
      case OIDC -> properties.oidc().name();
    };
  }

  @Override
  public @Nullable ClientRegistration findByRegistrationId(String registrationId) {
    SocialProvider provider = SocialProvider.of(registrationId).orElse(null);
    if (provider == null || !isEnabled(provider)) {
      return null;
    }
    return switch (provider) {
      case GOOGLE ->
          CommonOAuth2Provider.GOOGLE
              .getBuilder(provider.id())
              .clientId(properties.google().clientId())
              .clientSecret(properties.google().clientSecret())
              .redirectUri(REDIRECT_URI)
              .build();
      case GITHUB ->
          CommonOAuth2Provider.GITHUB
              .getBuilder(provider.id())
              .clientId(properties.github().clientId())
              .clientSecret(properties.github().clientSecret())
              .redirectUri(REDIRECT_URI)
              // user:email reads the verified addresses (GitHubEmails), private ones included.
              .scope("read:user", "user:email")
              .build();
      case OIDC -> oidc();
    };
  }

  private @Nullable ClientRegistration oidc() {
    ClientRegistration registration = oidc;
    if (registration != null) {
      return registration;
    }
    SocialProperties.Oidc settings = properties.oidc();
    try {
      ClientRegistration.Builder builder =
          ClientRegistrations.fromIssuerLocation(settings.issuerUri())
              .registrationId(SocialProvider.OIDC.id())
              .clientName(settings.name())
              .clientId(settings.clientId())
              .clientSecret(settings.clientSecret())
              .redirectUri(REDIRECT_URI)
              .scope("openid", "profile", "email");
      if (!settings.authorizationUri().isBlank()) {
        builder.authorizationUri(settings.authorizationUri());
      }
      registration = builder.build();
      oidc = registration;
      return registration;
    } catch (RuntimeException e) {
      // Tried again on the next login.
      log.warn("OpenID Connect provider {} is not reachable", settings.issuerUri(), e);
      return null;
    }
  }
}
