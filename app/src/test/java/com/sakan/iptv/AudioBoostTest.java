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
  public void nearestChoiceSnapsToMenuValues() {
    assertEquals(100, AudioBoost.nearestChoice(100));
    assertEquals(125, AudioBoost.nearestChoice(130));
    assertEquals(175, AudioBoost.nearestChoice(180));
    assertEquals(200, AudioBoost.nearestChoice(200));
  }
}
