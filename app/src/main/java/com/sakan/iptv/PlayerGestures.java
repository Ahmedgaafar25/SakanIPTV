package com.sakan.iptv;

import java.util.Locale;

/** Pure math for mobile player swipe gestures: horizontal seek, right-side volume, left-side brightness. */
public final class PlayerGestures {
  public static final int AXIS_NONE = 0;
  public static final int AXIS_HORIZONTAL = 1;
  public static final int AXIS_VERTICAL = 2;
  public static final int VERTICAL_BRIGHTNESS = 1;
  public static final int VERTICAL_VOLUME = 2;

  /** Vertical swipe zone: right half adjusts volume, left half brightness. */
  public static int verticalAction(float downXPx, float widthPx) {
    if (widthPx <= 0) return VERTICAL_VOLUME;
    return downXPx >= widthPx / 2f ? VERTICAL_VOLUME : VERTICAL_BRIGHTNESS;
  }

  /** Brightness percent after a vertical swipe; never fully black. */
  public static int brightnessPercent(int startPercent, float dyPx, float heightPx) {
    return Math.max(1, volumePercent(startPercent, dyPx, heightPx));
  }

  /** A full-width horizontal swipe seeks this far; shorter swipes scale linearly. */
  static final long FULL_SWIPE_SEEK_MS = 180_000L;

  private PlayerGestures() {}

  /** Dominant axis once movement passes the threshold, else AXIS_NONE. */
  public static int axis(float dx, float dy, float thresholdPx) {
    float ax = Math.abs(dx), ay = Math.abs(dy);
    if (Math.max(ax, ay) < thresholdPx) return AXIS_NONE;
    return ax >= ay ? AXIS_HORIZONTAL : AXIS_VERTICAL;
  }

  /** Signed seek offset for a horizontal swipe: right is forward, left is back. */
  public static long seekDeltaMs(float dxPx, float widthPx) {
    if (widthPx <= 0) return 0;
    return Math.round(dxPx / widthPx * FULL_SWIPE_SEEK_MS);
  }

  /** Seek target clamped to [0, duration] (duration unknown -> only floor at 0). */
  public static long seekTargetMs(long startMs, float dxPx, float widthPx, long durationMs) {
    long target = startMs + seekDeltaMs(dxPx, widthPx);
    if (target < 0) target = 0;
    if (durationMs > 0 && target > durationMs) target = durationMs;
    return target;
  }

  /** Volume percent after a vertical swipe: up (negative dy) raises, down lowers. */
  public static int volumePercent(int startPercent, float dyPx, float heightPx) {
    if (heightPx <= 0) return clampPercent(startPercent);
    return clampPercent(Math.round(startPercent - dyPx / heightPx * 100f));
  }

  static int clampPercent(int percent) {
    return Math.max(0, Math.min(100, percent));
  }

  /** "+45s" / "-1:20" style signed offset label. */
  public static String deltaLabel(long deltaMs) {
    long seconds = Math.round(deltaMs / 1000.0);
    String sign = seconds < 0 ? "-" : "+";
    long abs = Math.abs(seconds);
    if (abs < 60) return sign + abs + "s";
    return String.format(Locale.ROOT, "%s%d:%02d", sign, abs / 60, abs % 60);
  }

  /** "12:34" or "1:02:03" position label. */
  public static String timeLabel(long ms) {
    long total = Math.max(0, ms) / 1000;
    if (total < 3600)
      return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    return String.format(
        Locale.ROOT, "%d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60);
  }
}
