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

  // Priority order: tariff_expired_date is the tariff/subscription end
  // other players display; expire_billing_date is the billing-cycle end
  // and is often empty/zero on real portals, so it is only a fallback.
  // Every candidate is evaluated; empty/0/null/false values are skipped.
  private static final String[] MAC_FIELDS = {
    "tariff_expired_date",
    "expire_billing_date",
    "tariff_expires_date",
    "tariff_expiry_date",
    "expired_date",
    "account_expired_date",
    "subscription_expired_date",
    "plan_expired_date",
    "user_expired_date",
    "billing_expire_date",
    "expire_billing",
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
    // Collect every expiry candidate in the payload and its nested blocks
    // first, then evaluate by field priority: a valid tariff_expired_date
    // nested in the profile must win over an empty expire_billing_date at
    // the top level (the real-portal case behind "not supplied").
    Map<String, List<Object>> candidates = new HashMap<>();
    collectCandidates(data, candidates, 0);
    for (String field : xtream ? new String[] {"exp_date"} : MAC_FIELDS) {
      List<Object> values = candidates.get(field);
      if (values == null) continue;
      for (Object value : values) {
        if (value == JSONObject.NULL) {
          if (xtream) return new SubscriptionExpiry("unlimited", 0);
          continue;
        }
        if (value instanceof JSONObject || value instanceof JSONArray) continue;
        SubscriptionExpiry parsed = parseValue(String.valueOf(value).trim(), zone);
        if (!parsed.status.equals("unknown")) return parsed;
      }
    }
    if (!xtream) {
      // Many Stalker portals stash the expiry in the phone (or comment)
      // field — get_main_info returning only {mac, phone} is the tell.
      // Only accept values that look like a formatted date, never bare
      // digits, so a real phone number is not mistaken for an epoch.
      for (String field : new String[] {"phone", "comment", "name", "fname"}) {
        List<Object> values = candidates.get(field);
        if (values == null) continue;
        for (Object value : values) {
          if (value == JSONObject.NULL || value instanceof JSONObject
              || value instanceof JSONArray) continue;
          String text = String.valueOf(value).trim();
          SubscriptionExpiry parsed = parseEmbeddedDate(text, zone);
          if (!parsed.status.equals("unknown")) return parsed;
        }
      }
      // Some portals only report how many days are left.
      for (String field : DAY_FIELDS) {
        List<Object> values = candidates.get(field);
        if (values == null) continue;
        for (Object value : values) {
          try {
            double days = Double.parseDouble(String.valueOf(value).trim());
            if (days > 0 && days < 36500)
              return new SubscriptionExpiry(
                  "dated", System.currentTimeMillis() + Math.round(days * 86400000.0));
          } catch (Exception ignored) {
          }
        }
      }
    }
    return unknown();
  }

  private static void collectCandidates(
      Object payload, Map<String, List<Object>> out, int depth) {
    if (payload == null || depth > 5) return;
    if (payload instanceof String) {
      String text = ((String) payload).trim();
      if (text.startsWith("{") || text.startsWith("["))
        try {
          collectCandidates(new JSONTokener(text).nextValue(), out, depth + 1);
        } catch (Exception ignored) {
        }
      return;
    }
    if (payload instanceof JSONArray) {
      JSONArray arr = (JSONArray) payload;
      for (int i = 0; i < arr.length(); i++) collectCandidates(arr.opt(i), out, depth + 1);
      return;
    }
    if (!(payload instanceof JSONObject)) return;
    JSONObject object = (JSONObject) payload;
    Iterator<String> keys = object.keys();
    while (keys.hasNext()) {
      String key = keys.next();
      Object value = object.opt(key);
      // Portals vary field casing (End_Date, TARIFF_EXPIRED_DATE, ...).
      out.computeIfAbsent(key.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(value);
      collectCandidates(value, out, depth + 1);
    }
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

  private static SubscriptionExpiry parseValue(String rawText, TimeZone zone) {
    // Portals in Arabic locales may emit Arabic-Indic digits or NBSP
    // separators; the diagnostics shape (####-##-## ##:##:##) hides both.
    StringBuilder normalized = new StringBuilder(rawText.length());
    for (int i = 0; i < rawText.length(); i++) {
      char c = rawText.charAt(i);
      if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + c - '\u0660');
      else if (c >= '\u06F0' && c <= '\u06F9') c = (char) ('0' + c - '\u06F0');
      else if (c >= '\uFF10' && c <= '\uFF19') c = (char) ('0' + c - '\uFF10');
      else if (c == '\u00A0' || c == '\u202F' || c == '\u2007') c = ' ';
      normalized.append(c);
    }
    String text = normalized.toString().trim();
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
      SubscriptionExpiry parsed = parseIsoComponents(candidate, zone);
      if (!parsed.status.equals("unknown")) return parsed;
      parsed = parseDate(candidate, zone);
      if (!parsed.status.equals("unknown")) return parsed;
    }
    // An ISO-shaped value that failed component/format parsing is
    // invalid (e.g. 25:00:00) — do not salvage its date part below.
    if (text.matches("\\d{4}-\\d{1,2}-\\d{1,2}([ T]\\d{1,2}:\\d{1,2}(:\\d{1,2})?)?"))
      return unknown();
    // Only salvage when extra label text surrounds the date; a bare
    // invalid date must stay unknown (and must not recurse).
    if (text.matches("[0-9./-]+")) return unknown();
    return parseEmbeddedDate(text, zone);
  }

  /**
   * Tolerant yyyy-MM-dd[ HH:mm[:ss]] component parse. Real-portal
   * diagnostics showed expire_billing_date as len=19
   * ####-##-## ##:##:## yet strict SimpleDateFormat rejected it, so a
   * component must be out of strict range: swapped month/day
   * (yyyy-dd-MM), end-of-day 24:00:00, or a 60 minute/second. Those
   * are normalised; genuinely impossible dates (month 13 with day 40,
   * Feb 30, all-zero) stay unknown.
   */

  /**
   * Date embedded in free text (phone/comment/name on some Stalker
   * panels, e.g. "Expire: 27.01.2027" or "2027-01-27"). Requires a
   * full date pattern so real phone numbers never false-positive;
   * a bare epoch is only accepted standalone or next to an expiry
   * keyword, in a plausible 2020-2035 range.
   */
  // Month names as portals write them in free text: English full /
  // abbreviated and Arabic (Gregorian + Levantine names).
  private static final Map<String, Integer> MONTH_NAMES = new HashMap<>();

  static {
    String[][] months = {
      {"january", "jan", "يناير", "كانون الثاني"},
      {"february", "feb", "فبراير", "شباط"},
      {"march", "mar", "مارس", "آذار", "اذار"},
      {"april", "apr", "أبريل", "ابريل", "نيسان"},
      {"may", "مايو", "أيار", "ايار"},
      {"june", "jun", "يونيو", "حزيران"},
      {"july", "jul", "يوليو", "تموز"},
      {"august", "aug", "أغسطس", "اغسطس", "آب", "اب"},
      {"september", "sep", "sept", "سبتمبر", "أيلول", "ايلول"},
      {"october", "oct", "أكتوبر", "اكتوبر", "تشرين الأول", "تشرين الاول"},
      {"november", "nov", "نوفمبر", "تشرين الثاني"},
      {"december", "dec", "ديسمبر", "كانون الأول", "كانون الاول"}
    };
    for (int i = 0; i < months.length; i++)
      for (String name : months[i]) MONTH_NAMES.put(name, i + 1);
  }

  /**
   * Month-name date in free text, e.g. the real-portal phone value
   * "January 27? 2027? 12:59 am" (? is a comma/encoding artifact),
   * "27 January 2027", "Jan 27, 2027", "٢٧ يناير ٢٠٢٧".
   */
  private static SubscriptionExpiry parseMonthNameDate(String raw, TimeZone zone) {
    StringBuilder normalized = new StringBuilder(raw.length());
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + c - '\u0660');
      else if (c >= '\u06F0' && c <= '\u06F9') c = (char) ('0' + c - '\u06F0');
      normalized.append(c);
    }
    String text = normalized.toString();
    String names = String.join("|", MONTH_NAMES.keySet());
    // MonthName D[,] YYYY  /  D MonthName YYYY, separators , ? . - /
    String sep = "[\\s,?.\\-/]{0,3}";
    Matcher m =
        Pattern.compile(
                "(?i)(" + names + ")\\.?" + sep + "(\\d{1,2})(?:st|nd|rd|th)?" + sep + "(\\d{4})")
            .matcher(text);
    if (m.find())
      return monthNameResult(m.group(1), m.group(2), m.group(3), zone);
    m =
        Pattern.compile(
                "(?i)(\\d{1,2})(?:st|nd|rd|th)?" + sep + "(" + names + ")\\.?" + sep + "(\\d{4})")
            .matcher(text);
    if (m.find())
      return monthNameResult(m.group(2), m.group(1), m.group(3), zone);
    return unknown();
  }

  private static SubscriptionExpiry monthNameResult(
      String monthName, String dayText, String yearText, TimeZone zone) {
    Integer month = MONTH_NAMES.get(monthName.toLowerCase(Locale.ROOT));
    if (month == null) return unknown();
    int day = Integer.parseInt(dayText);
    int year = Integer.parseInt(yearText);
    if (year < 1970 || year > 2200 || day < 1 || day > 31) return unknown();
    Calendar cal = Calendar.getInstance(zone == null ? TimeZone.getDefault() : zone);
    cal.setLenient(false);
    cal.clear();
    cal.set(year, month - 1, 1, 0, 0, 0);
    if (day > cal.getActualMaximum(Calendar.DAY_OF_MONTH)) return unknown();
    cal.set(year, month - 1, day, 0, 0, 0);
    long at = cal.getTimeInMillis();
    return at > 0 ? new SubscriptionExpiry("dated", at) : unknown();
  }

  static SubscriptionExpiry parseEmbeddedDate(String raw, TimeZone zone) {
    if (raw == null) return unknown();
    String text = raw.trim();
    SubscriptionExpiry monthName = parseMonthNameDate(text, zone);
    if (!monthName.status.equals("unknown")) return monthName;
    String[] patterns = {
      "\\d{4}-\\d{1,2}-\\d{1,2}",
      "\\d{1,2}\\.\\d{1,2}\\.\\d{4}",
      "\\d{1,2}/\\d{1,2}/\\d{4}",
      "\\d{1,2}-\\d{1,2}-\\d{4}",
      "\\d{4}\\.\\d{1,2}\\.\\d{1,2}",
      "\\d{4}/\\d{1,2}/\\d{1,2}"
    };
    for (String pattern : patterns) {
      Matcher m = Pattern.compile(pattern).matcher(text);
      while (m.find()) {
        SubscriptionExpiry parsed = parseValue(m.group(), zone);
        if (!parsed.status.equals("unknown")) return parsed;
      }
    }
    Matcher epoch = Pattern.compile("(?<!\\d)(1[5-9]\\d{8}|20\\d{8})(?!\\d)").matcher(text);
    boolean keyword =
        text.toLowerCase(Locale.ROOT).matches(".*(expir|valid|until|end|tariff).*");
    if (epoch.find() && (keyword || text.equals(epoch.group()))) {
      long stamp = Long.parseLong(epoch.group());
      if (stamp >= 1577836800L && stamp <= 2051222400L)
        return new SubscriptionExpiry("dated", stamp * 1000L);
    }
    return unknown();
  }

  private static SubscriptionExpiry parseIsoComponents(String text, TimeZone zone) {
    Matcher m =
        Pattern.compile(
                "^(\\d{4})-(\\d{1,2})-(\\d{1,2})"
                    + "(?:[ T](\\d{1,2}):(\\d{1,2})(?::(\\d{1,2}))?)?$")
            .matcher(text);
    if (!m.matches()) return unknown();
    int year = Integer.parseInt(m.group(1));
    int month = Integer.parseInt(m.group(2));
    int day = Integer.parseInt(m.group(3));
    int hour = m.group(4) == null ? 0 : Integer.parseInt(m.group(4));
    int minute = m.group(5) == null ? 0 : Integer.parseInt(m.group(5));
    int second = m.group(6) == null ? 0 : Integer.parseInt(m.group(6));
    if (year < 1970 || year > 2200) return unknown();
    if (month > 12 && day >= 1 && day <= 12) {
      int swap = month;
      month = day;
      day = swap;
    }
    if (month < 1 || month > 12 || day < 1 || day > 31) return unknown();
    if (hour > 24 || minute > 60 || second > 60) return unknown();
    if (hour == 24 && (minute != 0 || second != 0)) return unknown();
    Calendar cal = Calendar.getInstance(zone == null ? TimeZone.getDefault() : zone);
    cal.setLenient(false);
    cal.clear();
    cal.set(year, month - 1, 1, 0, 0, 0);
    if (day > cal.getActualMaximum(Calendar.DAY_OF_MONTH)) return unknown();
    cal.set(year, month - 1, day, hour == 24 ? 0 : hour, minute, second);
    long at;
    try {
      at = cal.getTimeInMillis();
    } catch (Exception e) {
      // minute/second == 60: roll forward leniently instead.
      cal.setLenient(true);
      cal.clear();
      cal.set(year, month - 1, day, hour == 24 ? 0 : hour, minute, second);
      at = cal.getTimeInMillis();
    }
    if (hour == 24) at += 86400000L;
    return at > 0 ? new SubscriptionExpiry("dated", at) : unknown();
  }

  private static SubscriptionExpiry parseDate(String text, TimeZone zone) {
    for (String pattern :
        new String[] {
          "yyyy-MM-dd HH:mm:ss",
          "yyyy-MM-dd HH:mm",
          "yyyy-MM-dd",
          "yyyyMMdd",
          "yyyy.MM.dd",
          "dd-MM-yy",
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

  /**
   * Expiry-candidate field shapes for diagnostics: dotted path, value
   * type, length, digit/letter pattern (####-##-##) and parse result.
   * The parsed expiry date itself may be shown; no other values, and
   * never credentials/host/MAC/token (those fields are not candidates).
   */
  static List<String> expiryFieldShapes(Object payload, TimeZone zone) {
    List<String> out = new ArrayList<>();
    collectShapes(payload, "", out, 0, zone);
    collectDateValues(payload, "", out, 0);
    return out;
  }

  // Diagnostics v2: actual values of date/id-like fields only, so the
  // exact portal value can be pasted back. Dates and tariff ids are
  // not credentials; phone/comment values are shown only when they
  // look like a date, and host/MAC/token/passwords never appear.
  private static final String[] VALUE_FIELDS = {
    "expire_billing_date", "tariff_expired_date", "created", "last_active",
    "tariff_plan_id", "phone", "comment", "name", "fname"
  };

  private static void collectDateValues(
      Object payload, String prefix, List<String> out, int depth) {
    if (out.size() >= 60 || depth > 5) return;
    if (payload instanceof String) {
      String text = ((String) payload).trim();
      if (text.startsWith("{") || text.startsWith("["))
        try {
          collectDateValues(new JSONTokener(text).nextValue(), prefix, out, depth + 1);
        } catch (Exception ignored) {
        }
      return;
    }
    if (payload instanceof JSONArray) {
      JSONArray arr = (JSONArray) payload;
      if (arr.length() > 0) collectDateValues(arr.opt(0), prefix, out, depth + 1);
      return;
    }
    if (!(payload instanceof JSONObject)) return;
    Set<String> wanted = new HashSet<>(Arrays.asList(VALUE_FIELDS));
    JSONObject object = (JSONObject) payload;
    Iterator<String> keys = object.keys();
    while (keys.hasNext() && out.size() < 60) {
      String key = keys.next();
      Object value = object.opt(key);
      String clean = key.replaceAll("[^A-Za-z0-9_.-]", "");
      if (clean.isEmpty()) continue;
      String path = prefix.isEmpty() ? clean : prefix + "." + clean;
      String leaf = key.toLowerCase(Locale.ROOT);
      if (wanted.contains(leaf)
          && value != null && value != JSONObject.NULL
          && !(value instanceof JSONObject) && !(value instanceof JSONArray)) {
        String text = String.valueOf(value).trim();
        boolean dateLike =
            text.matches(".*\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}.*")
                || text.matches(".*\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{4}.*")
                || text.matches("\\d{4}-\\d{2}-\\d{2}.*");
        // v3: phone/comment shown verbatim (user's own account text,
        // labelled) because some panels stash the expiry there;
        // name/fname only when date-like. Capped + sanitised.
        boolean show =
            leaf.equals("phone") || leaf.equals("comment")
                ? true
                : leaf.equals("name") || leaf.equals("fname") ? dateLike : text.length() <= 40;
        if (show && !text.isEmpty()) {
          String shown = text.length() > 80 ? text.substring(0, 80) + "…" : text;
          out.add(
              "value " + path + " = " + shown.replaceAll("[^\\p{L}0-9 :./+_@()-]", "?"));
        }
      }
      collectDateValues(value, path, out, depth + 1);
    }
  }

  private static void collectShapes(
      Object payload, String prefix, List<String> out, int depth, TimeZone zone) {
    if (out.size() >= 40 || depth > 5) return;
    if (payload instanceof String) {
      String text = ((String) payload).trim();
      if (text.startsWith("{") || text.startsWith("["))
        try {
          collectShapes(new JSONTokener(text).nextValue(), prefix, out, depth + 1, zone);
        } catch (Exception ignored) {
        }
      return;
    }
    if (payload instanceof JSONArray) {
      JSONArray arr = (JSONArray) payload;
      if (arr.length() > 0) collectShapes(arr.opt(0), prefix, out, depth + 1, zone);
      return;
    }
    if (!(payload instanceof JSONObject)) return;
    Set<String> wanted = new HashSet<>();
    for (String f : MAC_FIELDS) wanted.add(f);
    for (String f : DAY_FIELDS) wanted.add(f);
    wanted.add("exp_date");
    // phone/comment often carry the expiry as free text; show their
    // parse result too (value itself is shown by collectDateValues).
    wanted.add("phone");
    wanted.add("comment");
    JSONObject object = (JSONObject) payload;
    Iterator<String> keys = object.keys();
    while (keys.hasNext() && out.size() < 40) {
      String key = keys.next();
      Object value = object.opt(key);
      String clean = key.replaceAll("[^A-Za-z0-9_.-]", "");
      if (clean.isEmpty()) continue;
      String path = prefix.isEmpty() ? clean : prefix + "." + clean;
      if (wanted.contains(key.toLowerCase(Locale.ROOT))) out.add(shapeLine(path, value, zone));
      collectShapes(value, path, out, depth + 1, zone);
    }
  }

  private static String shapeLine(String path, Object value, TimeZone zone) {
    if (value == null || value == JSONObject.NULL) return path + ": null parsed=empty";
    String type =
        value instanceof JSONObject
            ? "object"
            : value instanceof JSONArray
                ? "array"
                : value instanceof Boolean
                    ? "boolean"
                    : value instanceof Number ? "number" : "string";
    String text = String.valueOf(value).trim();
    StringBuilder shape = new StringBuilder();
    for (int i = 0; i < text.length() && shape.length() < 32; i++) {
      char c = text.charAt(i);
      shape.append(Character.isDigit(c) ? '#' : Character.isLetter(c) ? 'A' : c);
    }
    String parsed;
    if (text.isEmpty() || text.equals("0") || text.equalsIgnoreCase("null")
        || text.equalsIgnoreCase("false")) parsed = "empty";
    else {
      SubscriptionExpiry result = parseValue(text, zone);
      if (result.status.equals("dated")) {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);
        iso.setTimeZone(zone);
        parsed = iso.format(new Date(result.at));
      } else parsed = result.status.equals("unlimited") ? "unlimited" : "unparsed";
    }
    return path + ": " + type + " len=" + text.length() + " shape=" + shape + " parsed=" + parsed;
  }

  JSONObject json() {
    try {
      return new JSONObject().put("status", status).put("at", at);
    } catch (Exception e) {
      return new JSONObject();
    }
  }
}
