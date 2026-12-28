package com.sakan.iptv;

import static org.junit.Assert.*;

import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/** Transient catalogue failures retry once; permanent ones do not. */
public class CatalogRetryTest {
  @Test
  public void timeoutRetriesOnceAndSucceeds() throws Exception {
    AtomicInteger attempts = new AtomicInteger();
    String value =
        CatalogRetry.run(
            () -> {
              if (attempts.incrementAndGet() == 1) throw new SocketTimeoutException("slow");
              return "ok";
            },
            0);
    assertEquals("ok", value);
    assertEquals(2, attempts.get());
  }

  @Test
  public void wrappedTimeoutIsRetryable() {
    Exception wrapped =
        new Exception("تعذر تحميل المسلسلات", new SocketTimeoutException("slow"));
    assertTrue(CatalogRetry.retryable(wrapped));
    assertTrue(CatalogRetry.retryable(new Provider.HttpFailure(503, "Xtream API")));
    assertFalse(CatalogRetry.retryable(new Provider.HttpFailure(401, "Xtream API")));
    assertFalse(CatalogRetry.retryable(new Exception("لا توجد قائمة صالحة")));
  }

  @Test
  public void permanentFailureIsNotRetried() {
    AtomicInteger attempts = new AtomicInteger();
    try {
      CatalogRetry.run(
          () -> {
            attempts.incrementAndGet();
            throw new Provider.HttpFailure(401, "Xtream API");
          },
          0);
      fail("expected failure");
    } catch (Exception expected) {
      assertEquals(1, attempts.get());
    }
  }

  @Test
  public void secondTimeoutSurfaces() {
    AtomicInteger attempts = new AtomicInteger();
    try {
      CatalogRetry.run(
          () -> {
            attempts.incrementAndGet();
            throw new SocketTimeoutException("still slow");
          },
          0);
      fail("expected failure");
    } catch (Exception expected) {
      assertEquals(CatalogRetry.MAX_ATTEMPTS, attempts.get());
    }
  }

  @Test
  public void catalogTimeoutBudgetIsLongerThanDefault() {
    assertTrue(Provider.CATALOG_READ_TIMEOUT_MS >= 60000);
    assertTrue(Provider.CATALOG_CONNECT_TIMEOUT_MS >= 15000);
  }
}
