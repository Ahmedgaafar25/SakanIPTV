package com.sakan.iptv;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.*;

public final class Provider {
  public static class Item {
    public String id, name, category, cmd, ext, cover = "", rating = "", imdbRating = "", plot = "", direct = "";
    public String parentId = "";
    public String parentCover = "";
    public String url = "";
    public String epgId = "";
    public long durationSeconds = 0;
    boolean playbackResolved = false;
    public boolean folder, archive = false, censored = false;
    public int archiveDays = 0;
    public int season = 0;
    public int episodeNumber = 0;
    public String seriesNumbers = "";
    public String year = "", genre = "", cast = "", director = "", duration = "", parent = "";
    public String backdrop = "";
    /** Extra categories this item belongs to (Xtream category_ids), beyond {@link #category}. */
    public final List<String> categories = new ArrayList<>();

    JSONObject json(String kind, boolean favorite) throws Exception {
      return new JSONObject()
          .put("id", id)
          .put("uid", (folder ? "folder:" : "item:") + id)
          .put("name", name)
          .put("category", category)
          .put("categories", new JSONArray(categories))
          .put("cover", cover)
          .put("rating", rating)
          .put("imdbRating", imdbRating)
          .put("plot", plot)
          .put("folder", folder)
          .put("kind", kind)
          .put("favorite", favorite)
          .put("ext", ext)
          .put("archive", archive)
          .put("archiveDays", archiveDays)
          .put("year", year)
          .put("genre", genre)
          .put("cast", cast)
          .put("director", director)
          .put("duration", duration)
          .put("backdrop", backdrop)
          .put("parent", parent)
          .put("parentId", parentId)
          .put("parentCover", parentCover)
          .put("durationSeconds", durationSeconds)
          .put("url", url)
          .put("epgId", epgId)
          .put("season", season)
          .put("episodeNumber", episodeNumber)
          .put("seriesNumbers", seriesNumbers);
    }

    /** Full-fidelity form for the on-disk catalogue cache (includes cmd). */
    JSONObject cacheJson(String kind) throws Exception {
      JSONObject j = json(kind, false);
      j.put("cmd", cmd).put("direct", direct).put("censored", censored);
      return j;
    }

    Item(String i, String n, String c, String u, String e, boolean f) {
      id = i;
      name = n;
      category = c;
      cmd = u;
      ext = mediaExtension(e);
      folder = f;
    }
  }

  static String mediaExtension(String raw) {
    String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    if (value.startsWith(".")) value = value.substring(1);
    return Arrays.asList(
                "mp4", "mkv", "ts", "m3u8", "mpd", "avi", "mov", "webm", "m4v", "mpg", "mpeg",
                "wmv", "flv", "3gp")
            .contains(value)
        ? value
        : "mp4";
  }

  private static String value(JSONObject object, String key, String fallback) {
    String result = object.optString(key, "").trim();
    return result.isEmpty() || result.equalsIgnoreCase("null") ? fallback : result;
  }

  /** Normalises a rating to one decimal in (0,10]; "" when absent/invalid/zero. */
  static String cleanRating(String raw) {
    if (raw == null) return "";
    try {
      double v = Double.parseDouble(raw.trim().replace(",", "."));
      if (!(v > 0) || v > 10) return "";
      return String.format(Locale.ROOT, "%.1f", v);
    } catch (Exception e) {
      return "";
    }
  }

  /**
   * Splits IMDb from generic ratings: only rating_imdb/imdb_rating/imdb may be
   * labelled IMDb; Kinopoisk/plain rating stay generic (never relabelled).
   */
  static void applyRatings(Item item, JSONObject j) {
    String imdb =
        cleanRating(
            value(j, "rating_imdb", value(j, "imdb_rating", value(j, "imdb", ""))));
    if (!imdb.isEmpty()) item.imdbRating = imdb;
    String generic =
        cleanRating(
            value(
                j,
                "rating_kinopoisk",
                value(j, "rating", value(j, "rating_5based", ""))));
    if (!generic.isEmpty()) item.rating = generic;
  }

  public final JSONObject profile;
  public final boolean macMode;
  public final boolean m3uMode;
  public final String mode;
  public final String base;
  public final String playlistFile;
  /** App-private dir holding copied local M3U files; set by MainActivity. */
  public static volatile java.io.File playlistDir;
  private M3uPlaylist playlist;
  private XmltvGuide guide;
  private boolean guideLoaded = false;
  volatile SubscriptionExpiry expiry = SubscriptionExpiry.unknown();
  private volatile String lastTariffPlanId = "";
  private volatile String lastProfileId = "";
  private volatile Object lastHandshake;
  private volatile String endpoint = "", token = "";
  /** When the current MAC token was issued; drives stale-session refresh. */
  private volatile long tokenIssuedAt = 0;
  private final LinkCache linkCache = new LinkCache();
  private final ThreadLocal<String> stage = new ThreadLocal<>();
  private java.util.TimeZone serverZone = java.util.TimeZone.getDefault();
  private final Set<String> allowedFormats = new HashSet<>();
  public static final String UA =
      "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG250 stbapp"
          + " ver: 4 rev: 2721 Safari/533.3";

  public Provider(JSONObject p) throws Exception {
    profile = p;
    mode = p.optString("mode", "XTREAM");
    macMode = mode.equals("MAC");
    m3uMode = mode.equals("M3U");
    playlistFile = m3uMode ? p.optString("playlistFile", "").trim() : "";
    base =
        m3uMode
            ? (playlistFile.isEmpty() ? normalizePlaylistUrl(p.getString("url")) : "")
            : normalize(p.getString("url"));
  }

  static final class LoginFailure extends IOException {
    final String field;

    LoginFailure(String field, String message) {
      super(message);
      this.field = field;
    }
  }

  static final class HttpFailure extends IOException {
    final int status;
    final String stage;

    HttpFailure(int value, String operation) {
      super(ConnectionDiagnostics.http(value) + " · HTTP " + value + " · " + operation);
      status = value;
      stage = operation;
    }
  }

  static List<String> portalEndpoints(String base) throws Exception {
    LinkedHashSet<String> paths = new LinkedHashSet<>();
    String r = base;
    if (r.endsWith(".php")) {
      paths.add(r);
      if (r.endsWith("/server/load.php"))
        r = r.substring(0, r.length() - "/server/load.php".length());
      else if (r.endsWith("/portal.php")) r = r.substring(0, r.length() - "/portal.php".length());
      else return new ArrayList<>(paths);
    }
    r = r.replaceAll("/c(?:/index\\.html?)?$", "");
    paths.add(r + "/server/load.php");
    paths.add(r + "/portal.php");
    if (new URI(r).getPath().isEmpty()) {
      paths.add(r + "/stalker_portal/server/load.php");
      paths.add(r + "/stalker_portal/portal.php");
    }
    return new ArrayList<>(paths);
  }

  public static String normalize(String raw) throws Exception {
    String s = raw.trim();
    if (!s.matches("(?i)^https?://.*")) s = "http://" + s;
    URI u = new URI(s);
    if (u.getHost() == null
        || u.getUserInfo() != null
        || u.getQuery() != null
        || u.getFragment() != null)
      throw new Exception("أدخل رابط سيرفر صحيح بدون بيانات دخول أو استعلام");
    if (!u.getScheme().equalsIgnoreCase("http") && !u.getScheme().equalsIgnoreCase("https"))
      throw new Exception("رابط غير مدعوم");
    return s.replaceAll("/+$", "");
  }

  /** Playlist/EPG URLs legitimately carry query strings (tokens, username/password). */
  public static String normalizePlaylistUrl(String raw) throws Exception {
    String s = raw == null ? "" : raw.trim();
    if (s.isEmpty()) throw new Exception("أدخل رابط قائمة M3U صحيح");
    if (!s.matches("(?i)^https?://.*")) s = "http://" + s;
    URI u = new URI(s);
    if (u.getHost() == null || u.getUserInfo() != null)
      throw new Exception("أدخل رابط قائمة M3U صحيح بدون بيانات دخول مدمجة");
    if (!u.getScheme().equalsIgnoreCase("http") && !u.getScheme().equalsIgnoreCase("https"))
      throw new Exception("رابط غير مدعوم");
    return s;
  }

  static String enc(String s) {
    try {
      return URLEncoder.encode(s, "UTF-8");
    } catch (Exception e) {
      return "";
    }
  }

  String root() {
    return base.replaceAll("/(player_api\\.php|get\\.php)$", "");
  }

  String xc(String action, String extra) {
    return root()
        + "/player_api.php?username="
        + enc(profile.optString("user"))
        + "&password="
        + enc(profile.optString("pass"))
        + (action.isEmpty() ? "" : "&action=" + action)
        + extra;
  }

  Map<String, String> headers() {
    Map<String, String> h = new HashMap<>();
    h.put("User-Agent", macMode ? UA : profile.optString("agent", "VLC/3.0.21 LibVLC/3.0.21"));
    if (macMode) {
      h.put(
          "Cookie",
          // MAG boxes send the MAC plain (colons unencoded); some
          // portals key account_info lookups off the raw cookie value.
          "mac="
              + profile.optString("mac").toUpperCase(Locale.ROOT)
              + "; stb_lang=en; timezone=Asia%2FDubai");
      h.put("X-User-Agent", "Model: MAG250; Link: Ethernet");
      if (!token.isEmpty()) h.put("Authorization", "Bearer " + token);
      h.put("Referer", endpoint.replaceAll("/(server/load|portal)\\.php$", "") + "/c/");
    }
    return h;
  }

  /** Catalogue payloads can be huge/slow to generate server-side: a 20s read
   * timeout killed large Xtream categories ("AR | DISNEY+ KIDS DUBB") before
   * the first byte arrived. Catalogue requests get a longer budget. */
  static final int CATALOG_CONNECT_TIMEOUT_MS = 15000;
  static final int CATALOG_READ_TIMEOUT_MS = 60000;

  /** MAC portal session calls (handshake, get_profile, create_link) used the
   * 12s connect / 20s read defaults, and a slow portal answering create_link
   * after that surfaced as "failed to connect … after 12000ms" at playback
   * start. Session calls get a longer budget plus automatic retries below. */
  static final int SESSION_CONNECT_TIMEOUT_MS = 20000;
  static final int SESSION_READ_TIMEOUT_MS = 30000;

  /** create_link attempts: the initial try plus two automatic retries. */
  static final int CREATE_LINK_MAX_ATTEMPTS = 3;
  static final long CREATE_LINK_RETRY_DELAY_MS = 1000;
  /** A MAC token older than this is refreshed before a create_link retry. */
  static final long SESSION_STALE_MS = 10 * 60 * 1000L;

  static boolean sessionStale(long issuedAt, long now) {
    return issuedAt <= 0 || now - issuedAt >= SESSION_STALE_MS;
  }

  static boolean authFailure(Throwable error) {
    for (Throwable e = error; e != null; e = e.getCause()) {
      if (e instanceof HttpFailure) {
        int status = ((HttpFailure) e).status;
        if (status == 401 || status == 403) return true;
      }
      if (e.getCause() == e) break;
    }
    return false;
  }

  /** User-facing create_link failure: never raw socket text (host/port). */
  static String createLinkFailureMessage(Exception failure) {
    if (failure != null && (CatalogRetry.retryable(failure) || authFailure(failure)))
      return "السيرفر لا يرد حاليًا. تعذر تجهيز البث، جرّب مرة أخرى بعد قليل.";
    return "البوابة لم ترجع رابط تشغيل صالحًا لهذا العنصر. جرّب إعادة المحاولة أو عنصرًا آخر.";
  }

