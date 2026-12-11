package com.sakan.iptv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * 1.18.0 local QR sync: pairing payload, token expiry/single-use, direction + receiver-confirm
 * gating over a real localhost server, and encrypted payload round-trip.
 */
public class LocalSyncTest {

  private static JSONObject payload(String accountName) throws Exception {
    return new JSONObject()
        .put("format", "sakan-backup-payload")
        .put("version", 1)
        .put(
            "accounts",
            new JSONArray()
                .put(
                    new JSONObject()
                        .put("key", "k1")
                        .put("name", accountName)
                        .put("mode", "XTREAM")
                        .put("url", "http://example.test")
                        .put("user", "u")
                        .put("pass", "p")))
        .put(
            "prefs",
            new JSONObject()
                .put(
                    "favorites",
                    new JSONObject()
                        .put("k1:live:item:1", new JSONObject().put("t", "b").put("v", true))
                        .put("k1:live:item:2", new JSONObject().put("t", "b").put("v", false)))
                .put(
                    "history",
                    new JSONObject()
                        .put("k1:vod:item:9", new JSONObject().put("t", "s").put("v", "{}"))));
  }

  private static final class FakeListener implements SyncEngine.Listener {
    final JSONObject ownPayload;
    final AtomicBoolean confirmReceive;
    final AtomicBoolean confirmSend;
    final AtomicReference<JSONObject> applied = new AtomicReference<>();
    final AtomicReference<String> lastStatus = new AtomicReference<>("");

    FakeListener(JSONObject ownPayload, boolean confirmReceive, boolean confirmSend) {
      this.ownPayload = ownPayload;
      this.confirmReceive = new AtomicBoolean(confirmReceive);
      this.confirmSend = new AtomicBoolean(confirmSend);
    }

    @Override
    public String deviceName() {
      return "TV";
    }

    @Override
    public JSONArray accountsInfo() throws Exception {
      return AccountSync.accountsInfo(ownPayload.optJSONArray("accounts"), "k1");
    }

    @Override
    public String createEnvelope(String secret, JSONObject request) throws Exception {
      JSONObject account =
          AccountSync.findByIdentityHash(
              ownPayload.optJSONArray("accounts"), request.optString("identityHash"));
      JSONObject sync =
          AccountSync.extract(
              ownPayload, account.optString("key"), request.optBoolean("includeSettings"));
      return BackupCrypto.encrypt(secret.toCharArray(), sync.toString());
    }

    @Override
    public boolean confirmReceive(String peerName, JSONObject summary) {
      return confirmReceive.get();
    }

    @Override
    public boolean confirmSend(String peerName, JSONObject request) {
      return confirmSend.get();
    }

    @Override
    public void applyPayload(JSONObject payload) {
      applied.set(payload);
    }

    @Override
    public void status(String stage, String peerName) {
      lastStatus.set(stage);
    }
  }

  @Test
  public void qrPayloadRoundTripsAndRejectsForeignCodes() throws Exception {
    long now = System.currentTimeMillis();
    String token = SyncPairing.newToken();
    String qr = SyncPairing.encode("192.168.1.20", 54321, token, "TV", now + SyncPairing.TTL_MS);
    JSONObject parsed = SyncPairing.parse(qr);
    assertNotNull(parsed);
    assertEquals("192.168.1.20", parsed.optString("host"));
    assertEquals(54321, parsed.optInt("port"));
    assertEquals(token, parsed.optString("token"));
    assertFalse(SyncPairing.expired(parsed, now));
    assertTrue(SyncPairing.expired(parsed, now + SyncPairing.TTL_MS + 1));
    assertNull(SyncPairing.parse("https://example.test"));
    assertNull(SyncPairing.parse("sakan-sync://pair?d=not-base64!!"));
    assertNull(SyncPairing.parse(null));
  }

  @Test
  public void sessionExpirySingleUseAndAttemptLock() {
    long now = 1_000_000L;
    SyncPairing.Session session =
        new SyncPairing.Session("token-token-token", "123456", now + 1000);
    assertEquals("unauthorized", session.hello("wrong", "10.0.0.2", "Phone", now));
    assertEquals("", session.hello("123456", "10.0.0.2", "Phone", now));
    // A second device cannot join the same session.
    assertEquals("used", session.hello("token-token-token", "10.0.0.3", "Other", now));
    assertEquals("unauthorized", session.claim("token-token-token", "10.0.0.2", now));
    assertEquals("", session.claim("123456", "10.0.0.2", now));
    // Exactly one transfer per code.
    assertEquals("used", session.claim("123456", "10.0.0.2", now));

    SyncPairing.Session expired = new SyncPairing.Session("token-token-token", "123456", now - 1);
    assertEquals("expired", expired.hello("token-token-token", "10.0.0.2", "Phone", now));

    SyncPairing.Session locked = new SyncPairing.Session("token-token-token", "123456", now + 1000);
    for (int i = 0; i < SyncPairing.MAX_ATTEMPTS; i++)
      assertEquals("unauthorized", locked.hello("nope-" + i, "10.0.0.2", "Phone", now));
    assertEquals("used", locked.hello("token-token-token", "10.0.0.2", "Phone", now));
  }

  @Test
  public void summaryCountsWithoutCredentials() throws Exception {
    JSONObject summary = SyncPairing.summary(payload("Mine"));
    assertEquals(1, summary.optInt("accounts"));
    assertEquals(1, summary.optInt("favorites"));
    assertEquals(1, summary.optInt("history"));
    assertFalse(summary.toString().contains("example.test"));
  }

