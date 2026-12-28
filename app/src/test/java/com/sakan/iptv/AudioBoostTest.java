package com.sakan.iptv;

import static org.junit.Assert.*;

import org.junit.Test;

public class AudioBoostTest {
  @Test
  public void percentToMillibelsMatchesAmplitudeGain() {
    assertEquals(0, AudioBoost.targetGainMillibels(100));
    assertEquals(194, AudioBoost.targetGainMillibels(125));
    assertEquals(352, AudioBoost.targetGainMillibels(150));
    assertEquals(486, AudioBoost.targetGainMillibels(175));
    // 200% amplitude = +6.02 dB = 602 mB.
    assertEquals(602, AudioBoost.targetGainMillibels(200));
  }

  @Test
  public void percentIsClampedToSupportedRange() {
    assertEquals(100, AudioBoost.clampPercent(0));
    assertEquals(100, AudioBoost.clampPercent(99));
    assertEquals(200, AudioBoost.clampPercent(500));
    assertEquals(0, AudioBoost.targetGainMillibels(50));
    assertEquals(602, AudioBoost.targetGainMillibels(1000));
  }

  @Test
  public void softwareGainFactorMatchesPercent() {
    assertEquals(1f, AudioBoost.gainFactor(100), 0.0001f);
    assertEquals(1.5f, AudioBoost.gainFactor(150), 0.0001f);
    assertEquals(2f, AudioBoost.gainFactor(200), 0.0001f);
    assertEquals(2f, AudioBoost.gainFactor(500), 0.0001f);
  }

  @Test
  public void softwareGainIsLinearBelowKneeAndSoftClipsAbove() {
    // Quiet/mid samples scale by the full chosen percent.
    assertEquals(0.5f, AudioBoost.applyGain(0.25f, 2f), 0.0001f);
    assertEquals(-0.75f, AudioBoost.applyGain(-0.5f, 1.5f), 0.0001f);
    assertEquals(0.3f, AudioBoost.applyGain(0.3f, 1f), 0.0001f);
    // Already-loud samples compress toward full scale instead of clipping.
    float loud = AudioBoost.applyGain(0.9f, 2f);
    assertTrue(loud > 0.95f && loud < 1f);
    float full = AudioBoost.applyGain(1f, 2f);
    assertTrue(full > loud && full <= 1f);
    assertEquals(-full, AudioBoost.applyGain(-1f, 2f), 0.0001f);
  }

  @Test
  public void nearestChoiceSnapsToMenuValues() {
    assertEquals(100, AudioBoost.nearestChoice(100));
    assertEquals(125, AudioBoost.nearestChoice(130));
    assertEquals(175, AudioBoost.nearestChoice(180));
    assertEquals(200, AudioBoost.nearestChoice(200));
  }
}
