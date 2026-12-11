package com.sakan.iptv;

import static org.junit.Assert.*;

import java.util.*;
import org.json.*;
import org.junit.Test;

public class SubscriptionExpiryTest {
  private final TimeZone utc = TimeZone.getTimeZone("UTC");

  @Test
  public void distinguishesMissingAndExplicitUnlimited() throws Exception {
    assertEquals("unknown", SubscriptionExpiry.parse(new JSONObject(), true, utc).status);
    assertEquals(
        "unlimited",
        SubscriptionExpiry.parse(new JSONObject().put("exp_date", JSONObject.NULL), true, utc)
            .status);
    assertEquals(
        "unknown",
        SubscriptionExpiry.parse(new JSONObject().put("end_date", JSONObject.NULL), false, utc)
            .status);
  }

  @Test
  public void normalizesSecondsMillisecondsAndPortalDates() throws Exception {
    long expected = 1893456000000L;
    assertEquals(
        expected,
        SubscriptionExpiry.parse(new JSONObject().put("exp_date", "1893456000"), true, utc).at);
    assertEquals(
        expected,
        SubscriptionExpiry.parse(new JSONObject().put("exp_date", expected), true, utc).at);
    assertEquals(
        1893456000000L,
        SubscriptionExpiry.parse(
                new JSONObject().put("expire_billing_date", "2030-01-01 00:00:00"), false, utc)
            .at);
  }

  @Test
  public void rejectsInvalidDatesAndIgnoresPersonalFields() throws Exception {
    for (String text : Arrays.asList("bad", "2030-02-31", "0000-00-00 00:00:00", "0"))
      assertEquals(
          "unknown",
          SubscriptionExpiry.parse(new JSONObject().put("expire_billing_date", text), false, utc)
              .status);
    // MAC field/date variants and nested account blocks.
    assertEquals(
        1893456000000L,
        SubscriptionExpiry.parse(new JSONObject().put("expiry_date", "01/01/2030"), false, utc)
            .at);
    assertEquals(
        1893456000000L,
        SubscriptionExpiry.parse(
                new JSONObject()
                    .put(
                        "account_info",
                        new JSONObject().put("expire_billing_date", "2030-01-01")),
                false,
                utc)
            .at);
    assertEquals(
        "unlimited",
        SubscriptionExpiry.parse(new JSONObject().put("valid_until", "never"), false, utc)
            .status);
    JSONObject data = new JSONObject().put("phone", "971501234567").put("password", "secret");
    assertEquals("unknown", SubscriptionExpiry.parse(data, false, utc).status);
    assertEquals(2, SubscriptionExpiry.parse(data, false, utc).json().length());
  }

  @Test
  public void tariffExpiredDateFromRealPortalProfile() throws Exception {
    // Real portal diagnostics: get_main_info carries only mac/phone;
    // get_profile carries expire_billing_date AND tariff_expired_date,
    // one of them empty/zero, and another app shows 2027-01-27.
    long expected = 1801008000000L; // 2027-01-27 UTC
    for (Object empty : Arrays.asList("", "0", 0, false, JSONObject.NULL, "0000-00-00")) {
      assertEquals(
          expected,
          SubscriptionExpiry.parse(
                  new JSONObject()
                      .put("expire_billing_date", empty)
                      .put("tariff_expired_date", "2027-01-27"),
                  false,
                  utc)
              .at);
      assertEquals(
          expected,
          SubscriptionExpiry.parse(
                  new JSONObject()
                      .put("tariff_expired_date", empty)
                      .put("expire_billing_date", "2027-01-27"),
                  false,
                  utc)
              .at);
    }
    // Both valid: tariff_expired_date (subscription end) is preferred
    // over expire_billing_date (billing-cycle end), even nested.
    assertEquals(
        expected,
        SubscriptionExpiry.parse(
                new JSONObject()
                    .put("expire_billing_date", "2026-12-01")
                    .put(
                        "js",
                        new JSONObject().put("tariff_expired_date", "2027-01-27 00:00:00")),
                false,
                utc)
            .at);
    // Compact and dotted spellings of the same date.
    for (String text : Arrays.asList("20270127", "27.01.2027", "2027/01/27", "27-01-2027"))
      assertEquals(
          expected,
          SubscriptionExpiry.parse(
                  new JSONObject().put("tariff_expired_date", text), false, utc)
              .at);
  }