  @Test
  public void pushAppliesOnlyAfterReceiverConfirms() throws Exception {
    FakeListener tv = new FakeListener(payload("TV"), false, true);
    SyncEngine server = new SyncEngine();
    SyncPairing.Session session = SyncPairing.Session.create(System.currentTimeMillis());
    int port = server.startServer(session, tv);
    try {
      SyncEngine phone = new SyncEngine();
      JSONObject hello = phone.hello("127.0.0.1", port, session.token, "Phone");
      assertEquals("TV", hello.optString("name"));
      assertEquals(1, hello.optJSONArray("accounts").length());
      assertFalse(hello.toString().contains("example.test"));
      JSONObject mine = AccountSync.extract(payload("Phone"), "k1", false);
      String envelope = BackupCrypto.encrypt(session.token.toCharArray(), mine.toString());
      assertFalse(envelope.contains("example.test"));
      try {
        phone.push("127.0.0.1", port, session.token, "Phone", envelope, AccountSync.summary(mine));
        fail("push must be rejected when the receiver does not confirm");
      } catch (SyncEngine.SyncException e) {
        assertEquals("rejected", e.code);
      }
      assertNull("nothing applied without receiver confirmation", tv.applied.get());
    } finally {
      server.stop();
    }

    FakeListener tv2 = new FakeListener(payload("TV"), true, true);
    SyncEngine server2 = new SyncEngine();
    SyncPairing.Session session2 = SyncPairing.Session.create(System.currentTimeMillis());
    int port2 = server2.startServer(session2, tv2);
    try {
      SyncEngine phone = new SyncEngine();
      phone.hello("127.0.0.1", port2, session2.token, "Phone");
      JSONObject mine = AccountSync.extract(payload("Phone"), "k1", false);
      String envelope = BackupCrypto.encrypt(session2.token.toCharArray(), mine.toString());
      phone.push("127.0.0.1", port2, session2.token, "Phone", envelope, AccountSync.summary(mine));
      assertNotNull(tv2.applied.get());
      assertEquals(
          "Phone", tv2.applied.get().optJSONObject("account").optString("name"));
      // The same code cannot transfer twice.
      try {
        phone.push(
            "127.0.0.1", port2, session2.token, "Phone", envelope, AccountSync.summary(mine));
        fail();
      } catch (Exception expected) {
      }
    } finally {
      server2.stop();
    }
  }

  @Test
  public void pullSendsOnlyAfterSenderConfirmsAndDecryptsWithSecret() throws Exception {
    FakeListener tv = new FakeListener(payload("TV"), true, false);
    SyncEngine server = new SyncEngine();
    SyncPairing.Session session = SyncPairing.Session.create(System.currentTimeMillis());
    int port = server.startServer(session, tv);
    try {
      SyncEngine phone = new SyncEngine();
      phone.hello("127.0.0.1", port, session.code, "Phone");
      try {
        phone.pull(
            "127.0.0.1",
            port,
            session.code,
            "Phone",
            AccountSync.identityHash(tv.ownPayload.optJSONArray("accounts").optJSONObject(0)),
            false);
        fail("pull must be rejected when the sender does not confirm");
      } catch (SyncEngine.SyncException e) {
        assertEquals("rejected", e.code);
      }
    } finally {
      server.stop();
    }

    FakeListener tv2 = new FakeListener(payload("TV"), true, true);
    SyncEngine server2 = new SyncEngine();
    SyncPairing.Session session2 = SyncPairing.Session.create(System.currentTimeMillis());
    int port2 = server2.startServer(session2, tv2);
    try {
      SyncEngine phone = new SyncEngine();
      phone.hello("127.0.0.1", port2, session2.code, "Phone");
      JSONObject response =
          phone.pull(
              "127.0.0.1",
              port2,
              session2.code,
              "Phone",
              AccountSync.identityHash(tv2.ownPayload.optJSONArray("accounts").optJSONObject(0)),
              false);
      JSONObject received =
          new JSONObject(
              BackupCrypto.decrypt(session2.code.toCharArray(), response.optString("envelope")));
      assertEquals(AccountSync.FORMAT, received.optString("format"));
      assertEquals("TV", received.optJSONObject("account").optString("name"));
      assertEquals(1, AccountSync.summary(received).optInt("favorites"));
      // Wrong secret cannot decrypt the transferred envelope.
      try {
        BackupCrypto.decrypt("000000".toCharArray(), response.optString("envelope"));
        fail();
      } catch (Exception expected) {
      }
    } finally {
      server2.stop();
    }
  }

  @Test
  public void wrongSecretAndExpiredSessionAreRejectedOverTheWire() throws Exception {
    FakeListener tv = new FakeListener(payload("TV"), true, true);
    SyncEngine server = new SyncEngine();
    SyncPairing.Session session = SyncPairing.Session.create(System.currentTimeMillis());
    int port = server.startServer(session, tv);
    try {
      SyncEngine phone = new SyncEngine();
      try {
        phone.hello("127.0.0.1", port, "wrong-secret-value", "Phone");
        fail();
      } catch (SyncEngine.SyncException e) {
        assertEquals("unauthorized", e.code);
      }
    } finally {
      server.stop();
    }

    SyncEngine server2 = new SyncEngine();
    SyncPairing.Session expired =
        new SyncPairing.Session(
            SyncPairing.newToken(), SyncPairing.newCode(), System.currentTimeMillis() - 1);
    int port2 = server2.startServer(expired, tv);
    try {
      SyncEngine phone = new SyncEngine();
      try {
        phone.hello("127.0.0.1", port2, expired.token, "Phone");
        fail();
      } catch (SyncEngine.SyncException e) {
        assertEquals("expired", e.code);
      } catch (java.io.IOException e) {
        // The expiry timer stopped the one-shot server before the hello.
      }
    } finally {
      server2.stop();
    }
  }
}
