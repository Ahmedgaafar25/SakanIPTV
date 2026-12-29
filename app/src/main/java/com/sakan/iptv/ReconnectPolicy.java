package com.sakan.iptv;

final class ReconnectPolicy {
  static final int MAX_ATTEMPTS = 3;

  static long delay(int attempt) {
    return attempt < 0 || attempt >= MAX_ATTEMPTS ? -1 : Math.min(6000, 1000L << attempt);
  }

  /**
   * Decoder/parser failures that are worth one fresh-engine, fresh-link
   * retry before bothering the user: after the app sat closed/backgrounded
   * the reused codec/surface or a stale portal link can make the same
   * playable stream fail with ERROR_CODE_DECODING_FAILED (4003) or a
   * malformed-container parse error (3003). Genuinely unsupported formats
   * (4004/4005, container unsupported 3004) are not retried.
   */
  static boolean staleSession(int errorCode) {
    return errorCode == 4003 || errorCode == 3003;
  }

  /**
   * A 401/403 from the stream URL usually means the playback link/session
   * expired (portal token rotated), not that the subscription is dead.
   * Worth a bounded fresh-session, fresh-link retry before any dialog;
   * a persistent refusal still stops after the budget, so a genuinely
   * expired subscription does not loop.
   */
  static final int MAX_AUTH_RECOVERY = 2;

  static boolean authHttp(int status) {
    return status == 401 || status == 403;
  }

  static boolean transientHttp(int status) {
    return status == 0
        || status == 408
        || status == 429
        || status == 500
        || status == 502
        || status == 503
        || status == 504;
  }
}
