package com.sakan.iptv;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PlayerGesturesTest {
  @Test
  public void axisNeedsThresholdAndPicksDominantDirection() {
    assertEquals(PlayerGestures.AXIS_NONE, PlayerGestures.axis(10, 5, 24));
    assertEquals(PlayerGestures.AXIS_HORIZONTAL, PlayerGestures.axis(80, 20, 24));
    assertEquals(PlayerGestures.AXIS_HORIZONTAL, PlayerGestures.axis(-80, 20, 24));
    assertEquals(PlayerGestures.AXIS_VERTICAL, PlayerGestures.axis(20, -80, 24));
    assertEquals(PlayerGestures.AXIS_VERTICAL, PlayerGestures.axis(20, 80, 24));
  }

  @Test
  public void seekRightIsForwardLeftIsBackProportional() {
    // Half-width swipe = half of the 180 s full-swipe range.
    assertEquals(90_000L, PlayerGestures.seekDeltaMs(500, 1000));
    assertEquals(-90_000L, PlayerGestures.seekDeltaMs(-500, 1000));
    assertEquals(18_000L, PlayerGestures.seekDeltaMs(100, 1000));
    assertEquals(0L, PlayerGestures.seekDeltaMs(100, 0));
  }

  @Test
  public void seekTargetClampsToMediaBounds() {
    assertEquals(600_000L, PlayerGestures.seekTargetMs(570_000, 500, 1000, 600_000));
    assertEquals(0L, PlayerGestures.seekTargetMs(30_000, -500, 1000, 600_000));
    assertEquals(120_000L, PlayerGestures.seekTargetMs(30_000, 500, 1000, 600_000));
  }

  @Test
  public void volumeUpRaisesDownLowersClamped() {
    assertEquals(75, PlayerGestures.volumePercent(50, -250, 1000));
    assertEquals(25, PlayerGestures.volumePercent(50, 250, 1000));
    assertEquals(100, PlayerGestures.volumePercent(90, -500, 1000));
    assertEquals(0, PlayerGestures.volumePercent(10, 500, 1000));
  }

  @Test
  public void verticalZonesRightVolumeLeftBrightness() {
    assertEquals(PlayerGestures.VERTICAL_VOLUME, PlayerGestures.verticalAction(900, 1000));
    assertEquals(PlayerGestures.VERTICAL_VOLUME, PlayerGestures.verticalAction(500, 1000));
    assertEquals(PlayerGestures.VERTICAL_BRIGHTNESS, PlayerGestures.verticalAction(100, 1000));
    assertEquals(PlayerGestures.VERTICAL_BRIGHTNESS, PlayerGestures.verticalAction(499, 1000));
  }

  @Test
  public void brightnessUpRaisesDownLowersNeverBlack() {
    assertEquals(75, PlayerGestures.brightnessPercent(50, -250, 1000));
    assertEquals(25, PlayerGestures.brightnessPercent(50, 250, 1000));
    assertEquals(1, PlayerGestures.brightnessPercent(10, 500, 1000));
    assertEquals(100, PlayerGestures.brightnessPercent(90, -500, 1000));
  }

  @Test
  public void labels() {
    assertEquals("+45s", PlayerGestures.deltaLabel(45_000));
    assertEquals("-1:20", PlayerGestures.deltaLabel(-80_000));
    assertEquals("12:34", PlayerGestures.timeLabel(754_000));
    assertEquals("1:02:03", PlayerGestures.timeLabel(3_723_000));
  }
}
