package com.example.app.push;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The server's VAPID key pair, from {@code app.push.*} or made at startup; absent = Web Push off.
 */
@Component
class ServerKeys {

  private static final Logger log = LoggerFactory.getLogger(ServerKeys.class);

  private final @Nullable ECPublicKey publicKey;
  private final @Nullable ECPrivateKey privateKey;
  private final @Nullable String publicKeyText;

  ServerKeys(PushProperties properties) {
    String configuredPublic = blankToNull(properties.publicKey());
    String configuredPrivate = blankToNull(properties.privateKey());
    if (configuredPublic != null && configuredPrivate != null) {
      publicKey = VapidKeys.publicKey(configuredPublic);
      privateKey = VapidKeys.privateKey(configuredPrivate);
      checkPair(publicKey, privateKey);
    } else if (configuredPublic != null || configuredPrivate != null) {
      throw new IllegalStateException("Set both app.push.public-key and app.push.private-key");
    } else if (properties.generateKeys()) {
      KeyPair pair = VapidKeys.generate();
      publicKey = (ECPublicKey) pair.getPublic();
      privateKey = (ECPrivateKey) pair.getPrivate();
      log.info(
          "Web Push: no VAPID keys set, made a pair for this run; browsers subscribe again after"
              + " each restart");
    } else {
      publicKey = null;
      privateKey = null;
      log.warn("Web Push is off: set VAPID_PUBLIC_KEY and VAPID_PRIVATE_KEY to turn it on");
    }
    publicKeyText = publicKey == null ? null : VapidKeys.base64Url(VapidKeys.encode(publicKey));
  }

  /** The public key as browsers want it (base64url of the 65-byte point), or null when off. */
  @Nullable String publicKeyText() {
    return publicKeyText;
  }

  @Nullable ECPublicKey publicKey() {
    return publicKey;
  }

  @Nullable ECPrivateKey privateKey() {
    return privateKey;
  }

  /** A private key that does not belong to the public key would make every push fail with 403. */
  private static void checkPair(ECPublicKey publicKey, ECPrivateKey privateKey) {
    KeyPair probe = VapidKeys.generate();
    // ECDH both ways gives the same secret only for a matching pair.
    byte[] ours = PushEncryption.ecdh(privateKey, probe.getPublic());
    byte[] theirs = PushEncryption.ecdh(probe.getPrivate(), publicKey);
    if (!Arrays.equals(ours, theirs)) {
      throw new IllegalStateException("app.push.private-key does not match app.push.public-key");
    }
  }

  private static @Nullable String blankToNull(@Nullable String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
