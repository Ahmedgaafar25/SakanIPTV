package com.sakan.iptv;

import static org.junit.Assert.*;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import org.junit.Test;

/**
 * MAC create_link at playback start: longer session timeout than the old
 * 12s connect default, automatic retries, stale-session refresh decision,
 * and a plain user message with no raw socket detail.
 */
public class CreateLinkRetryTest {
  @Test
  public void sessionTimeoutBudgetIsLongerThanOldDefault() {
    assertTrue(Provider.SESSION_CONNECT_TIMEOUT_MS > 12000);
    assertTrue(Provider.SESSION_READ_TIMEOUT_MS > 20000);
  }

  @Test
  public void createLinkRetriesTwiceAfterFirstAttempt() {
    assertEquals(3, Provider.CREATE_LINK_MAX_ATTEMPTS);
    assertTrue(Provider.CREATE_LINK_RETRY_DELAY_MS > 0);
  }

  @Test
  public void staleSessionDetection() {
    long now = 1_000_000_000L;
    assertTrue(Provider.sessionStale(0, now));
    assertFalse(Provider.sessionStale(now - 60_000, now));
    assertTrue(Provider.sessionStale(now - Provider.SESSION_STALE_MS, now));
  }

  @Test
  public void authFailureDetection() {
    assertTrue(Provider.authFailure(new Provider.HttpFailure(401, "MAC / create_link")));
    assertTrue(
        Provider.authFailure(
            new Exception("wrapped", new Provider.HttpFailure(403, "MAC / create_link"))));
    assertFalse(Provider.authFailure(new Provider.HttpFailure(503, "MAC / create_link")));
    assertFalse(Provider.authFailure(new SocketTimeoutException("slow")));
  }

  @Test
  public void transientFailureMessageHasNoRawSocketDetail() {
    Exception failure =
        new ConnectException("failed to connect to /203.0.113.7 (port 80) after 12000ms");
    String message = Provider.createLinkFailureMessage(failure);
    assertFalse(message.contains("203.0.113.7"));
    assertFalse(message.contains("port"));
    assertFalse(message.contains("12000"));
    assertTrue(message.contains("لا يرد"));
    assertEquals(
        message,
        Provider.createLinkFailureMessage(new SocketTimeoutException("connect timed out")));
  }

  @Test
  public void permanentFailureMessageIsPlain() {
    String message =
        Provider.createLinkFailureMessage(new Exception("البوابة لم ترجع رابط تشغيل HTTP صالح"));
    assertFalse(message.contains("create_link"));
    assertTrue(message.contains("رابط تشغيل"));
  }

  @Test
  public void diagnosticTextRedactsBareAddresses() {
    String redacted =
        DiagnosticText.redact("failed to connect to /203.0.113.7 (port 80) after 12000ms");
    assertFalse(redacted.contains("203.0.113.7"));
    assertFalse(redacted.contains("port 80"));
  }
}
