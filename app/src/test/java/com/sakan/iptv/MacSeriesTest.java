package com.sakan.iptv;

import static org.junit.Assert.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import org.junit.*;

/** Stalker/Ministra series module fixtures: categories, list, seasons, episodes, links. */
public class MacSeriesTest {
  ServerSocket socket;
  Thread thread;
  volatile boolean running;
  String url;
  List<String> requests = Collections.synchronizedList(new ArrayList<>());
  boolean seriesModule = true;

  @Before
  public void setup() throws Exception {
    socket = new ServerSocket();
    socket.bind(new InetSocketAddress("127.0.0.1", 0));
    url = "http://127.0.0.1:" + socket.getLocalPort();
    running = true;
    thread =
        new Thread(
            () -> {
              while (running) {
                try (Socket s = socket.accept()) {
                  handle(s);
                } catch (Exception ignored) {
                }
              }
            });
    thread.setDaemon(true);
    thread.start();
  }

  @After
  public void stop() throws Exception {
    running = false;
    socket.close();
  }

  private void handle(Socket s) throws Exception {
    BufferedReader in =
        new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    String line = in.readLine();
    String target = line == null ? "" : line.split(" ")[1];
    requests.add(target);
    while (true) {
      String h = in.readLine();
      if (h == null || h.isEmpty()) break;
    }
    String data = route(target);
    byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
    OutputStream out = s.getOutputStream();
    out.write(
        ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                + bytes.length
                + "\r\nConnection: close\r\n\r\n")
            .getBytes(StandardCharsets.US_ASCII));
    out.write(bytes);
    out.flush();
  }

  private String route(String q) {
    if (q.contains("action=handshake")) return "{\"js\":{\"token\":\"t\"}}";
    if (q.contains("action=get_profile")) return "{\"js\":{\"blocked\":0}}";
    if (!seriesModule && q.contains("type=series")) return "{\"js\":false}";
    if (q.contains("type=series") && q.contains("action=get_categories"))
      return "{\"js\":[{\"id\":\"3\",\"title\":\"Drama\"},{\"id\":\"4\",\"title\":\"Comedy\"}]}";
    if (q.contains("type=vod") && q.contains("action=get_categories"))
      return "{\"js\":[{\"id\":\"8\",\"title\":\"Movies\"}]}";
    if (q.contains("action=create_link")) {
      if (q.contains("type=vod") && q.contains("series=2"))
        return "{\"js\":{\"cmd\":\"ffmpeg " + url + "/ep2.mp4\"}}";
      if (q.contains("type=vod")) return "{\"js\":{\"cmd\":\"\"}}";
      return "{\"js\":{\"cmd\":\"ffmpeg " + url + "/series-ep.mp4\"}}";
    }
    if (q.contains("action=get_ordered_list")) {
      if (q.contains("type=series") && q.contains("movie_id=0"))
        return "{\"js\":{\"total_items\":1,\"max_page_items\":14,\"data\":[{"
            + "\"id\":\"10\",\"name\":\"Ibn El Nady\",\"screenshot_uri\":\"/posters/10.jpg\","
            + "\"cmd\":\"ffmpeg http://localhost/series/10\",\"description\":\"Drama\"}]}}";
      if (q.contains("type=series") && q.contains("movie_id=10") && q.contains("season_id=0"))
        return "{\"js\":{\"total_items\":2,\"max_page_items\":14,\"data\":["
            + "{\"id\":\"101\",\"name\":\"Season 1\"},{\"id\":\"102\",\"name\":\"Season 2\"}]}}";
      if (q.contains("type=series") && q.contains("season_id=101"))
        return "{\"js\":{\"total_items\":2,\"max_page_items\":14,\"data\":["
            + "{\"id\":\"1001\",\"name\":\"Episode 1\",\"cmd\":\"ffmpeg http://localhost/ep/1001\"},"
            + "{\"id\":\"1002\",\"name\":\"Episode 2\",\"cmd\":\"ffmpeg http://localhost/ep/1002\"}]}}";
      if (q.contains("type=series") && q.contains("season_id=102"))
        return "{\"js\":{\"total_items\":1,\"max_page_items\":14,\"data\":["
            + "{\"id\":\"2001\",\"name\":\"Episode 1\",\"series\":[1],"
            + "\"cmd\":\"ffmpeg http://localhost/ep/2001\"}]}}";
      if (q.contains("type=vod"))
        return "{\"js\":{\"total_items\":2,\"max_page_items\":14,\"data\":["
            + "{\"id\":\"20\",\"name\":\"A Movie\",\"cmd\":\"ffmpeg http://localhost/m/20\"},"
            + "{\"id\":\"21\",\"name\":\"Old Series\",\"is_series\":1,\"series\":[1,2],"
            + "\"screenshot_uri\":\"/posters/21.jpg\","
            + "\"cmd\":\"ffmpeg http://localhost/series/21\"}]}}";
    }
    return "{\"js\":{}}";
  }

  private Provider mac() throws Exception {
    Provider p =
        new Provider(
            new JSONObject()
                .put("mode", "MAC")
                .put("url", url + "/portal.php")
                .put("mac", "00:1A:79:11:22:33"));
    p.login();
    return p;
  }

  @Test
  public void seriesModuleCategoriesListSeasonsEpisodesAndLink() throws Exception {
    Provider p = mac();
    assertEquals("Drama", p.categories("series").get("3"));
    List<Provider.Item> shows = p.items("series", "3");
    assertEquals(1, shows.size());
    assertTrue(shows.get(0).folder);
    assertEquals("/posters/10.jpg", shows.get(0).cover);
    List<Provider.Item> episodes = p.episodes(shows.get(0));
    assertEquals(3, episodes.size());
    assertEquals(1, episodes.get(0).season);
    assertEquals(2, episodes.get(1).episodeNumber);
    assertEquals(2, episodes.get(2).season);
    assertEquals("Ibn El Nady", episodes.get(0).parent);
    assertEquals("10", episodes.get(0).parentId);
    assertEquals("/posters/10.jpg", episodes.get(0).parentCover);
    assertEquals(url + "/ep2.mp4", p.stream(episodes.get(1), "series"));
    assertTrue(requests.toString().contains("type=series"));
  }

  @Test
  public void vodFallbackSeriesWithEpisodeNumbers() throws Exception {
    seriesModule = false;
    Provider p = mac();
    assertEquals("Movies", p.categories("series").get("8"));
    List<Provider.Item> shows = p.items("series", "*");
    assertEquals(1, shows.size());
    assertEquals("Old Series", shows.get(0).name);
    List<Provider.Item> episodes = p.episodes(shows.get(0));
    assertEquals(2, episodes.size());
    assertEquals(2, episodes.get(1).episodeNumber);
    assertEquals("/posters/21.jpg", episodes.get(1).parentCover);
    assertEquals(url + "/ep2.mp4", p.stream(episodes.get(1), "series"));
  }

  @Test
  public void parsersHandleVariants() throws Exception {
    assertEquals(
        Arrays.asList(1, 2, 3),
        Provider.seriesNumbers(new JSONObject().put("series", new JSONArray("[1,2,3]"))));
    assertEquals(
        Arrays.asList(1, 2),
        Provider.seriesNumbers(new JSONObject().put("series", "1, 2")));
    assertTrue(Provider.isSeasonRow(new JSONObject().put("name", "الموسم 2")));
    assertFalse(
        Provider.isSeasonRow(
            new JSONObject().put("name", "Season 1 Episode 2").put("cmd", "ffmpeg x")));
    assertEquals(
        3, Provider.episodeNumber(new JSONObject().put("name", "الحلقة 3"), 1));
    Provider.Item restored =
        Provider.restored(
            new JSONObject()
                .put("id", "10:1:2")
                .put("name", "S1 · Episode 2")
                .put("season", 1)
                .put("episodeNumber", 2)
                .put("parentId", "10")
                .put("parentCover", "/p.jpg"));
    assertEquals(2, restored.episodeNumber);
    assertEquals("/p.jpg", restored.parentCover);
  }
}
