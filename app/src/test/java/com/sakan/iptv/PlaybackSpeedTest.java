package com.sakan.iptv;

import static org.junit.Assert.*;

import org.junit.Test;

public class PlaybackSpeedTest {
  @Test
  public void bufferProfilesStartFastButKeepCushion() {
    BufferProfile balanced = BufferProfile.of("balanced");
    assertTrue(balanced.start <= 1000);
    assertTrue(balanced.rebuffer <= 2000);
    assertTrue(balanced.minimum >= 15000);
    assertTrue(BufferProfile.of("fast").start < balanced.start);
    assertTrue(BufferProfile.of("stable").minimum > balanced.minimum);
    assertTrue(BufferProfile.of("stable").start <= 2000);
  }

  @Test
  public void linkCacheExpiresAndInvalidates() {
    LinkCache cache = new LinkCache();
    cache.put("live:1:0", "http://x/1", 1000);
    assertEquals("http://x/1", cache.get("live:1:0", 2000));
    assertNull(cache.get("live:1:0", 1000 + LinkCache.TTL_MS));
    cache.put("live:2:0", "http://x/2", 1000);
    cache.invalidate("live:2:0");
    assertNull(cache.get("live:2:0", 1000));
    cache.put("live:3:0", "", 1000);
    assertNull(cache.get("live:3:0", 1000));
  }
}
