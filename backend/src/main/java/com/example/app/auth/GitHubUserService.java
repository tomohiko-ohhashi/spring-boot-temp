package com.example.app.auth;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * GitHub is OAuth 2.0 without OpenID Connect: its user has no "email verified" claim, and the
 * address on the profile is empty when the user keeps it private. This asks for the verified
 * primary address instead and adds it as {@link #VERIFIED_EMAIL}. Other providers pass through.
 */
@Component
class GitHubUserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

  static final String VERIFIED_EMAIL = "verified_email";

  private static final String EMAILS_URL = "https://api.github.com/user/emails";

  private record GitHubEmail(String email, boolean primary, boolean verified) {}

  private final DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();
  private final RestClient http;

  GitHubUserService(RestClient.Builder http) {
    this.http = http.build();
  }

  @Override
  public OAuth2User loadUser(OAuth2UserRequest request) {
    OAuth2User user = delegate.loadUser(request);
    if (!SocialProvider.GITHUB.id().equals(request.getClientRegistration().getRegistrationId())) {
      return user;
    }
    Map<String, @Nullable Object> attributes = new HashMap<>(user.getAttributes());
    attributes.put(VERIFIED_EMAIL, primaryVerifiedEmail(request));
    String nameKey =
        request
            .getClientRegistration()
            .getProviderDetails()
            .getUserInfoEndpoint()
            .getUserNameAttributeName();
    return new DefaultOAuth2User(user.getAuthorities(), attributes, nameKey);
  }

  private @Nullable String primaryVerifiedEmail(OAuth2UserRequest request) {
    List<GitHubEmail> emails =
        http.get()
            .uri(EMAILS_URL)
            .headers(headers -> headers.setBearerAuth(request.getAccessToken().getTokenValue()))
            .retrieve()
            .body(new ParameterizedTypeReference<List<GitHubEmail>>() {});
    if (emails == null) {
      return null;
    }
    return emails.stream()
        .filter(email -> email.primary() && email.verified())
        .map(GitHubEmail::email)
        .findFirst()
        .orElse(null);
  }
}
