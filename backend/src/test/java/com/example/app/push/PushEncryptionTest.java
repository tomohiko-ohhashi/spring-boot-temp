package com.example.app.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checked against the example in RFC 8291, appendix A, and by decrypting our own output. */
class PushEncryptionTest {

  // RFC 8291, appendix A.
  private static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
  private static final String SERVER_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
  private static final String SERVER_PUBLIC =
      "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
  private static final String BROWSER_PRIVATE = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94";
  private static final String BROWSER_PUBLIC =
      "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
  private static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
  private static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
  private static final String HEADER =
      "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
  private static final String CIPHERTEXT =
      "8pfeW0KbunFT06SuDKoJH9Ql87S1QUrdirN6GcG7sFz1y1sqLgVi1VhjVkHsUoEsbI_0LpXMuGvnzQ";

  @Test
  void matchesTheRfcExample() {
    KeyPair server =
        new KeyPair(VapidKeys.publicKey(SERVER_PUBLIC), VapidKeys.privateKey(SERVER_PRIVATE));

    byte[] body =
        PushEncryption.encrypt(
            PLAINTEXT.getBytes(StandardCharsets.UTF_8),
            VapidKeys.publicKey(BROWSER_PUBLIC),
            VapidKeys.decode(AUTH),
            server,
            VapidKeys.decode(SALT));

    assertThat(body).isEqualTo(rfcBody());
  }

  @Test
  void theBrowserCanDecryptAFreshMessage() {
    KeyPair browser = VapidKeys.generate();
    byte[] auth = VapidKeys.decode(AUTH);
    byte[] message = "こんにちは、プッシュ".getBytes(StandardCharsets.UTF_8);

    byte[] first = PushEncryption.encrypt(message, (ECPublicKey) browser.getPublic(), auth);
    byte[] second = PushEncryption.encrypt(message, (ECPublicKey) browser.getPublic(), auth);

    assertThat(PushTestBrowser.decrypt(first, browser, auth)).isEqualTo(message);
    assertThat(first).isNotEqualTo(second); // a new key and salt every time
  }

  @Test
  void theRfcBrowserKeyDecryptsTheRfcMessage() {
    byte[] plain =
        PushTestBrowser.decrypt(
            rfcBody(),
            new KeyPair(VapidKeys.publicKey(BROWSER_PUBLIC), VapidKeys.privateKey(BROWSER_PRIVATE)),
            VapidKeys.decode(AUTH));
    assertThat(new String(plain, StandardCharsets.UTF_8)).isEqualTo(PLAINTEXT);
  }

  @Test
  void aMessageTooLongForOnePushIsRefused() {
    KeyPair browser = VapidKeys.generate();
    byte[] tooLong = new byte[PushEncryption.MAX_PLAINTEXT + 1];
    Arrays.fill(tooLong, (byte) 'a');
    assertThatThrownBy(() ->
            PushEncryption.encrypt(
                tooLong, (ECPublicKey) browser.getPublic(), VapidKeys.decode(AUTH)))
        .isInstanceOf(IllegalArgumentException.class);
    byte[] longest = Arrays.copyOf(tooLong, PushEncryption.MAX_PLAINTEXT);
    assertThat(
            PushEncryption.encrypt(
                longest, (ECPublicKey) browser.getPublic(), VapidKeys.decode(AUTH)))
        .hasSize(4096);
  }

  @Test
  void aPointOffTheCurveIsRefused() {
    byte[] point = VapidKeys.decode(BROWSER_PUBLIC);
    point[64] ^= 1;
    assertThatThrownBy(() -> VapidKeys.publicKey(point))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void pemKeysReadTheSameAsRawOnes() {
    KeyPair pair = VapidKeys.generate();
    String publicPem = pem("PUBLIC KEY", pair.getPublic().getEncoded());
    String privatePem = pem("PRIVATE KEY", pair.getPrivate().getEncoded());

    assertThat(VapidKeys.encode(VapidKeys.publicKey(publicPem)))
        .isEqualTo(VapidKeys.encode((ECPublicKey) pair.getPublic()));
    assertThat(VapidKeys.privateKey(privatePem).getS())
        .isEqualTo(((ECPrivateKey) pair.getPrivate()).getS());
  }

  /** The 86-byte header followed by the ciphertext (encoded separately in the RFC). */
  private static byte[] rfcBody() {
    byte[] header = VapidKeys.decode(HEADER);
    byte[] ciphertext = VapidKeys.decode(CIPHERTEXT);
    byte[] body = Arrays.copyOf(header, header.length + ciphertext.length);
    System.arraycopy(ciphertext, 0, body, header.length, ciphertext.length);
    return body;
  }

  private static String pem(String type, byte[] der) {
    return "-----BEGIN "
        + type
        + "-----\n"
        + java.util.Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
            .encodeToString(der)
        + "\n-----END "
        + type
        + "-----\n";
  }
}
