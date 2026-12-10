package com.sakan.iptv;

/**
 * Playback buffering trade-offs. Start/rebuffer thresholds are deliberately
 * low so a channel shows its first frame quickly and recovers from a stall
 * without a long freeze, while minimum/maximum keep a healthy cushion once
 * playing so brief network dips do not cut the picture.
 */
final class BufferProfile {
  final String id;
  final int minimum, maximum, start, rebuffer, targetBytes;

  private BufferProfile(String id, int min, int max, int start, int retry, int megabytes) {
    this.id = id;
    minimum = min;
    maximum = max;
    this.start = start;
    rebuffer = retry;
    targetBytes = megabytes * 1024 * 1024;
  }

  static BufferProfile of(String id) {
    if ("fast".equals(id)) return new BufferProfile("fast", 10000, 20000, 500, 1000, 32);
    if ("stable".equals(id)) return new BufferProfile("stable", 45000, 75000, 1500, 3000, 96);
    return new BufferProfile("balanced", 20000, 40000, 750, 1500, 64);
  }
}
