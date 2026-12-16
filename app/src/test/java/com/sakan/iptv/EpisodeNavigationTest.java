package com.sakan.iptv;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class EpisodeNavigationTest {
  private Provider.Item episode(String id, int season) {
    Provider.Item item = new Provider.Item(id, "S" + season + " · Ep " + id, "1", "", "mp4", false);
    item.season = season;
    item.parentId = "series1";
    return item;
  }

  @Test
  public void nextCrossesSeasonBoundaryAndStopsAtEnd() {
    List<Provider.Item> episodes =
        Arrays.asList(episode("1", 1), episode("2", 1), episode("3", 2), episode("4", 2));
    assertEquals("2", EpisodeNavigation.next(episodes, "1").id);
    assertEquals("3", EpisodeNavigation.next(episodes, "2").id);
    assertNull(EpisodeNavigation.next(episodes, "4"));
    assertNull(EpisodeNavigation.next(episodes, "missing"));
    assertNull(EpisodeNavigation.next(Collections.emptyList(), "1"));
    assertNull(EpisodeNavigation.next(null, "1"));
  }

  @Test
  public void seasonFiltersCurrentSeasonOnly() {
    List<Provider.Item> episodes =
        Arrays.asList(episode("1", 1), episode("2", 1), episode("3", 2));
    assertEquals(2, EpisodeNavigation.season(episodes, 1).size());
    assertEquals("3", EpisodeNavigation.season(episodes, 2).get(0).id);
    assertEquals(3, EpisodeNavigation.season(episodes, 0).size());
    assertTrue(EpisodeNavigation.season(null, 1).isEmpty());
  }

  @Test
  public void autoAdvanceOnlyOnNaturalSeriesEnd() {
    assertTrue(EpisodeNavigation.shouldAutoAdvance(true, "series", true, true, false, false));
    // Setting off, movie/live, user paused or exited, preview, catch-up: never.
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(false, "series", true, true, false, false));
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(true, "vod", true, true, false, false));
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(true, "live", true, true, false, false));
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(true, "series", false, true, false, false));
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(true, "series", true, false, false, false));
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(true, "series", true, true, true, false));
    org.junit.Assert.assertFalse(
        EpisodeNavigation.shouldAutoAdvance(true, "series", true, true, false, true));
  }

  @Test
  public void speedLabelsAreCompact() {
    assertEquals("1x", EpisodeNavigation.speedLabel(1f));
    assertEquals("2x", EpisodeNavigation.speedLabel(2f));
    assertEquals("0.5x", EpisodeNavigation.speedLabel(0.5f));
    assertEquals("1.25x", EpisodeNavigation.speedLabel(1.25f));
  }
}
