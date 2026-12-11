package com.sakan.iptv;

import java.text.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/**
 * Subscription expiry as reported by the provider. Xtream sends
 * user_info.exp_date (epoch seconds, or null for unlimited). Stalker /
 * Ministra MAC portals are inconsistent: the date may ride on
 * get_profile (expire_billing_date), on account_info get_main_info
 * (end_date, sometimes nested under account_info), inside a tariff /
 * subscription block, as epoch seconds/milliseconds, as a formatted
 * date in many spellings, or only as a remaining-days counter. Other
 * players show the date for portals where we showed "not supplied",
 * so every known field, nesting and format is tried before giving up.
 * Only status + timestamp leave this class — never account fields.
 */
final class SubscriptionExpiry {
  final String status;
  final long at;

  private SubscriptionExpiry(String status, long at) {
    this.status = status;
    this.at = at;
  }

  static SubscriptionExpiry unknown() {
    return new SubscriptionExpiry("unknown", 0);
  }

  private static final String[] MAC_FIELDS = {
    "expire_billing_date",
    "expirydate",
    "expiry_date",
    "expire_date",
    "expiration_date",
    "valid_until",
    "tariff_expire_date",
    "tariff_end_date",
    "plan_end_date",
    "subscription_end_date",
    "subscription_end",
    "account_expire_date",
    "end_date",
    "enddate",
    "date_end",
    "exp_date",
    "expdate",
    "expires_at",
    "expires",
    "expiry",
    "expire",
    "expiration",
    "expire_time",
    "expiry_time",
    "end_time",
    "valid_to",
    "active_until",
    "billing_date",
    "paid_till",
    "paid_until",
    "valid_till",
    "tariff_expire",
    "account_end_date",
    "finish_date",
    "date_finish",
    "subscription_expire_date",
    "user_expire_date"
  };

  private static final String[] DAY_FIELDS = {
    "days_left", "remaining_days", "expire_days", "days_remaining", "left_days"
  };

  private static final String[] NESTS = {
    "account_info",
    "profile",
    "user_info",
    "user",
    "data",
    "tariff",
    "tariff_plan",
    "subscription",
    "plan",
    "account",
    "stb",
    "main_info",
    "info",
    "js",
    "data",
    "result",
    "response"
  };

  static SubscriptionExpiry parse(JSONObject data, boolean xtream, TimeZone zone) {
    if (data == null) return unknown();
    // Portals vary field casing (End_Date, EXPIRE_BILLING_DATE, ...).
    Map<String, Object> byLower = new HashMap<>();
    Iterator<String> keys = data.keys();
    while (keys.hasNext()) {
      String key = keys.next();
      byLower.put(key.toLowerCase(Locale.ROOT), data.opt(key));
    }
    for (String field : xtream ? new String[] {"exp_date"} : MAC_FIELDS) {
      if (!byLower.containsKey(field)) continue;
      Object value = byLower.get(field);
      if (value == JSONObject.NULL) {
        if (xtream) return new SubscriptionExpiry("unlimited", 0);
        continue;
      }
      SubscriptionExpiry parsed = parseValue(String.valueOf(value).trim(), zone);
      if (!parsed.status.equals("unknown")) return parsed;
    }
    if (!xtream) {
      // Some portals only report how many days are left.
      for (String field : DAY_FIELDS) {
        if (!byLower.containsKey(field)) continue;
        try {
          double days = Double.parseDouble(String.valueOf(byLower.get(field)).trim());
          if (days > 0 && days < 36500)
            return new SubscriptionExpiry(
                "dated", System.currentTimeMillis() + Math.round(days * 86400000.0));
        } catch (Exception ignored) {
        }
      }
    }
    for (String nest : NESTS) {
      Object child = data.opt(nest);
      SubscriptionExpiry nested = parseAny(child, xtream, zone);
      if (!nested.status.equals("unknown")) return nested;
    }
    return unknown();
  }

  /** Parses a portal payload that may be an object or an array wrapping one. */
  static SubscriptionExpiry parseAny(Object payload, boolean xtream, TimeZone zone) {
    if (payload instanceof String) {
      // Some portals double-encode the js block as a JSON string.
      String text = ((String) payload).trim();
      if (text.startsWith("{") || text.startsWith("["))
        try {
          return parseAny(new JSONTokener(text).nextValue(), xtream, zone);
        } catch (Exception ignored) {
          return unknown();
        }
      return unknown();
    }
    if (payload instanceof JSONObject) return parse((JSONObject) payload, xtream, zone);
    if (payload instanceof JSONArray) {
      JSONArray arr = (JSONArray) payload;
      for (int i = 0; i < arr.length(); i++) {
        SubscriptionExpiry parsed = parseAny(arr.opt(i), xtream, zone);
        if (!parsed.status.equals("unknown")) return parsed;
      }
    }
    return unknown();
  }

