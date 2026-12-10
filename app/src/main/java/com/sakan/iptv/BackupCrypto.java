package com.sakan.iptv;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

/**
 * Passphrase-encrypted backup envelope.
 *
 * <p>The account Vault key lives in the Android KeyStore and cannot leave the device, so backups
 * use a key derived from a user-chosen passphrase instead: PBKDF2-HMAC-SHA256 (implemented over
 * {@link Mac} so it behaves identically on every supported Android version) + AES-256-GCM. The file
 * is JSON with hex-encoded salt/IV/ciphertext; plaintext credentials are never written.
 */
final class BackupCrypto {
  static final String FORMAT = "sakan-backup";
  static final int VERSION = 1;
  static final int ITERATIONS = 210000;
  private static final int MIN_ITERATIONS = 50000;
  private static final int MAX_ITERATIONS = 2000000;

  static String encrypt(char[] passphrase, String plaintext) throws Exception {
    if (passphrase == null || passphrase.length < 6) {
      throw new Exception("اختر كلمة مرور للنسخة الاحتياطية من 6 أحرف على الأقل");
    }
    SecureRandom random = new SecureRandom();
    byte[] salt = new byte[24];
    byte[] iv = new byte[12];
    random.nextBytes(salt);
    random.nextBytes(iv);
    byte[] key = deriveKey(passphrase, salt, ITERATIONS);
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(
          Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
      byte[] data = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      return new JSONObject()
          .put("format", FORMAT)
          .put("version", VERSION)
          .put("kdf", "PBKDF2-HMAC-SHA256")
          .put("iterations", ITERATIONS)
          .put("salt", PinHash.hex(salt))
          .put("iv", PinHash.hex(iv))
          .put("data", PinHash.hex(data))
          .toString(2);
    } finally {
      Arrays.fill(key, (byte) 0);
    }
  }

  static String decrypt(char[] passphrase, String envelopeText) throws Exception {
    JSONObject envelope;
    try {
      envelope = new JSONObject(envelopeText);
    } catch (Exception e) {
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    }
    if (!FORMAT.equals(envelope.optString("format"))
        || envelope.optInt("version", 0) != VERSION
        || !"PBKDF2-HMAC-SHA256".equals(envelope.optString("kdf"))) {
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    }
    int iterations = envelope.optInt("iterations", 0);
    if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    }
    byte[] salt;
    byte[] iv;
    byte[] data;
    try {
      salt = PinHash.unhex(envelope.getString("salt"));
      iv = PinHash.unhex(envelope.getString("iv"));
      data = PinHash.unhex(envelope.getString("data"));
    } catch (Exception e) {
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    }
    if (salt.length < 16 || iv.length != 12 || data.length == 0) {
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    }
    byte[] key = deriveKey(passphrase, salt, iterations);
    try {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(
          Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
      return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
    } catch (Exception e) {
      throw new Exception("كلمة مرور النسخة الاحتياطية غير صحيحة أو الملف تالف");
    } finally {
      Arrays.fill(key, (byte) 0);
    }
  }

  /** PBKDF2 with HMAC-SHA256, 32-byte output (single block). */
  static byte[] deriveKey(char[] passphrase, byte[] salt, int iterations) throws Exception {
    byte[] password = new String(passphrase).getBytes(StandardCharsets.UTF_8);
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(password, "HmacSHA256"));
      mac.update(salt);
      mac.update(new byte[] {0, 0, 0, 1});
      byte[] result = mac.doFinal();
      byte[] block = result.clone();
      for (int i = 1; i < iterations; i++) {
        block = mac.doFinal(block);
        for (int j = 0; j < result.length; j++) result[j] ^= block[j];
      }
      return result;
    } finally {
      Arrays.fill(password, (byte) 0);
    }
  }
}
