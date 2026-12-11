package com.sakan.iptv;

import static org.junit.Assert.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.*;
import org.junit.*;

/** MAC catalogue performance: parallel pages, streaming, variants, cache. */
public class MacCatalogTest {
  ServerSocket socket;
  Thread thread;
  volatile boolean running;
  String url;
  List<String> requests = Collections.synchronizedList(new ArrayList<>());
  volatile boolean rejectStarCategory;
  volatile boolean rejectSortby;
  volatile boolean rejectMovieParams;
  final AtomicInteger inFlight = new AtomicInteger();
  final AtomicInteger maxInFlight = new AtomicInteger();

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
                try {
                  Socket s = socket.accept();
                  Thread handler =
                      new Thread(
                          () -> {
                            try {
                              handle(s);
                            } catch (Exception ignored) {
                            }
                          });
                  handler.setDaemon(true);
                  handler.start();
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
    int now = inFlight.incrementAndGet();
    maxInFlight.accumulateAndGet(now, Math::max);
    try {
      BufferedReader in =
          new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
      String line = in.readLine();
      String target = line == null ? "" : line.split(" ")[1];
      requests.add(target);
      while (true) {
        String h = in.readLine();
        if (h == null || h.isEmpty()) break;
      }
      if (target.contains("action=get_ordered_list")) Thread.sleep(60);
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
    } finally {
      inFlight.decrementAndGet();
      s.close();
    }
  }

  private String page(int p, int totalItems, String prefix) {
    StringBuilder rows = new StringBuilder();
    int from = (p - 1) * 14 + 1;
    int to = Math.min(p * 14, totalItems);
    for (int i = from; i <= to; i++) {
      if (rows.length() > 0) rows.append(',');
      rows.append("{\"id\":\"")
          .append(i)
          .append("\",\"name\":\"")
          .append(prefix)
          .append(' ')
          .append(i)
          .append("\",\"cmd\":\"ffmpeg http://localhost/m/")
          .append(i)
          .append("\"}");
    }
    return "{\"js\":{\"total_items\":"
        + totalItems
        + ",\"max_page_items\":14,\"data\":["
        + rows
        + "]}}";
  }

