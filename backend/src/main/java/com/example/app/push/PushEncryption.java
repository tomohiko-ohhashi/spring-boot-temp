package com.example.app.push;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts a push message for one browser (RFC 8291, "aes128gcm" content coding of RFC 8188).
 *
 * <p>Each message gets a fresh key pair and salt. An ECDH secret with the browser's key, mixed with
 * the browser's authentication secret through HKDF, gives the AES-128-GCM key and nonce. Only that
 * browser can decrypt the result; the push service that carries it cannot.
 */
final class PushEncryption {

  /** Record size written in the header. A push message is a single record of at most this. */
  private static final int RECORD_SIZE = 4096;

  /** The largest plaintext that fits: 4096 - 86 (header) - 16 (tag) - 1 (padding delimiter). */
  static final int MAX_PLAINTEXT = 3993;

  private static final SecureRandom RANDOM = new SecureRandom();

  private PushEncryption() {}

  /**
   * Encrypts {@code plaintext} for a browser.
   *
   * @param browserKey the subscription's {@code p256dh} key
   * @param authSecret the subscription's {@code auth} secret (16 bytes)
   * @return the request body: header (salt, record size, our public key) and the ciphertext
   */
  static byte[] encrypt(byte[] plaintext, ECPublicKey browserKey, byte[] authSecret) {
    byte[] salt = new byte[16];
    RANDOM.nextBytes(salt);
    return encrypt(plaintext, browserKey, authSecret, VapidKeys.generate(), salt);
  }

  /** Same, with the key pair and salt given (for the RFC's test vector). */
  static byte[] encrypt(
      byte[] plaintext, ECPublicKey browserKey, byte[] authSecret, KeyPair ours, byte[] salt) {
    if (plaintext.length > MAX_PLAINTEXT) {
      throw new IllegalArgumentException("Push message too long: " + plaintext.length + " bytes");
    }
    try {
      byte[] ecdhSecret = ecdh(ours.getPrivate(), browserKey);

      byte[] browserPublic = VapidKeys.encode(browserKey);
      byte[] ourPublic = VapidKeys.encode((ECPublicKey) ours.getPublic());

      // RFC 8291 section 3.3: IKM = HKDF(auth secret, ECDH secret, "WebPush: info" || 0 || keys).
      byte[] keyInfo =
          concat(
              "WebPush: info".getBytes(StandardCharsets.US_ASCII),
              new byte[] {0},
              browserPublic,
              ourPublic);
      byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);

      // RFC 8188 section 2.2: content encryption key and nonce from the salt.
      byte[] cek = hkdf(salt, ikm, info("Content-Encoding: aes128gcm"), 16);
      byte[] nonce = hkdf(salt, ikm, info("Content-Encoding: nonce"), 12);

      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(
          Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
      // A single (and so last) record ends with the delimiter 0x02 and no padding.
      byte[] ciphertext = cipher.doFinal(concat(plaintext, new byte[] {2}));

      ByteBuffer header = ByteBuffer.allocate(16 + 4 + 1 + ourPublic.length);
      header.put(salt).putInt(RECORD_SIZE).put((byte) ourPublic.length).put(ourPublic);
      return concat(header.array(), ciphertext);
    } catch (GeneralSecurityException e) {
      throw new IllegalArgumentException("Cannot encrypt for this browser key", e);
    }
  }

  /** The ECDH shared secret (the x coordinate, 32 bytes). */
  static byte[] ecdh(PrivateKey ours, PublicKey theirs) {
    try {
      KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
      agreement.init(ours);
      agreement.doPhase(theirs, true);
      return agreement.generateSecret();
    } catch (GeneralSecurityException e) {
      throw new IllegalArgumentException("ECDH failed", e);
    }
  }

  /** HKDF-SHA256 (RFC 5869) for up to 32 bytes of output: one expand round. */
  static byte[] hkdf(byte[] salt, byte[] inputKey, byte[] info, int length)
      throws GeneralSecurityException {
    byte[] prk = hmac(salt, inputKey);
    return Arrays.copyOf(hmac(prk, concat(info, new byte[] {1})), length);
  }

  private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(key, "HmacSHA256"));
    return mac.doFinal(data);
  }

  private static byte[] info(String label) {
    return concat(label.getBytes(StandardCharsets.US_ASCII), new byte[] {0});
  }

  private static byte[] concat(byte[]... parts) {
    int length = 0;
    for (byte[] part : parts) {
      length += part.length;
    }
    ByteBuffer buffer = ByteBuffer.allocate(length);
    for (byte[] part : parts) {
      buffer.put(part);
    }
    return buffer.array();
  }
}
