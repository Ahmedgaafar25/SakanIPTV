package com.sakan.iptv;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Streaming M3U/M3U8 playlist parser.
 *
 * <p>Reads line by line so very large playlists never need to be held as one string. Entries are
 * capped to keep memory bounded on TV hardware. Classification is deliberately conservative: an
 * entry is only treated as a movie/episode when its URL extension or group/name clearly says so;
 * everything else stays live TV.
 */
final class M3uPlaylist {
  static final int MAX_ENTRIES = 60000;

  static final class Entry {
    String id = "";
    String name = "";
    String url = "";
    String logo = "";
    String group = "";
    String tvgId = "";
    String kind = "live";
    String ext = "ts";
  }

  final List<Entry> entries = new ArrayList<>();
  String epgUrl = "";

  private static final Pattern ATTRIBUTE = Pattern.compile("([A-Za-z0-9_-]+)\\s*=\\s*\"([^\"]*)\"");
  private static final Pattern EPISODE =
      Pattern.compile(
          "(?i)\\bS\\d{1,2}\\s*E\\d{1,3}\\b|\\bseason\\s*\\d+\\b|\\bepisode\\s*\\d+\\b");

  static M3uPlaylist parse(BufferedReader reader) throws Exception {
    M3uPlaylist playlist = new M3uPlaylist();
    Map<String, Integer> seenIds = new HashMap<>();
    Entry pending = null;
    String pendingGroup = "";
    boolean sawHeader = false;
    String line;
    while ((line = reader.readLine()) != null) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
      String text = line.replace("\uFEFF", "").trim();
      if (text.isEmpty()) continue;
      String lower = text.toLowerCase(Locale.ROOT);
      if (lower.startsWith("#extm3u")) {
        sawHeader = true;
        Map<String, String> attrs = attributes(text);
        String epg = firstNonEmpty(attrs.get("x-tvg-url"), attrs.get("url-tvg"));
        if (!epg.isEmpty()) playlist.epgUrl = epg.split(",")[0].trim();
        continue;
      }
      if (lower.startsWith("#extinf")) {
        pending = new Entry();
        Map<String, String> attrs = attributes(text);
        pending.tvgId = value(attrs, "tvg-id");
        pending.logo = value(attrs, "tvg-logo");
        pending.group = firstNonEmpty(value(attrs, "group-title"), pendingGroup);
        String name = nameAfterComma(text);
        if (name.isEmpty()) name = value(attrs, "tvg-name");
        pending.name = name;
        continue;
      }
      if (lower.startsWith("#extgrp:")) {
        pendingGroup = text.substring("#extgrp:".length()).trim();
        if (pending != null && pending.group.isEmpty()) pending.group = pendingGroup;
        continue;
      }
      if (text.startsWith("#")) continue;
      // A non-directive line is a stream URL.
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
        pending = null;
        continue;
      }
      Entry entry = pending == null ? new Entry() : pending;
      pending = null;
      entry.url = text;
      if (entry.name.isEmpty()) entry.name = fallbackName(text);
      if (entry.group.isEmpty()) entry.group = pendingGroup;
      entry.kind = classify(entry);
      entry.ext = extensionOf(text, entry.kind);
      entry.id = stableId(entry, seenIds);
      playlist.entries.add(entry);
      if (playlist.entries.size() >= MAX_ENTRIES) break;
    }
    if (!sawHeader && playlist.entries.isEmpty()) {
      throw new Exception("الملف ليس قائمة M3U صالحة");
    }
    return playlist;
  }

  /** Categories for one kind, group-title used as both id and display name. */
  LinkedHashMap<String, String> categories(String kind) {
    LinkedHashMap<String, String> result = new LinkedHashMap<>();
    result.put("*", "كل التصنيفات");
    for (Entry entry : entries) {
      if (!entry.kind.equals(kind)) continue;
      String group = entry.group.isEmpty() ? "بدون تصنيف" : entry.group;
      if (!result.containsKey(group)) result.put(group, group);
    }
    return result;
  }

  List<Entry> entries(String kind, String category) {
    List<Entry> result = new ArrayList<>();
    for (Entry entry : entries) {
      if (!entry.kind.equals(kind)) continue;
      String group = entry.group.isEmpty() ? "بدون تصنيف" : entry.group;
      if (category.equals("*") || category.equals(group)) result.add(entry);
    }
    return result;
  }

  boolean hasKind(String kind) {
    for (Entry entry : entries) if (entry.kind.equals(kind)) return true;
    return false;
  }

  static String classify(Entry entry) {
    String ext = extensionOf(entry.url, "live");
    String haystack = (entry.group + " " + entry.name + " " + entry.url).toLowerCase(Locale.ROOT);
    boolean vodExtension =
        ext.equals("mp4")
            || ext.equals("mkv")
            || ext.equals("avi")
            || ext.equals("mov")
            || ext.equals("webm")
            || ext.equals("m4v")
            || ext.equals("mpg")
            || ext.equals("mpeg")
            || ext.equals("wmv")
            || ext.equals("flv");
    if (haystack.contains("/movie/")
        || haystack.contains("/series/")
        || haystack.contains("vod")
        || entry.group.toLowerCase(Locale.ROOT).contains("movie")
        || entry.group.contains("أفلام")
        || entry.group.contains("افلام")
        || entry.group.toLowerCase(Locale.ROOT).contains("film")
        || entry.group.toLowerCase(Locale.ROOT).contains("series")
        || entry.group.contains("مسلسلات")
        || EPISODE.matcher(entry.name).find()) {
      // Episodes are playable directly from Movies; M3U has no reliable season structure,
      // so nothing is ever classified into the folder-based Series section.
      return "vod";
    }
    if (vodExtension && !ext.equals("ts")) return "vod";
    return "live";
  }

  static String extensionOf(String url, String kind) {
    String path = url;
    int query = path.indexOf('?');
    if (query >= 0) path = path.substring(0, query);
    int fragment = path.indexOf('#');
    if (fragment >= 0) path = path.substring(0, fragment);
    int dot = path.lastIndexOf('.');
    int slash = path.lastIndexOf('/');
    if (dot > slash && dot >= 0 && dot < path.length() - 1) {
      String ext = path.substring(dot + 1).toLowerCase(Locale.ROOT);
      if (ext.length() <= 5 && ext.matches("[a-z0-9]+")) return Provider.mediaExtension(ext);
    }
    if (url.toLowerCase(Locale.ROOT).contains("m3u8")) return "m3u8";
    return kind.equals("live") ? "ts" : "mp4";
  }

  private static String stableId(Entry entry, Map<String, Integer> seenIds) {
    String base;
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash = digest.digest((entry.url + "\n" + entry.name).getBytes(StandardCharsets.UTF_8));
      StringBuilder out = new StringBuilder("m3u-");
      for (int i = 0; i < 8; i++) out.append(String.format(Locale.ROOT, "%02x", hash[i] & 255));
      base = out.toString();
    } catch (Exception e) {
      base = "m3u-" + Math.abs((entry.url + entry.name).hashCode());
    }
    int count = seenIds.containsKey(base) ? seenIds.get(base) + 1 : 0;
    seenIds.put(base, count);
    return count == 0 ? base : base + "-" + count;
  }

  private static Map<String, String> attributes(String line) {
    Map<String, String> attrs = new HashMap<>();
    Matcher matcher = ATTRIBUTE.matcher(line);
    while (matcher.find()) {
      attrs.put(matcher.group(1).toLowerCase(Locale.ROOT), matcher.group(2).trim());
    }
    return attrs;
  }

  private static String nameAfterComma(String line) {
    boolean quoted = false;
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (c == '"') quoted = !quoted;
      else if (c == ',' && !quoted) return line.substring(i + 1).trim();
    }
    return "";
  }

  private static String fallbackName(String url) {
    String path = url;
    int query = path.indexOf('?');
    if (query >= 0) path = path.substring(0, query);
    int slash = path.lastIndexOf('/');
    String name = slash >= 0 ? path.substring(slash + 1) : path;
    return name.isEmpty() ? "قناة" : name;
  }

  private static String value(Map<String, String> attrs, String key) {
    String value = attrs.get(key);
    return value == null ? "" : value.trim();
  }

  private static String firstNonEmpty(String first, String second) {
    if (first != null && !first.trim().isEmpty()) return first.trim();
    return second == null ? "" : second.trim();
  }
}
