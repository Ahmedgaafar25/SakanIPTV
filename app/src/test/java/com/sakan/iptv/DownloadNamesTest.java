package com.sakan.iptv;

import static org.junit.Assert.*;

import org.junit.Test;

public class DownloadNamesTest {
  @Test
  public void movieFileNameUsesTitleAndUrlExtension() {
    assertEquals(
        "The Movie.mkv",
        DownloadNames.fileName(
            "The Movie", "", 0, 0, "https://cdn.test/movie/9.mkv?token=x", "mp4"));
    assertEquals(
        "The Movie.mp4",
        DownloadNames.fileName("The Movie", "", 0, 0, "https://cdn.test/movie/9", "mp4"));
  }

  @Test
  public void episodeFileNameHasSeriesAndSxxExx() {
    assertEquals(
        "My Show S01E02 - Pilot.mp4",
        DownloadNames.fileName(
            "S1 · Pilot", "My Show", 1, 2, "http://h/series/u/p/77.mp4", "mp4"));
  }

  @Test
  public void fileNameSanitizesPathCharacters() {
    String name =
        DownloadNames.fileName("A/B: C?", "", 0, 0, "https://h/x.mp4", "mp4");
    assertFalse(name.contains("/"));
    assertFalse(name.contains(":"));
    assertTrue(name.endsWith(".mp4"));
  }

  @Test
  public void playlistsAreNotDownloadable() {
    assertFalse(DownloadNames.downloadable("https://h/live.m3u8"));
    assertFalse(DownloadNames.downloadable("https://h/manifest.mpd"));
    assertFalse(DownloadNames.downloadable("ftp://h/movie.mp4"));
    assertTrue(DownloadNames.downloadable("https://h/movie.mp4?x=.m3u8"));
  }

  @Test
  public void statusAndPercentMapping() {
    assertEquals("pending", DownloadNames.state(1));
    assertEquals("running", DownloadNames.state(2));
    assertEquals("paused", DownloadNames.state(4));
    assertEquals("done", DownloadNames.state(8));
    assertEquals("failed", DownloadNames.state(16));
    assertEquals(50, DownloadNames.percent(50, 100));
    assertEquals(-1, DownloadNames.percent(50, 0));
    assertEquals(100, DownloadNames.percent(150, 100));
  }
}