  @Test
  public void expireBillingDateTimeFromRealPortalDiagnostics() throws Exception {
    // 1.18.1 diagnostics: expire_billing_date len=19
    // ####-##-## ##:##:## parsed=unparsed, tariff_expired_date null,
    // another app shows 2027-01-27.
    long expected = 1801008000000L; // 2027-01-27 UTC
    JSONObject profile =
        new JSONObject()
            .put("expire_billing_date", "2027-01-27 00:00:00")
            .put("tariff_expired_date", JSONObject.NULL);
    assertEquals(expected, SubscriptionExpiry.parse(profile, false, utc).at);
    String joined = String.join("\n", SubscriptionExpiry.expiryFieldShapes(profile, utc));
    assertTrue(
        joined.contains(
            "expire_billing_date: string len=19 shape=####-##-## ##:##:##"
                + " parsed=2027-01-27"));
    // T separator and missing seconds.
    for (String text :
        Arrays.asList("2027-01-27T00:00:00", "2027-01-27 00:00", "2027-01-27T00:00"))
      assertEquals(
          expected,
          SubscriptionExpiry.parse(
                  new JSONObject().put("expire_billing_date", text), false, utc)
              .at);
    // Component variants strict parsing rejects but portals emit:
    // swapped month/day, Arabic-Indic digits, NBSP separator.
    for (String text :
        Arrays.asList(
            "2027-27-01 00:00:00",
            "٢٠٢٧-٠١-٢٧ ٠٠:٠٠:٠٠",
            "2027-01-27\u00A000:00:00"))
      assertEquals(
          text,
          expected,
          SubscriptionExpiry.parse(
                  new JSONObject().put("expire_billing_date", text), false, utc)
              .at);
    // End-of-day 24:00 rolls to the next midnight.
    assertEquals(
        expected + 86400000L,
        SubscriptionExpiry.parse(
                new JSONObject().put("expire_billing_date", "2027-01-27 24:00:00"),
                false,
                utc)
            .at);
    // Nonsense stays unknown.
    for (String text :
        Arrays.asList(
            "2027-13-40 00:00:00",
            "2027-02-30 00:00:00",
            "0000-00-00 00:00:00",
            "2027-01-27 25:00:00"))
      assertEquals(
          text,
          "unknown",
          SubscriptionExpiry.parse(
                  new JSONObject().put("expire_billing_date", text), false, utc)
              .status);
  }

  @Test
  public void expiryFieldShapesShowPatternAndParseResultOnly() throws Exception {
    JSONObject profile =
        new JSONObject()
            .put("mac", "00:1A:79:00:00:00")
            .put("phone", "971501234567")
            .put("expire_billing_date", "")
            .put("tariff_expired_date", "2027-01-27");
    java.util.List<String> shapes = SubscriptionExpiry.expiryFieldShapes(profile, utc);
    assertTrue(shapes.size() >= 2);
    String joined = String.join("\n", shapes);
    assertTrue(joined.contains("expire_billing_date: string len=0 shape= parsed=empty"));
    assertTrue(
        joined.contains(
            "tariff_expired_date: string len=10 shape=####-##-## parsed=2027-01-27"));
    assertFalse(joined.contains("00:1A"));
    assertTrue(joined.contains("value phone = 971501234567"));
  }

