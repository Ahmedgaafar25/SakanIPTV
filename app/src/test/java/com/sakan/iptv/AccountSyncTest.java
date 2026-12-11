package com.sakan.iptv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * 1.18.0 per-server sync: only the matching server's data moves; the receiver's other servers
 * are untouched, and global settings travel only on opt-in.
 */
public class AccountSyncTest {

  private static JSONObject account(
      String key, String name, String mode, String url, String user, String mac)
      throws Exception {
    JSONObject account =
        new JSONObject()
            .put("key", key)
            .put("name", name)
            .put("mode", mode)
            .put("url", url);
    if (!user.isEmpty()) account.put("user", user).put("pass", "secret-" + user);
    if (!mac.isEmpty()) account.put("mac", mac);
    return account;
  }

  private static JSONObject encoded(String type, Object value) throws Exception {
    return new JSONObject().put("t", type).put("v", value);
  }

  /** Full backup payload with two servers, each with its own scoped data. */
  private static JSONObject backup(String keyA, String keyB, String favA) throws Exception {
    JSONObject prefs = new JSONObject();
    prefs.put(
        "favorites",
        new JSONObject()
            .put(keyA + ":live:item:1", encoded("b", true))
            .put(keyB + ":live:item:2", encoded("b", true)));
    prefs.put(
        "favorite_items",
        new JSONObject()
            .put(keyA, encoded("s", "[{\"id\":\"" + favA + "\"}]"))
            .put(keyB, encoded("s", "[{\"id\":\"b-fav\"}]")));
    prefs.put(
        "history",
        new JSONObject()
            .put(keyA, encoded("s", "[{\"id\":\"a-hist\"}]"))
            .put(keyA + ":last", encoded("s", "a-last"))
            .put(keyB, encoded("s", "[{\"id\":\"b-hist\"}]")));
    prefs.put(
        "watch_progress",
        new JSONObject()
            .put(keyA, encoded("s", "[{\"id\":\"a-prog\"}]"))
            .put(keyB, encoded("s", "[{\"id\":\"b-prog\"}]")));
    prefs.put(
        "library_layout",
        new JSONObject()
            .put(keyA + ":live", encoded("s", "{\"hidden\":[\"a-cat\"]}"))
            .put(keyB + ":live", encoded("s", "{\"hidden\":[\"b-cat\"]}")));
    prefs.put(
        "parental",
        new JSONObject()
            .put("pin", encoded("s", "pin-hash"))
            .put("kinds", encoded("ss", new JSONArray().put("vod")))
            .put(
                "categories",
                encoded(
                    "ss",
                    new JSONArray().put(keyA + ":live:adult").put(keyB + ":live:kids"))));
    prefs.put(
        "options",
        new JSONObject()
            .put("theme", encoded("s", "dark"))
            .put("selected", encoded("s", keyA)));
    return new JSONObject()
        .put("format", "sakan-backup-payload")
        .put("version", 1)
        .put(
            "accounts",
            new JSONArray()
                .put(account(keyA, "Server A", "XTREAM", "http://a.example:8080", "alice", ""))
                .put(account(keyB, "Server B", "MAC", "http://b.example/c/", "", "00:1A:79:11:22:33")))
        .put("prefs", prefs);
  }

  @Test
  public void identityNormalisesHostPortAndMac() throws Exception {
    JSONObject one =
        account("k1", "A", "XTREAM", "http://A.Example:80/", "alice", "");
    JSONObject two =
        account("k2", "A copy", "xtream", "https://a.example/player_api.php", "alice", "");
    assertEquals(AccountSync.identity(one), AccountSync.identity(two));
    assertEquals(AccountSync.identityHash(one), AccountSync.identityHash(two));
    JSONObject mac1 = account("k3", "M", "MAC", "http://b.example/c/", "", "00:1a:79:11:22:33");
    JSONObject mac2 = account("k4", "M", "MAC", "http://B.example:80/portal.php", "", "001A79112233");
    assertEquals(AccountSync.identityHash(mac1), AccountSync.identityHash(mac2));
    JSONObject otherUser =
        account("k5", "A", "XTREAM", "http://a.example", "bob", "");
    assertFalse(AccountSync.identityHash(one).equals(AccountSync.identityHash(otherUser)));
  }

