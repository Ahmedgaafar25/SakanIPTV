package com.sakan.iptv;

import java.io.BufferedReader;
import java.io.PushbackReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Streaming XMLTV parser.
 *
 * <p>XMLTV files can be tens of megabytes, so this scans tags from the reader instead of building a
 * DOM, keeps only programmes inside a window around "now" (the guide UI browses the last week), and
 * caps the total kept. Matching is by channel id (tvg-id) with a display-name fallback.
 */
final class XmltvGuide {
  static final int MAX_PROGRAMMES = 200000;
  private static final long WINDOW_SECONDS = 8L * 86400L;
  private static final Pattern ATTRIBUTE = Pattern.compile("([A-Za-z0-9_-]+)\\s*=\\s*\"([^\"]*)\"");

  final Map<String, List<Programme>> byChannelId = new HashMap<>();
  final Map<String, String> nameToId = new HashMap<>();

  List<Programme> forChannel(String tvgId, String name) {
    List<Programme> result = null;
    if (tvgId != null && !tvgId.isEmpty()) result = byChannelId.get(tvgId);
    if (result == null && name != null) {
      String id = nameToId.get(normalizeName(name));
      if (id != null) result = byChannelId.get(id);
    }
    return result == null ? Collections.<Programme>emptyList() : result;
  }

