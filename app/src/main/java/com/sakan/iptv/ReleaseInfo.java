package com.sakan.iptv;

import java.net.URI;
import org.json.*;

/** Public GitHub release metadata; never accepts an access token. */
final class ReleaseInfo {
  final int versionCode;
  final String versionName, apkName, sha256, url;
  final long bytes;

  private ReleaseInfo(int code, String version, String name, String sha, String link, long size) {
    versionCode = code;
    versionName = version;
    apkName = name;
    sha256 = sha;
    url = link;
    bytes = size;
  }

  static String repository(String raw) {
    String r = raw.trim();
    if (!r.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}")
        || r.endsWith("/.")
        || r.endsWith("/.."))
      throw new IllegalArgumentException("Use owner/repository, without a URL or token");
    return r;
  }

  static String trustedAsset(String value, String repo) throws Exception {
    URI u = new URI(value);
    String prefix = "/" + repository(repo) + "/releases/download/";
    if (!"https".equals(u.getScheme())
        || !"github.com".equalsIgnoreCase(u.getHost())
        || u.getUserInfo() != null
        || u.getPort() != -1
        || u.getFragment() != null
        || !u.getPath()
            .toLowerCase(java.util.Locale.ROOT)
            .startsWith(prefix.toLowerCase(java.util.Locale.ROOT))
        || u.getPath().contains("/../"))
      throw new Exception("Release asset must belong to the configured GitHub repository");
    return value;
  }

  static JSONArray assets(JSONObject release) throws Exception {
    if (release.optBoolean("draft") || release.optBoolean("prerelease"))
      throw new Exception("Only stable published releases are supported");
    return release.getJSONArray("assets");
  }

  /**
   * Latest-release manifest served as a plain download. This deliberately avoids
   * api.github.com: unauthenticated API checks are rate-limited per network, and
   * when that limit is hit the automatic check used to fail silently, so a TV
   * could sit on an old version with no update prompt at all.
   */
  static String latestManifestUrl(String repo) {
    return "https://github.com/" + repository(repo) + "/releases/latest/download/update.json";
  }

  /**
   * Builds the update from the directly fetched manifest. {@code fetchedFrom} is
   * the github.com hop of GitHub's redirect chain, which names the concrete tag;
   * the APK URL is derived from that same tag directory so the manifest and the
   * APK always belong to the same release, even if a newer one is published
   * between the check and the download.
   */
  static ReleaseInfo parseDirect(JSONObject manifest, String repo, String fetchedFrom)
      throws Exception {
    String manifestUrl = trustedAsset(fetchedFrom, repo);
    if (!manifestUrl.endsWith("/update.json"))
      throw new Exception("Update manifest must be the release update.json asset");
    Manifest m = manifest(manifest);
    String apkUrl =
        trustedAsset(
            manifestUrl.substring(0, manifestUrl.length() - "update.json".length()) + m.name,
            repo);
    return new ReleaseInfo(m.code, m.version, m.name, m.sha, apkUrl, m.size);
  }

  private static final class Manifest {
    final int code;
    final String version, name, sha;
    final long size;

    Manifest(int code, String version, String name, String sha, long size) {
      this.code = code;
      this.version = version;
      this.name = name;
      this.sha = sha;
      this.size = size;
    }
  }

  private static Manifest manifest(JSONObject manifest) throws Exception {
    if (!"com.sakan.iptv".equals(manifest.getString("packageName")))
      throw new Exception("Update package mismatch");
    int code = manifest.getInt("versionCode");
    String version = manifest.getString("versionName"),
        name = manifest.getString("apkFileName"),
        sha = manifest.getString("sha256");
    long size = manifest.getLong("sizeBytes");
    if (code <= 0
        || version.isEmpty()
        || !name.matches("[A-Za-z0-9_.-]+\\.apk")
        || !sha.matches("[0-9a-fA-F]{64}")
        || size < 1
        || size > 50L * 1024 * 1024) throw new Exception("Invalid update manifest");
    return new Manifest(code, version, name, sha.toLowerCase(java.util.Locale.ROOT), size);
  }

  static String manifestUrl(JSONObject release, String repo) throws Exception {
    JSONArray list = assets(release);
    for (int i = 0; i < list.length(); i++) {
      JSONObject a = list.getJSONObject(i);
      if (a.optString("name").equals("update.json"))
        return trustedAsset(a.getString("browser_download_url"), repo);
    }
    throw new Exception("The latest release has no update.json manifest");
  }

  static ReleaseInfo parse(JSONObject manifest, JSONObject release, String repo) throws Exception {
    Manifest m = manifest(manifest);
    JSONArray list = assets(release);
    for (int i = 0; i < list.length(); i++) {
      JSONObject a = list.getJSONObject(i);
      if (m.name.equals(a.optString("name"))) {
        long advertised = a.optLong("size", m.size);
        if (advertised != m.size) throw new Exception("Update size mismatch");
        return new ReleaseInfo(
            m.code,
            m.version,
            m.name,
            m.sha,
            trustedAsset(a.getString("browser_download_url"), repo),
            m.size);
      }
    }
    throw new Exception("The APK named in the manifest is missing from the release");
  }
}