  @Test
  public void zeroDateExpireFallsThroughToPhoneAndTariffPlan() throws Exception {
    long expected = 1801008000000L; // 2027-01-27 UTC
    // 1.18.2 diagnostics: expire_billing_date len=19 unparsed (zero
    // date), tariff_expired_date null. Real date stashed in phone.
    JSONObject mainInfo =
        new JSONObject()
            .put("mac", "00:1A:79:00:00:00")
            .put("phone", "2027-01-27");
    assertEquals(expected, SubscriptionExpiry.parse(mainInfo, false, utc).at);
    JSONObject profile =
        new JSONObject()
            .put("expire_billing_date", "0000-00-00 00:00:00")
            .put("tariff_expired_date", JSONObject.NULL)
            .put("comment", "Expires 2027-01-27");
    assertEquals(expected, SubscriptionExpiry.parse(profile, false, utc).at);
    // A real phone number is not an expiry.
    assertEquals(
        "unknown",
        SubscriptionExpiry.parse(
                new JSONObject().put("phone", "971501234567"), false, utc)
            .status);
    // Tariff plan record carrying the end date.
    JSONObject plan =
        new JSONObject()
            .put("id", 5)
            .put("name", "Year")
            .put("end_date", "2027-01-27 00:00:00");
    assertEquals(expected, SubscriptionExpiry.parseAny(plan, false, utc).at);
    // Diagnostics v3 shows date/id values and the phone/comment text
    // (user's own account text), never MAC.
    JSONObject diag =
        new JSONObject()
            .put("mac", "00:1A:79:00:00:00")
            .put("phone", "971501234567")
            .put("expire_billing_date", "0000-00-00 00:00:00")
            .put("tariff_plan_id", 5)
            .put("created", "2026-01-27 10:00:00");
    String joined = String.join("\n", SubscriptionExpiry.expiryFieldShapes(diag, utc));
    assertTrue(joined.contains("value expire_billing_date = 0000-00-00 00:00:00"));
    assertTrue(joined.contains("value tariff_plan_id = 5"));
    assertTrue(joined.contains("value created = 2026-01-27 10:00:00"));
    assertFalse(joined.contains("00:1A"));
    assertTrue(joined.contains("value phone = 971501234567"));
  }

  @Test
  public void embeddedDateInTextFields() throws Exception {
    long expected = 1801008000000L; // 2027-01-27 UTC
    String[][] cases = {
      {"phone", "Expire: 27.01.2027"},
      {"phone", "27/01/2027"},
      {"comment", "valid until 2027-01-27 thanks"},
      {"name", "User exp 27-01-2027"},
      {"fname", "2027.01.27"},
      {"phone", "expiry 1801008000"}
    };
    for (String[] c : cases)
      assertEquals(
          c[0] + "=" + c[1],
          expected,
          SubscriptionExpiry.parse(new JSONObject().put(c[0], c[1]), false, utc).at);
    // Real phone numbers / bare digits never false-positive.
    for (String phone : new String[] {"971501234567", "+971 50 123 4567", "0501234567"})
      assertEquals(
          "unknown",
          SubscriptionExpiry.parse(new JSONObject().put("phone", phone), false, utc).status);
    // Zero expire_billing_date ignored, phone date wins.
    JSONObject profile =
        new JSONObject()
            .put("expire_billing_date", "0000-00-00 00:00:00")
            .put("tariff_expired_date", JSONObject.NULL)
            .put("phone", "2027-01-27");
    assertEquals(expected, SubscriptionExpiry.parse(profile, false, utc).at);
  }

  @Test
  public void monthNameDateInPhone() throws Exception {
    long expected = 1801008000000L; // 2027-01-27 UTC
    // Exact real-portal get_main_info phone value (? = comma artifact).
    String[] cases = {
      "January 27? 2027? 12:59 am",
      "January 27, 2027, 12:59 am",
      "27 January 2027",
      "Jan 27, 2027",
      "27 Jan 2027",
      "January 27th, 2027",
      "٢٧ يناير ٢٠٢٧",
      "27 يناير 2027"
    };
    for (String phone : cases)
      assertEquals(
          phone,
          expected,
          SubscriptionExpiry.parse(new JSONObject().put("phone", phone), false, utc).at);
    // Diagnostics show the phone parse result.
    String joined =
        String.join(
            "\n",
            SubscriptionExpiry.expiryFieldShapes(
                new JSONObject().put("phone", "January 27? 2027? 12:59 am"), utc));
    assertTrue(joined.contains("phone:"));
    assertTrue(joined.contains("parsed=2027-01-27"));
    // Impossible month-name dates stay unknown.
    assertEquals(
        "unknown",
        SubscriptionExpiry.parse(
                new JSONObject().put("phone", "February 30, 2027"), false, utc)
            .status);
  }
}
