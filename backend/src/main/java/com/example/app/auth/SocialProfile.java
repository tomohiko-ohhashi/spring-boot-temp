package com.example.app.auth;

import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * Who the provider says logged in.
 *
 * @param subject the provider's stable id for the person
 * @param email the address, only when the provider says it is verified
 * @param name a name to start the display name with, if the provider has one
 */
record SocialProfile(
    SocialProvider provider, String subject, @Nullable String email, @Nullable String name) {

  static SocialProfile from(OAuth2AuthenticationToken token) {
    SocialProvider provider =
        SocialProvider.of(token.getAuthorizedClientRegistrationId())
            .orElseThrow(() -> new IllegalStateException("Unknown provider"));
    OAuth2User user = token.getPrincipal();
    if (user instanceof OidcUser oidc) {
      // An unverified address could belong to someone else: it is not used at all.
      String email = Boolean.TRUE.equals(oidc.getEmailVerified()) ? oidc.getEmail() : null;
      String name = oidc.getFullName() != null ? oidc.getFullName() : oidc.getPreferredUsername();
      return new SocialProfile(provider, oidc.getSubject(), normalize(email), name);
    }
    // GitHub: a numeric id, and the verified address GitHubUserService added.
    String name = user.getAttribute("name");
    return new SocialProfile(
        provider,
        String.valueOf(user.getAttributes().get("id")),
        normalize(user.getAttribute(GitHubUserService.VERIFIED_EMAIL)),
        name != null ? name : user.getAttribute("login"));
  }

  private static @Nullable String normalize(@Nullable String email) {
    return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
  }
}