  private String route(String q) {
    if (q.contains("action=handshake")) return "{\"js\":{\"token\":\"t\"}}";
    if (q.contains("action=get_profile")) return "{\"js\":{\"blocked\":0}}";
    if (q.contains("action=get_categories"))
      return "{\"js\":[{\"id\":\"8\",\"title\":\"Movies\"}]}";
    if (q.contains("action=get_ordered_list")) {
      if (rejectStarCategory && q.contains("category=*")) return "{\"js\":false}";
      if (rejectSortby && q.contains("sortby=")) return "{\"js\":false}";
      if (rejectMovieParams && q.contains("movie_id=")) return "{\"js\":false}";
      int p = 1;
      for (String part : q.split("&")) if (part.startsWith("p=")) p = Integer.parseInt(part.substring(2));
      if (q.contains("type=series")) return page(p, 28, "Show");
      return page(p, 140, "Movie");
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
  public void moviesStreamFirstPageAndFetchRestInParallel() throws Exception {
    Provider p = mac();
    List<Integer> batchSizes = Collections.synchronizedList(new ArrayList<>());
    List<String> streamed = Collections.synchronizedList(new ArrayList<>());
    long started = System.currentTimeMillis();
    List<Provider.Item> items =
        p.items(
            "vod",
            "*",
            batch -> {
              batchSizes.add(batch.size());
              for (Provider.Item i : batch) streamed.add(i.name);
            });
    long elapsed = System.currentTimeMillis() - started;
    assertEquals(140, items.size());
    assertEquals(140, streamed.size());
    assertEquals("Movie 1", streamed.get(0));
    assertEquals("Movie 140", streamed.get(139));
    assertEquals(Integer.valueOf(14), batchSizes.get(0));
    assertTrue("pages fetched in parallel, max in flight=" + maxInFlight.get(),
        maxInFlight.get() >= 3);
    // 10 pages x 60ms sequential would exceed 600ms before any UI update.
    assertTrue("elapsed " + elapsed + "ms", elapsed < 600);
  }

  @Test
  public void categoryAndSortbyVariantsFallBack() throws Exception {
    rejectStarCategory = true;
    rejectSortby = true;
    Provider p = mac();
    List<Provider.Item> items = p.items("vod", "*");
    assertEquals(140, items.size());
    assertTrue(requests.toString().contains("category=0"));
  }

  @Test
  public void seriesWithoutMovieParamsVariant() throws Exception {
    rejectMovieParams = true;
    Provider p = mac();
    List<Provider.Item> shows = p.items("series", "*");
    assertEquals(28, shows.size());
    assertTrue(shows.get(0).folder);
  }

  @Test
  public void collectPagesOrdersDedupesAndKeepsPartialOn429() throws Exception {
    Provider.clearMacPartial();
    List<JSONObject> first = new ArrayList<>();
    first.add(new JSONObject().put("id", "1").put("name", "A"));
    Provider.MacPage firstPage = new Provider.MacPage(first, 4, true);
    List<String> emitted = new ArrayList<>();
    List<JSONObject> all =
        Provider.collectMacPages(
            firstPage,
            page -> {
              if (page == 3) throw new Provider.HttpFailure(429, "MAC / get_ordered_list");
              List<JSONObject> rows = new ArrayList<>();
              rows.add(new JSONObject().put("id", String.valueOf(page)).put("name", "N" + page));
              rows.add(new JSONObject().put("id", "1").put("name", "A")); // duplicate
              return new Provider.MacPage(rows, 4, true);
            },
            rows -> {
              for (JSONObject j : rows) emitted.add(j.optString("id"));
            },
            10_000);
    // Page 2 landed; the 429 on page 3 stops further collection and the
    // partial result is kept instead of failing the whole list.
    assertEquals(Arrays.asList("1", "2"), emitted);
    assertEquals(2, all.size());
    // ...and it is flagged partial so category counts stay unknown, not 0.
    assertFalse(mac().itemsComplete());
    Provider.clearMacPartial();
    assertTrue(mac().itemsComplete());
  }

  @Test
  public void catalogCacheRoundTripTtlAndKeyHashing() throws Exception {
    File dir = Files.createTempDirectory("catalog-cache").toFile();
    CatalogCache cache = new CatalogCache(dir);
    Provider.Item item = new Provider.Item("7", "Film", "8", "ffmpeg http://x/7", "", false);
    item.cover = "/p/7.jpg";
    LinkedHashMap<String, String> cats = new LinkedHashMap<>();
    cats.put("*", "All");
    cats.put("8", "Movies");
    cache.write("account-secret-key", "vod", "*", cats, Collections.singletonList(item));
    String[] names = dir.list();
    assertNotNull(names);
    assertEquals(1, names.length);
    assertFalse(names[0].contains("account-secret-key"));
    CatalogCache.Entry entry = cache.read("account-secret-key", "vod", "*");
    assertNotNull(entry);
    assertTrue(entry.fresh(System.currentTimeMillis()));
    assertFalse(entry.fresh(System.currentTimeMillis() + CatalogCache.TTL_MS + 1));
    assertEquals(1, entry.items.size());
    assertEquals("ffmpeg http://x/7", entry.items.get(0).cmd);
    assertEquals("Movies", entry.categories.get("8"));
    assertNull(cache.read("other-account", "vod", "*"));
    // Completeness round-trips; legacy/default writes are not complete.
    assertFalse(entry.complete);
    cache.write("account-secret-key", "vod", "*", cats, Collections.singletonList(item), true);
    assertTrue(cache.read("account-secret-key", "vod", "*").complete);
  }

  @Test
  public void macItemCategorySpellingsAndMultiCategory() throws Exception {
    // genre_id / category spellings, whitespace, and no "*" fallback:
    // rows counted under "*" made their real category show 0.
    assertEquals(
        "9",
        Provider.macItem(
                new JSONObject().put("id", "1").put("name", "A").put("genre_id", " 9 "),
                "*",
                false)
            .category);
    assertEquals(
        "9",
        Provider.macItem(
                new JSONObject().put("id", "1").put("name", "A").put("category", 9), "*", false)
            .category);
    assertEquals(
        "",
        Provider.macItem(new JSONObject().put("id", "1").put("name", "A"), "*", false).category);
    assertEquals(
        "9",
        Provider.macItem(new JSONObject().put("id", "1").put("name", "A"), "9", false).category);
    Provider.Item multi =
        Provider.macItem(
            new JSONObject()
                .put("id", "1")
                .put("name", "A")
                .put("category_id", "7")
                .put("category_ids", new JSONArray().put(7).put(" 9 ").put("9").put("*")),
            "*",
            false);
    assertEquals("7", multi.category);
    assertEquals(Collections.singletonList("9"), multi.categories);
    assertEquals("9", multi.json("vod", false).getJSONArray("categories").getString(0));
    // Disk-cache restore keeps multi-category membership.
    Provider.Item restored = Provider.restored(multi.cacheJson("vod"));
    assertEquals(Collections.singletonList("9"), restored.categories);
  }
}
