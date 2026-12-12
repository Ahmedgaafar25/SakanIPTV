package com.sakan.iptv;

import java.util.Locale;

/** Pure helpers for mobile downloads: filenames, extensions and status mapping. */
public final class DownloadNames {
  private DownloadNames() {}

  /** HLS/DASH playlists are not single downloadable files. */
  public static boolean downloadable(String url) {
    if (url == null) return false;
    String s = url.toLowerCase(Locale.ROOT);
    if (!s.startsWith("http://") && !s.startsWith("https://")) return false;
    String path = s.split("[?#]", 2)[0];
    return !path.endsWith(".m3u8") && !path.endsWith(".mpd") && !path.endsWith(".m3u");
  }

  /** Extension from the stream URL path, else the container extension, else mp4. */
  public static String extension(String url, String fallback) {
    if (url != null) {
      String path = url.split("[?#]", 2)[0];
      int slash = path.lastIndexOf('/');
      int dot = path.lastIndexOf('.');
      if (dot > slash && dot < path.length() - 1) {
        String ext = Provider.mediaExtension(path.substring(dot + 1));
        // mediaExtension defaults unknown values to mp4; only trust known ones.
        String raw = path.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (ext.equals(raw)) return ext;
      }
    }
    return Provider.mediaExtension(fallback == null ? "" : fallback);
  }

  static String sanitize(String raw) {
    if (raw == null) return "";
    String s =
        raw.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ")
            .replaceAll("\\s+", " ")
            .trim()
            .replaceAll("^\\.+|\\.+$", "")
            .trim();
    if (s.length() > 90) s = s.substring(0, 90).trim();
    return s;
  }

  /** "Title.ext" for movies, "Series S01E02 - Episode.ext" for episodes. */
  public static String fileName(
      String title, String parent, int season, int episode, String url, String fallbackExt) {
    String name = sanitize(title);
    String show = sanitize(parent);
    String base;
    if (!show.isEmpty() && (season > 0 || episode > 0)) {
      String tag =
          String.format(
              Locale.ROOT, "S%02dE%02d", Math.max(1, season), Math.max(1, episode));
      // Episode titles often repeat the Sxx marker; drop a leading one.
      String clean = name.replaceFirst("(?i)^S\\d+\\s*[·\\-:]\\s*", "").trim();
      base = show + " " + tag + (clean.isEmpty() ? "" : " - " + clean);
    } else {
      base = name.isEmpty() ? show : name;
    }
    if (base.isEmpty()) base = "SakanIPTV";
    return base + "." + extension(url, fallbackExt);
  }

  /** Maps DownloadManager status constants to stable UI states. */
  public static String state(int status) {
    switch (status) {
      case 1: // STATUS_PENDING
        return "pending";
      case 2: // STATUS_RUNNING
        return "running";
      case 4: // STATUS_PAUSED
        return "paused";
      case 8: // STATUS_SUCCESSFUL
        return "done";
      case 16: // STATUS_FAILED
        return "failed";
      default:
        return "unknown";
    }
  }

  public static int percent(long downloaded, long total) {
    if (total <= 0 || downloaded < 0) return -1;
    return (int) Math.min(100, downloaded * 100 / total);
  }
}