  @Test
  public void mergeReplacesOnlyMatchingServerAndLeavesOtherUntouched() throws Exception {
    JSONObject sender = backup("phone-a", "phone-b", "phone-fav");
    JSONObject sync = AccountSync.extract(sender, "phone-a", false);
    // Receiver has the same Server A under a different local key, plus Server B.
    JSONObject receiver = backup("tv-a", "tv-b", "tv-fav");
    String receiverBBefore =
        receiver.optJSONObject("prefs").optJSONObject("favorite_items").optJSONObject("tv-b").toString();
    AccountSync.MergeResult result = AccountSync.merge(receiver, sync);
    assertFalse(result.addedAccount);
    assertEquals("tv-a", result.receiverKey);
    JSONObject prefs = result.payload.optJSONObject("prefs");
    // Server A data came from the phone, remapped to the TV's key.
    assertTrue(
        prefs.optJSONObject("favorite_items").optJSONObject("tv-a").optString("v")
            .contains("phone-fav"));
    assertTrue(prefs.optJSONObject("favorites").has("tv-a:live:item:1"));
    assertTrue(prefs.optJSONObject("history").has("tv-a:last"));
    assertTrue(
        prefs.optJSONObject("library_layout").optJSONObject("tv-a:live").optString("v")
            .contains("a-cat"));
    // Server B account and every scoped entry are byte-identical.
    assertEquals(
        receiverBBefore,
        prefs.optJSONObject("favorite_items").optJSONObject("tv-b").toString());
    assertTrue(prefs.optJSONObject("favorites").optJSONObject("tv-b:live:item:2").optBoolean("v"));
    assertTrue(
        prefs.optJSONObject("history").optJSONObject("tv-b").optString("v").contains("b-hist"));
    assertTrue(
        prefs.optJSONObject("library_layout").optJSONObject("tv-b:live").optString("v")
            .contains("b-cat"));
    JSONArray categories =
        prefs.optJSONObject("parental").optJSONObject("categories").optJSONArray("v");
    assertTrue(categories.toString().contains("tv-a:live:adult"));
    assertTrue(categories.toString().contains("tv-b:live:kids"));
    // No settings opt-in: receiver theme/selection/PIN unchanged.
    assertEquals(
        "dark", prefs.optJSONObject("options").optJSONObject("theme").optString("v"));
    assertEquals(
        "tv-a", prefs.optJSONObject("options").optJSONObject("selected").optString("v"));
    assertEquals(2, result.payload.optJSONArray("accounts").length());
  }

  @Test
  public void absentServerIsAddedAloneAndSettingsOnlyOnOptIn() throws Exception {
    JSONObject sender = backup("phone-a", "phone-b", "phone-fav");
    JSONObject receiver =
        new JSONObject()
            .put("format", "sakan-backup-payload")
            .put("version", 1)
            .put(
                "accounts",
                new JSONArray()
                    .put(account("tv-b", "Server B", "MAC", "http://b.example/c/", "",
                        "00:1A:79:11:22:33")))
            .put(
                "prefs",
                new JSONObject()
                    .put(
                        "options",
                        new JSONObject()
                            .put("theme", encoded("s", "light"))
                            .put("selected", encoded("s", "tv-b"))));
    JSONObject syncNoSettings = AccountSync.extract(sender, "phone-a", false);
    assertFalse(syncNoSettings.optJSONObject("prefs").has("options"));
    AccountSync.MergeResult result = AccountSync.merge(receiver, syncNoSettings);
    assertTrue(result.addedAccount);
    assertEquals(2, result.payload.optJSONArray("accounts").length());
    assertNotNull(AccountSync.findAccount(result.payload.optJSONArray("accounts"), "tv-b"));
    // Receiver settings untouched without opt-in.
    assertEquals(
        "light",
        result.payload.optJSONObject("prefs").optJSONObject("options")
            .optJSONObject("theme").optString("v"));
    assertEquals(
        "tv-b",
        result.payload.optJSONObject("prefs").optJSONObject("options")
            .optJSONObject("selected").optString("v"));

    JSONObject syncSettings = AccountSync.extract(sender, "phone-a", true);
    AccountSync.MergeResult withSettings = AccountSync.merge(receiver, syncSettings);
    assertEquals(
        "dark",
        withSettings.payload.optJSONObject("prefs").optJSONObject("options")
            .optJSONObject("theme").optString("v"));
    // Selected remapped from the sender key to the receiver key.
    assertEquals(
        withSettings.receiverKey,
        withSettings.payload.optJSONObject("prefs").optJSONObject("options")
            .optJSONObject("selected").optString("v"));
  }

  @Test
  public void summaryNamesServerWithoutCredentials() throws Exception {
    JSONObject sync = AccountSync.extract(backup("phone-a", "phone-b", "x"), "phone-a", false);
    JSONObject summary = AccountSync.summary(sync);
    assertEquals("Server A", summary.optString("accountName"));
    assertEquals(1, summary.optInt("favorites"));
    assertFalse(summary.toString().contains("alice"));
    assertFalse(summary.toString().contains("secret"));
    assertFalse(summary.toString().contains("a.example"));
    JSONArray info = AccountSync.accountsInfo(backup("phone-a", "phone-b", "x")
        .optJSONArray("accounts"), "phone-b");
    assertEquals(2, info.length());
    assertTrue(info.optJSONObject(1).optBoolean("active"));
    assertFalse(info.toString().contains("alice"));
    assertFalse(info.toString().contains("00:1A"));
  }
}
