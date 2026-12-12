package com.example.app.push;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** What a browser does with a push message: decrypts it (RFC 8291 / RFC 8188, one record). */
final class PushTestBrowser {

  private PushTestBrowser() {}

  static byte[] decrypt(byte[] body, KeyPair browser, byte[] authSecret) {
    ByteBuffer in = ByteBuffer.wrap(body);
    byte[] salt = new byte[16];
    in.get(salt);
    in.getInt(); // record size
    byte[] serverPublic = new byte[in.get()];
    in.get(serverPublic);
    byte[] ciphertext = new byte[in.remaining()];
    in.get(ciphertext);
    try {
      ECPublicKey server = VapidKeys.publicKey(serverPublic);
      byte[] secret = PushEncryption.ecdh(browser.getPrivate(), server);
      byte[] browserPublic = VapidKeys.encode((ECPublicKey) browser.getPublic());
      byte[] keyInfo =
          ByteBuffer.allocate(14 + 65 + 65)
              .put("WebPush: info\0".getBytes(StandardCharsets.US_ASCII))
              .put(browserPublic)
              .put(serverPublic)
              .array();
      byte[] ikm = PushEncryption.hkdf(authSecret, secret, keyInfo, 32);
      byte[] cek =
          PushEncryption.hkdf(
              salt, ikm, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
      byte[] nonce =
          PushEncryption.hkdf(
              salt, ikm, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(
          Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
      byte[] padded = cipher.doFinal(ciphertext);
      int end = padded.length - 1;
      while (padded[end] == 0) {
        end--;
      }
      if (padded[end] != 2) {
        throw new IllegalStateException("Not the last record");
      }
      return Arrays.copyOf(padded, end);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
