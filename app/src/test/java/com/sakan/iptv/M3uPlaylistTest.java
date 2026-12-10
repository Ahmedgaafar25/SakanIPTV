package com.sakan.iptv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.StringReader;
import org.junit.Test;

public class M3uPlaylistTest {
  private static M3uPlaylist parse(String text) throws Exception {
    return M3uPlaylist.parse(new BufferedReader(new StringReader(text)));
  }

  @Test
  public void parsesEntriesAttributesAndHeaderEpg() throws Exception {
    M3uPlaylist playlist =
        parse(
            "#EXTM3U x-tvg-url=\"http://example.test/epg.xml.gz\"\n"
                + "#EXTINF:-1 tvg-id=\"news1\" tvg-logo=\"http://img.test/n.png\""
                + " group-title=\"News, World\",News One\n"
                + "http://stream.test/live/news1.m3u8\n"
                + "#EXTINF:-1 group-title=\"Sports\",Match Day\n"
                + "http://stream.test/live/match.ts\n");
    assertEquals("http://example.test/epg.xml.gz", playlist.epgUrl);
    assertEquals(2, playlist.entries.size());
    M3uPlaylist.Entry first = playlist.entries.get(0);
    assertEquals("News One", first.name);
    assertEquals("news1", first.tvgId);
    assertEquals("http://img.test/n.png", first.logo);
    assertEquals("News, World", first.group);
    assertEquals("live", first.kind);
    assertEquals("m3u8", first.ext);
    assertTrue(first.id.startsWith("m3u-"));
    assertEquals(3, playlist.categories("live").size()); // "*" + News, World + Sports
    assertEquals(1, playlist.entries("live", "Sports").size());
  }

  @Test
  public void classifiesMoviesAndEpisodesAsVodButKeepsLiveLive() throws Exception {
    M3uPlaylist playlist =
        parse(
            "#EXTM3U\n"
                + "#EXTINF:-1 group-title=\"Movies\",A Film (2024)\n"
                + "http://stream.test/movie/film.mp4\n"
                + "#EXTINF:-1 group-title=\"Series\",Show S01E02\n"
                + "http://stream.test/series/show.mkv\n"
                + "#EXTINF:-1 group-title=\"Live\",Channel\n"
                + "http://stream.test/live/channel.m3u8\n");
    assertEquals("vod", playlist.entries.get(0).kind);
    assertEquals("vod", playlist.entries.get(1).kind);
    assertEquals("live", playlist.entries.get(2).kind);
    assertTrue(playlist.hasKind("vod"));
    assertFalse(playlist.hasKind("series"));
  }

  @Test
  public void idsAreStableAndDuplicatesAreDisambiguated() throws Exception {
    String text =
        "#EXTM3U\n#EXTINF:-1,Same\nhttp://stream.test/a.m3u8\n"
            + "#EXTINF:-1,Same\nhttp://stream.test/a.m3u8\n";
    M3uPlaylist first = parse(text);
    M3uPlaylist second = parse(text);
    assertEquals(first.entries.get(0).id, second.entries.get(0).id);
    assertFalse(first.entries.get(0).id.equals(first.entries.get(1).id));
  }

  @Test
  public void rejectsNonPlaylistAndSkipsUnsupportedUrls() throws Exception {
    try {
      parse("<html>not a playlist</html>");
      fail();
    } catch (Exception expected) {
    }
    M3uPlaylist playlist =
        parse(
            "#EXTM3U\n"
                + "#EXTINF:-1,Local\n"
                + "file:///etc/passwd\n"
                + "#EXTINF:-1,Web\n"
                + "https://s.test/x.m3u8\n");
    assertEquals(1, playlist.entries.size());
    assertEquals("Web", playlist.entries.get(0).name);
  }
}
