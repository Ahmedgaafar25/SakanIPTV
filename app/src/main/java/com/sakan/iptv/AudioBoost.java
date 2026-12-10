package com.sakan.iptv;

/**
 * Pure conversion for the MX-Player-style audio boost. The percent is an amplitude multiplier (200%
 * = twice the amplitude), and {@code LoudnessEnhancer.setTargetGain} takes millibels, so gain mB =
 * 2000 * log10(percent / 100). 200% is therefore about +602 mB (+6.02 dB).
 */
final class AudioBoost {
  static final int[] CHOICES = {100, 125, 150, 175, 200};

  private AudioBoost() {}

  static int clampPercent(int percent) {
    return Math.max(100, Math.min(200, percent));
  }

  static int nearestChoice(int percent) {
    int clamped = clampPercent(percent);
    int best = CHOICES[0];
    for (int choice : CHOICES)
      if (Math.abs(choice - clamped) < Math.abs(best - clamped)) best = choice;
    return best;
  }

  static int targetGainMillibels(int percent) {
    int clamped = clampPercent(percent);
    if (clamped <= 100) return 0;
    return (int) Math.round(2000.0 * Math.log10(clamped / 100.0));
  }
}
