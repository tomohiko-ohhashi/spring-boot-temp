package com.example.app.auth;

import java.util.Arrays;
import java.util.Optional;

/**
 * The social logins this app knows. Each is turned on by giving it a client id ({@code
 * app.social.*}, see {@link SocialProperties}); the id is also the OAuth 2.0 registration id and
 * the {@code user_identities.provider} value.
 */
enum SocialProvider {
  GOOGLE("google"),
  GITHUB("github"),
  /** Any OpenID Connect provider (Keycloak, Microsoft Entra ID, Okta...); a mock one locally. */
  OIDC("oidc");

  private final String id;

  SocialProvider(String id) {
    this.id = id;
  }

  String id() {
    return id;
  }

  static Optional<SocialProvider> of(String id) {
    return Arrays.stream(values()).filter(provider -> provider.id.equals(id)).findFirst();
  }
}
