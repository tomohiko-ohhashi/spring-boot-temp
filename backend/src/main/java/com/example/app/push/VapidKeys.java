package com.example.app.push;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * P-256 keys in the shapes Web Push uses: a public key is the 65-byte uncompressed point ({@code
 * 0x04 || x || y}) in base64url, as browsers hand it out and expect the server's.
 */
final class VapidKeys {

  private static final ECParameterSpec P256 = p256();

  private VapidKeys() {}

  /** A new random key pair. */
  static KeyPair generate() {
    try {
      KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec("secp256r1"));
      return generator.generateKeyPair();
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("P-256 is not available", e);
    }
  }

  /** Reads a public key: base64url of the 65-byte point, or a PEM "PUBLIC KEY" block. */
  static ECPublicKey publicKey(String text) {
    try {
      KeyFactory factory = KeyFactory.getInstance("EC");
      if (isPem(text)) {
        return (ECPublicKey) factory.generatePublic(new X509EncodedKeySpec(pemBytes(text)));
      }
      return publicKey(decode(text));
    } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
      throw new IllegalArgumentException("Not a P-256 public key", e);
    }
  }

  /** Reads the 65-byte uncompressed point. */
  static ECPublicKey publicKey(byte[] point) {
    if (point.length != 65 || point[0] != 0x04) {
      throw new IllegalArgumentException("Not an uncompressed P-256 point");
    }
    ECPoint w =
        new ECPoint(
            new BigInteger(1, Arrays.copyOfRange(point, 1, 33)),
            new BigInteger(1, Arrays.copyOfRange(point, 33, 65)));
    if (!onCurve(w)) {
      throw new IllegalArgumentException("Not a point on P-256");
    }
    try {
      return (ECPublicKey)
          KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(w, P256));
    } catch (GeneralSecurityException e) {
      throw new IllegalArgumentException("Not a P-256 public key", e);
    }
  }

  /** y^2 = x^3 + ax + b (mod p): a key from a browser must be a real point on the curve. */
  private static boolean onCurve(ECPoint w) {
    BigInteger p = ((ECFieldFp) P256.getCurve().getField()).getP();
    BigInteger x = w.getAffineX();
    BigInteger y = w.getAffineY();
    if (x.compareTo(p) >= 0 || y.compareTo(p) >= 0) {
      return false;
    }
    BigInteger right =
        x.pow(3).add(P256.getCurve().getA().multiply(x)).add(P256.getCurve().getB()).mod(p);
    return y.pow(2).mod(p).equals(right);
  }

  /** Reads a private key: base64url of the 32-byte scalar, or a PEM "PRIVATE KEY" (PKCS#8). */
  static ECPrivateKey privateKey(String text) {
    try {
      KeyFactory factory = KeyFactory.getInstance("EC");
      if (isPem(text)) {
        return (ECPrivateKey) factory.generatePrivate(new PKCS8EncodedKeySpec(pemBytes(text)));
      }
      byte[] scalar = decode(text);
      if (scalar.length != 32) {
        throw new IllegalArgumentException("Not 32 bytes");
      }
      return (ECPrivateKey)
          factory.generatePrivate(new ECPrivateKeySpec(new BigInteger(1, scalar), P256));
    } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
      throw new IllegalArgumentException("Not a P-256 private key", e);
    }
  }

  /** The 65-byte uncompressed point. */
  static byte[] encode(ECPublicKey key) {
    byte[] point = new byte[65];
    point[0] = 0x04;
    copyFixed(key.getW().getAffineX(), point, 1);
    copyFixed(key.getW().getAffineY(), point, 33);
    return point;
  }

  static String base64Url(byte[] bytes) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** Decodes base64url with or without padding. */
  static byte[] decode(String base64Url) {
    return Base64.getUrlDecoder().decode(base64Url.strip());
  }

  /** Writes {@code value} as exactly 32 big-endian bytes (BigInteger adds or drops leading 0s). */
  private static void copyFixed(BigInteger value, byte[] target, int offset) {
    byte[] bytes = value.toByteArray();
    int length = Math.min(bytes.length, 32);
    System.arraycopy(bytes, bytes.length - length, target, offset + 32 - length, length);
  }

  private static boolean isPem(String text) {
    return text.strip().startsWith("-----BEGIN");
  }

  private static byte[] pemBytes(String pem) {
    String body = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
    return Base64.getDecoder().decode(body);
  }

  private static ECParameterSpec p256() {
    try {
      AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
      parameters.init(new ECGenParameterSpec("secp256r1"));
      return parameters.getParameterSpec(ECParameterSpec.class);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("P-256 is not available", e);
    }
  }
}
