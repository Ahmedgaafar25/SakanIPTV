package com.sakan.iptv;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import org.junit.*;

/**
 * 1.17.5: MAC expiry found wherever the portal hides it, and sidebar
 * counts resolved from page-1 total_items without opening categories.
 */
public class MacExpiryCountsTest {
  private ProviderTest fixture;
  private final List<String> queries = Collections.synchronizedList(new ArrayList<>());
  private volatile boolean rateLimitCounts;

  @Before
  public void start() throws Exception {
    fixture = new ProviderTest();
    fixture.setup();
    fixture.server.createContext(
        "/",
        e -> {
          String q = e.getRequestURI().getRawQuery();
          queries.add(q == null ? "" : q);
          int status = 200;
          String result;
          if (q != null && q.contains("handshake")) {
            result = "{\"js\":{\"token\":\"mock\"}}";
          } else if (q != null && q.contains("type=account_info") && q.contains("get_main_info")) {
            // This portal's main info has no date at all.
            result = "{\"js\":{\"fname\":\"A\",\"phone\":\"private\"}}";
          } else if (q != null && q.contains("get_profile")) {
            // Login profile: no date. Refresh profile: tariff block date.
            result =
                queries.stream().filter(x -> x.contains("get_profile")).count() > 1
                    ? "{\"js\":{\"blocked\":0,\"tariff_plan\":{\"end_date\":\"2030-01-01\"}}}"
                    : "{\"js\":{\"blocked\":0}}";
          } else if (q != null && q.contains("get_ordered_list")) {
            if (rateLimitCounts && q.contains("category=9")) {
              status = 429;
              result = "{}";
            } else if (q.contains("category=7")) {
              result =
                  "{\"js\":{\"total_items\":275,\"max_page_items\":14,\"data\":"
                      + "[{\"id\":\"1\",\"name\":\"A\",\"cmd\":\"ffmpeg http://x/1\"}]}}";
            } else if (q.contains("category=9")) {
              result =
                  "{\"js\":{\"total_items\":42,\"max_page_items\":14,\"data\":"
                      + "[{\"id\":\"2\",\"name\":\"B\",\"cmd\":\"ffmpeg http://x/2\"}]}}";
            } else {
              result = "{\"js\":{\"total_items\":0,\"max_page_items\":14,\"data\":[]}}";
            }
          } else {
            result = "{\"js\":{}}";
          }
          byte[] b = result.getBytes(StandardCharsets.UTF_8);
          e.sendResponseHeaders(status, b.length);
          e.getResponseBody().write(b);
          e.close();
        });
  }

  @After
  public void stop() {
    fixture.stop();
  }

  private Provider mac() throws Exception {
    Provider p =
        new Provider(
            new JSONObject()
                .put("mode", "MAC")
                .put("url", fixture.url + "/c/")
                .put("mac", "00:1A:79:11:22:33"));
    p.login();
    return p;
  }

  @Test
  public void macExpiryFallsBackToProfileTariffBlock() throws Exception {
    Provider p = mac();
    assertEquals("unknown", p.expiry.status);
    p.refreshSubscription();
    assertEquals("dated", p.expiry.status);
    assertTrue(p.expiry.at > 0);
    assertFalse(p.expiry.json().toString().contains("private"));
  }

  @Test
  public void macCountsFromTotalItemsWithoutOpeningCategories() throws Exception {
    Provider p = mac();
    Map<String, Long> streamed = new ConcurrentHashMap<>();
    Map<String, Long> counts =
        p.categoryCounts("vod", Arrays.asList("7", "9", "11"), streamed::put);
    assertEquals(Long.valueOf(275), counts.get("7"));
    assertEquals(Long.valueOf(42), counts.get("9"));
    assertEquals(Long.valueOf(0), counts.get("11"));
    assertEquals(counts, streamed);
    // One page-1 request per category, never a full category download.
    long ordered =
        queries.stream().filter(q -> q.contains("get_ordered_list")).count();
    assertEquals(3, ordered);
    assertTrue(queries.stream().allMatch(q -> !q.contains("p=2")));
  }

  @Test
  public void macCountsKeepPartialResultsOn429() throws Exception {
    rateLimitCounts = true;
    Provider p = mac();
    Map<String, Long> counts = p.categoryCounts("vod", Arrays.asList("7", "9"), null);
    assertEquals(Long.valueOf(275), counts.get("7"));
    assertFalse("rate-limited category stays unknown, not 0", counts.containsKey("9"));
  }

  @Test
  public void expiryFieldAndFormatVariants() throws Exception {
    TimeZone utc = TimeZone.getTimeZone("UTC");
    long expected = 1893456000000L; // 2030-01-01 UTC
    assertEquals(
        expected,
        SubscriptionExpiry.parse(new JSONObject().put("expires_at", "2030-01-01T00:00:00.000Z"),
                false, utc)
            .at);
    assertEquals(
        expected,
        SubscriptionExpiry.parse(new JSONObject().put("end_date", "01.01.2030 00:00:00"), false, utc)
            .at);
    assertEquals(
        expected,
        SubscriptionExpiry.parse(new JSONObject().put("valid_to", "1 Jan 2030"), false, utc).at);
    assertEquals(
        expected,
        SubscriptionExpiry.parse(
                new JSONObject()
                    .put("subscription", new JSONObject().put("expire_date", "1893456000.0")),
                false,
                utc)
            .at);
    assertEquals(
        expected,
        SubscriptionExpiry.parseAny(
            new JSONArray().put(new JSONObject().put("expiry", "Expires: 2030-01-01")), false, utc)
            .at);
    long before = System.currentTimeMillis();
    SubscriptionExpiry days =
        SubscriptionExpiry.parse(new JSONObject().put("days_left", 30), false, utc);
    assertEquals("dated", days.status);
    assertTrue(days.at >= before + 29L * 86400000 && days.at <= before + 31L * 86400000);
  }
}
