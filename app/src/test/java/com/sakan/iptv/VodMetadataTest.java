package com.sakan.iptv;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import org.junit.*;

public class VodMetadataTest {
  private ProviderTest fixture;
  private final java.util.concurrent.atomic.AtomicInteger vodInfoCalls =
      new java.util.concurrent.atomic.AtomicInteger();

  @Before
  public void start() throws Exception {
    fixture = new ProviderTest();
    fixture.setup();
    fixture.server.createContext(
        "/",
        e -> {
          String q = e.getRequestURI().getRawQuery();
          if (q.contains("get_vod_info")) vodInfoCalls.incrementAndGet();
          String result =
              q.contains("get_vod_info")
                  ? "{\"info\":{\"movie_image\":\"https://img.test/movie.jpg\",\"duration_secs\":1800,\"plot\":\"A hero crosses the desert.\",\"cast\":\"Actor A\",\"director\":\"Dir One\",\"genre\":\"Drama\",\"releasedate\":\"2024-05-01\",\"rating\":\"8.1\",\"duration\":\"01:45:00\",\"backdrop_path\":[\"https://img.test/back.jpg\"]},\"movie_data\":{\"container_extension\":\"mkv\",\"direct_source\":\"https://cdn.test/movie.php?id=9\"}}"
                  : q.contains("get_series_info")
                      ? "{\"info\":{\"cover\":\"https://img.test/series.jpg\",\"plot\":\"Series synopsis.\",\"rating\":\"7.9\"},\"episodes\":{\"1\":[{\"id\":77,\"title\":\"Episode\",\"container_extension\":\"\",\"direct_source\":\"https://cdn.test/episode.m3u8\",\"info\":{\"container_extension\":\"mkv\",\"duration_secs\":2400,\"plot\":\"Episode synopsis.\"}}]}}"
                      : "{}";
          byte[] b = result.getBytes(StandardCharsets.UTF_8);
          e.sendResponseHeaders(200, b.length);
          e.getResponseBody().write(b);
          e.close();
        });
  }

  @After
  public void stop() {
    fixture.stop();
  }

  private Provider provider() throws Exception {
    return new Provider(
        new JSONObject()
            .put("mode", "XTREAM")
            .put("url", fixture.url)
            .put("user", "user")
            .put("pass", "pass"));
  }

  @Test
  public void movieInfoRepairsMissingExtensionAndPrefersProviderDirectSource() throws Exception {
    Provider p = provider();
    Provider.Item movie = new Provider.Item("9", "Movie", "1", "", "null", false);
    List<String> urls = p.streams(movie, "vod", "auto");
    assertEquals("https://cdn.test/movie.php?id=9", urls.get(0));
    assertTrue(urls.stream().anyMatch(u -> u.endsWith("/9.mkv")));
    assertEquals(1800, movie.durationSeconds);
    assertEquals("https://img.test/movie.jpg", movie.cover);
  }

  @Test
  public void episodesUseInfoExtensionDirectSourceAndInheritedPoster() throws Exception {
    Provider p = provider();
    Provider.Item episode = p.episodes(new Provider.Item("5", "Show", "1", "", "", true)).get(0);
    assertEquals("mkv", episode.ext);
    assertEquals("5", episode.parentId);
    assertEquals("https://img.test/series.jpg", episode.cover);
    assertEquals(2400, episode.durationSeconds);
    assertEquals("https://cdn.test/episode.m3u8", p.streams(episode, "series", "auto").get(0));
    Provider.Item restored = Provider.restored(episode.json("series", false));
    assertEquals("5", restored.parentId);
    assertEquals("https://cdn.test/episode.m3u8", p.streams(restored, "series", "auto").get(0));
  }

  @Test
  public void movieDetailsParseSynopsisAndCachePerItem() throws Exception {
    Provider p = provider();
    Provider.Item movie = new Provider.Item("9", "Movie", "1", "", "mp4", false);
    p.details(movie, "vod");
    assertEquals("A hero crosses the desert.", movie.plot);
    assertEquals("Actor A", movie.cast);
    assertEquals("Dir One", movie.director);
    assertEquals("Drama", movie.genre);
    assertEquals("2024", movie.year);
    assertEquals("8.1", movie.rating);
    assertEquals("01:45:00", movie.duration);
    assertEquals("https://img.test/back.jpg", movie.backdrop);
    assertEquals(1, vodInfoCalls.get());
    // A fresh catalogue copy of the same movie reuses the cache: no refetch.
    Provider.Item again = new Provider.Item("9", "Movie", "1", "", "mp4", false);
    p.details(again, "vod");
    assertEquals("A hero crosses the desert.", again.plot);
    assertEquals(1, vodInfoCalls.get());
    Provider.Item restored = Provider.restored(movie.json("vod", false));
    assertEquals("https://img.test/back.jpg", restored.backdrop);
    assertEquals("A hero crosses the desert.", restored.plot);
  }

  @Test
  public void seriesAndEpisodeSynopsisFromSeriesInfo() throws Exception {
    Provider p = provider();
    Provider.Item series = new Provider.Item("5", "Show", "1", "", "", true);
    Provider.Item episode = p.episodes(series).get(0);
    assertEquals("Series synopsis.", series.plot);
    assertEquals("7.9", series.rating);
    assertEquals("Episode synopsis.", episode.plot);
  }

  @Test
  public void macRowMetadataFieldsParse() throws Exception {
    Provider.Item item =
        Provider.macItem(
            new JSONObject(
                "{\"id\":3,\"name\":\"Film\",\"description\":\"MAC synopsis.\","
                    + "\"actors\":\"Actor M\",\"director\":\"Dir M\",\"year\":\"2022\","
                    + "\"genres_str\":\"Action\",\"rating_kinopoisk\":\"7.4\",\"time\":\"95\","
                    + "\"screenshot_uri\":\"https://img.test/shot.jpg\"}"),
            "*",
            false);
    assertEquals("MAC synopsis.", item.plot);
    assertEquals("Actor M", item.cast);
    assertEquals("Dir M", item.director);
    assertEquals("2022", item.year);
    assertEquals("Action", item.genre);
    assertEquals("7.4", item.rating);
    // Kinopoisk must never be relabelled as IMDb.
    assertEquals("", item.imdbRating);
    assertEquals("95 min", item.duration);
    assertEquals("https://img.test/shot.jpg", item.backdrop);
  }

  @Test
  public void imdbRatingSplitFromGenericRating() throws Exception {
    Provider.Item mac =
        Provider.macItem(
            new JSONObject(
                "{\"id\":4,\"name\":\"Film\",\"rating_imdb\":\"8.50\","
                    + "\"rating_kinopoisk\":\"7.4\"}"),
            "*",
            false);
    assertEquals("8.5", mac.imdbRating);
    assertEquals("7.4", mac.rating);
    Provider.Item zero =
        Provider.macItem(
            new JSONObject("{\"id\":5,\"name\":\"Film\",\"rating_imdb\":\"0\"}"),
            "*",
            false);
    assertEquals("", zero.imdbRating);
    assertEquals("", Provider.cleanRating("not-a-number"));
    assertEquals("", Provider.cleanRating("11"));
    assertEquals("9.0", Provider.cleanRating("9"));
  }

  @Test
  public void extensionNormalizationNeverCreatesNullOrPathFragments() {
    assertEquals("mp4", Provider.mediaExtension(""));
    assertEquals("mp4", Provider.mediaExtension("null"));
    assertEquals("mp4", Provider.mediaExtension("../secret"));
    assertEquals("mkv", Provider.mediaExtension(".MKV"));
  }
}
