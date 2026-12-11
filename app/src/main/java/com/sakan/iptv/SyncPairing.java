package com.sakan.iptv;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Pure pairing logic for local phone/TV sync (1.18.0).
 *
 * <p>The TV shows a QR code carrying a one-time random token, its LAN address and an expiry. The
 * phone scans it (or types the short manual code shown under the QR) and pairs over the same Wi-Fi.
 * The accepted secret doubles as the passphrase for the encrypted backup envelope, so account
 * credentials never cross the LAN in plaintext. A session pairs with one device, allows exactly one
 * transfer, expires after {@link #TTL_MS}, and locks after a few wrong secrets.
 */
final class SyncPairing {
  static final int VERSION = 1;
  static final long TTL_MS = 5 * 60 * 1000L;
  static final int MAX_ATTEMPTS = 5;
  private static final String PREFIX = "sakan-sync://pair?d=";
  private static final SecureRandom RANDOM = new SecureRandom();

  private SyncPairing() {}

  static String newToken() {
    byte[] bytes = new byte[18];
    RANDOM.nextBytes(bytes);
    return base64Url(bytes);
  }

  static String newCode() {
    return String.format(java.util.Locale.US, "%06d", RANDOM.nextInt(1000000));
  }

  static String encode(String host, int port, String token, String name, long expiresAt)
      throws Exception {
    JSONObject data =
        new JSONObject()
            .put("v", VERSION)
            .put("app", "sakan-sync")
            .put("host", host)
            .put("port", port)
            .put("token", token)
            .put("name", name == null ? "" : name)
            .put("exp", expiresAt);
    return PREFIX + base64Url(data.toString().getBytes(StandardCharsets.UTF_8));
  }

  /** Parses a scanned QR text; returns null for anything that is not a Sakan sync code. */
  static JSONObject parse(String text) {
    if (text == null) return null;
    String trimmed = text.trim();
    if (!trimmed.startsWith(PREFIX)) return null;
    try {
      JSONObject data =
          new JSONObject(
              new String(unbase64Url(trimmed.substring(PREFIX.length())), StandardCharsets.UTF_8));
      if (!"sakan-sync".equals(data.optString("app")) || data.optInt("v", 0) != VERSION)
        return null;
      String host = data.optString("host");
      int port = data.optInt("port", 0);
      String token = data.optString("token");
      if (host.isEmpty() || port < 1 || port > 65535 || token.length() < 16) return null;
      return data;
    } catch (Exception e) {
      return null;
    }
  }

  static boolean expired(JSONObject pairing, long now) {
    long exp = pairing == null ? 0 : pairing.optLong("exp", 0);
    return exp > 0 && now > exp;
  }

  /** Counts only — never names or credentials — for the receiver confirmation summary. */
  static JSONObject summary(JSONObject payload) throws Exception {
    JSONObject out = new JSONObject();
    JSONArray accounts = payload == null ? null : payload.optJSONArray("accounts");
    out.put("accounts", accounts == null ? 0 : accounts.length());
    JSONObject prefs = payload == null ? null : payload.optJSONObject("prefs");
    out.put("favorites", countTrue(prefs == null ? null : prefs.optJSONObject("favorites")));
    out.put("history", countKeys(prefs == null ? null : prefs.optJSONObject("history")));
    out.put("progress", countKeys(prefs == null ? null : prefs.optJSONObject("watch_progress")));
    return out;
  }

  private static int countKeys(JSONObject entries) {
    if (entries == null) return 0;
    int count = 0;
    Iterator<String> keys = entries.keys();
    while (keys.hasNext()) {
      keys.next();
      count++;
    }
    return count;
  }

  private static int countTrue(JSONObject entries) {
    if (entries == null) return 0;
    int count = 0;
    Iterator<String> keys = entries.keys();
    while (keys.hasNext()) {
      JSONObject encoded = entries.optJSONObject(keys.next());
      if (encoded != null && "b".equals(encoded.optString("t")) && encoded.optBoolean("v")) count++;
    }
    return count;
  }

  static boolean constantTimeEquals(String a, String b) {
    if (a == null || b == null) return false;
    return MessageDigest.isEqual(
        a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }

  static String base64Url(byte[] bytes) {
    String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < bytes.length; i += 3) {
      int b0 = bytes[i] & 0xff;
      int b1 = i + 1 < bytes.length ? bytes[i + 1] & 0xff : 0;
      int b2 = i + 2 < bytes.length ? bytes[i + 2] & 0xff : 0;
      out.append(alphabet.charAt(b0 >> 2));
      out.append(alphabet.charAt(((b0 & 3) << 4) | (b1 >> 4)));
      if (i + 1 < bytes.length) out.append(alphabet.charAt(((b1 & 15) << 2) | (b2 >> 6)));
      if (i + 2 < bytes.length) out.append(alphabet.charAt(b2 & 63));
    }
    return out.toString();
  }

  static byte[] unbase64Url(String text) throws Exception {
    String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    int buffer = 0, bits = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '=') break;
      int value = alphabet.indexOf(c);
      if (value < 0) throw new Exception("invalid base64url");
      buffer = (buffer << 6) | value;
      bits += 6;
      if (bits >= 8) {
        bits -= 8;
        out.write((buffer >> bits) & 0xff);
      }
    }
    return out.toByteArray();
  }

  /** One pairing session on the device showing the QR code. */
  static final class Session {
    final String token;
    final String code;
    final long expiresAt;
    private int attempts = 0;
    private String pairedIp = "";
    private String pairedName = "";
    private String secret = "";
    private boolean used = false;
    private boolean locked = false;

    Session(String token, String code, long expiresAt) {
      this.token = token;
      this.code = code;
      this.expiresAt = expiresAt;
    }

    static Session create(long now) {
      return new Session(newToken(), newCode(), now + TTL_MS);
    }

    synchronized boolean isExpired(long now) {
      return now > expiresAt;
    }

    synchronized boolean isUsed() {
      return used || locked;
    }

    synchronized String pairedName() {
      return pairedName;
    }

    /**
     * Validates a hello. Returns "" on success or an error code: expired, unauthorized, used. The
     * accepted secret (QR token or manual code) becomes the envelope passphrase.
     */
    synchronized String hello(String presented, String ip, String name, long now) {
      if (used || locked) return "used";
      if (isExpired(now)) return "expired";
      boolean ok = constantTimeEquals(presented, token) || constantTimeEquals(presented, code);
      if (!ok) {
        if (++attempts >= MAX_ATTEMPTS) locked = true;
        return "unauthorized";
      }
      if (!pairedIp.isEmpty() && !pairedIp.equals(ip)) return "used";
      pairedIp = ip == null ? "" : ip;
      pairedName = name == null ? "" : name;
      secret = presented;
      return "";
    }

    /** Checks a transfer request from the paired device and claims the single transfer. */
    synchronized String claim(String presented, String ip, long now) {
      if (used || locked) return "used";
      if (isExpired(now)) return "expired";
      if (pairedIp.isEmpty() || !pairedIp.equals(ip) || !constantTimeEquals(presented, secret))
        return "unauthorized";
      used = true;
      return "";
    }
  }
}
