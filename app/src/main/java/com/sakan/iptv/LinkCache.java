package com.sakan.iptv;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short-lived cache of resolved MAC create_link URLs. Zapping back to a
 * channel (or retrying after a stall) then skips a portal round-trip.
 * Entries expire after a few minutes because portal tokens do, and callers
 * invalidate on playback failure so a dead link is never retried blindly.
 */
final class LinkCache {
  static final long TTL_MS = 3 * 60 * 1000L;
  private static final int MAX_ENTRIES = 64;

  private static final class Entry {
    final String url;
    final long expiresAt;

    Entry(String url, long expiresAt) {
      this.url = url;
      this.expiresAt = expiresAt;
    }
  }

  private final Map<String, Entry> entries = new ConcurrentHashMap<>();

  String get(String key, long nowMs) {
    Entry entry = entries.get(key);
    if (entry == null) return null;
    if (nowMs >= entry.expiresAt) {
      entries.remove(key, entry);
      return null;
    }
    return entry.url;
  }

  void put(String key, String url, long nowMs) {
    if (key == null || url == null || url.isEmpty()) return;
    if (entries.size() >= MAX_ENTRIES) entries.clear();
    entries.put(key, new Entry(url, nowMs + TTL_MS));
  }

  void invalidate(String key) {
    if (key != null) entries.remove(key);
  }

  void clear() {
    entries.clear();
  }

  int size() {
    return entries.size();
  }
}