  private static SubscriptionExpiry parseValue(String text, TimeZone zone) {
    if (text.isEmpty()
        || text.equalsIgnoreCase("null")
        || text.equals("0")
        || text.equalsIgnoreCase("false")) return unknown();
    if (text.equalsIgnoreCase("unlimited")
        || text.equalsIgnoreCase("never")
        || text.equalsIgnoreCase("lifetime")) return new SubscriptionExpiry("unlimited", 0);
    // Epoch seconds / milliseconds, possibly as a float string.
    try {
      double stamp = Double.parseDouble(text);
      if (stamp > 100000000000.0) stamp /= 1000.0;
      if (stamp > 946684800.0 && stamp < 10413792000.0)
        return new SubscriptionExpiry("dated", Math.round(stamp * 1000.0));
    } catch (Exception ignored) {
    }
    // ISO timestamps with zone designators: normalise to a plain local form.
    String cleaned =
        text.replaceAll("(?<=\\d)T(?=\\d)", " ")
            .replaceAll("(?i)(Z|[+-]\\d{2}:?\\d{2})$", "")
            .replaceAll("\\.\\d{1,6}(?= |$)", "")
            .trim();
    for (String candidate : new String[] {text, cleaned}) {
      SubscriptionExpiry parsed = parseDate(candidate, zone);
      if (!parsed.status.equals("unknown")) return parsed;
    }
    // Date embedded in a longer label, e.g. "Expires: 2030-01-01".
    Matcher iso = Pattern.compile("\\d{4}-\\d{2}-\\d{2}").matcher(text);
    if (iso.find()) return parseDate(iso.group(), zone);
    Matcher dotted = Pattern.compile("\\d{2}\\.\\d{2}\\.\\d{4}").matcher(text);
    if (dotted.find()) return parseDate(dotted.group(), zone);
    return unknown();
  }

  private static SubscriptionExpiry parseDate(String text, TimeZone zone) {
    for (String pattern :
        new String[] {
          "yyyy-MM-dd HH:mm:ss",
          "yyyy-MM-dd HH:mm",
          "yyyy-MM-dd",
          "yyyy/MM/dd HH:mm:ss",
          "yyyy/MM/dd",
          "dd.MM.yyyy HH:mm:ss",
          "dd.MM.yyyy",
          "dd/MM/yyyy HH:mm:ss",
          "dd/MM/yyyy",
          "dd-MM-yyyy HH:mm:ss",
          "dd-MM-yyyy",
          "MM/dd/yyyy",
          "d MMM yyyy",
          "dd MMM yyyy",
          "MMM d, yyyy",
          "MMMM d, yyyy"
        })
      try {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.ENGLISH);
        format.setLenient(false);
        format.setTimeZone(zone);
        ParsePosition pos = new ParsePosition(0);
        Date date = format.parse(text, pos);
        if (date != null && pos.getIndex() == text.length() && date.getTime() > 0)
          return new SubscriptionExpiry("dated", date.getTime());
      } catch (Exception ignored) {
      }
    return unknown();
  }

  /**
   * Field NAMES present in a portal payload (dotted paths, keys only —
   * never values), for the expiry diagnostics screen. Sanitised and
   * capped so a screenshot can be shared safely.
   */
  static List<String> fieldNames(Object payload) {
    List<String> out = new ArrayList<>();
    collectFieldNames(payload, "", out, 0);
    return out;
  }

  private static void collectFieldNames(
      Object payload, String prefix, List<String> out, int depth) {
    if (out.size() >= 120 || depth > 4) return;
    if (payload instanceof String) {
      String text = ((String) payload).trim();
      if (text.startsWith("{") || text.startsWith("["))
        try {
          collectFieldNames(new JSONTokener(text).nextValue(), prefix, out, depth + 1);
        } catch (Exception ignored) {
        }
      return;
    }
    if (payload instanceof JSONArray) {
      JSONArray arr = (JSONArray) payload;
      if (arr.length() > 0) collectFieldNames(arr.opt(0), prefix, out, depth + 1);
      return;
    }
    if (!(payload instanceof JSONObject)) return;
    JSONObject object = (JSONObject) payload;
    Iterator<String> keys = object.keys();
    while (keys.hasNext() && out.size() < 120) {
      String key = keys.next();
      String clean = key.replaceAll("[^A-Za-z0-9_.-]", "").substring(
          0, Math.min(48, key.replaceAll("[^A-Za-z0-9_.-]", "").length()));
      if (clean.isEmpty()) continue;
      String path = prefix.isEmpty() ? clean : prefix + "." + clean;
      out.add(path);
      collectFieldNames(object.opt(key), path, out, depth + 1);
    }
  }

  /** True when any expiry-like field name appears anywhere in the payload. */
  static boolean hasExpiryField(Object payload) {
    Set<String> wanted = new HashSet<>();
    for (String f : MAC_FIELDS) wanted.add(f);
    for (String f : DAY_FIELDS) wanted.add(f);
    wanted.add("exp_date");
    for (String path : fieldNames(payload)) {
      String leaf = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
      if (wanted.contains(leaf)) return true;
    }
    return false;
  }

  JSONObject json() {
    try {
      return new JSONObject().put("status", status).put("at", at);
    } catch (Exception e) {
      return new JSONObject();
    }
  }
}