  Object request(String url) throws Exception {
    return request(url, 12000, 20000);
  }

  Object requestCatalog(String url) throws Exception {
    return request(url, CATALOG_CONNECT_TIMEOUT_MS, CATALOG_READ_TIMEOUT_MS);
  }

  Object request(String url, int connectTimeoutMs, int readTimeoutMs) throws Exception {
    URL current = new URL(url);
    Map<String, String> h = headers();
    for (int redirects = 0; redirects < 6; redirects++) {
      HttpURLConnection c = (HttpURLConnection) current.openConnection();
      c.setUseCaches(false);
      c.setRequestProperty("Cache-Control", "no-cache");
      c.setConnectTimeout(connectTimeoutMs);
      c.setReadTimeout(readTimeoutMs);
      c.setInstanceFollowRedirects(false);
      c.setRequestProperty("Accept", "application/json");
      for (Map.Entry<String, String> e : h.entrySet())
        c.setRequestProperty(e.getKey(), e.getValue());
      try {
        int status = c.getResponseCode();
        if (status >= 300 && status < 400) {
          String location = c.getHeaderField("Location");
          if (location == null) throw new Exception("تحويل غير صالح");
          URL next = new URL(current, location);
          if (!Arrays.asList("http", "https").contains(next.getProtocol()))
            throw new Exception("تحويل غير مدعوم");
          if (current.getProtocol().equals("https") && next.getProtocol().equals("http"))
            throw new Exception("السيرفر يحاول تحويل اتصال آمن إلى غير آمن");
          if (!current.getAuthority().equalsIgnoreCase(next.getAuthority())) {
            h.remove("Authorization");
            h.remove("Cookie");
          }
          current = next;
          continue;
        }
        if (status != 200) throw new HttpFailure(status, macMode ? "MAC / " + stage.get() : "Xtream API");
        try (InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream()) {
          byte[] b = new byte[8192];
          int n;
          while ((n = in.read(b)) != -1) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            out.write(b, 0, n);
            if (out.size() > 32 * 1024 * 1024)
              throw new Exception("قائمة السيرفر أكبر من الحد المدعوم");
          }
          return new JSONTokener(out.toString("UTF-8").replace("\uFEFF", "")).nextValue();
        }
      } finally {
        c.disconnect();
      }
    }
    throw new Exception("تحويلات كثيرة من السيرفر");
  }

  Object portal(String type, String action, String extra) throws Exception {
    return portalAt(endpoint, type, action, extra);
  }

  Object portalCatalog(String type, String action, String extra) throws Exception {
    stage.set(action);
    Object o =
        requestCatalog(
            endpoint + "?type=" + type + "&action=" + action + "&JsHttpRequest=1-xml" + extra);
    if (!(o instanceof JSONObject)) throw new Exception("رد البوابة غير صالح");
    return unwrapPortal((JSONObject) o);
  }

  Object portalAt(String base, String type, String action, String extra) throws Exception {
    stage.set(action);
    Object o =
        request(
            base + "?type=" + type + "&action=" + action + "&JsHttpRequest=1-xml" + extra,
            SESSION_CONNECT_TIMEOUT_MS,
            SESSION_READ_TIMEOUT_MS);
    if (!(o instanceof JSONObject)) throw new Exception("رد البوابة غير صالح");
    return unwrapPortal((JSONObject) o);
  }

  /**
   * Portal payloads normally ride under "js", but some Ministra builds
   * wrap account replies in "data"/"result" or double-encode the block
   * as a JSON string — reading only "js" silently yielded nothing.
   */
  static Object unwrapPortal(JSONObject o) {
    for (String key : new String[] {"js", "data", "result"}) {
      if (!o.has(key)) continue;
      Object value = o.opt(key);
      if (value == null || value == JSONObject.NULL) continue;
      if (value instanceof String) {
        String text = ((String) value).trim();
        if (text.startsWith("{") || text.startsWith("["))
          try {
            return new JSONTokener(text).nextValue();
          } catch (Exception ignored) {
            return value;
          }
      }
      return value;
    }
    return o.opt("js");
  }

  /** Opens a text resource (playlist/XMLTV) with the same redirect policy as request(). */
  private InputStream openText(String url) throws Exception {
    URL current = new URL(url);
    Map<String, String> h = headers();
    for (int redirects = 0; redirects < 6; redirects++) {
      HttpURLConnection c = (HttpURLConnection) current.openConnection();
      c.setUseCaches(false);
      c.setRequestProperty("Cache-Control", "no-cache");
      c.setConnectTimeout(CATALOG_CONNECT_TIMEOUT_MS);
      c.setReadTimeout(CATALOG_READ_TIMEOUT_MS);
      c.setInstanceFollowRedirects(false);
      c.setRequestProperty("Accept", "text/plain,application/xml,text/xml,*/*");
      c.setRequestProperty("Accept-Encoding", "gzip");
      for (Map.Entry<String, String> e : h.entrySet())
        c.setRequestProperty(e.getKey(), e.getValue());
      int status = c.getResponseCode();
      if (status >= 300 && status < 400) {
        String location = c.getHeaderField("Location");
        c.disconnect();
        if (location == null) throw new Exception("تحويل غير صالح");
        URL next = new URL(current, location);
        if (!Arrays.asList("http", "https").contains(next.getProtocol()))
          throw new Exception("تحويل غير مدعوم");
        if (current.getProtocol().equals("https") && next.getProtocol().equals("http"))
          throw new Exception("السيرفر يحاول تحويل اتصال آمن إلى غير آمن");
        if (!current.getAuthority().equalsIgnoreCase(next.getAuthority())) {
          h.remove("Authorization");
          h.remove("Cookie");
        }
        current = next;
        continue;
      }
      if (status != 200) {
        c.disconnect();
        throw new HttpFailure(status, "M3U");
      }
      InputStream in = c.getInputStream();
      String encoding = c.getContentEncoding();
      if ((encoding != null && encoding.toLowerCase(Locale.ROOT).contains("gzip"))
          || current.getPath().toLowerCase(Locale.ROOT).endsWith(".gz"))
        in = new java.util.zip.GZIPInputStream(in);
      final HttpURLConnection connection = c;
      return new java.io.FilterInputStream(in) {
        @Override
        public void close() throws IOException {
          super.close();
          connection.disconnect();
        }
      };
    }
    throw new Exception("تحويلات كثيرة من السيرفر");
  }

  private BufferedReader textReader(String url, long maxBytes) throws Exception {
    InputStream in = openText(url);
    InputStream bounded =
        new java.io.FilterInputStream(in) {
          long total = 0;

          @Override
          public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) {
              total += n;
              if (total > maxBytes) throw new IOException("الملف أكبر من الحد المدعوم");
            }
            return n;
          }
        };
    return new BufferedReader(new InputStreamReader(bounded, StandardCharsets.UTF_8));
  }

  synchronized M3uPlaylist loadPlaylist() throws Exception {
    if (playlist != null) return playlist;
    if (!playlistFile.isEmpty()) {
      // Local file copied into app-private storage when it was picked, so
      // the subscription survives the original file being moved/deleted.
      java.io.File dir = playlistDir;
      java.io.File file =
          dir == null ? null : new java.io.File(dir, new java.io.File(playlistFile).getName());
      if (file == null || !file.isFile())
        throw new Exception("ملف قائمة M3U غير موجود على الجهاز. اختر الملف مرة أخرى من تعديل الحساب.");
      try (BufferedReader reader =
          new BufferedReader(
              new InputStreamReader(
                  bounded(new java.io.FileInputStream(file), 64L * 1024 * 1024),
                  StandardCharsets.UTF_8))) {
        playlist = M3uPlaylist.parse(reader);
      }
      return playlist;
    }
    try (BufferedReader reader = textReader(base, 64L * 1024 * 1024)) {
      playlist = M3uPlaylist.parse(reader);
    }
    return playlist;
  }

  private static InputStream bounded(InputStream in, long maxBytes) {
    return new java.io.FilterInputStream(in) {
      long total = 0;

      @Override
      public int read(byte[] b, int off, int len) throws IOException {
        int n = super.read(b, off, len);
        if (n > 0) {
          total += n;
          if (total > maxBytes) throw new IOException("الملف أكبر من الحد المدعوم");
        }
        return n;
      }
    };
  }

  synchronized XmltvGuide loadGuide() throws Exception {
    if (guideLoaded) return guide;
    guideLoaded = true;
    String epg = profile.optString("epg", "").trim();
    if (epg.isEmpty() && playlist != null) epg = playlist.epgUrl;
    if (epg.isEmpty()) {
      guide = new XmltvGuide();
      return guide;
    }
    try (BufferedReader reader = textReader(normalizePlaylistUrl(epg), 96L * 1024 * 1024)) {
      guide = XmltvGuide.parse(reader, System.currentTimeMillis() / 1000);
    }
    return guide;
  }

  public void login() throws Exception {
    if (m3uMode) {
      try {
        loadPlaylist();
      } catch (Exception e) {
        throw new LoginFailure(
            "url",
            (playlistFile.isEmpty()
                    ? "تعذر تحميل قائمة M3U من هذا الرابط. راجع الرابط وصلاحية الاشتراك. "
                    : "تعذر قراءة ملف قائمة M3U من الجهاز. ")
                + (e.getMessage() == null ? "" : e.getMessage()));
      }
      if (playlist.entries.isEmpty())
        throw new LoginFailure("url", "القائمة فارغة أو ليست قائمة M3U صالحة");
      expiry = SubscriptionExpiry.unknown();
      return;
    }
    if (!macMode) {
      Object o;
      try {
        o = request(xc("", ""));
      } catch (HttpFailure e) {
        if (e.status == 401 || e.status == 403)
          throw new LoginFailure(
              "credentials", "رفض السيرفر تسجيل الدخول. راجع الهوست واسم المستخدم وكلمة المرور.");
        throw new LoginFailure(
            "url", "تعذر الوصول إلى خدمة Xtream على هذا الرابط. راجع الهوست والمنفذ.");
      } catch (org.json.JSONException e) {
        throw new LoginFailure(
            "url", "السيرفر لم يرجع بيانات Xtream صالحة. راجع رابط السيرفر والمنفذ.");
      }
      if (!(o instanceof JSONObject))
        throw new LoginFailure(
            "url", "السيرفر لم يرجع بيانات Xtream صالحة. راجع رابط السيرفر والمنفذ.");
      JSONObject user = ((JSONObject) o).optJSONObject("user_info");
      if (user == null || !user.has("auth"))
        throw new LoginFailure(
            "url", "رد السيرفر لا يحتوي على بيانات دخول Xtream. راجع الهوست والمنفذ.");
      if (user.optInt("auth", 0) != 1)
        throw new LoginFailure("credentials", "اسم المستخدم أو كلمة المرور غير صحيحة");
      JSONObject server = ((JSONObject) o).optJSONObject("server_info");
      if (server != null && !server.optString("timezone").isEmpty())
        serverZone = java.util.TimeZone.getTimeZone(server.optString("timezone"));
      JSONArray formats = user.optJSONArray("allowed_output_formats");
      if (formats != null)
        for (int i = 0; i < formats.length(); i++) allowedFormats.add(formats.optString(i));
      expiry = SubscriptionExpiry.parse(user, true, serverZone);
      String status = user.optString("status", "Active");
      if (!status.equalsIgnoreCase("Active"))
        throw new LoginFailure(
            "subscription",
            status.equalsIgnoreCase("Expired")
                ? "انتهى الاشتراك. يرجى التجديد لدى المزود."
                : "الاشتراك غير نشط أو موقوف لدى المزود.");
      return;
    }
    if (!profile.optString("mac").matches("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}"))
      throw new LoginFailure("mac", "عنوان MAC غير صحيح");
    List<String> paths = portalEndpoints(base);
    Exception last = null;
    for (String p : paths) {
      endpoint = p;
      token = "";
      tokenIssuedAt = 0;
      try {
        Object o = portal("stb", "handshake", "&token=");
        lastHandshake = o;
        token = o instanceof JSONObject ? value((JSONObject) o, "token", "") : "";
        if (token.isEmpty()) throw new Exception("البوابة لم ترجع رمز دخول");
        tokenIssuedAt = System.currentTimeMillis();
        // Some portals already carry the expiry on the handshake reply.
        SubscriptionExpiry handshakeExpiry = SubscriptionExpiry.parseAny(o, false, serverZone);
        if (!handshakeExpiry.status.equals("unknown")) expiry = handshakeExpiry;
        break;
      } catch (Exception e) {
        last = e;
      }
    }
    if (token.isEmpty())
      throw new Exception(
          "تعذر تسجيل MAC. راجع رابط البوابة وتفعيل اشتراكك. "
              + (last == null ? "" : last.getMessage()));
    Object info = portal("stb", "get_profile", profileExtra());
    if (!(info instanceof JSONObject) || ((JSONObject) info).length() == 0)
      throw new LoginFailure(
          "portal", "البوابة لم تؤكد صلاحية الحساب. راجع رابط البوابة وعنوان MAC.");
    if (((JSONObject) info).has("auth") && ((JSONObject) info).optInt("auth", 0) != 1)
      throw new LoginFailure("portal", "البوابة رفضت الحساب. راجع عنوان MAC وتفعيل الاشتراك.");
    if (((JSONObject) info).has("error")
        && !((JSONObject) info).optString("error").matches("(?i)0|false|"))
      throw new LoginFailure("portal", "البوابة رفضت الحساب. راجع عنوان MAC وتفعيل الاشتراك.");
    SubscriptionExpiry profileExpiry = SubscriptionExpiry.parseAny(info, false, serverZone);
    if (!profileExpiry.status.equals("unknown")) expiry = profileExpiry;
    if (info instanceof JSONObject && ((JSONObject) info).optInt("blocked", 0) == 1)
      throw new LoginFailure("subscription", "هذا الاشتراك موقوف لدى المزود");
  }

  private String profileExtra() {
    // Full MAG250 get_profile parameter set: some portals only include
    // expire_billing_date/tariff fields when ver/num_banks are present.
    return "&hd=1&ver="
        + enc(
            "ImageDescription: 0.2.18-r23-250; ImageDate: Fri Jan 15 15:20:44 EET 2016;"
                + " PORTAL version: 5.6.1; API Version: JS API version: 343;"
                + " STB API version: 134; Player Engine version: 0x566")
        + "&num_banks=2&stb_type=MAG250&client_type=STB&image_version=218&video_out=hdmi"
        + "&hw_version=1.7-BD-00&not_valid_token=0"
        + "&auth_second_step=1&sn="
        + enc(profile.optString("serial"))
        + "&device_id="
        + enc(profile.optString("device"))
        + "&device_id2="
        + enc(profile.optString("device"));
  }

  public void refreshSubscription() throws Exception {
    if (m3uMode) return;
    if (!macMode) {
      Object response = request(xc("", ""));
      if (!(response instanceof JSONObject)) return;
      JSONObject data = ((JSONObject) response).optJSONObject("user_info");
      if (data == null || data.optInt("auth", 0) != 1) return;
      SubscriptionExpiry value = SubscriptionExpiry.parse(data, true, serverZone);
      if (!value.status.equals("unknown")) expiry = value;
      return;
    }
    walkMacExpiry(false);
  }

  private String[][] macExpiryAttempts() {
    // get_profile first: it is the endpoint that actually carries
    // tariff_expired_date/expire_billing_date on real portals (the
    // diagnostics walk proved get_main_info returns only mac/phone
    // there), so Home gets the date in one round trip instead of
    // waiting behind account_info timeouts.
    return new String[][] {
      {"stb", "get_profile", profileExtra()},
      {"account_info", "get_main_info", ""},
      {"account_info", "get_account_info", ""},
      {"tariff", "get_tariff_plan", ""},
      {"tariff", "get_tariff_plans", ""},
      {"stb", "get_subscription", ""},
      {"subscription", "get_subscription", ""},
      {"account_info", "get_subscription", ""},
      {"stb", "get_main_info", ""},
      {"stb", "get_account_info", ""},
      {"account_info", "get_billing_info", ""},
      {"billing", "get_billing_info", ""},
      {"stb", "get_modules", ""},
      {"account_info", "get_profile", profileExtra()}
    };
  }

  /**
   * MAC portals disagree on where the expiry lives; other players show
   * it for portals where get_main_info alone gave us nothing. Walk the
   * known account endpoints (bounded, stop at the first real answer).
   * If every attempt comes back empty, refresh the token once and
   * retry the two canonical endpoints, then try the sibling portal
   * path (server/load.php vs portal.php — account modules sometimes
   * exist on only one of them). When {@code collect} is set, returns
   * a keys-only diagnostics object (field names, never values).
   */
  private JSONObject walkMacExpiry(boolean collect) {
    JSONArray report = new JSONArray();
    if (collect && lastHandshake != null) {
      // Diagnostics v3: handshake reply field names + date-like values
      // (never the token itself — it is not a date/id field).
      try {
        report.put(
            new JSONObject()
                .put("endpoint", "stb/handshake (captured)")
                .put("ok", true)
                .put("fields", new JSONArray(SubscriptionExpiry.fieldNames(lastHandshake)))
                .put(
                    "expiryFields",
                    new JSONArray(
                        SubscriptionExpiry.expiryFieldShapes(lastHandshake, serverZone)))
                .put("expiryFieldFound", SubscriptionExpiry.hasExpiryField(lastHandshake)));
      } catch (Exception ignored) {
      }
      SubscriptionExpiry hs = SubscriptionExpiry.parseAny(lastHandshake, false, serverZone);
      if (!hs.status.equals("unknown") && expiry.status.equals("unknown")) expiry = hs;
    }
    for (String[] attempt : macExpiryAttempts()) {
      if (tryExpiryEndpoint(endpoint, attempt, "", collect ? report : null)) break;
    }
    if (expiry.status.equals("unknown") && !lastTariffPlanId.isEmpty()) {
      // The profile names the tariff plan but carries a zero/null
      // expiry; the plan record itself may carry the end date.
      String[][] byPlan = {
        {"tariff", "get_tariff_plan", "&tariff_plan_id=" + enc(lastTariffPlanId)},
        {"tariff", "get_tariff_plan", "&id=" + enc(lastTariffPlanId)},
        {"tariff", "get_tariff_plans", "&tariff_plan_id=" + enc(lastTariffPlanId)}
      };
      for (String[] attempt : byPlan) {
        if (tryExpiryEndpoint(endpoint, attempt, " (by tariff_plan_id)",
            collect ? report : null)) break;
      }
    }
    if (expiry.status.equals("unknown") && !lastProfileId.isEmpty()) {
      String[][] byId = {
        {"account_info", "get_main_info", "&id=" + enc(lastProfileId)},
        {"account_info", "get_account_info", "&id=" + enc(lastProfileId)}
      };
      for (String[] attempt : byId) {
        if (tryExpiryEndpoint(endpoint, attempt, " (by profile id)",
            collect ? report : null)) break;
      }
    }
    if (expiry.status.equals("unknown")) {
      forceRehandshake();
      String[][] retry = {
        {"stb", "get_profile", profileExtra()},
        {"account_info", "get_main_info", ""}
      };
      for (String[] attempt : retry) {
        if (tryExpiryEndpoint(endpoint, attempt, " (after re-handshake)",
            collect ? report : null)) break;
      }
    }
    if (expiry.status.equals("unknown")) {
      String sibling =
          endpoint.endsWith("/portal.php")
              ? endpoint.replaceAll("/portal\\.php$", "/server/load.php")
              : endpoint.endsWith("/server/load.php")
                  ? endpoint.replaceAll("/server/load\\.php$", "/portal.php")
                  : "";
      if (!sibling.isEmpty() && !sibling.equals(endpoint)) {
        String[][] retry = {
          {"stb", "get_profile", profileExtra()},
          {"account_info", "get_main_info", ""}
        };
        for (String[] attempt : retry) {
          if (tryExpiryEndpoint(sibling, attempt, " (alternate portal path)",
              collect ? report : null)) break;
        }
      }
    }
    if (!collect) return null;
    JSONObject diag = new JSONObject();
    try {
      diag.put("accountType", "MAC")
          .put("status", expiry.status)
          .put("at", expiry.at)
          .put("endpoints", report);
    } catch (Exception ignored) {
    }
    return diag;
  }

  /** One expiry attempt; true when a real expiry was found. */
  private boolean tryExpiryEndpoint(
      String base, String[] attempt, String suffix, JSONArray report) {
    JSONObject entry = new JSONObject();
    try {
      Object payload = portalAt(base, attempt[0], attempt[1], attempt[2]);
      if (payload instanceof JSONObject) {
        JSONObject obj = (JSONObject) payload;
        String plan = obj.optString("tariff_plan_id", "").trim();
        if (!plan.isEmpty() && !plan.equals("0")) lastTariffPlanId = plan;
        String pid = obj.optString("id", "").trim();
        if (!pid.isEmpty() && attempt[1].equals("get_profile")) lastProfileId = pid;
      }
      boolean responded =
          payload != null
              && (!(payload instanceof JSONObject) || ((JSONObject) payload).length() > 0)
              && (!(payload instanceof JSONArray) || ((JSONArray) payload).length() > 0);
      if (report != null)
        entry
            .put("endpoint", attempt[0] + "/" + attempt[1] + suffix)
            .put("ok", responded)
            .put("fields", new JSONArray(SubscriptionExpiry.fieldNames(payload)))
            .put(
                "expiryFields",
                new JSONArray(SubscriptionExpiry.expiryFieldShapes(payload, serverZone)))
            .put("expiryFieldFound", SubscriptionExpiry.hasExpiryField(payload));
      SubscriptionExpiry value = SubscriptionExpiry.parseAny(payload, false, serverZone);
      if (!value.status.equals("unknown")) {
        expiry = value;
        if (report != null) report.put(entry);
        return true;
      }
    } catch (Exception e) {
      // Optional account endpoints: a missing module must not fail refresh.
      if (report != null)
        try {
          entry
              .put("endpoint", attempt[0] + "/" + attempt[1] + suffix)
              .put("ok", false)
              .put(
                  "error",
                  e instanceof HttpFailure ? "HTTP " + ((HttpFailure) e).status : "no response")
              .put("fields", new JSONArray())
              .put("expiryFieldFound", false);
        } catch (Exception ignored) {
        }
    }
    if (report != null) report.put(entry);
    return false;
  }

  private void forceRehandshake() {
    synchronized (this) {
      try {
        Object o = portal("stb", "handshake", "&token=");
        lastHandshake = o;
        String fresh = o instanceof JSONObject ? value((JSONObject) o, "token", "") : "";
        if (!fresh.isEmpty()) {
          token = fresh;
          tokenIssuedAt = System.currentTimeMillis();
        }
        SubscriptionExpiry handshakeExpiry = SubscriptionExpiry.parseAny(o, false, serverZone);
        if (!handshakeExpiry.status.equals("unknown")) expiry = handshakeExpiry;
      } catch (Exception ignored) {
      }
    }
  }

  /**
   * Keys-only expiry diagnostics for the Settings screen: which account
   * endpoints responded and which field NAMES they carried. No values,
   * no host, no MAC, no token — safe to screenshot and share.
   */
  public JSONObject expiryDiagnostics() {
    JSONObject diag = new JSONObject();
    try {
      if (m3uMode) {
        return diag.put("accountType", "M3U")
            .put("status", expiry.status)
            .put("at", expiry.at)
            .put("endpoints", new JSONArray());
      }
      if (!macMode) {
        JSONArray report = new JSONArray();
        JSONObject entry = new JSONObject();
        try {
          Object response = request(xc("", ""));
          JSONObject data =
              response instanceof JSONObject
                  ? ((JSONObject) response).optJSONObject("user_info")
                  : null;
          entry
              .put("endpoint", "player_api user_info")
              .put("ok", data != null)
              .put("fields", new JSONArray(SubscriptionExpiry.fieldNames(data)))
              .put(
                  "expiryFields",
                  new JSONArray(SubscriptionExpiry.expiryFieldShapes(data, serverZone)))
              .put("expiryFieldFound", SubscriptionExpiry.hasExpiryField(data));
          if (data != null) {
            SubscriptionExpiry value = SubscriptionExpiry.parse(data, true, serverZone);
            if (!value.status.equals("unknown")) expiry = value;
          }
        } catch (Exception e) {
          entry
              .put("endpoint", "player_api user_info")
              .put("ok", false)
              .put(
                  "error",
                  e instanceof HttpFailure ? "HTTP " + ((HttpFailure) e).status : "no response")
              .put("fields", new JSONArray())
              .put("expiryFieldFound", false);
        }
        report.put(entry);
        return diag.put("accountType", "Xtream")
            .put("status", expiry.status)
            .put("at", expiry.at)
            .put("endpoints", report);
      }
      return walkMacExpiry(true);
    } catch (Exception e) {
      return diag;
    }
  }

  String artworkUrl(String raw) {
    try {
      String value = raw == null ? "" : raw.trim();
      if (m3uMode && (value.startsWith("http://") || value.startsWith("https://")))
        return value.length() > 4096 ? "" : value;
      if (value.isEmpty()
          || value.equals("0")
          || value.equalsIgnoreCase("null")
          || value.length() > 4096) return "";
      URL url =
          new URL(
              new URL(base.endsWith(".php") ? base : base + "/"),
              value.replace("&amp;", "&").replace(" ", "%20"));
      URI uri = url.toURI().normalize();
      String scheme = url.getProtocol().toLowerCase(Locale.ROOT);
      if (!Arrays.asList("http", "https").contains(scheme) || uri.getUserInfo() != null) return "";
      String host = url.getHost().toLowerCase(Locale.ROOT);
      if (!host.contains(":")) host = IDN.toASCII(host);
      if (host.isEmpty()) return "";
      int port = url.getPort();
      if (scheme.equals("http") && port == 80 || scheme.equals("https") && port == 443) port = -1;
      String path = uri.getRawPath();
      if (path == null || path.isEmpty()) path = "/";
      return new URI(
              scheme
                  + "://"
                  + host
                  + (port < 0 ? "" : ":" + port)
                  + path
                  + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery()))
          .toASCIIString();
    } catch (Exception e) {
      return "";
    }
  }

  public LinkedHashMap<String, String> categories(String kind) throws Exception {
    if (m3uMode) return loadPlaylist().categories(kind);
    LinkedHashMap<String, String> result = new LinkedHashMap<>();
    result.put("*", "كل التصنيفات");
    if (macMode && kind.equals("series")) {
      // Ministra portals expose a dedicated series module; older portals keep
      // series inside VOD, so fall back to the VOD categories when the series
      // module is missing or empty.
      try {
        addMacCategories(result, portalCatalog("series", "get_categories", ""));
      } catch (Exception ignored) {
      }
      if (result.size() == 1) {
        try {
          addMacCategories(result, portalCatalog("vod", "get_categories", ""));
        } catch (Exception e) {
          throw new Exception(
              "تعذر تحميل تصنيفات المسلسلات من بوابة MAC (series get_categories): "
                  + e.getMessage(),
              e);
        }
      }
      return result;
    }
    Object o =
        macMode
            ? portalCatalog(
                kind.equals("live") ? "itv" : "vod",
                kind.equals("live") ? "get_genres" : "get_categories",
                "")
            : requestCatalog(xc("get_" + kind + "_categories", ""));
    if (o instanceof JSONArray) {
      JSONArray arr = (JSONArray) o;
      for (int i = 0; i < arr.length(); i++) {
        JSONObject j = arr.optJSONObject(i);
        if (j != null)
          result.put(
              j.optString(macMode ? "id" : "category_id").trim(),
              j.optString(macMode ? "title" : "category_name"));
      }
    }
    return result;
  }

  private static void addMacCategories(LinkedHashMap<String, String> result, Object o) {
    JSONArray arr = portalRows(o);
    if (arr == null) return;
    for (int i = 0; i < arr.length(); i++) {
      JSONObject j = arr.optJSONObject(i);
      if (j == null) continue;
      String id = value(j, "id", value(j, "category_id", ""));
      String title = value(j, "title", value(j, "name", value(j, "category_name", "")));
      if (!id.isEmpty() && !id.equals("*") && !title.isEmpty()) result.put(id, title);
    }
  }

  /** Rows from a portal js payload: bare array, or {data:[...]}. Null when neither. */
  static JSONArray portalRows(Object o) {
    if (o instanceof JSONArray) return (JSONArray) o;
    if (o instanceof JSONObject) return ((JSONObject) o).optJSONArray("data");
    return null;
  }

  static String macCover(JSONObject j) {
    for (String key :
        new String[] {"screenshot_uri", "cover", "cover_big", "poster", "image", "logo", "icon"}) {
      String v = value(j, key, "");
      if (!v.isEmpty()) return v;
    }
    return "";
  }

  /** Episode numbers from a Stalker "series" field: [1,2,3], "1,2,3" or a count. */
  static List<Integer> seriesNumbers(JSONObject j) {
    LinkedHashSet<Integer> numbers = new LinkedHashSet<>();
    Object raw = j.opt("series");
    if (raw instanceof JSONArray) {
      JSONArray arr = (JSONArray) raw;
      for (int i = 0; i < arr.length(); i++) {
        int n = arr.optInt(i, 0);
        if (n <= 0) {
          try {
            n = Integer.parseInt(arr.optString(i).trim());
          } catch (Exception ignored) {
            n = 0;
          }
        }
        if (n > 0) numbers.add(n);
      }
    } else if (raw instanceof String) {
      for (String part : ((String) raw).split("[,;\\s]+")) {
        try {
          int n = Integer.parseInt(part.trim());
          if (n > 0) numbers.add(n);
        } catch (Exception ignored) {
        }
      }
    } else if (raw instanceof Number) {
      int count = ((Number) raw).intValue();
      if (count > 1 && count <= 2000) for (int n = 1; n <= count; n++) numbers.add(n);
    }
    return new ArrayList<>(numbers);
  }

  static String joinNumbers(List<Integer> numbers) {
    StringBuilder out = new StringBuilder();
    for (int n : numbers) {
      if (out.length() > 0) out.append(',');
      out.append(n);
    }
    return out.toString();
  }

  static List<Integer> parseNumbers(String csv) {
    List<Integer> numbers = new ArrayList<>();
    if (csv == null) return numbers;
    for (String part : csv.split(",")) {
      try {
        int n = Integer.parseInt(part.trim());
        if (n > 0) numbers.add(n);
      } catch (Exception ignored) {
      }
    }
    return numbers;
  }

  static boolean isSeriesRow(JSONObject j) {
    return j.optInt("is_series", 0) == 1
        || j.optBoolean("is_series", false)
        || !seriesNumbers(j).isEmpty();
  }

  /** Stalker duration spellings: minutes in time/length, or a ready string. */
  static String macDuration(JSONObject j) {
    String raw = value(j, "duration", value(j, "time", value(j, "length", "")));
    return raw.matches("\\d+") ? raw + " min" : raw;
  }

  /** First backdrop URL from Xtream backdrop_path (array or string). */
  static String firstBackdrop(JSONObject j) {
    JSONArray arr = j.optJSONArray("backdrop_path");
    if (arr != null) {
      for (int i = 0; i < arr.length(); i++) {
        String url = arr.optString(i, "").trim();
        if (!url.isEmpty() && !url.equalsIgnoreCase("null")) return url;
      }
      return "";
    }
    return value(j, "backdrop_path", value(j, "backdrop", ""));
  }

  static Item macItem(JSONObject j, String category, boolean folder) {
    // Portals spell the row's category differently (category_id, genre_id,
    // category) and some omit it; falling back to the requested "*" made
    // every such row count under "all" and its real category show 0.
    String own =
        value(
            j,
            "category_id",
            value(j, "genre_id", value(j, "category", "")));
    Item item =
        new Item(
            value(j, "id", value(j, "movie_id", "")),
            value(j, "name", value(j, "title", value(j, "old_name", ""))),
            !own.isEmpty() ? own : (category == null || category.equals("*") ? "" : category),
            j.optString("cmd", ""),
            "",
            folder);
    item.cover = macCover(j);
    item.plot = value(j, "description", value(j, "plot", value(j, "about", "")));
    item.year = value(j, "year", "");
    item.genre = value(j, "genres_str", value(j, "genre", ""));
    applyRatings(item, j);
    item.cast = value(j, "actors", value(j, "cast", ""));
    item.director = value(j, "director", "");
    item.duration = macDuration(j);
    item.backdrop = value(j, "screenshot_uri", value(j, "backdrop", ""));
    item.censored = j.optInt("censored", 0) == 1;
    item.seriesNumbers = joinNumbers(seriesNumbers(j));
    addCategoryIds(item, j);
    return item;
  }

  /** Multi-category membership (Xtream/Stalker category_ids array), trimmed/deduped. */
  static void addCategoryIds(Item item, JSONObject j) {
    JSONArray arr = j.optJSONArray("category_ids");
    if (arr == null) arr = j.optJSONArray("categories"); // disk-cache form
    if (arr == null) return;
    for (int i = 0; i < arr.length(); i++) {
      String id = arr.optString(i, "").trim();
      if (!id.isEmpty() && !id.equals("*") && !id.equals(item.category)
          && !item.categories.contains(id)) item.categories.add(id);
    }
  }

  /**
   * Whether the catalogue list built on this thread ended partial (MAC
   * deadline, 429, skipped pages, page cap). Partial lists are still shown,
   * but the UI must not treat missing categories as known-empty (count 0).
   */
  private static final ThreadLocal<Boolean> MAC_PARTIAL = new ThreadLocal<>();

  static void markMacPartial() {
    MAC_PARTIAL.set(Boolean.TRUE);
  }

  static void clearMacPartial() {
    MAC_PARTIAL.remove();
  }

  /** Completeness of the most recent {@link #items} call on this thread. */
  public boolean itemsComplete() {
    return !Boolean.TRUE.equals(MAC_PARTIAL.get());
  }

  /** Receives catalogue items in portal order as pages land (MAC streaming). */
  public interface BatchSink {
    void accept(List<Item> batch);
  }

  public List<Item> items(String kind, String category) throws Exception {
    return items(kind, category, null);
  }

  public List<Item> items(String kind, String category, BatchSink sink) throws Exception {
    clearMacPartial();
    List<Item> list = new ArrayList<>();
    if (m3uMode) {
      for (M3uPlaylist.Entry entry : loadPlaylist().entries(kind, category)) {
        Item item =
            new Item(
                entry.id,
                entry.name,
                entry.group.isEmpty() ? "بدون تصنيف" : entry.group,
                "",
                entry.ext,
                false);
        item.url = entry.url;
        item.direct = entry.url;
        item.epgId = entry.tvgId;
        item.cover = entry.logo;
        list.add(item);
      }
      return list;
    }
    if (!macMode) {
      String action = kind.equals("series") ? "get_series" : "get_" + kind + "_streams";
      Object o = requestCatalog(xc(action, category.equals("*") ? "" : "&category_id=" + enc(category)));
      if (!(o instanceof JSONArray)) throw new Exception("لا توجد قائمة صالحة من السيرفر");
      JSONArray arr = (JSONArray) o;
      for (int i = 0; i < arr.length(); i++) {
        JSONObject j = arr.getJSONObject(i);
        Item item =
            new Item(
                j.optString(kind.equals("series") ? "series_id" : "stream_id"),
                j.optString("name"),
                j.optString("category_id").trim(),
                "",
                j.optString("container_extension", kind.equals("live") ? "ts" : "mp4"),
                kind.equals("series"));
        item.cover =
            value(
                j,
                kind.equals("series") ? "cover" : "stream_icon",
                value(j, "movie_image", value(j, "cover_big", value(j, "cover", ""))));
        applyRatings(item, j);
        item.plot = j.optString("plot", "");
        item.direct = j.optString("direct_source", "");
        item.archive = j.optInt("tv_archive", 0) == 1;
        item.archiveDays = j.optInt("tv_archive_duration", 0);
        item.censored = j.optInt("is_adult", 0) == 1;
        item.year = j.optString("year", j.optString("releaseDate", ""));
        item.genre = j.optString("genre", "");
        item.cast = value(j, "cast", value(j, "actors", ""));
        item.director = value(j, "director", "");
        item.backdrop = firstBackdrop(j);
        addCategoryIds(item, j);
        list.add(item);
      }
      return list;
    }
    if (kind.equals("live")) {
      Object o = portalCatalog("itv", "get_all_channels", "");
      JSONArray arr = o instanceof JSONObject ? ((JSONObject) o).optJSONArray("data") : null;
      if (arr == null && o instanceof JSONArray) arr = (JSONArray) o;
      if (arr == null) throw new Exception("البوابة لم ترجع قنوات");
      for (int i = 0; i < arr.length(); i++) {
        JSONObject j = arr.getJSONObject(i);
        String cat = j.optString("tv_genre_id").trim();
        if (category.equals("*") || category.equals(cat)) {
          Item item =
              new Item(j.optString("id"), j.optString("name"), cat, j.optString("cmd"), "", false);
          item.cover = j.optString("logo", "");
          item.archive = j.optInt("archive", j.optInt("enable_tv_archive", 0)) == 1;
          item.archiveDays = j.optInt("tv_archive_duration", j.optInt("archive_days", 0));
          item.censored = j.optInt("censored", 0) == 1;
          list.add(item);
        }
      }
      return list;
    }
    if (kind.equals("series")) return macSeriesItems(category, sink);
    List<JSONObject> rows = macOrderedList("vod", categoryVariants(category), rowSink(category, false, list, sink));
    if (rows == null)
      throw new Exception("تعذر تحميل الأفلام من بوابة MAC (vod get_ordered_list)");
    return list;
  }

  /** Receives one resolved category count as soon as it is known. */
  public interface CountSink {
    void accept(String categoryId, long count);
  }

  private static final int COUNT_CONCURRENCY = 4;

  /**
   * Resolves sidebar counts for {@code categoryIds} (in priority order)
   * without downloading whole categories. MAC movie/series categories
   * cost one ordered_list page-1 request each and read the portal's own
   * total_items; MAC live counts come from the single get_all_channels
   * payload; Xtream/M3U count the complete all-items catalogue. Bounded
   * parallelism, a 429 stops further portal requests and keeps partial
   * results, and unknown categories are simply absent from the result
   * (the UI keeps showing "…" for them, never a false 0).
   */
  public Map<String, Long> categoryCounts(
      String kind, List<String> categoryIds, CountSink sink) throws Exception {
    Map<String, Long> result = new ConcurrentHashMap<>();
    List<String> wanted = new ArrayList<>();
    for (String id : categoryIds)
      if (id != null && !id.trim().isEmpty() && !id.equals("*") && !wanted.contains(id.trim()))
        wanted.add(id.trim());
    if (wanted.isEmpty()) return result;
    if (!macMode || kind.equals("live")) {
      // One complete catalogue pass counts every category at once.
      Map<String, Long> tally = new HashMap<>();
      for (Item item : items(kind, "*")) {
        Set<String> seen = new HashSet<>();
        List<String> ids = new ArrayList<>();
        ids.add(item.category);
        ids.addAll(item.categories);
        for (String raw : ids) {
          String id = raw == null ? "" : raw.trim();
          if (!id.isEmpty() && !id.equals("*") && seen.add(id))
            tally.merge(id, 1L, Long::sum);
        }
      }
      for (String id : wanted) {
        long count = tally.getOrDefault(id, 0L);
        result.put(id, count);
        if (sink != null) sink.accept(id, count);
      }
      return result;
    }
    AtomicBoolean rateLimited = new AtomicBoolean();
    ExecutorService pool = Executors.newFixedThreadPool(COUNT_CONCURRENCY);
    try {
      List<Future<?>> futures = new ArrayList<>();
      for (String id : wanted)
        futures.add(
            pool.submit(
                () -> {
                  if (rateLimited.get()) return;
                  try {
                    long count = macCategoryCount(kind, id);
                    if (count >= 0) {
                      result.put(id, count);
                      if (sink != null) sink.accept(id, count);
                    }
                  } catch (HttpFailure e) {
                    if (e.status == 429) rateLimited.set(true);
                  } catch (Exception ignored) {
                    // One bad category must not lose the rest.
                  }
                }));
      for (Future<?> future : futures) {
        try {
          future.get(60, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
      }
    } finally {
      pool.shutdownNow();
    }
    return result;
  }

  /** Page-1 total_items for one MAC category, or -1 when unknowable cheaply. */
  private long macCategoryCount(String kind, String category) throws Exception {
    List<String> variants = new ArrayList<>();
    if (kind.equals("series") && !seriesModuleMissing) {
      variants.add("&category=" + enc(category) + "&movie_id=0&season_id=0&episode_id=0");
      variants.add("&category=" + enc(category));
      for (String extra : variants) {
        MacPage page = macPage("series", extra + "&sortby=added", 1);
        if (!page.listPayload) continue;
        if (page.totalItems >= 0) return page.totalItems;
        if (page.rows.isEmpty()) return 0;
        if (page.totalPages == 1) return page.rows.size();
        return -1;
      }
      // No series module answer: series hide inside VOD flagged is_series,
      // which total_items cannot separate — leave unknown rather than lie.
      return -1;
    }
    MacPage page = macPage("vod", "&category=" + enc(category) + "&sortby=added", 1);
    if (!page.listPayload) return -1;
    if (page.totalItems >= 0) return page.totalItems;
    if (page.rows.isEmpty()) return 0;
    if (page.totalPages == 1) return page.rows.size();
    return -1;
  }

  /** Category parameter spellings portals accept for "all" / a real category. */
  static List<String> categoryVariants(String category) {
    if (category == null || category.equals("*") || category.isEmpty())
      return Arrays.asList("&category=*", "&category=0", "");
    return Collections.singletonList("&category=" + enc(category));
  }

  private RowSink rowSink(String category, boolean folder, List<Item> into, BatchSink sink) {
    return rows -> {
      List<Item> batch = new ArrayList<>();
      for (JSONObject j : rows) {
        Item item = macItem(j, category, folder);
        if (!item.id.isEmpty() && (!folder || !item.name.isEmpty())) batch.add(item);
      }
      into.addAll(batch);
      if (sink != null && !batch.isEmpty()) sink.accept(batch);
    };
  }

  /** Receives deduped rows in page order as contiguous pages land. */
  interface RowSink {
    void accept(List<JSONObject> rows);
  }

  private static final int MAC_PAGE_CONCURRENCY = 8;
  private static final int MAC_MAX_PAGES = 2000;
  private static final long MAC_LIST_DEADLINE_MS = 150_000;

  /** One portal page: rows plus the portal's own pagination totals. */
  static final class MacPage {
    final List<JSONObject> rows;
    final int totalPages;
    final boolean listPayload;
    /** Portal-reported total_items for the list, or -1 when not reported. */
    final long totalItems;

    MacPage(List<JSONObject> rows, int totalPages, boolean listPayload) {
      this(rows, totalPages, listPayload, -1);
    }

    MacPage(List<JSONObject> rows, int totalPages, boolean listPayload, long totalItems) {
      this.rows = rows;
      this.totalPages = totalPages;
      this.listPayload = listPayload;
      this.totalItems = totalItems;
    }
  }

  interface MacPageFetcher {
    MacPage fetch(int page) throws Exception;
  }

  private static String rowKey(JSONObject j) {
    return value(j, "id", "")
        + "|"
        + value(j, "season_id", "")
        + "|"
        + value(j, "name", value(j, "title", ""));
  }

  /**
   * Fetches pages 2..N with bounded concurrency, emitting deduped rows to the
   * sink in page order as contiguous pages complete. Page 1 is fetched by the
   * caller (variant probing) and passed in. A slow/huge portal yields partial
   * results at the deadline instead of endless loading; a 429 stops further
   * requests and keeps what arrived; isolated page failures are skipped
   * unless most pages fail.
   */
  static List<JSONObject> collectMacPages(
      MacPage first, MacPageFetcher fetcher, RowSink sink, long deadlineMs) throws Exception {
    List<JSONObject> all = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    java.util.function.Consumer<List<JSONObject>> emit =
        rows -> {
          List<JSONObject> fresh = new ArrayList<>();
          for (JSONObject j : rows) if (seen.add(rowKey(j))) fresh.add(j);
          all.addAll(fresh);
          if (sink != null && !fresh.isEmpty()) sink.accept(fresh);
        };
    emit.accept(first.rows);
    if (first.totalPages > MAC_MAX_PAGES) markMacPartial();
    int total = Math.min(first.totalPages, MAC_MAX_PAGES);
    if (total <= 1) return all;
    long deadline = System.currentTimeMillis() + deadlineMs;
    ExecutorService pool = Executors.newFixedThreadPool(MAC_PAGE_CONCURRENCY);
    try {
      Map<Integer, Future<MacPage>> futures = new LinkedHashMap<>();
      for (int page = 2; page <= total; page++) {
        final int p = page;
        futures.put(p, pool.submit(() -> fetcher.fetch(p)));
      }
      int failures = 0;
      Exception lastFailure = null;
      for (Map.Entry<Integer, Future<MacPage>> entry : futures.entrySet()) {
        long remaining = deadline - System.currentTimeMillis();
        if (remaining <= 0) {
          markMacPartial();
          break; // partial results beat endless loading
        }
        MacPage page;
        try {
          page = entry.getValue().get(remaining, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
          markMacPartial();
          break;
        } catch (ExecutionException e) {
          Throwable cause = e.getCause() == null ? e : e.getCause();
          if (cause instanceof HttpFailure && ((HttpFailure) cause).status == 429) {
            markMacPartial();
            break;
          }
          failures++;
          lastFailure = cause instanceof Exception ? (Exception) cause : new Exception(cause);
          continue;
        }
        if (page == null || !page.listPayload) {
          failures++;
          continue;
        }
        if (page.rows.isEmpty()) continue;
        int before = all.size();
        emit.accept(page.rows);
        if (all.size() == before && entry.getKey() > 8) {
          // Portal repeats the same page regardless of p: stop trusting totals.
          markMacPartial();
          break;
        }
      }
      if (failures > 0) markMacPartial();
      if (failures > Math.max(2, (total - 1) / 2) && all.size() <= first.rows.size())
        throw lastFailure == null ? new Exception("تعذر تحميل القائمة من البوابة") : lastFailure;
      return all;
    } finally {
      pool.shutdownNow();
    }
  }

  private final AtomicBoolean rehandshook = new AtomicBoolean();
  private volatile boolean seriesModuleMissing = false;

  /** Refreshes the portal token once per list load when a page is rejected. */
  private void rehandshakeOnce() {
    if (!rehandshook.compareAndSet(false, true)) return;
    synchronized (this) {
      try {
        Object o = portal("stb", "handshake", "&token=");
        lastHandshake = o;
        String fresh = o instanceof JSONObject ? value((JSONObject) o, "token", "") : "";
        if (!fresh.isEmpty()) {
          token = fresh;
          tokenIssuedAt = System.currentTimeMillis();
        }
      } catch (Exception ignored) {
      }
    }
  }

  private MacPage macPage(String type, String extra, int page) throws Exception {
    Object o;
    try {
      o = portalCatalog(type, "get_ordered_list", extra + "&p=" + page);
    } catch (HttpFailure e) {
      if (e.status == 401 || e.status == 403) {
        rehandshakeOnce();
        o = portalCatalog(type, "get_ordered_list", extra + "&p=" + page);
      } else throw e;
    }
    JSONArray arr = portalRows(o);
    if (arr == null) return new MacPage(new ArrayList<>(), 1, false);
    List<JSONObject> rows = new ArrayList<>();
    for (int i = 0; i < arr.length(); i++) {
      JSONObject j = arr.optJSONObject(i);
      if (j != null) rows.add(j);
    }
    int total = 1;
    long totalItems = -1;
    if (o instanceof JSONObject) {
      JSONObject data = (JSONObject) o;
      double reported = data.optDouble("total_items", 0);
      if (reported > 0) totalItems = Math.round(reported);
      else if (rows.isEmpty() && data.has("total_items")) totalItems = 0;
      if (!rows.isEmpty()) {
        double perPage = data.optDouble("max_page_items", rows.size());
        if (reported > rows.size() && perPage > 0) total = (int) Math.ceil(reported / perPage);
        else if (reported <= 0 && rows.size() >= 10) total = -1; // totals unknown
      }
    }
    return new MacPage(rows, total, true, totalItems);
  }

  /**
   * All pages of a Stalker get_ordered_list call, streamed to {@code sink} in
   * page order. {@code extras} are parameter spellings tried in order for page
   * 1 (category/series parameter variants); sortby spellings are tried inside
   * each. Returns null when no variant yields a list payload at all (missing
   * module), which callers use to trigger fallbacks; a valid empty list
   * returns empty. Pages after the first are fetched in parallel — sequential
   * fetching of a large library (14 rows/page) took minutes and looked like
   * the section never opened.
   */
  List<JSONObject> macOrderedList(String type, List<String> extras, RowSink sink)
      throws Exception {
    rehandshook.set(false);
    Exception failure = null;
    boolean sawEmptyList = false;
    for (String extra : extras) {
      for (String sort : new String[] {"&sortby=added", "&sortby=name", ""}) {
        MacPage first;
        try {
          first = macPage(type, extra + sort, 1);
        } catch (Exception e) {
          if (failure == null) failure = e;
          continue;
        }
        if (!first.listPayload) continue;
        if (first.rows.isEmpty()) {
          sawEmptyList = true;
          break;
        }
        String chosen = extra + sort;
        if (first.totalPages < 0) {
          // Portal omits totals: probe further pages in parallel batches
          // until a short/empty page ends the list.
          int pageSize = first.rows.size();
          MacPage probe = new MacPage(first.rows, 9, true);
          List<JSONObject> all =
              collectMacPages(probe, p -> macPage(type, chosen, p), sink, MAC_LIST_DEADLINE_MS);
          int next = 10;
          while (all.size() >= (next - 1) * pageSize && next <= MAC_MAX_PAGES) {
            int batchEnd = Math.min(next + 7, MAC_MAX_PAGES);
            final int from = next;
            MacPage more =
                new MacPage(new ArrayList<>(), batchEnd - from + 2, true);
            List<JSONObject> extraRows =
                collectMacPages(
                    more, p -> macPage(type, chosen, from + p - 2), null, MAC_LIST_DEADLINE_MS);
            Set<String> seen = new HashSet<>();
            for (JSONObject j : all) seen.add(rowKey(j));
            List<JSONObject> fresh = new ArrayList<>();
            for (JSONObject j : extraRows) if (seen.add(rowKey(j))) fresh.add(j);
            all.addAll(fresh);
            if (sink != null && !fresh.isEmpty()) sink.accept(fresh);
            if (fresh.size() < (batchEnd - from + 1) * pageSize) break;
            next = batchEnd + 1;
            if (next > MAC_MAX_PAGES) markMacPartial();
          }
          return all;
        }
        return collectMacPages(
            first, p -> macPage(type, chosen, p), sink, MAC_LIST_DEADLINE_MS);
      }
    }
    if (sawEmptyList) return new ArrayList<>();
    if (failure != null) throw failure;
    return null;
  }

  List<JSONObject> macOrderedList(String type, String extra) throws Exception {
    return macOrderedList(type, Collections.singletonList(extra), null);
  }

  private List<Item> macSeriesItems(String category) throws Exception {
    return macSeriesItems(category, null);
  }

  private List<Item> macSeriesItems(String category, BatchSink sink) throws Exception {
    List<String> variants = new ArrayList<>();
    for (String cat : categoryVariants(category)) {
      variants.add(cat + "&movie_id=0&season_id=0&episode_id=0");
      variants.add(cat);
    }
    List<Item> list = new ArrayList<>();
    List<JSONObject> rows = null;
    Exception failure = null;
    if (!seriesModuleMissing) {
      try {
        rows = macOrderedList("series", variants, rowSink(category, true, list, sink));
        if (rows == null) seriesModuleMissing = true;
      } catch (Exception e) {
        failure = e;
      }
    }
    if (rows != null && !rows.isEmpty()) return list;
    // Older portals have no series module: series live inside VOD flagged
    // is_series with a "series" episode-number array.
    list.clear();
    try {
      List<JSONObject> vod =
          macOrderedList(
              "vod",
              categoryVariants(category),
              rowsBatch -> {
                List<Item> batch = new ArrayList<>();
                for (JSONObject j : rowsBatch) {
                  if (!isSeriesRow(j)) continue;
                  Item item = macItem(j, category, true);
                  if (!item.id.isEmpty() && !item.name.isEmpty()) batch.add(item);
                }
                list.addAll(batch);
                if (sink != null && !batch.isEmpty()) sink.accept(batch);
              });
      if (vod != null) return list;
      if (rows != null) return list;
    } catch (Exception e) {
      if (failure == null) failure = e;
    }
    throw new Exception(
        "تعذر تحميل المسلسلات من بوابة MAC (series get_ordered_list): "
            + (failure == null ? "البوابة لم ترجع قائمة مسلسلات" : failure.getMessage()),
        failure);
  }

  public List<Item> episodes(Item series) throws Exception {
    if (m3uMode) return new ArrayList<>();
    if (macMode) return macEpisodes(series, true);
    JSONObject o = (JSONObject) request(xc("get_series_info", "&series_id=" + enc(series.id)));
    JSONObject parentInfo = o.optJSONObject("info");
    if (parentInfo != null) fillInfo(series, parentInfo);
    JSONObject eps = o.optJSONObject("episodes");
    List<Item> list = new ArrayList<>();
    if (eps == null) return list;
    List<String> seasons = new ArrayList<>();
    Iterator<String> it = eps.keys();
    while (it.hasNext()) seasons.add(it.next());
    Collections.sort(
        seasons,
        (a, b) -> {
          try {
            return Integer.compare(Integer.parseInt(a), Integer.parseInt(b));
          } catch (Exception e) {
            return a.compareTo(b);
          }
        });
    for (String s : seasons) {
      JSONArray arr = eps.optJSONArray(s);
      if (arr == null) continue;
      for (int i = 0; i < arr.length(); i++) {
        JSONObject j = arr.getJSONObject(i);
        Item episode =
            new Item(
                value(j, "id", j.optString("stream_id")),
                "S" + s + " · " + j.optString("title", "حلقة " + (i + 1)),
                series.category,
                "",
                j.optString("container_extension", "mp4"),
                false);
        try {
          episode.season = Integer.parseInt(s.trim());
        } catch (Exception ignored) {
          java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(s);
          episode.season = m.find() ? Integer.parseInt(m.group()) : 0;
        }
        episode.cover = series.cover;
        episode.parentCover = series.cover;
        episode.parent = series.name;
        episode.parentId = series.id;
        JSONObject info = j.optJSONObject("info");
        if (info != null) {
          fillInfo(episode, info);
          episode.ext =
              mediaExtension(
                  value(j, "container_extension", value(info, "container_extension", "mp4")));
        }
        if (episode.cover == null || episode.cover.trim().isEmpty())
          episode.cover = episode.parentCover;
        episode.direct =
            value(j, "direct_source", info == null ? "" : value(info, "direct_source", ""));
        episode.playbackResolved = true;
        list.add(episode);
      }
    }
    return list;
  }

  static boolean isSeasonRow(JSONObject j) {
    if (j.optInt("is_season", 0) == 1 || j.optBoolean("is_season", false)) return true;
    if (!value(j, "season_id", "").isEmpty() && value(j, "cmd", "").isEmpty()
        && seriesNumbers(j).isEmpty()) return true;
    String name = value(j, "name", value(j, "title", ""));
    return name.matches("(?i)\\s*(season|الموسم)\\s*\\d+.*")
        && value(j, "cmd", "").isEmpty()
        && seriesNumbers(j).isEmpty();
  }

  static int seasonNumber(JSONObject j, int fallback) {
    int n = j.optInt("season_number", j.optInt("season", 0));
    if (n > 0) return n;
    String name = value(j, "name", value(j, "title", ""));
    java.util.regex.Matcher m =
        java.util.regex.Pattern.compile("(?i)(?:season|الموسم|S)\\s*(\\d+)").matcher(name);
    if (m.find()) return Integer.parseInt(m.group(1));
    return fallback;
  }

  static int episodeNumber(JSONObject j, int fallback) {
    int n = j.optInt("episode_number", j.optInt("episode", j.optInt("num", 0)));
    if (n > 0) return n;
    String name = value(j, "name", value(j, "title", ""));
    java.util.regex.Matcher m =
        java.util.regex.Pattern.compile("(?i)(?:episode|ep|الحلقة|E)\\s*(\\d+)").matcher(name);
    if (m.find()) return Integer.parseInt(m.group(1));
    return fallback;
  }

  private Item macEpisode(
      Item series, String rowId, String title, String cmd, String cover, int season, int number) {
    Item episode =
        new Item(
            series.id + ":" + season + ":" + (number > 0 ? number : rowId),
            "S" + Math.max(1, season) + " · " + title,
            series.category,
            cmd == null || cmd.isEmpty() ? series.cmd : cmd,
            "",
            false);
    episode.season = Math.max(1, season);
    episode.episodeNumber = number;
    episode.parent = series.name;
    episode.parentId = series.id;
    episode.parentCover = series.cover;
    episode.cover = cover == null || cover.isEmpty() ? series.cover : cover;
    return episode;
  }

  private void addMacEpisodeRow(List<Item> list, Item series, JSONObject j, int seasonHint) {
    int season = seasonNumber(j, seasonHint > 0 ? seasonHint : 1);
    List<Integer> numbers = seriesNumbers(j);
    String title = value(j, "name", value(j, "title", ""));
    if (numbers.size() > 1) {
      for (int n : numbers)
        list.add(
            macEpisode(series, value(j, "id", ""), "حلقة " + n, j.optString("cmd", ""),
                macCover(j), season, n));
      return;
    }
    int number = numbers.size() == 1 ? numbers.get(0) : episodeNumber(j, list.size() + 1);
    if (title.isEmpty()) title = "حلقة " + number;
    // Strip a redundant leading season marker; the UI adds "S<n> ·" itself.
    title = title.replaceFirst("(?i)^\\s*(season|الموسم)\\s*\\d+\\s*[-·:|]?\\s*", "");
    Item episode =
        macEpisode(series, value(j, "id", ""), title, j.optString("cmd", ""), macCover(j),
            season, number);
    episode.plot = value(j, "description", value(j, "plot", value(j, "about", "")));
    episode.year = value(j, "year", "");
    episode.genre = value(j, "genres_str", value(j, "genre", ""));
    applyRatings(episode, j);
    episode.cast = value(j, "actors", value(j, "cast", ""));
    episode.director = value(j, "director", "");
    episode.duration = macDuration(j);
    list.add(episode);
  }

  private List<Item> macEpisodes(Item series, boolean mayResolve) throws Exception {
    List<Item> list = new ArrayList<>();
    List<Integer> numbers = parseNumbers(series.seriesNumbers);
    if (!numbers.isEmpty()) {
      for (int n : numbers)
        list.add(macEpisode(series, "", "حلقة " + n, series.cmd, series.cover, 1, n));
      return list;
    }
    Exception failure = null;
    try {
      List<JSONObject> rows =
          macOrderedList(
              "series",
              Arrays.asList(
                  "&category=*&movie_id=" + enc(series.id) + "&season_id=0&episode_id=0",
                  "&movie_id=" + enc(series.id) + "&season_id=0&episode_id=0",
                  "&movie_id=" + enc(series.id)),
              null);
      if (rows != null && !rows.isEmpty()) {
        boolean seasons = false;
        for (JSONObject j : rows) if (isSeasonRow(j)) seasons = true;
        if (!seasons) {
          for (JSONObject j : rows) addMacEpisodeRow(list, series, j, 1);
        } else {
          int index = 0;
          for (JSONObject seasonRow : rows) {
            index++;
            if (!isSeasonRow(seasonRow)) {
              addMacEpisodeRow(list, series, seasonRow, 1);
              continue;
            }
            int season = seasonNumber(seasonRow, index);
            String seasonId = value(seasonRow, "season_id", value(seasonRow, "id", ""));
            List<JSONObject> episodeRows = null;
            try {
              episodeRows =
                  macOrderedList(
                      "series",
                      Arrays.asList(
                          "&category=*&movie_id="
                              + enc(series.id)
                              + "&season_id="
                              + enc(seasonId)
                              + "&episode_id=0",
                          "&movie_id=" + enc(series.id) + "&season_id=" + enc(seasonId)),
                      null);
            } catch (Exception e) {
              failure = e;
            }
            if ((episodeRows == null || episodeRows.isEmpty())
                && !seasonId.equals(String.valueOf(season))) {
              try {
                episodeRows =
                    macOrderedList(
                        "series",
                        Arrays.asList(
                            "&category=*&movie_id="
                                + enc(series.id)
                                + "&season_id="
                                + season
                                + "&episode_id=0",
                            "&movie_id=" + enc(series.id) + "&season_id=" + season),
                        null);
              } catch (Exception e) {
                failure = e;
              }
            }
            if (episodeRows != null)
              for (JSONObject j : episodeRows) addMacEpisodeRow(list, series, j, season);
          }
        }
      }
    } catch (Exception e) {
      failure = e;
    }
    if (!list.isEmpty()) {
      list.sort(
          Comparator.comparingInt((Item i) -> i.season)
              .thenComparingInt(i -> i.episodeNumber));
      return list;
    }
    if (mayResolve) {
      // Synthetic series (history/next-episode) may lack cmd/series numbers:
      // resolve the real catalogue entry once and retry with it.
      try {
        for (Item candidate : macSeriesItems("*"))
          if (candidate.id.equals(series.id)) {
            if (series.cover == null || series.cover.isEmpty()) series.cover = candidate.cover;
            List<Item> resolved = macEpisodes(candidate, false);
            if (!resolved.isEmpty()) return resolved;
            break;
          }
      } catch (Exception e) {
        if (failure == null) failure = e;
      }
    }
    if (failure != null)
      throw new Exception(
          "تعذر تحميل حلقات المسلسل من بوابة MAC (series get_ordered_list): "
              + failure.getMessage());
    return list;
  }

  static Item restored(JSONObject j) {
    Item i =
        new Item(
            j.optString("id"),
            j.optString("name"),
            j.optString("category"),
            "",
            j.optString("ext", "mp4"),
            j.optBoolean("folder") || j.optString("uid").startsWith("folder:"));
    i.cmd = j.optString("cmd", "");
    i.direct = j.optString("direct", "");
    i.censored = j.optBoolean("censored", false);
    i.rating = cleanRating(j.optString("rating"));
    i.imdbRating = cleanRating(j.optString("imdbRating"));
    i.plot = j.optString("plot");
    i.year = j.optString("year");
    i.genre = j.optString("genre");
    i.cast = j.optString("cast");
    i.director = j.optString("director");
    i.duration = j.optString("duration");
    i.backdrop = j.optString("backdrop");
    i.cover = j.optString("cover");
    i.parent = j.optString("parent");
    i.parentId = j.optString("parentId");
    i.parentCover = j.optString("parentCover");
    i.durationSeconds = j.optLong("durationSeconds");
    i.archive = j.optBoolean("archive");
    i.archiveDays = j.optInt("archiveDays");
    i.url = j.optString("url");
    i.epgId = j.optString("epgId");
    i.season = j.optInt("season", 0);
    i.episodeNumber = j.optInt("episodeNumber", 0);
    i.seriesNumbers = j.optString("seriesNumbers", "");
    addCategoryIds(i, j);
    if (i.season <= 0) {
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("^S(\\d+)\\s*·").matcher(i.name);
      if (m.find()) i.season = Integer.parseInt(m.group(1));
    }
    if (!i.url.isEmpty()) i.direct = i.url;
    return i;
  }

  private void fillInfo(Item item, JSONObject info) {
    item.direct = value(info, "direct_source", item.direct);
    if (!value(info, "container_extension", "").isEmpty())
      item.ext = mediaExtension(value(info, "container_extension", item.ext));
    // Only non-empty server values overwrite catalogue metadata: some panels
    // send plot:"" in info while the catalogue row carried the synopsis.
    item.plot =
        value(info, "plot", value(info, "description", value(info, "about", item.plot)));
    item.cover =
        value(info, "movie_image", value(info, "cover_big", value(info, "cover", item.cover)));
    String backdrop = firstBackdrop(info);
    if (!backdrop.isEmpty()) item.backdrop = backdrop;
    item.durationSeconds = info.optLong("duration_secs", item.durationSeconds);
    String released =
        value(
            info,
            "releasedate",
            value(info, "releaseDate", value(info, "year", item.year)));
    java.util.regex.Matcher year = java.util.regex.Pattern.compile("(19|20)\\d{2}").matcher(released);
    item.year = year.find() ? year.group() : released;
    item.genre = value(info, "genre", item.genre);
    item.cast = value(info, "cast", value(info, "actors", item.cast));
    item.director = value(info, "director", item.director);
    applyRatings(item, info);
    item.duration =
        value(info, "duration", value(info, "episode_run_time", item.duration));
  }

  /** Per-item details cache so reopening info does not refetch the panel. */
  private final Map<String, Item> detailsCache = new ConcurrentHashMap<>();

  private void applyCachedDetails(Item item, Item cached) {
    if (!cached.plot.isEmpty()) item.plot = cached.plot;
    if (!cached.cover.isEmpty()) item.cover = cached.cover;
    if (!cached.backdrop.isEmpty()) item.backdrop = cached.backdrop;
    if (!cached.year.isEmpty()) item.year = cached.year;
    if (!cached.genre.isEmpty()) item.genre = cached.genre;
    if (!cached.cast.isEmpty()) item.cast = cached.cast;
    if (!cached.director.isEmpty()) item.director = cached.director;
    if (!cached.rating.isEmpty()) item.rating = cached.rating;
    if (!cached.imdbRating.isEmpty()) item.imdbRating = cached.imdbRating;
    if (!cached.duration.isEmpty()) item.duration = cached.duration;
    if (cached.durationSeconds > 0) item.durationSeconds = cached.durationSeconds;
    if (!cached.direct.isEmpty()) item.direct = cached.direct;
    item.ext = cached.ext;
    item.playbackResolved = item.playbackResolved || cached.playbackResolved;
  }

  public Item details(Item item, String kind) throws Exception {
    // MAC/M3U metadata rides on the catalogue row itself; Xtream episodes
    // already carry info.plot from get_series_info. Only Xtream movie and
    // series-folder info needs a lazy panel fetch (cached per item).
    if (m3uMode || macMode || kind.equals("live") || kind.equals("series") && !item.folder)
      return item;
    String cacheKey = kind + ":" + item.id;
    Item cached = detailsCache.get(cacheKey);
    if (cached != null) {
      applyCachedDetails(item, cached);
      return item;
    }
    JSONObject result =
        (JSONObject)
            request(
                xc(
                    kind.equals("series") ? "get_series_info" : "get_vod_info",
                    "&" + (kind.equals("series") ? "series_id" : "vod_id") + "=" + enc(item.id)));
    JSONObject info = result.optJSONObject("info");
    if (info != null) fillInfo(item, info);
    JSONObject data = result.optJSONObject("movie_data");
    if (kind.equals("vod") && data != null) {
      item.ext = mediaExtension(value(data, "container_extension", item.ext));
      item.direct = value(data, "direct_source", item.direct);
      item.playbackResolved = true;
    }
    detailsCache.put(cacheKey, item);
    return item;
  }

  public List<Programme> epg(Item channel, boolean history) throws Exception {
    return epg(channel, history, "");
  }

  public List<Programme> epg(Item channel, boolean history, String day) throws Exception {
    if (m3uMode) {
      List<Programme> all = loadGuide().forChannel(channel.epgId, channel.name);
      long now = System.currentTimeMillis() / 1000;
      List<Programme> result = new ArrayList<>();
      java.text.SimpleDateFormat date = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
      date.setTimeZone(serverZone);
      for (Programme programme : all) {
        if (history) {
          if (day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")
              && !date.format(new Date(programme.start * 1000)).equals(day)) continue;
          result.add(programme);
        } else if (programme.end > now && result.size() < 12) result.add(programme);
      }
      return result;
    }
    JSONArray rows = null;
    if (!macMode) {
      Object response =
          request(
              xc(
                  history ? "get_simple_data_table" : "get_short_epg",
                  "&stream_id=" + enc(channel.id) + "&limit=" + (history ? 200 : 12)));
      if (response instanceof JSONObject)
        rows = ((JSONObject) response).optJSONArray("epg_listings");
    } else {
      if (history) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        f.setTimeZone(serverZone);
        String date = day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") ? day : f.format(new Date());
        rows = new JSONArray();
        int page = 1, total = 1;
        do {
          Object response =
              portal(
                  "epg",
                  "get_simple_data_table",
                  "&ch_id=" + enc(channel.id) + "&date=" + date + "&p=" + page);
          JSONObject data =
              response instanceof JSONObject ? (JSONObject) response : new JSONObject();
          JSONArray batch = data.optJSONArray("data");
          if (batch == null || batch.length() == 0) break;
          for (int i = 0; i < batch.length(); i++) rows.put(batch.get(i));
          total =
              Math.min(
                  10,
                  (int)
                      Math.ceil(
                          data.optDouble("total_items", batch.length())
                              / Math.max(1, batch.length())));
          page++;
        } while (page <= total);
      } else {
        Object response = portal("itv", "get_short_epg", "&ch_id=" + enc(channel.id) + "&size=12");
        if (response instanceof JSONArray) rows = (JSONArray) response;
        else if (response instanceof JSONObject)
          rows = ((JSONObject) response).optJSONArray("data");
      }
    }
    List<Programme> parsed =
        Programme.parse(
            rows,
            serverZone,
            channel.archive,
            channel.archiveDays,
            System.currentTimeMillis() / 1000);
    if (history && !macMode && day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
      java.text.SimpleDateFormat date = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
      date.setTimeZone(serverZone);
      List<Programme> selected = new ArrayList<>();
      for (Programme item : parsed)
        if (date.format(new Date(item.start * 1000)).equals(day)) selected.add(item);
      return selected;
    }
    return parsed;
  }

  public String catchup(Item channel, Programme programme) throws Exception {
    if (m3uMode) throw new Exception("Archive is not available for M3U playlists");
    if (!programme.archive) throw new Exception("Archive is not available for this programme");
    if (macMode) {
      return createLinkUrl(
          new String[] {"tv_archive"},
          "&cmd=" + enc("ffmpeg http://localhost/media/" + programme.id + ".mpg") + "&download=0");
    }
    java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.ROOT);
    f.setTimeZone(serverZone);
    long minutes = Math.max(1, (programme.end - programme.start + 59) / 60);
    return root()
        + "/timeshift/"
        + enc(profile.optString("user")).replace("+", "%20")
        + "/"
        + enc(profile.optString("pass")).replace("+", "%20")
        + "/"
        + minutes
        + "/"
        + f.format(new Date(programme.start * 1000))
        + "/"
        + enc(channel.id)
        + ".ts";
  }

  public TimeZone timeZone() {
    return (TimeZone) serverZone.clone();
  }

  public String stream(Item item, String kind) throws Exception {
    if (m3uMode) {
      String url = !item.url.isEmpty() ? item.url : item.direct;
      if (!url.startsWith("http://") && !url.startsWith("https://"))
        throw new Exception("رابط البث في القائمة غير صالح");
      return url;
    }
    if (!macMode)
      return root()
          + "/"
          + (kind.equals("vod") ? "movie" : kind)
          + "/"
          + enc(profile.optString("user")).replace("+", "%20")
          + "/"
          + enc(profile.optString("pass")).replace("+", "%20")
          + "/"
          + enc(item.id)
          + "."
          + enc(item.ext);
    if (item.cmd == null || item.cmd.isEmpty())
      throw new Exception("البوابة لم ترجع أمر تشغيل لهذا العنصر (MAC create_link)");
    String cacheKey = kind + ":" + item.id + ":" + Math.max(0, item.episodeNumber);
    String cached = linkCache.get(cacheKey, System.currentTimeMillis());
    if (cached != null) return cached;
    String extra =
        "&cmd="
            + enc(item.cmd)
            + "&series="
            + Math.max(0, item.episodeNumber)
            + "&forced_storage=0&disable_ad=0&download=0";
    // Episodes live under type=vod on classic portals and type=series on the
    // Ministra series module; try vod first, then series.
    String[] types =
        kind.equals("live")
            ? new String[] {"itv"}
            : kind.equals("series") ? new String[] {"vod", "series"} : new String[] {"vod"};
    String url = createLinkUrl(types, extra);
    linkCache.put(cacheKey, url, System.currentTimeMillis());
    return url;
  }

  /** Fresh MAC handshake; true when a new token was stored. Never throws. */
  private boolean refreshMacSession() {
    synchronized (this) {
      try {
        Object o = portal("stb", "handshake", "&token=");
        lastHandshake = o;
        String fresh = o instanceof JSONObject ? value((JSONObject) o, "token", "") : "";
        if (fresh.isEmpty()) return false;
        token = fresh;
        tokenIssuedAt = System.currentTimeMillis();
        SubscriptionExpiry handshakeExpiry = SubscriptionExpiry.parseAny(o, false, serverZone);
        if (!handshakeExpiry.status.equals("unknown")) expiry = handshakeExpiry;
        return true;
      } catch (Exception ignored) {
        return false;
      }
    }
  }

  /**
   * MAC create_link with automatic retries: a slow/unreachable portal used to
   * fail playback start outright after the old 12s connect timeout. Transient
   * failures (timeout / dropped connection / gateway 5xx) and rejected tokens
   * retry up to {@link #CREATE_LINK_MAX_ATTEMPTS} attempts with a short pause,
   * refreshing the MAC session first when it is stale or was rejected. A
   * type that merely returns no usable URL falls through to the next type in
   * the same attempt (vod → series). The final failure is a plain user
   * message with no raw socket detail, and nothing is cached on failure, so
   * a later attempt starts clean.
   */
  private String createLinkUrl(String[] types, String extra) throws Exception {
    Exception failure = null;
    for (int attempt = 1; attempt <= CREATE_LINK_MAX_ATTEMPTS; attempt++) {
      for (String type : types) {
        try {
          Object o = portal(type, "create_link", extra);
          String cmd = o instanceof JSONObject ? ((JSONObject) o).optString("cmd") : "";
          String url = extractUrl(cmd);
          if (url.startsWith("http://") || url.startsWith("https://")) return url;
          failure = new Exception("البوابة لم ترجع رابط تشغيل HTTP صالح");
        } catch (Exception e) {
          failure = e;
          // A connection/auth failure hits every type on this portal the
          // same way; stop trying types and go to the retry path instead.
          if (CatalogRetry.retryable(e) || authFailure(e)) break;
        }
      }
      boolean retryable =
          failure != null && (CatalogRetry.retryable(failure) || authFailure(failure));
      if (attempt == CREATE_LINK_MAX_ATTEMPTS || !retryable) break;
      if (authFailure(failure) || sessionStale(tokenIssuedAt, System.currentTimeMillis()))
        refreshMacSession();
      try {
        Thread.sleep(CREATE_LINK_RETRY_DELAY_MS * attempt);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw e;
      }
    }
    throw new Exception(createLinkFailureMessage(failure), failure);
  }

  /** Drops a cached create_link result after it failed to play. */
  public void invalidateLink(Item item, String kind) {
    if (item != null)
      linkCache.invalidate(kind + ":" + item.id + ":" + Math.max(0, item.episodeNumber));
  }

  /**
   * Renews whatever a playback URL depends on after the server refused it
   * (HTTP 401/403), so the next streams()/catchup() call resolves a fresh
   * link instead of replaying the rejected one. Best effort: a refresh
   * failure is swallowed and the retry surfaces the real playback error.
   * MAC: new handshake/login, cached create_link dropped. Xtream: login
   * revalidated and any stale direct_source/details dropped so the URL is
   * rebuilt from the account. M3U: playlist re-read (URL playlists may
   * carry rotated tokens) and the item re-pointed at the fresh entry.
   */
  public void refreshPlaybackSession(Item item, String kind) {
    invalidateLink(item, kind);
    try {
      if (m3uMode) {
        synchronized (this) {
          playlist = null;
        }
        M3uPlaylist fresh = loadPlaylist();
        if (item != null) {
          for (M3uPlaylist.Entry entry : fresh.entries) {
            if (entry.kind.equals(kind)
                && (entry.id.equals(item.id)
                    || (entry.name.equals(item.name)
                        && entry.group.equals(item.category)))) {
              item.url = entry.url;
              item.direct = entry.url;
              item.ext = entry.ext;
              break;
            }
          }
        }
        return;
      }
      if (!macMode && item != null && !kind.equals("live")) {
        item.direct = "";
        item.playbackResolved = false;
        detailsCache.remove(kind + ":" + item.id);
        if (!item.parentId.isEmpty()) detailsCache.remove("series:" + item.parentId);
      }
      login();
    } catch (Exception ignored) {
      // Fresh link resolution may still work; playback errors surface normally.
    }
  }

  /** Drops every cached create_link URL (e.g. after a long background). */
  public void clearLinks() {
    linkCache.clear();
  }

  public static String extractUrl(String cmd) throws Exception {
    java.util.regex.Matcher m =
        java.util.regex.Pattern.compile(
                "https?://[^\\s\"']+", java.util.regex.Pattern.CASE_INSENSITIVE)
            .matcher(cmd);
    if (!m.find()) throw new Exception("لم ترجع البوابة رابط HTTP صالحًا");
    return m.group().replace("&amp;", "&");
  }

  public List<String> streams(Item item, String kind, String preference) throws Exception {
    LinkedHashSet<String> urls = new LinkedHashSet<>();
    if (!m3uMode && !macMode && !item.playbackResolved && !kind.equals("live")) {
      try {
        if (kind.equals("vod")) details(item, kind);
        else if (!item.parentId.isEmpty()) {
          Item parent = new Item(item.parentId, item.parent, item.category, "", "mp4", true);
          for (Item episode : episodes(parent))
            if (episode.id.equals(item.id)) {
              item.ext = episode.ext;
              item.direct = episode.direct;
              item.playbackResolved = true;
              break;
            }
        }
      } catch (Exception ignored) {
      }
    }
    if (m3uMode || macMode) {
      urls.add(stream(item, kind));
      return new ArrayList<>(urls);
    }
    boolean directValid = item.direct.startsWith("https://") || item.direct.startsWith("http://");
    if (directValid && (preference.equals("auto") || !kind.equals("live"))) urls.add(item.direct);
    String original = stream(item, kind);
    if (kind.equals("live")) {
      String stem = original.substring(0, original.lastIndexOf('.'));
      if (preference.equals("ts")) {
        urls.add(stem + ".ts");
        urls.add(stem + ".m3u8");
      } else if (preference.equals("hls")
          || allowedFormats.isEmpty()
          || allowedFormats.contains("m3u8")) {
        urls.add(stem + ".m3u8");
        urls.add(stem + ".ts");
      } else {
        urls.add(stem + ".ts");
        urls.add(stem + ".m3u8");
      }
    } else urls.add(original);
    if (directValid) urls.add(item.direct);
    return new ArrayList<>(urls);
  }

  public static String mime(String url) {
    String s = url.toLowerCase(Locale.ROOT);
    if (s.contains(".m3u8") || s.matches(".*[?&](output|extension)=m3u8.*"))
      return "application/x-mpegURL";
    if (s.contains(".mpd")) return "application/dash+xml";
    return null;
  }

  public Map<String, String> playbackHeaders(String url) {
    Map<String, String> h = new HashMap<>();
    h.put("User-Agent", macMode ? UA : profile.optString("agent", "VLC/3.0.21 LibVLC/3.0.21"));
    try {
      if (macMode && new URI(url).getAuthority().equalsIgnoreCase(new URI(endpoint).getAuthority()))
        h.putAll(headers());
    } catch (Exception ignored) {
    }
    return h;
  }
}
