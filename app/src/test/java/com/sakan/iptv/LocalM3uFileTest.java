package com.sakan.iptv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.JSONObject;
import org.junit.Test;

/** 1.20.2: an M3U account can come from a file copied into app storage. */
public class LocalM3uFileTest {
  @Test
  public void loadsPlaylistFromCopiedLocalFileWithoutUrl() throws Exception {
    File dir = Files.createTempDirectory("sakan-playlists").toFile();
    File file = new File(dir, "account1.m3u");
    Files.write(
        file.toPath(),
        ("#EXTM3U\n"
                + "#EXTINF:-1 group-title=\"News\",News One\n"
                + "http://stream.test/live/news1.m3u8\n"
                + "#EXTINF:-1 group-title=\"Movies\",A Film (2024)\n"
                + "http://stream.test/movie/film.mp4\n")
            .getBytes(StandardCharsets.UTF_8));
    Provider.playlistDir = dir;
    try {
      Provider provider =
          new Provider(
              new JSONObject()
                  .put("mode", "M3U")
                  .put("url", "")
                  .put("playlistFile", "account1.m3u"));
      provider.login();
      assertEquals(1, provider.loadPlaylist().entries("live", "*").size());
      assertEquals(1, provider.loadPlaylist().entries("vod", "*").size());
    } finally {
      Provider.playlistDir = null;
    }
  }

  @Test
  public void missingLocalFileFailsWithClearMessage() throws Exception {
    Provider.playlistDir = Files.createTempDirectory("sakan-empty").toFile();
    try {
      Provider provider =
          new Provider(
              new JSONObject().put("mode", "M3U").put("url", "").put("playlistFile", "gone.m3u"));
      provider.login();
      fail("expected login failure");
    } catch (Exception e) {
      assertEquals(true, e.getMessage().contains("ملف قائمة M3U غير موجود"));
    } finally {
      Provider.playlistDir = null;
    }
  }
}
