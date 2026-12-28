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

  /** Linear amplitude factor for the software PCM gain (150% → 1.5). */
  static float gainFactor(int percent) {
    return clampPercent(percent) / 100f;
  }

  /**
   * Scales one normalized sample (-1..1) by {@code gain} with a soft knee: linear up to 0.85,
   * then smoothly compressing toward full scale, so already-loud audio gets louder without the
   * harsh clipping a plain multiply-and-clamp would produce.
   */
  static float applyGain(float sample, float gain) {
    float scaled = sample * gain;
    float magnitude = Math.abs(scaled);
    if (magnitude <= 0.85f) return scaled;
    float compressed = 0.85f + 0.15f * (float) Math.tanh((magnitude - 0.85f) / 0.15f);
    return scaled < 0 ? -compressed : compressed;
  }
}
