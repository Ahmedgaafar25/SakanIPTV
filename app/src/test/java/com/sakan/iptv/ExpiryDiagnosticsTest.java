package com.sakan.iptv;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import org.junit.*;

/**
 * 1.17.6: MAC expiry still read "Not supplied by provider" while another
 * player showed a date-only expiry for the same source. Account replies
 * may be wrapped in "data" instead of "js", double-encoded as a JSON
 * string, or carry the field in another casing — all must parse. The
 * Settings diagnostics report field NAMES only, never values.
 */
public class ExpiryDiagnosticsTest {
  private ProviderTest fixture;
  private final List<String> queries = Collections.synchronizedList(new ArrayList<>());
  private final List<String> cookies = Collections.synchronizedList(new ArrayList<>());

  @Before
  public void start() throws Exception {
    fixture = new ProviderTest();
    fixture.setup();
    fixture.server.createContext(
        "/",
        e -> {
          String q = e.getRequestURI().getRawQuery();
          queries.add(q == null ? "" : q);
          cookies.add(String.valueOf(e.getRequestHeaders().getFirst("cookie")));
          String result;
          if (q != null && q.contains("handshake")) {
            result = "{\"js\":{\"token\":\"secret-token\"}}";
          } else if (q != null && q.contains("type=account_info") && q.contains("get_main_info")) {
            // Wrapped in "data", field casing differs, date-only value.
            result =
                "{\"data\":{\"fname\":\"Private Name\",\"phone\":\"+000-private\","
                    + "\"End_Date\":\"2027-01-27\"}}";
          } else if (q != null && q.contains("get_profile")) {
            // Double-encoded js block.
            result = "{\"js\":\"{\\\"blocked\\\":0,\\\"tariff_plan_id\\\":3}\"}";
          } else {
            result = "{\"js\":{}}";
          }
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
  public void expiryFromDataWrapperWithDifferentCasing() throws Exception {
    Provider p = mac();
    p.refreshSubscription();
    assertEquals("dated", p.expiry.status);
    Calendar cal = Calendar.getInstance();
    cal.setTimeInMillis(p.expiry.at);
    assertEquals(2027, cal.get(Calendar.YEAR));
    assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH));
    assertEquals(27, cal.get(Calendar.DAY_OF_MONTH));
  }

  @Test
  public void diagnosticsAreKeysOnly() throws Exception {
    Provider p = mac();
    JSONObject diag = p.expiryDiagnostics();
    String text = diag.toString();
    assertEquals("MAC", diag.optString("accountType"));
    assertEquals("dated", diag.optString("status"));
    // Field names are reported…
    assertTrue(text.contains("End_Date"));
    assertTrue(text.contains("account_info/get_main_info"));
    assertTrue(text.contains("\"expiryFieldFound\":true"));
    // …but no credentials, host, MAC or token ever leave the device.
    // The expiry date itself may appear in the field-shape parse result.
    assertTrue(text.contains("parsed=2027-01-27"));
    assertFalse(text.contains("Private Name"));
    // v3: phone value shown labelled (user own account text).
    assertTrue(text.contains("value phone = +000-private")
        || text.contains("value data.phone = +000-private"));
    assertFalse(text.contains("secret-token"));
    assertFalse(text.contains("00:1A:79"));
    assertFalse(text.contains("127.0.0.1"));
  }

  @Test
  public void profileRequestCarriesMagParametersAndPlainMacCookie() throws Exception {
    mac();
    assertTrue(
        "get_profile sends ver + num_banks like a MAG box",
        queries.stream()
            .anyMatch(q -> q.contains("get_profile") && q.contains("ver=") && q.contains("num_banks=2")));
    assertTrue(
        "cookie MAC is plain, not percent-encoded",
        cookies.stream().anyMatch(c -> c.contains("mac=00:1A:79:11:22:33")));
  }

  @Test
  public void unwrapAndFieldNameVariants() throws Exception {
    TimeZone utc = TimeZone.getTimeZone("UTC");
    Object data = Provider.unwrapPortal(new JSONObject("{\"data\":{\"end_date\":\"2030-01-01\"}}"));
    assertEquals(1893456000000L, SubscriptionExpiry.parseAny(data, false, utc).at);
    Object stringified =
        Provider.unwrapPortal(new JSONObject("{\"js\":\"{\\\"end_date\\\":\\\"2030-01-01\\\"}\"}"));
    assertEquals(1893456000000L, SubscriptionExpiry.parseAny(stringified, false, utc).at);
    assertEquals(
        1893456000000L,
        SubscriptionExpiry.parseAny("{\"result\":{\"EXPIRE_BILLING_DATE\":\"2030-01-01\"}}", false, utc)
            .at);
    List<String> fields =
        SubscriptionExpiry.fieldNames(
            new JSONObject("{\"tariff\":{\"end_date\":\"2030-01-01\"},\"phone\":\"x\"}"));
    assertTrue(fields.contains("tariff"));
    assertTrue(fields.contains("tariff.end_date"));
    assertTrue(fields.contains("phone"));
    assertFalse(fields.toString().contains("2030"));
    assertTrue(
        SubscriptionExpiry.hasExpiryField(new JSONObject("{\"a\":{\"Days_Left\":5}}")));
    assertFalse(SubscriptionExpiry.hasExpiryField(new JSONObject("{\"a\":{\"phone\":\"x\"}}")));
  }
}
