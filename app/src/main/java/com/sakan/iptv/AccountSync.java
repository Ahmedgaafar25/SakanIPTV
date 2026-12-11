package com.sakan.iptv;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Per-server sync scope (1.18.0 refinement): sync moves ONE server account's data between phone
 * and TV — never a different server, and never the receiver's other servers.
 *
 * <p>Accounts match by identity: type + normalised host + username (Xtream/M3U) or MAC
 * (Stalker). The synced scope is that account's favourites, history/resume, hidden/locked
 * categories and category/channel organisation. Global settings travel only when the user opts
 * in separately. If the receiver has no matching server, only that one account is added (after
 * confirmation); every other account and its data on the receiver is left untouched.
 *
 * <p>Pure JSONObject transforms over the backup payload shape, so the merge semantics are
 * unit-testable without Android.
 */
final class AccountSync {
  static final String FORMAT = "sakan-sync-account";
  private static final String[] SCOPED_FILES = {
    "favorites", "favorite_items", "history", "watch_progress", "library_layout"
  };

  private AccountSync() {}

  /** Normalised identity: mode|host[:port]|username-or-MAC. Never shown in UI. */
  static String identity(JSONObject account) {
    if (account == null) return "";
    String mode = account.optString("mode").trim().toUpperCase(Locale.ROOT);
    String host = hostOf(account.optString("url"));
    String who;
    if (mode.equals("MAC")) {
      who = account.optString("mac").replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.ROOT);
    } else if (mode.equals("M3U")) {
      who = queryParam(account.optString("url"), "username");
      if (who.isEmpty()) who = pathOf(account.optString("url"));
    } else {
      who = account.optString("user").trim();
    }
    return mode + "|" + host + "|" + who;
  }

  /** Hash of the identity, safe to exchange for matching without revealing username/MAC. */
  static String identityHash(JSONObject account) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256")
              .digest(identity(account).getBytes(StandardCharsets.UTF_8));
      StringBuilder out = new StringBuilder();
      for (byte b : digest) out.append(String.format(Locale.US, "%02x", b));
      return out.toString();
    } catch (Exception e) {
      return "";
    }
  }

  static String hostOf(String url) {
    String value = url == null ? "" : url.trim();
    int scheme = value.indexOf("://");
    if (scheme >= 0) value = value.substring(scheme + 3);
    int slash = value.indexOf('/');
    if (slash >= 0) value = value.substring(0, slash);
    int at = value.lastIndexOf('@');
    if (at >= 0) value = value.substring(at + 1);
    value = value.toLowerCase(Locale.ROOT);
    if (value.endsWith(":80") || value.endsWith(":443"))
      value = value.substring(0, value.lastIndexOf(':'));
    return value;
  }

  private static String pathOf(String url) {
    String value = url == null ? "" : url.trim();
    int scheme = value.indexOf("://");
    if (scheme >= 0) value = value.substring(scheme + 3);
    int slash = value.indexOf('/');
    String path = slash >= 0 ? value.substring(slash) : "";
    int query = path.indexOf('?');
    if (query >= 0) path = path.substring(0, query);
    return path.toLowerCase(Locale.ROOT);
  }

  private static String queryParam(String url, String name) {
    if (url == null) return "";
    int query = url.indexOf('?');
    if (query < 0) return "";
    for (String pair : url.substring(query + 1).split("&")) {
      int eq = pair.indexOf('=');
      if (eq > 0 && pair.substring(0, eq).equalsIgnoreCase(name))
        return pair.substring(eq + 1).trim();
    }
    return "";
  }

  static JSONObject findAccount(JSONArray accounts, String key) {
    if (accounts == null) return null;
    for (int i = 0; i < accounts.length(); i++) {
      JSONObject account = accounts.optJSONObject(i);
      if (account != null && account.optString("key").equals(key)) return account;
    }
    return null;
  }

  static JSONObject findByIdentityHash(JSONArray accounts, String hash) {
    if (accounts == null || hash == null || hash.isEmpty()) return null;
    for (int i = 0; i < accounts.length(); i++) {
      JSONObject account = accounts.optJSONObject(i);
      if (account != null && identityHash(account).equals(hash)) return account;
    }
    return null;
  }

  /** Account list for pairing/hello: name + mode + identity hash + active flag only. */
  static JSONArray accountsInfo(JSONArray accounts, String activeKey) throws Exception {
    JSONArray out = new JSONArray();
    if (accounts == null) return out;
    for (int i = 0; i < accounts.length(); i++) {
      JSONObject account = accounts.optJSONObject(i);
      if (account == null) continue;
      out.put(
          new JSONObject()
              .put("name", account.optString("name"))
              .put("mode", account.optString("mode"))
              .put("identityHash", identityHash(account))
              .put("active", account.optString("key").equals(activeKey)));
    }
    return out;
  }

  private static boolean scopedKey(String key, String accountKey) {
    return key.equals(accountKey) || key.startsWith(accountKey + ":");
  }

  private static String remapKey(String key, String from, String to) {
    if (key.equals(from)) return to;
    if (key.startsWith(from + ":")) return to + key.substring(from.length());
    return key;
  }

  /**
   * Extracts one account's sync payload from a full backup payload. Global settings are included
   * only when {@code includeSettings} is true.
   */
  static JSONObject extract(JSONObject backup, String accountKey, boolean includeSettings)
      throws Exception {
    JSONObject account = findAccount(backup.optJSONArray("accounts"), accountKey);
    if (account == null) throw new Exception("account not found");
    JSONObject prefs = backup.optJSONObject("prefs");
    JSONObject scoped = new JSONObject();
    for (String file : SCOPED_FILES) {
      JSONObject entries = prefs == null ? null : prefs.optJSONObject(file);
      JSONObject kept = new JSONObject();
      if (entries != null) {
        Iterator<String> keys = entries.keys();
        while (keys.hasNext()) {
          String key = keys.next();
          if (scopedKey(key, accountKey)) kept.put(key, entries.opt(key));
        }
      }
      scoped.put(file, kept);
    }
    // Parental: locked categories for this account always; PIN/global
    // locks only with the settings opt-in.
    JSONObject parental = prefs == null ? null : prefs.optJSONObject("parental");
    JSONObject keptParental = new JSONObject();
    if (parental != null) {
      JSONObject categories = parental.optJSONObject("categories");
      if (categories != null) {
        JSONArray values = categories.optJSONArray("v");
        JSONArray keptValues = new JSONArray();
        if (values != null)
          for (int i = 0; i < values.length(); i++) {
            String value = values.optString(i);
            if (value.startsWith(accountKey + ":")) keptValues.put(value);
          }
        keptParental.put(
            "categories", new JSONObject().put("t", "ss").put("v", keptValues));
      }
      if (includeSettings) {
        for (String key : new String[] {"pin", "kinds", "manage"})
          if (parental.has(key)) keptParental.put(key, parental.opt(key));
      }
    }
    scoped.put("parental", keptParental);
    if (includeSettings && prefs != null) {
      if (prefs.has("options")) scoped.put("options", prefs.opt("options"));
      if (prefs.has("updater")) scoped.put("updater", prefs.opt("updater"));
    }
    JSONObject payload =
        new JSONObject()
            .put("format", FORMAT)
            .put("version", 1)
            .put("account", new JSONObject(account.toString()))
            .put("identityHash", identityHash(account))
            .put("includeSettings", includeSettings)
            .put("prefs", scoped);
    payload.put("summary", summary(payload));
    return payload;
  }

  /** Counts for the confirmation summary; names the server profile, no credentials. */
  static JSONObject summary(JSONObject syncPayload) throws Exception {
    JSONObject account = syncPayload.optJSONObject("account");
    JSONObject prefs = syncPayload.optJSONObject("prefs");
    String key = account == null ? "" : account.optString("key");
    int favorites = 0;
    JSONObject favEntries = prefs == null ? null : prefs.optJSONObject("favorites");
    if (favEntries != null) {
      Iterator<String> keys = favEntries.keys();
      while (keys.hasNext()) {
        JSONObject encoded = favEntries.optJSONObject(keys.next());
        if (encoded != null && encoded.optBoolean("v")) favorites++;
      }
    }
    return new JSONObject()
        .put("accountName", account == null ? "" : account.optString("name"))
        .put("mode", account == null ? "" : account.optString("mode"))
        .put("identityHash", syncPayload.optString("identityHash"))
        .put("includeSettings", syncPayload.optBoolean("includeSettings"))
        .put("favorites", favorites)
        .put("history", arrayLength(prefs, "history", key))
        .put("progress", arrayLength(prefs, "watch_progress", key));
  }

  private static int arrayLength(JSONObject prefs, String file, String key) {
    try {
      JSONObject entries = prefs == null ? null : prefs.optJSONObject(file);
      JSONObject encoded = entries == null ? null : entries.optJSONObject(key);
      if (encoded == null) return 0;
      return new JSONArray(encoded.optString("v", "[]")).length();
    } catch (Exception e) {
      return 0;
    }
  }

  static final class MergeResult {
    final JSONObject payload;
    final String receiverKey;
    final boolean addedAccount;

    MergeResult(JSONObject payload, String receiverKey, boolean addedAccount) {
      this.payload = payload;
      this.receiverKey = receiverKey;
      this.addedAccount = addedAccount;
    }
  }

  /**
   * Merges a per-account sync payload into the receiver's full backup payload. The matching
   * server's scoped data is replaced; other accounts and their data are untouched. Global
   * settings are applied only when the payload carries the opt-in.
   */
  static MergeResult merge(JSONObject receiverBackup, JSONObject syncPayload) throws Exception {
    if (!FORMAT.equals(syncPayload.optString("format"))
        || syncPayload.optInt("version", 0) != 1)
      throw new Exception("version");
    JSONObject senderAccount = syncPayload.optJSONObject("account");
    if (senderAccount == null) throw new Exception("version");
    String senderKey = senderAccount.optString("key");
    JSONObject merged = new JSONObject(receiverBackup.toString());
    JSONArray accounts = merged.optJSONArray("accounts");
    if (accounts == null) {
      accounts = new JSONArray();
      merged.put("accounts", accounts);
    }
    JSONObject match = findByIdentityHash(accounts, syncPayload.optString("identityHash"));
    boolean added = false;
    String receiverKey;
    if (match != null) {
      receiverKey = match.optString("key");
    } else {
      receiverKey = senderKey;
      if (findAccount(accounts, receiverKey) != null) {
        int suffix = 2;
        while (findAccount(accounts, senderKey + "-sync" + suffix) != null) suffix++;
        receiverKey = senderKey + "-sync" + suffix;
      }
      JSONObject addedAccount = new JSONObject(senderAccount.toString());
      addedAccount.put("key", receiverKey);
      accounts.put(addedAccount);
      added = true;
    }
    JSONObject prefs = merged.optJSONObject("prefs");
    if (prefs == null) {
      prefs = new JSONObject();
      merged.put("prefs", prefs);
    }
    JSONObject senderPrefs = syncPayload.optJSONObject("prefs");
    for (String file : SCOPED_FILES) {
      JSONObject entries = prefs.optJSONObject(file);
      if (entries == null) {
        entries = new JSONObject();
        prefs.put(file, entries);
      }
      List<String> remove = new ArrayList<>();
      Iterator<String> keys = entries.keys();
      while (keys.hasNext()) {
        String key = keys.next();
        if (scopedKey(key, receiverKey)) remove.add(key);
      }
      for (String key : remove) entries.remove(key);
      JSONObject senderEntries = senderPrefs == null ? null : senderPrefs.optJSONObject(file);
      if (senderEntries != null) {
        Iterator<String> senderKeys = senderEntries.keys();
        while (senderKeys.hasNext()) {
          String key = senderKeys.next();
          entries.put(remapKey(key, senderKey, receiverKey), senderEntries.opt(key));
        }
      }
    }
    // Parental locked categories: replace only this account's entries.
    JSONObject parental = prefs.optJSONObject("parental");
    if (parental == null) {
      parental = new JSONObject();
      prefs.put("parental", parental);
    }
    JSONArray keptCategories = new JSONArray();
    JSONObject existingCategories = parental.optJSONObject("categories");
    JSONArray existingValues =
        existingCategories == null ? null : existingCategories.optJSONArray("v");
    if (existingValues != null)
      for (int i = 0; i < existingValues.length(); i++) {
        String value = existingValues.optString(i);
        if (!value.startsWith(receiverKey + ":")) keptCategories.put(value);
      }
    JSONObject senderParental = senderPrefs == null ? null : senderPrefs.optJSONObject("parental");
    JSONObject senderCategories =
        senderParental == null ? null : senderParental.optJSONObject("categories");
    JSONArray senderValues = senderCategories == null ? null : senderCategories.optJSONArray("v");
    if (senderValues != null)
      for (int i = 0; i < senderValues.length(); i++)
        keptCategories.put(remapKey(senderValues.optString(i), senderKey, receiverKey));
    parental.put("categories", new JSONObject().put("t", "ss").put("v", keptCategories));
    if (syncPayload.optBoolean("includeSettings")) {
      if (senderParental != null)
        for (String key : new String[] {"pin", "kinds", "manage"})
          if (senderParental.has(key)) parental.put(key, senderParental.opt(key));
      if (senderPrefs != null && senderPrefs.has("options")) {
        JSONObject options = new JSONObject(senderPrefs.optJSONObject("options").toString());
        JSONObject selected = options.optJSONObject("selected");
        if (selected != null && selected.optString("v").equals(senderKey))
          selected.put("v", receiverKey);
        prefs.put("options", options);
      }
      if (senderPrefs != null && senderPrefs.has("updater"))
        prefs.put("updater", senderPrefs.opt("updater"));
    }
    return new MergeResult(merged, receiverKey, added);
  }
}
