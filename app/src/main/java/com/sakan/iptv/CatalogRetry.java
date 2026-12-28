package com.sakan.iptv;

import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.Callable;

/**
 * One automatic retry for transient catalogue failures (timeout / dropped
 * connection / gateway 5xx / 429) before the user ever sees an error screen.
 * A slow server generating a large category JSON often answers on the second
 * attempt once its cache is warm. Non-transient failures (bad credentials,
 * invalid payload) are never retried.
 */
final class CatalogRetry {
  static final int MAX_ATTEMPTS = 2;
  static final long RETRY_DELAY_MS = 750;

  private CatalogRetry() {}

  static boolean retryable(Throwable error) {
    for (Throwable e = error; e != null; e = e.getCause()) {
      if (e instanceof SocketTimeoutException
          || e instanceof ConnectException
          || e instanceof UnknownHostException
          || e instanceof InterruptedIOException) return true;
      if (e instanceof Provider.HttpFailure) {
        int status = ((Provider.HttpFailure) e).status;
        if (status == 429 || status == 502 || status == 503 || status == 504) return true;
      }
      if (e.getCause() == e) break;
    }
    return false;
  }

  static <T> T run(Callable<T> call) throws Exception {
    return run(call, RETRY_DELAY_MS);
  }

  static <T> T run(Callable<T> call, long delayMs) throws Exception {
    Exception failure = null;
    for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
      try {
        return call.call();
      } catch (Exception e) {
        failure = e;
        if (attempt == MAX_ATTEMPTS || !retryable(e)) throw e;
        if (delayMs > 0) Thread.sleep(delayMs);
      }
    }
    throw failure;
  }
}
