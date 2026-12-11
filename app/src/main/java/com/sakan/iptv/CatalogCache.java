package com.sakan.iptv;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/**
 * On-disk catalogue cache keyed by account+kind+category. A large MAC library
 * takes many portal pages to rebuild; serving the last good copy instantly
 * (and refreshing it in the background) keeps Movies/Series opening fast.
 * Entries are size-bounded and pruned oldest-first; keys are hashed so no
 * account identifier lands in a filename.
 */
final class CatalogCache {
  static final long TTL_MS = 6L * 60 * 60 * 1000;
  static final long MAX_ENTRY_BYTES = 8L * 1024 * 1024;
  static final long MAX_TOTAL_BYTES = 24L * 1024 * 1024;

  static final class Entry {
    final long savedAt;
    final LinkedHashMap<String, String> categories;
    final List<Provider.Item> items;
    /** False for partial lists (and pre-flag entries): missing categories are unknown, not 0. */
    final boolean complete;

    Entry(long savedAt, LinkedHashMap<String, String> categories, List<Provider.Item> items) {
      this(savedAt, categories, items, false);
    }

    Entry(
        long savedAt,
        LinkedHashMap<String, String> categories,
        List<Provider.Item> items,
        boolean complete) {
      this.savedAt = savedAt;
      this.categories = categories;
      this.items = items;
      this.complete = complete;
    }

    boolean fresh(long now) {
      return now - savedAt < TTL_MS;
    }
  }

  private final File dir;

  CatalogCache(File dir) {
    this.dir = dir;
  }

  static String fileName(String accountKey, String kind, String category) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash =
          digest.digest(
              (accountKey + "|" + kind + "|" + category).getBytes(StandardCharsets.UTF_8));
      StringBuilder out = new StringBuilder();
      for (byte b : hash) out.append(String.format(Locale.ROOT, "%02x", b));
      return out + ".json";
    } catch (Exception e) {
      return Math.abs((accountKey + kind + category).hashCode()) + ".json";
    }
  }

  Entry read(String accountKey, String kind, String category) {
    File file = new File(dir, fileName(accountKey, kind, category));
    if (!file.isFile() || file.length() > MAX_ENTRY_BYTES) return null;
    try (InputStream in = new FileInputStream(file)) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[16384];
      int n;
      while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
      JSONObject root = new JSONObject(out.toString("UTF-8"));
      if (!kind.equals(root.optString("kind"))) return null;
      LinkedHashMap<String, String> categories = new LinkedHashMap<>();
      JSONArray cats = root.optJSONArray("categories");
      if (cats != null)
        for (int i = 0; i < cats.length(); i++) {
          JSONObject c = cats.optJSONObject(i);
          if (c != null) categories.put(c.optString("id"), c.optString("name"));
        }
      List<Provider.Item> items = new ArrayList<>();
      JSONArray rows = root.optJSONArray("items");
      if (rows != null)
        for (int i = 0; i < rows.length(); i++) {
          JSONObject row = rows.optJSONObject(i);
          if (row != null) items.add(Provider.restored(row));
        }
      if (items.isEmpty()) return null;
      return new Entry(
          root.optLong("savedAt", 0), categories, items, root.optBoolean("complete", false));
    } catch (Exception e) {
      return null;
    }
  }

  void write(
      String accountKey,
      String kind,
      String category,
      LinkedHashMap<String, String> categories,
      List<Provider.Item> items) {
    write(accountKey, kind, category, categories, items, false);
  }

  void write(
      String accountKey,
      String kind,
      String category,
      LinkedHashMap<String, String> categories,
      List<Provider.Item> items,
      boolean complete) {
    if (items == null || items.isEmpty()) return;
    try {
      JSONObject root = new JSONObject();
      root.put("savedAt", System.currentTimeMillis())
          .put("kind", kind)
          .put("complete", complete);
      JSONArray cats = new JSONArray();
      if (categories != null)
        for (Map.Entry<String, String> c : categories.entrySet())
          cats.put(new JSONObject().put("id", c.getKey()).put("name", c.getValue()));
      root.put("categories", cats);
      JSONArray rows = new JSONArray();
      for (Provider.Item item : items) rows.put(item.cacheJson(kind));
      root.put("items", rows);
      byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
      if (bytes.length > MAX_ENTRY_BYTES) return;
      if (!dir.isDirectory() && !dir.mkdirs()) return;
      File file = new File(dir, fileName(accountKey, kind, category));
      File temp = new File(dir, file.getName() + ".tmp");
      try (OutputStream out = new FileOutputStream(temp)) {
        out.write(bytes);
      }
      if (!temp.renameTo(file)) {
        temp.delete();
        return;
      }
      prune();
    } catch (Exception ignored) {
      // Cache is an optimisation; never fail a catalogue load over it.
    }
  }

  private void prune() {
    File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
    if (files == null) return;
    long total = 0;
    for (File f : files) total += f.length();
    if (total <= MAX_TOTAL_BYTES) return;
    Arrays.sort(files, Comparator.comparingLong(File::lastModified));
    for (File f : files) {
      if (total <= MAX_TOTAL_BYTES) break;
      total -= f.length();
      f.delete();
    }
  }
}
