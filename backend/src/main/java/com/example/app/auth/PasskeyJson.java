package com.example.app.auth;

import java.util.Map;
import org.springframework.security.web.webauthn.api.AuthenticatorAssertionResponse;
import org.springframework.security.web.webauthn.api.AuthenticatorAttestationResponse;
import org.springframework.security.web.webauthn.api.PublicKeyCredential;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Converts between Spring Security's WebAuthn types and the JSON the browser speaks (binary as
 * Base64URL, as in {@code PublicKeyCredential.toJSON()}). Kept apart from the application's own
 * JSON settings, so the WebAuthn format cannot drift with them.
 */
@Component
class PasskeyJson {

  private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

  private final JsonMapper mapper =
      JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();

  Map<String, Object> toMap(Object options) {
    return mapper.convertValue(options, MAP);
  }

  PublicKeyCredential<AuthenticatorAttestationResponse> attestation(Map<String, Object> json) {
    return mapper.convertValue(json, type(AuthenticatorAttestationResponse.class));
  }

  PublicKeyCredential<AuthenticatorAssertionResponse> assertion(Map<String, Object> json) {
    return mapper.convertValue(json, type(AuthenticatorAssertionResponse.class));
  }

  private JavaType type(Class<?> response) {
    return mapper.getTypeFactory().constructParametricType(PublicKeyCredential.class, response);
  }
}
