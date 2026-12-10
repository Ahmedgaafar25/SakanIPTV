package com.sakan.iptv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import org.junit.Test;

public class BackupCryptoTest {
  @Test
  public void roundTripPreservesPayloadAndHidesPlaintext() throws Exception {
    String payload = "{\"accounts\":[{\"user\":\"secret-user\",\"pass\":\"secret-pass\"}]}";
    String envelope = BackupCrypto.encrypt("correct horse".toCharArray(), payload);
    assertFalse(envelope.contains("secret-user"));
    assertFalse(envelope.contains("secret-pass"));
    assertEquals(payload, BackupCrypto.decrypt("correct horse".toCharArray(), envelope));
  }

  @Test
  public void wrongPassphraseAndTamperingAreRejected() throws Exception {
    String envelope = BackupCrypto.encrypt("correct horse".toCharArray(), "payload");
    try {
      BackupCrypto.decrypt("wrong horse".toCharArray(), envelope);
      fail();
    } catch (Exception expected) {
    }
    String tampered = envelope.replaceFirst("\"data\": \"[0-9a-f]{2}", "\"data\": \"00");
    if (!tampered.equals(envelope)) {
      try {
        BackupCrypto.decrypt("correct horse".toCharArray(), tampered);
        fail();
      } catch (Exception expected) {
      }
    }
    try {
      BackupCrypto.decrypt("correct horse".toCharArray(), "{\"format\":\"other\"}");
      fail();
    } catch (Exception expected) {
    }
  }

  @Test
  public void shortPassphraseIsRejected() throws Exception {
    try {
      BackupCrypto.encrypt("12345".toCharArray(), "payload");
      fail();
    } catch (Exception expected) {
    }
  }
}
