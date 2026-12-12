package com.example.app.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Social login settings ({@code app.social.*}). A provider without a client id is off: its button
 * is not shown and its addresses answer 404-like errors.
 *
 * @param google an OAuth client from Google Cloud ("Web application")
 * @param github an OAuth App from GitHub (Settings → Developer settings)
 * @param oidc any other OpenID Connect provider
 */
@ConfigurationProperties("app.social")
public record SocialProperties(
    @DefaultValue Client google, @DefaultValue Client github, @DefaultValue Oidc oidc) {

  public record Client(@DefaultValue("") String clientId, @DefaultValue("") String clientSecret) {

    boolean configured() {
      return !clientId.isBlank();
    }
  }

  /**
   * @param name shown on the button ("Log in with ...")
   * @param issuerUri the provider's issuer; its {@code /.well-known/openid-configuration} is read
   *     on first use
   * @param authorizationUri where browsers go to log in, when it differs from what the issuer says
   *     (only for the mock provider in Docker Compose, which names itself after the address the
   *     backend reaches it at)
   */
  public record Oidc(
      @DefaultValue("OpenID Connect") String name,
      @DefaultValue("") String clientId,
      @DefaultValue("") String clientSecret,
      @DefaultValue("") String issuerUri,
      @DefaultValue("") String authorizationUri) {

    boolean configured() {
      return !clientId.isBlank() && !issuerUri.isBlank();
    }
  }
}
