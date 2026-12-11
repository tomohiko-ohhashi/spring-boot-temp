package com.example.app.auth;

import com.example.app.config.SecurityProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Encrypts TOTP secrets for the database with AES-256-GCM. A TOTP secret cannot be hashed (it is
 * needed to compute codes), so this keeps a leaked database from giving away second factors. The
 * key is {@code app.security.mfa-encryption-key} (MFA_ENCRYPTION_KEY), which is never stored next
 * to the data.
 *
 * <p>The user id is bound in as associated data, so a secret copied onto another user's row does
 * not decrypt.
 */
@Component
class MfaSecretCipher {

  /** Shortest key accepted, so a weak placeholder cannot reach production by accident. */
  private static final int MIN_KEY_LENGTH = 32;

  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final SecretKey key;

  MfaSecretCipher(SecurityProperties properties) {
    String passphrase = properties.mfaEncryptionKey();
    if (passphrase.length() < MIN_KEY_LENGTH) {
      throw new IllegalStateException(
          "app.security.mfa-encryption-key (MFA_ENCRYPTION_KEY) must be at least "
              + MIN_KEY_LENGTH
              + " characters");
    }
    this.key = new SecretKeySpec(sha256(passphrase.getBytes(StandardCharsets.UTF_8)), "AES");
  }

  /** The 12-byte nonce followed by the ciphertext and tag. */
  byte[] encrypt(UUID userId, byte[] secret) {
    byte[] nonce = new byte[NONCE_BYTES];
    RANDOM.nextBytes(nonce);
    byte[] sealed = run(Cipher.ENCRYPT_MODE, userId, nonce, secret);
    return ByteBuffer.allocate(NONCE_BYTES + sealed.length).put(nonce).put(sealed).array();
  }

  byte[] decrypt(UUID userId, byte[] stored) {
    byte[] nonce = Arrays.copyOfRange(stored, 0, NONCE_BYTES);
    byte[] sealed = Arrays.copyOfRange(stored, NONCE_BYTES, stored.length);
    return run(Cipher.DECRYPT_MODE, userId, nonce, sealed);
  }

  private byte[] run(int mode, UUID userId, byte[] nonce, byte[] input) {
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
      cipher.updateAAD(userId.toString().getBytes(StandardCharsets.US_ASCII));
      return cipher.doFinal(input);
    } catch (GeneralSecurityException e) {
      // A wrong key, or a secret that was tampered with.
      throw new IllegalStateException("Could not decrypt or encrypt a TOTP secret", e);
    }
  }

  private static byte[] sha256(byte[] input) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(input);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("SHA-256 is always available", e);
    }
  }
}