  static XmltvGuide parse(BufferedReader input, long nowSeconds) throws Exception {
    XmltvGuide guide = new XmltvGuide();
    PushbackReader reader = new PushbackReader(input, 16);
    String channelId = "";
    String programmeChannel = "";
    long programmeStart = 0;
    long programmeEnd = 0;
    String title = "";
    String description = "";
    boolean inProgramme = false;
    String capture = ""; // "display-name" | "title" | "desc"
    int kept = 0;
    StringBuilder text = new StringBuilder();
    int c;
    while ((c = reader.read()) != -1) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
      if (c != '<') {
        if (!capture.isEmpty() && text.length() < 4096) text.append((char) c);
        continue;
      }
      String tag = readTag(reader);
      if (tag == null) break;
      if (tag.startsWith("![CDATA[")) {
        if (!capture.isEmpty() && text.length() < 4096) {
          int end = tag.endsWith("]]>") ? tag.length() - 3 : tag.length();
          text.append(tag.substring("![CDATA[".length(), Math.max(8, end)));
        }
        continue;
      }
      if (tag.startsWith("!") || tag.startsWith("?")) continue;
      boolean closing = tag.startsWith("/");
      boolean selfClosing = tag.endsWith("/");
      String body = closing ? tag.substring(1) : tag;
      if (selfClosing && !closing) body = body.substring(0, body.length() - 1);
      body = body.trim();
      int space = body.indexOf(' ');
      String name = (space < 0 ? body : body.substring(0, space)).toLowerCase(Locale.ROOT);
      Map<String, String> attrs =
          space < 0
              ? Collections.<String, String>emptyMap()
              : attributes(body.substring(space + 1));
      if (!closing) {
        if (name.equals("channel")) {
          channelId = value(attrs, "id");
        } else if (name.equals("display-name") && !channelId.isEmpty()) {
          capture = "display-name";
          text.setLength(0);
        } else if (name.equals("programme")) {
          inProgramme = true;
          programmeChannel = value(attrs, "channel");
          programmeStart = timestamp(value(attrs, "start"));
          programmeEnd = timestamp(value(attrs, "stop"));
          title = "";
          description = "";
        } else if (inProgramme && (name.equals("title") || name.equals("desc"))) {
          capture = name;
          text.setLength(0);
        }
        if (selfClosing) {
          capture = "";
          if (name.equals("programme")) inProgramme = false;
        }
      } else {
        if (name.equals("display-name") && capture.equals("display-name")) {
          String display = decodeEntities(text.toString()).trim();
          if (!display.isEmpty() && !channelId.isEmpty()) {
            guide.nameToId.put(normalizeName(display), channelId);
          }
          capture = "";
        } else if (name.equals("title") && capture.equals("title")) {
          title = decodeEntities(text.toString()).trim();
          capture = "";
        } else if (name.equals("desc") && capture.equals("desc")) {
          description = decodeEntities(text.toString()).trim();
          capture = "";
        } else if (name.equals("channel")) {
          channelId = "";
        } else if (name.equals("programme") && inProgramme) {
          inProgramme = false;
          if (kept < MAX_PROGRAMMES
              && !programmeChannel.isEmpty()
              && programmeStart > 0
              && programmeEnd > programmeStart
              && programmeEnd >= nowSeconds - WINDOW_SECONDS
              && programmeStart <= nowSeconds + WINDOW_SECONDS) {
            List<Programme> list = guide.byChannelId.get(programmeChannel);
            if (list == null) {
              list = new ArrayList<>();
              guide.byChannelId.put(programmeChannel, list);
            }
            list.add(
                new Programme(
                    programmeChannel + ":" + programmeStart,
                    title,
                    description,
                    programmeStart,
                    programmeEnd,
                    false));
            kept++;
          }
        }
      }
    }
    for (List<Programme> list : guide.byChannelId.values()) {
      Collections.sort(list, (a, b) -> Long.compare(a.start, b.start));
    }
    return guide;
  }

  /** Reads one tag body after '<', handling CDATA and comments. Returns null at EOF. */
  private static String readTag(PushbackReader reader) throws Exception {
    StringBuilder tag = new StringBuilder();
    int c;
    boolean quoted = false;
    while ((c = reader.read()) != -1) {
      char ch = (char) c;
      if (tag.length() == 8 && tag.toString().equals("![CDATA[")) {
        // Consume until ]]>
        StringBuilder data = new StringBuilder(tag);
        int previous1 = 0;
        int previous2 = 0;
        int d = ch;
        while (d != -1) {
          data.append((char) d);
          if (previous2 == ']' && previous1 == ']' && d == '>') break;
          previous2 = previous1;
          previous1 = d;
          d = reader.read();
          if (data.length() > 8192) break;
        }
        return data.toString();
      }
      if (ch == '"') quoted = !quoted;
      if (ch == '>' && !quoted) return tag.toString();
      if (tag.length() < 8192) tag.append(ch);
    }
    return null;
  }

  /** XMLTV timestamps: yyyyMMddHHmmss with optional " +ZZZZ" offset (shorter forms tolerated). */
  static long timestamp(String raw) {
    if (raw == null) return 0;
    String value = raw.trim();
    if (value.isEmpty()) return 0;
    String[] parts = value.split("\\s+");
    String digits = parts[0].replaceAll("[^0-9]", "");
    if (digits.length() < 8) return 0;
    while (digits.length() < 14) digits = digits + "0";
    String offset = parts.length > 1 ? parts[1] : "+0000";
    if (!offset.matches("[+-][0-9]{4}")) offset = "+0000";
    try {
      SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmssZ", Locale.ROOT);
      format.setLenient(false);
      format.setTimeZone(TimeZone.getTimeZone("UTC"));
      return format.parse(digits.substring(0, 14) + offset).getTime() / 1000;
    } catch (Exception e) {
      return 0;
    }
  }

  static String normalizeName(String name) {
    return name == null ? "" : name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
  }

  static String decodeEntities(String value) {
    if (value == null) return "";
    String result =
        value
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'");
    Matcher numeric = Pattern.compile("&#(\\d+);").matcher(result);
    StringBuffer out = new StringBuffer();
    while (numeric.find()) {
      int code = Integer.parseInt(numeric.group(1));
      numeric.appendReplacement(
          out,
          Matcher.quoteReplacement(
              code > 0 && code < 0x110000 ? new String(Character.toChars(code)) : ""));
    }
    numeric.appendTail(out);
    return out.toString().replace("&amp;", "&");
  }

  private static Map<String, String> attributes(String text) {
    Map<String, String> attrs = new HashMap<>();
    Matcher matcher = ATTRIBUTE.matcher(text);
    while (matcher.find()) {
      attrs.put(matcher.group(1).toLowerCase(Locale.ROOT), decodeEntities(matcher.group(2)));
    }
    return attrs;
  }

  private static String value(Map<String, String> attrs, String key) {
    String value = attrs.get(key);
    return value == null ? "" : value.trim();
  }
}
