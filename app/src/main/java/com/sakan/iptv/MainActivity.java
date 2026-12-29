package com.sakan.iptv;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory;
import androidx.media3.ui.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
  private final ExecutorService workers = Executors.newFixedThreadPool(3);
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Map<String, Provider.Item> store = new ConcurrentHashMap<>();
  private final Map<String, List<Provider.Item>> cache = new ConcurrentHashMap<>();
  /** Completeness per cached library (kind:category); partial lists keep counts unknown. */
  private final Map<String, Boolean> cacheComplete = new ConcurrentHashMap<>();
  private JSONArray accounts = new JSONArray();
  private Provider api;
  private JSONObject account;
  private FrameLayout webHost;
  private boolean previewMode = false, previewEligible = false, previewRectVisible = false;
  private float previewX, previewY, previewW, previewH, previewViewport;
  private WebView web;
  private ExoPlayer player;
  private Provider engineApi;
  private String engineProfile = "";
  private int attemptGeneration = -1, attemptIndex = -1;
  private String attemptUrl = "";
  private final Map<String, LinkedHashMap<String, String>> categoryCache =
      new ConcurrentHashMap<>();
  private PlayerView playerView;
  private TextView playerState;
  private Provider.Item playing;
  private String playingKind = "live";
  private List<String> urls = new ArrayList<>();
  private int attempt = 0, playGeneration = 0;
  private volatile int accountGeneration = 0;
  private boolean destroyed = false, inPlayer = false, showingFailure = false, foreground = false;
  private ParentalControls parental;
  private LinearLayout playerHeader, playerOverlay;
  private FrameLayout playerStage;
  private TextView programmeText;
  private android.media.session.MediaSession mediaSession;
  private String autoNextFromId = "";
  private boolean playIntent = true,
      playerReady = false,
      archivePlaying = false,
      lastTransient = true,
      seekApplied = false;
  private Programme archivedProgramme;
  private long initialSeek = 0;
  private int reconnectAttempt = 0;
  private int decodeRecoveryAttempt = 0;
  private boolean lastStaleSession = false;
  private int authRecoveryAttempt = 0;
  private boolean lastAuthFailure = false;
  private long backgroundedAtMs = 0;
  private Runnable reconnectTask, stallTask, stableTask;
  private final Set<String> artwork =
      Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
  private final Map<String, Integer> catalogEpoch = new ConcurrentHashMap<>();
  /** kind:category loads currently running; sidebar counts wait for these
   * instead of downloading the whole library in parallel with the category
   * the user just opened (that contention helped time categories out). */
  private final Set<String> catalogInFlight =
      Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
  private boolean subscriptionRefreshing = false;
  private ProgressBar streamLoading;
  private LinearLayout playerChrome;
  private boolean consumeRevealKey = false;
  private LinearLayout channelBar;
  private final Set<View> styledPlayerControls =
      Collections.newSetFromMap(new WeakHashMap<View, Boolean>());
  private LinearLayout episodeBar;
  private Button episodeSpeedButton, episodeAspectButton, episodeNextButton;
  private Button playerDownloadButton;
  private TextView gestureOverlay;
  private float gestureDownX, gestureDownY;
  private int gestureMode;
  private long gestureStartPosition, gestureTarget;
  private int gestureStartVolume;
  private int gestureStartBrightness;
  private boolean gestureExcluded, gestureConsuming;
  private volatile List<Provider.Item> cachedEpisodes;
  private volatile String cachedEpisodesParentId = "";
  private boolean loadingLiveChannels = false;
  private final ChannelRecall channelRecall = new ChannelRecall();
  private AppUpdates updates;
  private AppLanguage strings;
  private int previousOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
  private final List<String> failures = new ArrayList<>();
  private Runnable watchdog;
  private String returnOrientation = "";
  /** Software PCM gain for audio boost; shared by every player this activity builds. */
  private final GainAudioProcessor audioGain = new GainAudioProcessor();
  private Runnable sleepTask;
  private long sleepDeadlineMs = 0;
  private char[] pendingBackupPassphrase;
  private static final int REQUEST_EXPORT_BACKUP = 4101;
  private static final int REQUEST_IMPORT_BACKUP = 4102;
  private static final int REQUEST_SYNC_SCAN = 4103;
  private static final int REQUEST_SYNC_CAMERA = 4104;
  private static final int REQUEST_PICK_M3U = 4105;
  private SyncEngine syncEngine;
  private AlertDialog syncDialog;
  private TextView syncStatusText;
  private volatile boolean syncCancelled = false;

  private android.content.SharedPreferences prefs() {
    return getSharedPreferences("options", 0);
  }

  private String deviceMode() {
    String value = prefs().getString("deviceMode", "");
    return value.equals("mobile") || value.equals("tv") ? value : "";
  }

  private int modeOrientation() {
    // TV stays landscape; mobile rotates freely between portrait and landscape.
    return deviceMode().equals("tv")
        ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        : ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR;
  }

  private void applyDeviceMode() {
    if (!deviceMode().isEmpty()) {
      if (inPlayer) previousOrientation = modeOrientation();
      else setRequestedOrientation(modeOrientation());
    }
  }

  private String language() {
    return AppLanguage.language(prefs().getString("language", "en"));
  }

  private String l(String value) {
    return strings == null ? value : strings.text(value, language());
  }

  @SuppressWarnings("deprecation")
  private void applyNativeLocale() {
    java.util.Locale locale = new java.util.Locale(language());
    java.util.Locale.setDefault(locale);
    Configuration config = new Configuration(getResources().getConfiguration());
    config.setLocale(locale);
    config.setLayoutDirection(locale);
    getResources().updateConfiguration(config, getResources().getDisplayMetrics());
  }

  private void rotatePlayback() {
    if (!inPlayer) return;
    boolean landscape =
        getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    setRequestedOrientation(
        landscape
            ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
  }

  private int dp(float n) {
    return (int) (getResources().getDisplayMetrics().density * n + .5f);
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    Provider.playlistDir = new java.io.File(getFilesDir(), "playlists");
    //noinspection ResultOfMethodCallIgnored
    Provider.playlistDir.mkdirs();
    applyNativeLocale();
    applyDeviceMode();
    try (java.io.InputStream in = getAssets().open("i18n.json");
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
      byte[] buf = new byte[4096];
      int count;
      while ((count = in.read(buf)) != -1) out.write(buf, 0, count);
      strings = new AppLanguage(out.toString("UTF-8"));
    } catch (Exception ignored) {
    }
    getWindow().setStatusBarColor(Color.rgb(226, 232, 241));
    getWindow().setNavigationBarColor(Color.rgb(226, 232, 241));
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    try {
      accounts = new JSONArray(Vault.load(this));
    } catch (Exception e) {
      Toast.makeText(this, l("تعذر قراءة الحسابات؛ أضف حسابك مرة أخرى"), 1).show();
    }
    updates = new AppUpdates(this, () -> foreground && !pipActive());
    parental =
        new ParentalControls(
            this,
            () -> {
              state();
              emit("libraryReset", new JSONObject());
              historyChanged();
              favoriteChannelsChanged();
            });
    createWeb();
  }

  @SuppressWarnings("deprecation")
  private void createWeb() {
    web = new WebView(this);
    web.setBackgroundColor(Color.rgb(226, 232, 241));
    // The page scrolls inside #main; the WebView's own overlay scrollbars
    // showed as a stray teal line along the bottom edge on some devices.
    web.setHorizontalScrollBarEnabled(false);
    web.setVerticalScrollBarEnabled(false);
    web.setOverScrollMode(View.OVER_SCROLL_NEVER);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(false);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setAllowFileAccessFromFileURLs(false);
    s.setAllowUniversalAccessFromFileURLs(false);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
    s.setSupportMultipleWindows(false);
    s.setTextZoom(100);
    s.setMediaPlaybackRequiresUserGesture(true);
    web.addJavascriptInterface(new Bridge(), "Sakan");
    web.setWebViewClient(
        new WebViewClient() {
          @Override
          public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return !r.getUrl().toString().equals("https://sakan.local/index.html");
          }

          @Override
          public boolean shouldOverrideUrlLoading(WebView v, String url) {
            return !url.equals("https://sakan.local/index.html");
          }

          @Override
          public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            UriParts uri = new UriParts(r.getUrl().toString());
            if (uri.local) {
              try {
                String file = uri.path;
                if (file.isEmpty() || file.equals("/")) file = "/index.html";
                if (file.contains("..")) return denied();
                String type =
                    file.endsWith(".ttf")
                        ? "font/ttf"
                        : file.endsWith(".txt")
                            ? "text/plain"
                            : file.endsWith(".css")
                                ? "text/css"
                                : file.endsWith(".js")
                                    ? "application/javascript"
                                    : file.endsWith(".webp")
                                        ? "image/webp"
                                        : file.endsWith(".png")
                                            ? "image/png"
                                            : file.endsWith(".jpg") ? "image/jpeg" : "text/html";
                return new WebResourceResponse(type, "UTF-8", getAssets().open(file.substring(1)));
              } catch (Exception e) {
                return denied();
              }
            }
            if (!r.isForMainFrame()
                && "GET".equals(r.getMethod())
                && artwork.contains(r.getUrl().toString())) return null;
            return denied();
          }

          private WebResourceResponse denied() {
            return new WebResourceResponse(
                "text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
          }
        });
    web.setWebChromeClient(new WebChromeClient());
    webHost = new FrameLayout(this);
    webHost.setOnApplyWindowInsetsListener(
        (view, insets) -> {
          view.setPadding(
              0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
          return insets;
        });
    webHost.addView(web, new FrameLayout.LayoutParams(-1, -1));
    setContentView(webHost);
    web.loadUrl("https://sakan.local/index.html");
  }

  private static final class UriParts {
    final boolean local;
    final String path;

    UriParts(String s) {
      java.net.URI u = java.net.URI.create(s);
      local = "https".equals(u.getScheme()) && "sakan.local".equals(u.getHost());
      path = u.getPath();
    }
  }

  private JSONObject object(String value) throws Exception {
    return new JSONObject(value);
  }

  private void emit(String type, JSONObject value) {
    main.post(
        () -> {
          if (destroyed || web == null) return;
          try {
            JSONObject event = new JSONObject().put("type", type).put("data", value);
            web.evaluateJavascript(
                "window.NativeEvents&&window.NativeEvents("
                    + JSONObject.quote(event.toString())
                    + ")",
                null);
          } catch (Exception ignored) {
          }
        });
  }

  private JSONObject json(String key, Object value) {
    try {
      return new JSONObject().put(key, value);
    } catch (Exception e) {
      return new JSONObject();
    }
  }

  private String safe(Exception e) {
    if (ConnectionDiagnostics.ssl(e) || ConnectionDiagnostics.plaintextTls(e))
      return l(ConnectionDiagnostics.tls(e));
    String m = e.getMessage();
    // Wrapped socket failures carry raw host/port text in their message;
    // surface a plain explanation instead, whatever layer wrapped them.
    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
      if (cause instanceof SocketTimeoutException)
        return l("انتهت مهلة الاتصال بالسيرفر. جرّب مرة أخرى.");
      if (cause instanceof UnknownHostException)
        return l("تعذر العثور على السيرفر. راجع الرابط والإنترنت.");
      if (cause instanceof ConnectException)
        return l("السيرفر لا يرد حاليًا. جرّب مرة أخرى بعد قليل.");
      if (cause.getCause() == cause) break;
    }
    if (m == null) return l("تعذر إكمال الاتصال");
    if (e instanceof org.json.JSONException)
      return tr("The server did not return valid JSON data.", "السيرفر لم يرجع بيانات JSON صالحة.");
    return DiagnosticText.redact(l(m));
  }

  private void error(String message, String request) {
    JSONObject j = json("message", message);
    try {
      j.put("request", request);
    } catch (Exception ignored) {
    }
    emit("error", j);
  }


  // ---- Mobile downloads (DownloadManager -> Downloads/SakanIPTV) ----

  private JSONArray downloadRecords() {
    try {
      return new JSONArray(prefs().getString("downloads", "[]"));
    } catch (Exception e) {
      return new JSONArray();
    }
  }

  private void saveDownloadRecords(JSONArray records) {
    prefs().edit().putString("downloads", records.toString()).apply();
  }

  private void startDownload(String kind, String uid) {
    if (!deviceMode().equals("mobile")) {
      error(tr("Downloads are available in mobile mode.", "التحميل متاح في وضع الموبايل."), "");
      return;
    }
    Provider.Item item = store.get(kind + ":" + uid);
    if (item == null) {
      JSONObject saved = WatchHistory.find(history(), kind, uid);
      if (saved == null) saved = savedFavorite(kind, uid);
      if (saved != null) {
        item = Provider.restored(saved);
        store.put(key(kind, item), item);
      }
    }
    if (item == null || item.folder || kind.equals("live") || api == null) {
      error(tr("Choose a movie or episode to download.", "اختر فيلمًا أو حلقة للتحميل."), "");
      return;
    }
    final Provider.Item target = item;
    final Provider client = api;
    workers.submit(
        () -> {
          try {
            List<String> urls = client.streams(target, kind, "auto");
            String url = "";
            for (String candidate : urls)
              if (DownloadNames.downloadable(candidate)) {
                url = candidate;
                break;
              }
            if (url.isEmpty())
              throw new Exception(
                  tr(
                      "This stream is a playlist (HLS) and cannot be downloaded as a file.",
                      "هذا البث قائمة تشغيل (HLS) ولا يمكن تحميله كملف."));
            String fileName =
                DownloadNames.fileName(
                    target.name, target.parent, target.season, target.episodeNumber, url,
                    target.ext);
            DownloadManager manager =
                (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Request request =
                new DownloadManager.Request(android.net.Uri.parse(url))
                    .setTitle(fileName)
                    .setDescription("Sakan IPTV")
                    .setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setAllowedNetworkTypes(
                        DownloadManager.Request.NETWORK_WIFI
                            | DownloadManager.Request.NETWORK_MOBILE)
                    .setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS, "SakanIPTV/" + fileName);
            for (Map.Entry<String, String> header : client.playbackHeaders(url).entrySet())
              request.addRequestHeader(header.getKey(), header.getValue());
            long id = manager.enqueue(request);
            JSONArray records = downloadRecords();
            records.put(
                new JSONObject()
                    .put("id", id)
                    .put("title", target.name)
                    .put("parent", target.parent)
                    .put("kind", kind)
                    .put("uid", uid)
                    .put("fileName", fileName)
                    .put("createdAt", System.currentTimeMillis()));
            saveDownloadRecords(records);
            emit("downloadStarted", json("title", target.name));
            emitDownloads();
          } catch (Exception e) {
            error(safe(e), "");
          }
        });
  }

  private void emitDownloads() {
    try {
      DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
      JSONArray records = downloadRecords();
      JSONArray out = new JSONArray();
      boolean active = false;
      for (int i = records.length() - 1; i >= 0; i--) {
        JSONObject record = records.getJSONObject(i);
        long id = record.optLong("id");
        String state = "unknown";
        long downloaded = 0, total = 0;
        try (android.database.Cursor cursor =
            manager.query(new DownloadManager.Query().setFilterById(id))) {
          if (cursor != null && cursor.moveToFirst()) {
            state =
                DownloadNames.state(
                    cursor.getInt(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)));
            downloaded =
                cursor.getLong(
                    cursor.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            total =
                cursor.getLong(
                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
          }
        } catch (Exception ignored) {
        }
        if (state.equals("running") || state.equals("pending") || state.equals("paused"))
          active = true;
        out.put(
            new JSONObject()
                .put("id", id)
                .put("title", record.optString("title"))
                .put("parent", record.optString("parent"))
                .put("fileName", record.optString("fileName"))
                .put("state", state)
                .put("percent", DownloadNames.percent(downloaded, total))
                .put("downloadedBytes", downloaded)
                .put("totalBytes", total));
      }
      emit("downloads", new JSONObject().put("items", out));
      if (active && !destroyed) main.postDelayed(this::emitDownloads, 1500);
    } catch (Exception e) {
      error(safe(e), "");
    }
  }

  private void removeDownload(long id, boolean deleteFile) {
    try {
      DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
      // remove() cancels an active download; for a finished one it also
      // deletes the downloaded file.
      manager.remove(id);
      {
        JSONArray records = downloadRecords();
        JSONArray kept = new JSONArray();
        for (int i = 0; i < records.length(); i++)
          if (records.getJSONObject(i).optLong("id") != id) kept.put(records.getJSONObject(i));
        saveDownloadRecords(kept);
      }
    } catch (Exception ignored) {
    }
    emitDownloads();
  }

  private void playDownload(long id) {
    try {
      DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
      android.net.Uri uri = manager.getUriForDownloadedFile(id);
      if (uri == null) throw new Exception(tr("File not found.", "الملف غير موجود."));
      Intent intent =
          new Intent(Intent.ACTION_VIEW)
              .setDataAndType(uri, "video/*")
              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(intent);
    } catch (Exception e) {
      error(safe(e), "");
    }
  }

  private JSONObject find(String key) {
    for (int i = 0; i < accounts.length(); i++) {
      JSONObject p = accounts.optJSONObject(i);
      if (p != null && p.optString("key").equals(key)) return p;
    }
    return null;
  }

  private void state() {
    try {
      JSONArray a = new JSONArray();
      for (int i = 0; i < accounts.length(); i++) {
        JSONObject p = accounts.getJSONObject(i);
        a.put(
            new JSONObject()
                .put("key", p.optString("key"))
                .put("name", p.optString("name"))
                .put("mode", p.optString("mode")));
      }
      emit(
          "state",
          new JSONObject()
              .put("deviceMode", deviceMode())
              .put("suggestedDeviceMode", television() ? "tv" : "mobile")
              .put("accounts", a)
              .put("selected", prefs().getString("selected", ""))
              .put("format", prefs().getString("format", "auto"))
              .put("agent", prefs().getString("agent", "vlc"))
              .put("updateRepository", updates.repository())
              .put("automaticUpdates", updates.automatic())
              .put("version", "1.20.2")
              .put(
                  "bufferProfile",
                  BufferProfile.of(prefs().getString("bufferProfile", "balanced")).id)
              .put("lockedKinds", new JSONArray(parental.kinds()))
              .put("parentalEnabled", parental.enabled())
              .put("parentalUnlocked", parental.unlocked())
              .put("openLastChannel", prefs().getBoolean("openLastChannel", false))
              .put("smartReconnect", prefs().getBoolean("smartReconnect", true))
              .put("autoNextEpisode", prefs().getBoolean("autoNextEpisode", true))
              .put("pip", prefs().getBoolean("pip", true))
              .put("language", language())
              .put("theme", prefs().getString("theme", "light"))
              .put("fontSize", prefs().getString("fontSize", "normal")));
    } catch (Exception e) {
      error(safe(e), "");
    }
  }

  private void persist() throws Exception {
    Vault.save(this, accounts.toString());
  }

  private String key(String kind, Provider.Item item) {
    return kind + ":" + (item.folder ? "folder:" : "item:") + item.id;
  }

  private boolean favorite(String kind, Provider.Item item) {
    return getSharedPreferences("favorites", 0)
        .getBoolean(
            account.optString("key") + ":" + key(kind, item),
            getSharedPreferences("favorites", 0)
                .getBoolean(account.optString("key") + ":" + kind + ":" + item.id, false));
  }

  private JSONObject catalogStartJson(
      String request, String kind, int count, LinkedHashMap<String, String> categories)
      throws Exception {
    JSONObject start =
        new JSONObject().put("request", request).put("kind", kind).put("count", count);
    JSONArray c = new JSONArray();
    if (categories != null) {
      CatalogLayout layout = layout(kind);
      if (categories.containsKey("*"))
        c.put(new JSONObject().put("id", "*").put("name", categories.get("*")));
      for (String id : layout.ordered(true, categories.keySet()))
        if (!id.equals("*") && !layout.hidden(true, id))
          c.put(
              new JSONObject()
                  .put("id", id)
                  .put("name", categories.get(id))
                  .put(
                      "locked",
                      parental.categoryStored(accountKey(), kind, id)
                          || parental.kindStored(kind)));
    }
    start.put("categories", c);
    return start;
  }

  private void sendCatalogBatch(
      String event, String request, String kind, List<Provider.Item> batch, int generation)
      throws Exception {
    CatalogLayout currentLayout = layout(kind);
    JSONArray out = new JSONArray();
    for (Provider.Item item : batch) {
      if (generation != accountGeneration) return;
      if (blocked(kind, item) || hidden(currentLayout, item)) continue;
      registerArtwork(item);
      store.put(key(kind, item), item);
      out.put(item.json(kind, favorite(kind, item)));
      if (out.length() == 100) {
        emit(
            event + "Chunk",
            new JSONObject().put("request", request).put("kind", kind).put("items", out));
        out = new JSONArray();
      }
    }
    if (out.length() > 0)
      emit(
          event + "Chunk",
          new JSONObject().put("request", request).put("kind", kind).put("items", out));
  }

  private void sendItems(
      String event,
      String request,
      String kind,
      List<Provider.Item> list,
      LinkedHashMap<String, String> categories,
      int generation)
      throws Exception {
    sendItems(event, request, kind, list, categories, generation, true, "*", false);
  }

  private void sendItems(
      String event,
      String request,
      String kind,
      List<Provider.Item> list,
      LinkedHashMap<String, String> categories,
      int generation,
      boolean complete,
      String category,
      boolean update)
      throws Exception {
    if (generation != accountGeneration) return;
    CatalogLayout currentLayout = layout(kind);
    List<Provider.Item> allowed = new ArrayList<>();
    for (Provider.Item i : list) if (!blocked(kind, i) && !hidden(currentLayout, i)) allowed.add(i);
    list = arrange(kind, allowed);
    JSONObject start = catalogStartJson(request, kind, list.size(), categories);
    if (update) start.put("update", true).put("category", category);
    emit(event + "Start", start);
    sendCatalogBatch(event, request, kind, list, generation);
    if (generation != accountGeneration) return;
    emit(
        event + "End",
        json("request", request).put("kind", kind).put("complete", complete));
    main.post(
        () -> {
          if (generation != accountGeneration) return;
          favoriteItemsChanged(kind);
          // The series catalogue just landed: heal episode recents posters now
          // instead of waiting for some unrelated history change.
          if (kind.equals("series")) historyChanged();
        });
  }

  private CatalogCache catalogCache() {
    return new CatalogCache(new File(getFilesDir(), "catalog-cache"));
  }

  /** A previously loaded catalogue copy usable instantly while fresh data loads. */
  private static final class StaleCatalog {
    LinkedHashMap<String, String> categories;
    List<Provider.Item> items;
    boolean complete;
    boolean fromDisk;
    boolean fresh;
    boolean derived;
  }

  private static final class FreshCatalog {
    LinkedHashMap<String, String> categories;
    List<Provider.Item> items;
    boolean complete;
    boolean streamed;
  }

  private static List<Provider.Item> filterCategory(List<Provider.Item> all, String category) {
    List<Provider.Item> out = new ArrayList<>();
    for (Provider.Item item : all)
      if (category.equals(item.category) || item.categories.contains(category)) out.add(item);
    return out;
  }

  /**
   * Best already-known copy of kind:category — memory, then disk (even past
   * its TTL: stale content beats an error screen), then derived by filtering
   * a cached all-items library. Disk is skipped for M3U, whose item URLs can
   * carry playlist credentials; the parsed playlist itself is memory-cached.
   */
  private StaleCatalog staleCatalog(
      Provider client, String accountKey, String kind, String category) {
    boolean allowDisk = !client.m3uMode;
    List<Provider.Item> memory = cache.get(kind + ":" + category);
    if (memory != null && !memory.isEmpty()) {
      StaleCatalog stale = new StaleCatalog();
      stale.items = memory;
      stale.categories = categoryCache.get(kind);
      stale.complete = Boolean.TRUE.equals(cacheComplete.get(kind + ":" + category));
      stale.fresh = true;
      return stale;
    }
    if (allowDisk) {
      CatalogCache.Entry disk = catalogCache().read(accountKey, kind, category);
      if (disk != null && !disk.items.isEmpty()) {
        StaleCatalog stale = new StaleCatalog();
        stale.items = disk.items;
        stale.categories =
            disk.categories.isEmpty() ? categoryCache.get(kind) : disk.categories;
        stale.complete = disk.complete;
        stale.fromDisk = true;
        stale.fresh = disk.fresh(System.currentTimeMillis());
        return stale;
      }
    }
    if (!category.equals("*")) {
      List<Provider.Item> all = cache.get(kind + ":*");
      boolean fromDisk = false;
      boolean fresh = true;
      boolean complete = Boolean.TRUE.equals(cacheComplete.get(kind + ":*"));
      LinkedHashMap<String, String> cats = categoryCache.get(kind);
      if ((all == null || all.isEmpty()) && allowDisk) {
        CatalogCache.Entry disk = catalogCache().read(accountKey, kind, "*");
        if (disk != null && !disk.items.isEmpty()) {
          all = disk.items;
          fromDisk = true;
          fresh = disk.fresh(System.currentTimeMillis());
          complete = disk.complete;
          if (cats == null && !disk.categories.isEmpty()) cats = disk.categories;
        }
      }
      if (all != null && !all.isEmpty()) {
        List<Provider.Item> derived = filterCategory(all, category);
        if (!derived.isEmpty()) {
          StaleCatalog stale = new StaleCatalog();
          stale.items = derived;
          stale.categories = cats;
          stale.complete = complete;
          stale.fromDisk = fromDisk;
          stale.fresh = fresh;
          stale.derived = true;
          return stale;
        }
      }
    }
    return null;
  }

  private void rememberCatalog(
      Provider client,
      String accountKey,
      String kind,
      String category,
      LinkedHashMap<String, String> categories,
      List<Provider.Item> list,
      boolean complete) {
    cache.put(kind + ":" + category, list);
    cacheComplete.put(kind + ":" + category, complete);
    if (categories != null && !categories.isEmpty()) categoryCache.put(kind, categories);
    if (!client.m3uMode && list != null && !list.isEmpty())
      catalogCache().write(accountKey, kind, category, categories, list, complete);
  }

  /**
   * Fetches categories + items with one automatic retry on transient
   * failures. MAC libraries stream page batches to the UI as they land; if
   * the portal dies mid-stream the partial list is returned (complete=false)
   * instead of an error, and a retry only happens before the first batch so
   * the UI never sees duplicates.
   */
  private FreshCatalog fetchCatalog(
      Provider client,
      String kind,
      String category,
      boolean refresh,
      String request,
      int generation,
      int epoch,
      LinkedHashMap<String, String> staleCategories)
      throws Exception {
    LinkedHashMap<String, String> categories = categoryCache.get(kind);
    if (categories == null || refresh) {
      try {
        categories = CatalogRetry.run(() -> client.categories(kind));
        categoryCache.put(kind, categories);
      } catch (Exception e) {
        if (categories == null) categories = staleCategories;
        if (categories == null) throw e;
        // Known categories are enough to try the items; a categories hiccup
        // must not block a category that may load fine.
      }
    }
    boolean macLibrary = client.macMode && (kind.equals("vod") || kind.equals("series"));
    FreshCatalog fresh = new FreshCatalog();
    fresh.categories = categories;
    if (request != null)
      emit("catalogStart", catalogStartJson(request, kind, -1, categories));
    if (macLibrary && request != null) {
      List<Provider.Item> collected = new ArrayList<>();
      Exception failure = null;
      for (int attempt = 1; attempt <= CatalogRetry.MAX_ATTEMPTS; attempt++) {
        try {
          fresh.items =
              client.items(
                  kind,
                  category,
                  batch -> {
                    collected.addAll(batch);
                    try {
                      if (epoch == catalogEpoch(kind))
                        sendCatalogBatch("catalog", request, kind, batch, generation);
                    } catch (Exception ignored) {
                    }
                  });
          fresh.complete = client.itemsComplete();
          fresh.streamed = true;
          return fresh;
        } catch (Exception e) {
          failure = e;
          if (!collected.isEmpty()) {
            // Partial results already on screen beat an error screen.
            fresh.items = collected;
            fresh.complete = false;
            fresh.streamed = true;
            return fresh;
          }
          if (attempt == CatalogRetry.MAX_ATTEMPTS || !CatalogRetry.retryable(e)) throw e;
          Thread.sleep(CatalogRetry.RETRY_DELAY_MS);
          emit("catalogStart", catalogStartJson(request, kind, -1, categories));
        }
      }
      throw failure;
    }
    fresh.items = CatalogRetry.run(() -> client.items(kind, category));
    fresh.complete = client.itemsComplete();
    return fresh;
  }

  private void connect(JSONObject p, boolean save) {
    channelRecall.clear();
    loadingLiveChannels = false;
    subscriptionRefreshing = false;
    artwork.clear();
    catalogEpoch.clear();
    accountGeneration++;
    int generation = accountGeneration;
    api = null;
    account = null;
    cache.clear();
    cacheComplete.clear();
    store.clear();
    workers.submit(
        () -> {
          try {
            JSONObject copy = new JSONObject(p.toString());
            copy.put(
                "agent",
                prefs().getString("agent", "vlc").equals("vlc")
                    ? "VLC/3.0.21 LibVLC/3.0.21"
                    : "SakanIPTV/1.17.0");
            Provider client = new Provider(copy);
            client.login();
            main.post(
                () -> {
                  if (generation != accountGeneration || destroyed) return;
                  try {
                    if (save) {
                      boolean updated = false;
                      for (int i = 0; i < accounts.length(); i++)
                        if (accounts.getJSONObject(i).optString("key").equals(p.optString("key"))) {
                          accounts.put(i, p);
                          updated = true;
                          break;
                        }
                      if (!updated) accounts.put(p);
                      persist();
                    }
                    api = client;
                    account = p;
                    prefs().edit().putString("selected", p.optString("key")).apply();
                    state();
                    emit(
                        "connected",
                        new JSONObject()
                            .put("key", p.optString("key"))
                            .put("name", p.optString("name"))
                            .put("mode", p.optString("mode"))
                            .put("refreshTimes", refreshTimes(p.optString("key"))));
                    historyChanged();
                    favoriteChannelsChanged();
                    maybeBackfillSeriesPosters(generation);
                    refreshSubscription();
                    if (prefs().getBoolean("openLastChannel", false)) {
                      try {
                        JSONObject last =
                            new JSONObject(historyPrefs().getString(accountKey() + ":last", "{}"));
                        if (last.has("uid")
                            && !layout("live").hidden(true, last.optString("category"))
                            && !layout("live").hidden(false, last.optString("uid"))
                            && !parental.locked(accountKey(), "live", last.optString("category")))
                          historyPlay("live", last.optString("uid"), true);
                      } catch (Exception ignored) {
                      }
                    }
                  } catch (Exception e) {
                    error(safe(e), "connect");
                  }
                });
          } catch (Exception e) {
            if (generation == accountGeneration) {
              try {
                emit(
                    "error",
                    new JSONObject()
                        .put("message", safe(e))
                        .put("request", "connect")
                        .put(
                            "field",
                            e instanceof Provider.LoginFailure
                                ? ((Provider.LoginFailure) e).field
                                : e instanceof java.net.UnknownHostException
                                        || e instanceof java.net.SocketTimeoutException
                                        || ConnectionDiagnostics.ssl(e)
                                        || ConnectionDiagnostics.plaintextTls(e)
                                    ? "url"
                                    : "")
                        .put(
                            "suggestHttp",
                            p.optString("url").startsWith("https://")
                                && ConnectionDiagnostics.plaintextTls(e)));
              } catch (Exception ignored) {
                error(safe(e), "connect");
              }
            }
          }
        });
  }

  public final class Bridge {
    @JavascriptInterface
    public void call(String action, String payload) {
      main.post(
          () -> {
            try {
              dispatch(action, object(payload));
            } catch (Exception e) {
              error(safe(e), "");
            }
          });
    }
  }

  private void dispatch(String action, JSONObject data) throws Exception {
    if (parental.manages()
        && Arrays.asList(
                "edit",
                "delete",
                "save",
                "settings",
                "parental",
                "organize",
                "exportBackup",
                "importBackup",
                "syncShowQr",
                "syncScanQr")
            .contains(action)) {
      parental.require(
          () -> {
            try {
              dispatch(action, data);
            } catch (Exception e) {
              error(safe(e), "");
            }
          });
      return;
    }
    switch (action) {
      case "theme":
        // Header moon/sun toggle: persist only the theme preference (same
        // pref the Settings select writes) and echo state so they stay in sync.
        prefs()
            .edit()
            .putString("theme", data.optString("theme", "light").equals("dark") ? "dark" : "light")
            .apply();
        state();
        break;
      case "parental":
        parental.settings(
            accountKey(), data.optString("kind", "live"), data.optString("category", "*"));
        break;
      case "lockNow":
        parental.lockNow();
        break;
      case "unlockCategory":
        {
          String kind = data.optString("kind"), category = data.optString("category");
          Runnable open =
              () -> {
                state();
                try {
                  emit(
                      "sectionUnlocked",
                      new JSONObject().put("kind", kind).put("category", category));
                } catch (Exception ignored) {
                }
              };
          if (parental.locked(accountKey(), kind, category)) parental.require(open);
          else open.run();
          break;
        }
      case "unlockSection":
        {
          String kind = data.optString("kind");
          parental.require(
              () -> {
                state();
                emit("sectionUnlocked", json("kind", kind));
              });
          break;
        }
      case "history":
        historyChanged();
        break;
      case "subscription":
        refreshSubscription();
        break;
      case "historyPlay":
        historyPlay(data.optString("kind"), data.optString("uid"), data.optBoolean("restart"));
        break;
      case "clearHistory":
        {
          if (parental.manages()) {
            parental.require(
                () -> {
                  clearWatchHistory(data.optString("kind"));
                });
          } else {
            clearWatchHistory(data.optString("kind"));
          }
          break;
        }
      case "diagnostics":
        connectionTest();
        break;
      case "expiryDiagnostics":
        {
          Provider client = api;
          int generation = accountGeneration;
          workers.submit(
              () -> {
                JSONObject diag =
                    client == null ? new JSONObject() : client.expiryDiagnostics();
                main.post(
                    () -> {
                      if (generation != accountGeneration || destroyed) return;
                      emit("expiryDiagnostics", diag);
                      // A date found by diagnostics should show on Home too.
                      refreshSubscription();
                    });
              });
          break;
        }
      case "copyText":
        {
          String text = data.optString("text", "");
          if (!text.isEmpty() && text.length() <= 20000) {
            android.content.ClipboardManager clipboard =
                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (clipboard != null)
              clipboard.setPrimaryClip(
                  android.content.ClipData.newPlainText("Sakan IPTV", text));
          }
          break;
        }
      case "previewBounds":
        previewBounds(data);
        break;
      case "expandPreview":
        expandPreview();
        break;
      case "stopPreview":
        if (inPlayer && previewMode) stopPlayer();
        break;
      case "itemOptions":
        {
          Provider.Item item = optionItem(data.optString("kind"), data.optString("uid"));
          if (item != null) showItemOptions(item, data.optString("kind"));
          break;
        }
      case "categoryOptions":
        {
          String kind = data.optString("kind");
          String category = data.optString("category");
          if (account != null
              && Arrays.asList("live", "vod", "series").contains(kind)
              && !category.isEmpty()
              && !category.equals("*")) {
            List<String> visible = new ArrayList<>();
            JSONArray rows = data.optJSONArray("visible");
            if (rows != null)
              for (int i = 0; i < rows.length(); i++) {
                String id = rows.optString(i);
                if (!id.isEmpty() && !id.equals("*") && !visible.contains(id)) visible.add(id);
              }
            if (!visible.contains(category)) visible.add(category);
            String name = data.optString("name", category);
            if (parental.enabled() && !parental.unlocked())
              parental.require(() -> showCategoryOptions(kind, category, name, visible));
            else showCategoryOptions(kind, category, name, visible);
          }
          break;
        }
      case "categoryBulk":
        {
          String kind = data.optString("kind");
          String bulkAction = data.optString("action");
          List<String> selected = new ArrayList<>();
          JSONArray rows = data.optJSONArray("categories");
          if (rows != null)
            for (int i = 0; i < rows.length(); i++) {
              String id = rows.optString(i);
              if (!id.isEmpty() && !id.equals("*") && !selected.contains(id)) selected.add(id);
            }
          List<String> visible = new ArrayList<>();
          JSONArray visibleRows = data.optJSONArray("visible");
          if (visibleRows != null)
            for (int i = 0; i < visibleRows.length(); i++) {
              String id = visibleRows.optString(i);
              if (!id.isEmpty() && !id.equals("*") && !visible.contains(id)) visible.add(id);
            }
          if (account != null
              && Arrays.asList("live", "vod", "series").contains(kind)
              && !selected.isEmpty()
              && Arrays.asList("hide", "lock", "unlock", "top", "up", "down").contains(bulkAction))
            bulkCategoryLayout(kind, bulkAction, selected, visible);
          break;
        }
      case "organize":
        {
          String organizeKind = data.optString("kind", "live");
          if (parental.enabled() && !parental.unlocked())
            parental.require(() -> organizeMenu(organizeKind));
          else organizeMenu(organizeKind);
          break;
        }
      case "guide":
        {
          Provider.Item channel = store.get("live:" + data.optString("uid"));
          if (channel == null) {
            JSONObject saved = WatchHistory.find(history(), "live", data.optString("uid"));
            if (saved == null) saved = savedFavorite(data.optString("uid"));
            if (saved != null) channel = Provider.restored(saved);
          }
          if (channel == null)
            throw new Exception(tr("Select a channel first.", "اختر قناة أولًا."));
          showGuide(channel, "");
          break;
        }
      case "details":
        {
          Provider.Item known = store.get(data.optString("kind") + ":" + data.optString("uid"));
          String kind = data.optString("kind");
          if (known == null) {
            JSONObject saved = WatchHistory.find(history(), kind, data.optString("uid"));
            if (saved != null) known = Provider.restored(saved);
          }
          final Provider.Item item = known;
          if (item == null) break;
          if (blocked(kind, item)) {
            parental.require(
                () -> {
                  try {
                    dispatch(action, data);
                  } catch (Exception e) {
                    error(safe(e), "");
                  }
                });
            break;
          }
          Provider client = api;
          int g = accountGeneration;
          workers.submit(
              () -> {
                try {
                  Provider.Item result = client.details(item, kind);
                  if (g == accountGeneration) {
                    registerArtwork(result);
                  }
                  if (g == accountGeneration)
                    emit("details", result.json(kind, favorite(kind, result)));
                } catch (Exception e) {
                  if (g == accountGeneration) {
                    JSONObject failure = json("message", safe(e));
                    try {
                      failure.put("kind", kind);
                      failure.put("uid", (item.folder ? "folder:" : "item:") + item.id);
                    } catch (Exception ignored) {
                    }
                    emit("detailsError", failure);
                  }
                }
              });
          break;
        }
      case "ready":
        state();
        break;
      case "deviceMode":
        {
          String mode = data.optString("mode");
          if (!mode.equals("mobile") && !mode.equals("tv"))
            throw new Exception(tr("Choose Mobile or TV.", "اختر موبايل أو شاشة."));
          if (!prefs().edit().putString("deviceMode", mode).commit())
            throw new Exception(
                tr(
                    "Could not save device mode. Try again.",
                    "تعذر حفظ نوع الجهاز. حاول مرة أخرى."));
          applyDeviceMode();
          state();
          break;
        }
      case "checkUpdates":
        {
          String repo = data.optString("repository", updates.repository());
          updates.configure(repo, data.optBoolean("automatic", updates.automatic()));
          updates.check(true);
          break;
        }
      case "cancelPlay":
        playGeneration++;
        break;
      case "connect":
        {
          if (deviceMode().isEmpty())
            throw new Exception(tr("Choose Mobile or TV first.", "اختر موبايل أو شاشة أولًا."));
          JSONObject p = find(data.optString("key"));
          if (p == null) throw new Exception(l("الحساب غير موجود"));
          connect(p, false);
          break;
        }
      case "edit":
        {
          JSONObject p = find(data.optString("key"));
          if (p != null) emit("edit", p);
          break;
        }
      case "save":
        {
          if (deviceMode().isEmpty())
            throw new Exception(tr("Choose Mobile or TV first.", "اختر موبايل أو شاشة أولًا."));
          JSONObject p = new JSONObject();
          String existing = data.optString("key");
          p.put("key", find(existing) == null ? UUID.randomUUID().toString() : existing);
          p.put(
              "name",
              data.optString("name").trim().isEmpty()
                  ? l("اشتراكي")
                  : data.optString("name").trim());
          String mode = data.optString("mode");
          if (!mode.equals("MAC") && !mode.equals("XTREAM") && !mode.equals("M3U"))
            throw new Exception(l("نوع حساب غير صحيح"));
          p.put("mode", mode);
          String pickedFile = mode.equals("M3U") ? data.optString("playlistFile").trim() : "";
          if (!pickedFile.isEmpty()) {
            // Move the picked copy to this account's own file so it stays
            // with the subscription (app-private storage).
            java.io.File dir = Provider.playlistDir;
            java.io.File source =
                dir == null ? null : new java.io.File(dir, new java.io.File(pickedFile).getName());
            String targetName = p.optString("key") + ".m3u";
            java.io.File target = dir == null ? null : new java.io.File(dir, targetName);
            if (source == null || !source.isFile() || target == null)
              throw new Exception(
                  tr(
                      "The chosen M3U file could not be read. Choose it again.",
                      "تعذر قراءة ملف M3U المختار. اختره مرة أخرى."));
            if (!source.getCanonicalPath().equals(target.getCanonicalPath())) {
              try (InputStream in = new java.io.FileInputStream(source);
                  OutputStream out = new java.io.FileOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
              }
              //noinspection ResultOfMethodCallIgnored
              source.delete();
            }
            p.put("playlistFile", targetName);
            p.put("url", "");
          } else {
            p.put("playlistFile", "");
            p.put(
                "url",
                mode.equals("M3U")
                    ? Provider.normalizePlaylistUrl(data.optString("url"))
                    : Provider.normalize(data.optString("url")));
          }
          for (String field : new String[] {"user", "pass", "mac", "serial", "device", "epg"})
            p.put(
                field, field.equals("pass") ? data.optString(field) : data.optString(field).trim());
          if (mode.equals("M3U") && !p.optString("epg").isEmpty())
            p.put("epg", Provider.normalizePlaylistUrl(p.optString("epg")));
          if (mode.equals("XTREAM")
              && (p.optString("user").isEmpty() || p.optString("pass").isEmpty()))
            throw new Exception(l("أدخل اسم المستخدم وكلمة المرور"));
          connect(p, true);
          break;
        }
      case "pickM3uFile":
        {
          Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
          intent.addCategory(Intent.CATEGORY_OPENABLE);
          intent.setType("*/*");
          intent.putExtra(
              Intent.EXTRA_MIME_TYPES,
              new String[] {
                "audio/x-mpegurl",
                "application/x-mpegurl",
                "audio/mpegurl",
                "application/vnd.apple.mpegurl",
                "text/plain",
                "application/octet-stream",
                "*/*"
              });
          try {
            startActivityForResult(intent, REQUEST_PICK_M3U);
          } catch (ActivityNotFoundException e) {
            emit(
                "m3uFileError",
                json(
                    "message",
                    tr(
                        "No file app on this device to choose an M3U file.",
                        "لا يوجد تطبيق ملفات على هذا الجهاز لاختيار ملف M3U.")));
          }
          break;
        }
      case "delete":
        {
          String id = data.optString("key");
          for (int i = 0; i < accounts.length(); i++)
            if (accounts.getJSONObject(i).optString("key").equals(id)) {
              accounts.remove(i);
              break;
            }
          persist();
          if (Provider.playlistDir != null)
            //noinspection ResultOfMethodCallIgnored
            new java.io.File(Provider.playlistDir, id + ".m3u").delete();
          if (account != null && account.optString("key").equals(id)) {
            api = null;
            account = null;
            accountGeneration++;
            cache.clear();
    cacheComplete.clear();
            categoryCache.clear();
            store.clear();
            emit("disconnected", new JSONObject());
          }
          state();
          break;
        }
      case "catalog":
        {
          Provider client = api;
          if (client == null) throw new Exception(l("أضف حسابًا واتصل به أولًا"));
          String kind = data.optString("kind", "live"),
              category = data.optString("category", "*"),
              request = data.optString("request");
          if (parental.locked(accountKey(), kind, category)) {
            error(
                tr(
                    "This section is PIN protected. Unlock it from the navigation menu.",
                    "هذا القسم محمي برقم سري. افتحه من القائمة الرئيسية."),
                request);
            break;
          }
          if (!Arrays.asList("live", "vod", "series").contains(kind))
            throw new Exception(l("مكتبة غير صحيحة"));
          if (kind.equals("series") && client.m3uMode) {
            error(l("المسلسلات غير متاحة لقوائم M3U حاليًا"), request);
            break;
          }
          int generation = accountGeneration;
          String refreshAccountKey = accountKey();
          boolean refresh = data.optBoolean("refresh");
          if (refresh) catalogEpoch.put(kind, catalogEpoch(kind) + 1);
          int epoch = catalogEpoch(kind);
          // Never clear the cached copy before a refresh: if the server
          // times out, the stale library is shown instead of an error.
          workers.submit(
              () -> {
                String flightKey = kind + ":" + category;
                catalogInFlight.add(flightKey);
                try {
                  StaleCatalog stale = staleCatalog(client, refreshAccountKey, kind, category);
                  if (!refresh && stale != null) {
                    cache.put(kind + ":" + category, stale.items);
                    cacheComplete.put(kind + ":" + category, stale.complete);
                    sendItems(
                        "catalog",
                        request,
                        kind,
                        stale.items,
                        stale.categories,
                        generation,
                        stale.complete,
                        category,
                        false);
                    boolean needsBackground =
                        stale.derived || (stale.fromDisk && !stale.fresh);
                    // Never let a silent catalogue refresh compete with
                    // playback bandwidth; the stale copy is already shown.
                    if (!needsBackground || (inPlayer && player != null && player.isPlaying()))
                      return;
                    try {
                      FreshCatalog fresh =
                          fetchCatalog(
                              client, kind, category, false, null, generation, epoch,
                              stale.categories);
                      if (generation == accountGeneration && epoch == catalogEpoch(kind)) {
                        rememberCatalog(
                            client, refreshAccountKey, kind, category, fresh.categories,
                            fresh.items, fresh.complete);
                        sendItems(
                            "catalog",
                            "update:" + kind + ":" + category + ":" + System.nanoTime(),
                            kind,
                            fresh.items,
                            fresh.categories,
                            generation,
                            fresh.complete,
                            category,
                            true);
                      }
                    } catch (Exception ignored) {
                      // Stale copy stays on screen; no error for a silent refresh.
                    }
                    return;
                  }
                  try {
                    FreshCatalog fresh =
                        fetchCatalog(
                            client, kind, category, refresh, request, generation, epoch,
                            stale == null ? null : stale.categories);
                    if (epoch != catalogEpoch(kind)) return;
                    if (generation == accountGeneration)
                      rememberCatalog(
                          client, refreshAccountKey, kind, category, fresh.categories,
                          fresh.items, fresh.complete);
                    if (fresh.streamed) {
                      emit(
                          "catalogEnd",
                          json("request", request)
                              .put("kind", kind)
                              .put("complete", fresh.complete));
                      main.post(
                          () -> {
                            if (generation != accountGeneration) return;
                            favoriteItemsChanged(kind);
                            if (kind.equals("series")) historyChanged();
                          });
                    } else {
                      sendItems(
                          "catalog",
                          request,
                          kind,
                          fresh.items,
                          fresh.categories,
                          generation,
                          fresh.complete,
                          category,
                          false);
                    }
                    if (refresh
                        && generation == accountGeneration
                        && epoch == catalogEpoch(kind)) {
                      recordRefresh(refreshAccountKey, kind);
                      main.post(this::refreshSubscription);
                    }
                  } catch (Exception e) {
                    if (stale != null && generation == accountGeneration
                        && epoch == catalogEpoch(kind)) {
                      // Retries exhausted: show the last good copy and say
                      // the refresh failed, instead of an empty error screen.
                      sendItems(
                          "catalog",
                          request,
                          kind,
                          stale.items,
                          stale.categories,
                          generation,
                          stale.complete,
                          category,
                          false);
                      error(safe(e), request);
                    } else throw e;
                  }
                } catch (Exception e) {
                  if (generation == accountGeneration) error(safe(e), request);
                } finally {
                  catalogInFlight.remove(flightKey);
                }
              });
          break;
        }
      case "categoryCounts":
        {
          Provider client = api;
          if (client == null) break;
          String kind = data.optString("kind", "vod");
          if (!Arrays.asList("live", "vod", "series").contains(kind)) break;
          List<String> ids = new ArrayList<>();
          JSONArray requested = data.optJSONArray("categories");
          if (requested != null)
            for (int i = 0; i < requested.length() && ids.size() < 400; i++) {
              String id = requested.optString(i, "").trim();
              if (!id.isEmpty() && !id.equals("*") && !ids.contains(id)) ids.add(id);
            }
          if (!ids.isEmpty()) resolveCategoryCounts(client, kind, ids, accountGeneration);
          break;
        }
      case "episodes":
        {
          Provider client = api;
          if (client == null) break;
          Provider.Item series = store.get("series:" + data.optString("uid"));
          String request = data.optString("request");
          int generation = accountGeneration;
          if (series != null && blocked("series", series)) {
            parental.require(
                () -> {
                  try {
                    dispatch(action, data);
                  } catch (Exception e) {
                    error(safe(e), "");
                  }
                });
            break;
          }
          if (series == null || !series.folder) throw new Exception(l("اختر مسلسلًا من القائمة"));
          workers.submit(
              () -> {
                try {
                  List<Provider.Item> episodes = client.episodes(series);
                  if (generation != accountGeneration) return;
                  cachedEpisodes = episodes;
                  cachedEpisodesParentId = series.id;
                  registerArtwork(series);
                  emit("details", series.json("series", favorite("series", series)));
                  sendItems("episodes", request, "series", episodes, null, generation);
                } catch (Exception e) {
                  if (generation == accountGeneration) error(safe(e), request);
                }
              });
          break;
        }
      case "play":
        {
          String kind = data.optString("kind");
          if (kind.equals("live") && data.optBoolean("preview")) {
            if (inPlayer
                && previewEligible
                && playing != null
                && ("item:" + playing.id).equals(data.optString("uid"))) {
              if (previewMode) expandPreview();
              break;
            }
            previewMode = true;
            previewEligible = true;
          }
          Provider.Item item = store.get(kind + ":" + data.optString("uid"));
          if ((item == null || api != null && api.macMode && item.cmd.isEmpty())
              && (WatchHistory.find(history(), kind, data.optString("uid")) != null
                  || savedFavorite(kind, data.optString("uid")) != null)) {
            historyPlay(kind, data.optString("uid"), data.optBoolean("restart"));
            break;
          }
          if (item == null || item.folder) throw new Exception(l("اختر قناة أو حلقة من القائمة"));
          if (data.optBoolean("restart")) beginPlayback(item, kind, 0, true);
          else startPlayback(item, kind);
          break;
        }
      case "favorite":
        {
          String kind = data.optString("kind");
          Provider.Item item = store.get(kind + ":" + data.optString("uid"));
          if (item == null) {
            JSONObject saved = WatchHistory.find(history(), kind, data.optString("uid"));
            if (saved == null) saved = savedFavorite(kind, data.optString("uid"));
            if (saved != null) {
              item = Provider.restored(saved);
              store.put(key(kind, item), item);
            }
          }
          if (item == null || account == null) break;
          boolean value = !favorite(kind, item);
          getSharedPreferences("favorites", 0)
              .edit()
              .putBoolean(account.optString("key") + ":" + key(kind, item), value)
              .putBoolean(account.optString("key") + ":" + kind + ":" + item.id, value)
              .apply();
          emit(
              "favorite",
              new JSONObject()
                  .put("kind", kind)
                  .put("uid", data.optString("uid"))
                  .put("favorite", value));
          favoriteChannelsChanged();
          historyChanged();
          break;
        }
      case "download":
        startDownload(data.optString("kind"), data.optString("uid"));
        break;
      case "downloadsList":
        emitDownloads();
        break;
      case "downloadCancel":
      case "downloadDelete":
        removeDownload(data.optLong("id"), action.equals("downloadDelete"));
        break;
      case "downloadPlay":
        playDownload(data.optLong("id"));
        break;
      case "exportBackup":
        promptBackup(true);
        break;
      case "importBackup":
        promptBackup(false);
        break;
      case "syncShowQr":
        showSyncQr();
        break;
      case "syncScanQr":
        scanSyncQr();
        break;
      case "settings":
        {
          String mode = data.optString("deviceMode", deviceMode());
          if (mode.equals("mobile") || mode.equals("tv"))
            prefs().edit().putString("deviceMode", mode).apply();
          applyDeviceMode();
          updates.configure(
              data.optString("updateRepository", updates.repository()),
              data.optBoolean("automaticUpdates", updates.automatic()));
          String f = data.optString("format", "auto"), agent = data.optString("agent", "vlc");
          if (!Arrays.asList("auto", "hls", "ts").contains(f)) f = "auto";
          if (!Arrays.asList("vlc", "sakan").contains(agent)) agent = "vlc";
          prefs()
              .edit()
              .putString(
                  "bufferProfile",
                  BufferProfile.of(
                          data.optString(
                              "bufferProfile", prefs().getString("bufferProfile", "balanced")))
                      .id)
              .putBoolean(
                  "openLastChannel",
                  data.optBoolean("openLastChannel", prefs().getBoolean("openLastChannel", false)))
              .putBoolean(
                  "smartReconnect",
                  data.optBoolean("smartReconnect", prefs().getBoolean("smartReconnect", true)))
              .putBoolean(
                  "autoNextEpisode",
                  data.optBoolean("autoNextEpisode", prefs().getBoolean("autoNextEpisode", true)))
              .putBoolean("pip", data.optBoolean("pip", prefs().getBoolean("pip", true)))
              .putString("format", f)
              .putString("agent", agent)
              .putString("language", AppLanguage.language(data.optString("language", language())))
              .putString(
                  "theme", data.optString("theme", "light").equals("dark") ? "dark" : "light")
              .putString(
                  "fontSize",
                  Arrays.asList("small", "normal", "large", "xlarge")
                          .contains(data.optString("fontSize", "normal"))
                      ? data.optString("fontSize", "normal")
                      : "normal")
              .apply();
          applyNativeLocale();
          if (api != null)
            api.profile.put(
                "agent", agent.equals("vlc") ? "VLC/3.0.21 LibVLC/3.0.21" : "SakanIPTV/1.17.0");
          state();
          emit("toast", json("message", l("تم حفظ إعدادات التشغيل")));
          break;
        }
    }
  }

  // App-wide focus identity (user chose palette 1, electric blue):
  // gradient #38bdf8 -> #0ea5e9 with a white ring inside a dark
  // outline, matching the web UI --focus/--focus-deep tokens. One
  // identity everywhere; yellow home focus and magenta-pink player
  // focus were both removed.
  private static final int FOCUS_BLUE = 0xff38bdf8;
  private static final int FOCUS_BLUE_DEEP = 0xff0ea5e9;
  private static final int FOCUS_DARK = 0xff04121f;

  /** Layered focus drawable: dark outline, white ring, blue fill. */
  private android.graphics.drawable.Drawable playerFocusDrawable(boolean oval) {
    android.graphics.drawable.GradientDrawable outer =
        new android.graphics.drawable.GradientDrawable();
    outer.setColor(FOCUS_DARK);
    android.graphics.drawable.GradientDrawable ring =
        new android.graphics.drawable.GradientDrawable();
    ring.setColor(Color.WHITE);
    android.graphics.drawable.GradientDrawable fill =
        new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {FOCUS_BLUE, FOCUS_BLUE_DEEP});
    if (oval) {
      outer.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      fill.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    } else {
      outer.setCornerRadius(dp(9));
      ring.setCornerRadius(dp(7));
      fill.setCornerRadius(dp(5));
    }
    android.graphics.drawable.LayerDrawable layers =
        new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[] {outer, ring, fill});
    layers.setLayerInset(1, dp(3), dp(3), dp(3), dp(3));
    layers.setLayerInset(2, dp(6), dp(6), dp(6), dp(6));
    return layers;
  }

  private Button playerButton(String label, Runnable action) {
    Button b = new Button(this);
    b.setText(label);
    b.setTextSize(13);
    b.setTextColor(Color.WHITE);
    b.setAllCaps(false);
    b.setMinWidth(0);
    b.setMinHeight(0);
    b.setPadding(dp(8), 0, dp(8), 0);
    b.setFocusable(true);
    b.setFocusableInTouchMode(true);
    android.graphics.drawable.StateListDrawable background =
        new android.graphics.drawable.StateListDrawable();
    for (int i = 0; i < 3; i++) {
      android.graphics.drawable.GradientDrawable shape =
          new android.graphics.drawable.GradientDrawable();
      shape.setColor(i == 0 ? FOCUS_BLUE : i == 1 ? 0xee0284c7 : 0xb31c4358);
      shape.setCornerRadius(dp(6));
      shape.setStroke(i == 0 ? dp(3) : dp(1), i == 0 ? Color.WHITE : i < 2 ? 0xff7dd3fc : 0x668bbbcf);
      background.addState(
          i == 0
              ? new int[] {android.R.attr.state_focused}
              : i == 1 ? new int[] {android.R.attr.state_pressed} : new int[] {},
          shape);
    }
    b.setBackground(background);
    b.setTextColor(
        new android.content.res.ColorStateList(
            new int[][] {
              new int[] {android.R.attr.state_focused}, new int[] {}
            },
            new int[] {Color.WHITE, Color.WHITE}));
    // Swap the background directly on focus change as well: relying on
    // the state list alone left some TV controls with no visible focus.
    b.setOnFocusChangeListener(
        (v, focused) -> {
          v.setBackground(focused ? playerFocusDrawable(false) : background);
          ((Button) v).setTextColor(Color.WHITE);
          v.setScaleX(focused ? 1.08f : 1f);
          v.setScaleY(focused ? 1.08f : 1f);
          v.setElevation(focused ? dp(10) : 0);
          if (focused) scheduleControlsHide();
        });
    b.setOnClickListener(
        v -> {
          scheduleControlsHide();
          action.run();
        });
    return b;
  }

  private Provider.Item optionItem(String kind, String uid) {
    Provider.Item item = store.get(kind + ":" + uid);
    if (item != null) return item;
    JSONObject saved = WatchHistory.find(history(), kind, uid);
    if (saved == null) saved = savedFavorite(kind, uid);
    return saved == null ? null : Provider.restored(saved);
  }

  private void showItemOptions(Provider.Item item, String kind) {
    if (item == null || account == null) return;
    int generation = accountGeneration;
    if (blocked(kind, item)) {
      parental.require(() -> showItemOptions(item, kind));
      return;
    }
    List<String> labels = new ArrayList<>();
    List<String> icons = new ArrayList<>();
    List<Runnable> actions = new ArrayList<>();
    String uid = (item.folder ? "folder:" : "item:") + item.id;
    if (!item.folder) {
      labels.add(tr("Watch now", "شاهد الآن"));
      icons.add("▶");
      actions.add(
          () -> {
            closeOverlay();
            try {
              dispatch("play", new JSONObject().put("kind", kind).put("uid", uid));
            } catch (Exception e) {
              error(safe(e), "");
            }
          });
    }
    labels.add(
        favorite(kind, item)
            ? tr("Remove from favorites", "إزالة من المفضلة")
            : tr("Add to favorites", "إضافة إلى المفضلة"));
    icons.add(favorite(kind, item) ? "★" : "☆");
    actions.add(
        () -> {
          try {
            dispatch("favorite", new JSONObject().put("kind", kind).put("uid", uid));
          } catch (Exception e) {
            error(safe(e), "");
          }
        });
    if (kind.equals("live")) {
      labels.add(tr("Programme guide / Catch-up", "دليل البرامج والإعادة"));
      icons.add("◷");
      actions.add(() -> showGuide(item, ""));
    }
    labels.add(tr("Open category", "فتح الباقة"));
    icons.add("▦");
    actions.add(
        () -> {
          if (inPlayer) stopPlayer();
          try {
            dispatch(
                "unlockCategory",
                new JSONObject().put("kind", kind).put("category", item.category));
          } catch (Exception e) {
            error(safe(e), "");
          }
        });
    labels.add(tr("Move to top", "نقل للبداية"));
    icons.add("↑");
    actions.add(() -> editItemLayout(kind, item, false));
    labels.add(tr("Hide channel / title", "إخفاء القناة / العنوان"));
    icons.add("⊘");
    actions.add(
        () ->
            new AlertDialog.Builder(this)
                .setTitle(item.name)
                .setMessage(
                    tr(
                        "Hide this item? Restore it through Settings > Show / hide categories"
                            + " and channels.",
                        "إخفاء هذا العنصر؟ يمكنك إظهاره مجددًا من الإعدادات ← إظهار وإخفاء"
                            + " الباقات والقنوات."))
                .setPositiveButton(tr("Hide", "إخفاء"), (d, w) -> editItemLayout(kind, item, true))
                .setNegativeButton(tr("Cancel", "إلغاء"), null)
                .show());
    labels.add(tr("Parental controls", "الرقابة الأبوية"));
    icons.add("⛨");
    actions.add(() -> parental.settings(accountKey(), kind, item.category));
    showOptionsSheet(
        item.name,
        kind.equals("live")
            ? tr("Live channel", "قناة مباشرة")
            : kind.equals("vod") ? tr("Movie", "فيلم") : tr("Series", "مسلسل"),
        item,
        labels,
        icons,
        actions,
        generation);
  }

  /** Long-press options for one real category (hide / move / PIN lock). */
  private void showCategoryOptions(
      String kind, String category, String name, List<String> visible) {
    if (account == null) return;
    int generation = accountGeneration;
    int index = visible.indexOf(category);
    boolean stored = parental.categoryStored(accountKey(), kind, category);
    List<String> labels = new ArrayList<>();
    List<String> icons = new ArrayList<>();
    List<Runnable> actions = new ArrayList<>();
    labels.add(tr("Open category", "فتح القسم"));
    icons.add("▦");
    actions.add(
        () -> {
          try {
            dispatch(
                "unlockCategory",
                new JSONObject().put("kind", kind).put("category", category));
          } catch (Exception e) {
            error(safe(e), "");
          }
        });
    if (index > 0) {
      labels.add(tr("Move up", "نقل لأعلى"));
      icons.add("↑");
      actions.add(() -> editCategoryLayout(kind, category, visible, "up"));
      labels.add(tr("Move to top", "نقل للبداية"));
      icons.add("⇑");
      actions.add(() -> editCategoryLayout(kind, category, visible, "top"));
    }
    if (index >= 0 && index < visible.size() - 1) {
      labels.add(tr("Move down", "نقل لأسفل"));
      icons.add("↓");
      actions.add(() -> editCategoryLayout(kind, category, visible, "down"));
    }
    labels.add(tr("Hide category", "إخفاء القسم"));
    icons.add("⊘");
    actions.add(
        () ->
            new AlertDialog.Builder(this)
                .setTitle(name)
                .setMessage(
                    tr(
                        "Hide this category? Restore it through Settings > Show / hide"
                            + " categories and channels.",
                        "إخفاء هذا القسم؟ يمكنك إظهاره مجددًا من الإعدادات ← إظهار وإخفاء"
                            + " الباقات والقنوات."))
                .setPositiveButton(
                    tr("Hide", "إخفاء"),
                    (d, w) -> editCategoryLayout(kind, category, visible, "hide"))
                .setNegativeButton(tr("Cancel", "إلغاء"), null)
                .show());
    labels.add(
        stored
            ? tr("Remove PIN lock", "إلغاء قفل الرمز")
            : parental.enabled()
                ? tr("Lock with PIN", "قفل برمز")
                : tr("Lock with PIN (create PIN)", "قفل برمز (إنشاء رقم سري)"));
    icons.add(stored ? "🔓" : "🔒");
    actions.add(
        () ->
            parental.toggleCategory(
                accountKey(),
                kind,
                category,
                () -> {
                  boolean nowStored = parental.categoryStored(accountKey(), kind, category);
                  emitCategoryFocus(kind, category);
                  Toast.makeText(
                          this,
                          nowStored
                              ? tr(
                                  "Category locked. Opening it asks for the PIN.",
                                  "تم قفل القسم. فتحه سيطلب الرقم السري.")
                              : tr("PIN lock removed.", "تم إلغاء قفل الرمز."),
                          0)
                      .show();
                }));
    labels.add(tr("Select multiple", "تحديد متعدد"));
    icons.add("☑");
    actions.add(
        () -> {
          try {
            emit(
                "categorySelectMode",
                new JSONObject().put("kind", kind).put("category", category));
          } catch (Exception ignored) {
          }
        });
    labels.add(tr("Show / hide categories", "إظهار وإخفاء الباقات"));
    icons.add("⚙");
    actions.add(() -> organizeMenu(kind));
    String section =
        kind.equals("live")
            ? tr("Live TV category", "قسم بث مباشر")
            : kind.equals("vod")
                ? tr("Movies category", "قسم أفلام")
                : tr("Series category", "قسم مسلسلات");
    showOptionsSheet(name, section, null, labels, icons, actions, generation);
  }

  private void emitCategoryFocus(String kind, String category) {
    try {
      emit("categoryFocus", new JSONObject().put("kind", kind).put("category", category));
    } catch (Exception ignored) {
    }
  }

  private void editCategoryLayout(
      String kind, String category, List<String> visible, String action) {
    if (parental.manages()) {
      parental.require(() -> editCategoryLayout(kind, category, visible, action));
      return;
    }
    int index = visible.indexOf(category);
    CatalogLayout value = layout(kind);
    String focus = category;
    String message;
    switch (action) {
      case "hide":
        value.hide(true, category, true);
        focus =
            index >= 0 && index + 1 < visible.size()
                ? visible.get(index + 1)
                : index > 0 ? visible.get(index - 1) : "";
        message =
            tr(
                "Hidden. Restore it from Show / hide in Settings.",
                "تم الإخفاء. يمكنك إظهاره من إظهار وإخفاء في الإعدادات.");
        break;
      case "up":
        if (index > 0) value.move(true, category, visible.get(index - 1), visible);
        message = tr("Moved up.", "تم النقل لأعلى.");
        break;
      case "down":
        if (index >= 0 && index < visible.size() - 1)
          value.move(
              true,
              category,
              index + 2 < visible.size() ? visible.get(index + 2) : null,
              visible);
        message = tr("Moved down.", "تم النقل لأسفل.");
        break;
      default:
        if (!visible.isEmpty()) value.move(true, category, visible.get(0), visible);
        message = tr("Moved to the top.", "تم النقل للبداية.");
        break;
    }
    emitCategoryFocus(kind, focus);
    saveLayout(kind, value);
    Toast.makeText(this, message, 0).show();
  }

  /** Applies one bulk action to many categories atomically. */
  private void bulkCategoryLayout(
      String kind, String action, List<String> selected, List<String> visible) {
    if ((action.equals("hide") || action.equals("top") || action.equals("up")
            || action.equals("down"))
        && parental.manages()) {
      parental.require(() -> bulkCategoryLayout(kind, action, selected, visible));
      return;
    }
    int count = selected.size();
    switch (action) {
      case "hide":
        {
          CatalogLayout value = layout(kind);
          value.hideAll(true, selected);
          String focus = "";
          for (String id : visible)
            if (!selected.contains(id)) {
              focus = id;
              break;
            }
          emitCategoryFocus(kind, focus);
          saveLayout(kind, value);
          Toast.makeText(
                  this,
                  tr(
                      count + " categories hidden. Restore them from Show / hide in Settings.",
                      "تم إخفاء " + count + " قسم. يمكنك إظهارها من إظهار وإخفاء في الإعدادات."),
                  0)
              .show();
          break;
        }
      case "top":
        {
          CatalogLayout value = layout(kind);
          value.moveAllToTop(true, selected, visible);
          emitCategoryFocus(kind, selected.get(0));
          saveLayout(kind, value);
          Toast.makeText(
                  this,
                  tr(
                      count + " categories moved to the top.",
                      "تم نقل " + count + " قسم للبداية."),
                  0)
              .show();
          break;
        }
      case "up":
      case "down":
        {
          // One step, staying in select mode so it can repeat; focus
          // stays on the action button (no categoryFocus emit).
          CatalogLayout value = layout(kind);
          boolean moved =
              value.moveAll(true, selected, visible, action.equals("up") ? -1 : 1);
          saveLayout(kind, value);
          Toast.makeText(
                  this,
                  moved
                      ? action.equals("up")
                          ? tr("Moved up.", "تم التحريك لفوق.")
                          : tr("Moved down.", "تم التحريك لتحت.")
                      : tr("Already at the edge.", "وصلت للحد بالفعل."),
                  0)
              .show();
          break;
        }
      default:
        {
          boolean lock = action.equals("lock");
          parental.setCategories(
              accountKey(),
              kind,
              selected,
              lock,
              () -> {
                emitCategoryFocus(kind, selected.get(0));
                Toast.makeText(
                        this,
                        lock
                            ? tr(
                                count + " categories locked. Opening them asks for the PIN.",
                                "تم قفل " + count + " قسم. فتحها سيطلب الرقم السري.")
                            : tr(
                                "PIN lock removed from " + count + " categories.",
                                "تم إلغاء قفل الرمز عن " + count + " قسم."),
                        0)
                    .show();
              });
          break;
        }
    }
  }

  /**
   * Polished options sheet opened by long-press (remote OK, touch or mouse): header with the
   * item logo and name, then one icon+label row per action with a clear focus highlight in
   * both themes. Back / outside tap dismisses and focus returns to the row underneath.
   */
  private void showOptionsSheet(
      String title,
      String subtitleText,
      Provider.Item item,
      List<String> labels,
      List<String> icons,
      List<Runnable> actions,
      int generation) {
    boolean dark = prefs().getString("theme", "light").equals("dark");
    int ink = dark ? Color.WHITE : Color.rgb(18, 52, 68);
    int muted = dark ? Color.rgb(168, 188, 204) : Color.rgb(94, 116, 130);
    int accent = dark ? Color.rgb(255, 193, 7) : Color.rgb(23, 109, 127);
    int onAccent = dark ? Color.rgb(40, 30, 0) : Color.WHITE;
    int rowFill = dark ? Color.argb(28, 255, 255, 255) : Color.rgb(238, 245, 248);

    LinearLayout sheet = new LinearLayout(this);
    sheet.setOrientation(LinearLayout.VERTICAL);
    sheet.setPadding(dp(18), dp(18), dp(18), dp(14));
    android.graphics.drawable.GradientDrawable sheetBg =
        new android.graphics.drawable.GradientDrawable();
    sheetBg.setColor(dark ? Color.rgb(18, 34, 46) : Color.WHITE);
    sheetBg.setCornerRadius(dp(20));
    sheetBg.setStroke(dp(1), dark ? Color.argb(70, 255, 255, 255) : Color.rgb(205, 226, 235));
    sheet.setBackground(sheetBg);

    LinearLayout header = new LinearLayout(this);
    header.setOrientation(LinearLayout.HORIZONTAL);
    header.setGravity(Gravity.CENTER_VERTICAL);
    FrameLayout logoBox = new FrameLayout(this);
    android.graphics.drawable.GradientDrawable logoBg =
        new android.graphics.drawable.GradientDrawable();
    logoBg.setColor(dark ? Color.rgb(28, 58, 74) : Color.rgb(222, 240, 246));
    logoBg.setCornerRadius(dp(14));
    logoBox.setBackground(logoBg);
    TextView initial = new TextView(this);
    initial.setText(title == null || title.isEmpty() ? "?" : title.substring(0, 1));
    initial.setTextColor(accent);
    initial.setTextSize(24);
    initial.setTypeface(null, android.graphics.Typeface.BOLD);
    initial.setGravity(Gravity.CENTER);
    logoBox.addView(initial, new FrameLayout.LayoutParams(-1, -1));
    ImageView logo = new ImageView(this);
    logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    logo.setPadding(dp(6), dp(6), dp(6), dp(6));
    logoBox.addView(logo, new FrameLayout.LayoutParams(-1, -1));
    header.addView(logoBox, new LinearLayout.LayoutParams(dp(60), dp(60)));
    LinearLayout titles = new LinearLayout(this);
    titles.setOrientation(LinearLayout.VERTICAL);
    titles.setPadding(dp(14), 0, dp(14), 0);
    TextView name = new TextView(this);
    name.setText(title);
    name.setTextColor(ink);
    name.setTextSize(19);
    name.setTypeface(null, android.graphics.Typeface.BOLD);
    name.setMaxLines(2);
    name.setEllipsize(android.text.TextUtils.TruncateAt.END);
    titles.addView(name);
    TextView subtitle = new TextView(this);
    subtitle.setText(subtitleText);
    subtitle.setTextColor(muted);
    subtitle.setTextSize(13);
    titles.addView(subtitle);
    header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
    sheet.addView(header);

    View divider = new View(this);
    divider.setBackgroundColor(dark ? Color.argb(45, 255, 255, 255) : Color.rgb(220, 234, 241));
    LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
    dividerParams.setMargins(0, dp(14), 0, dp(10));
    sheet.addView(divider, dividerParams);

    AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
    Button first = null;
    for (int i = 0; i < labels.size(); i++) {
      final int index = i;
      Button row =
          optionsRow(icons.get(i) + "   " + labels.get(i), ink, rowFill, accent, onAccent);
      row.setOnClickListener(
          v -> {
            dialog.dismiss();
            if (generation == accountGeneration) actions.get(index).run();
          });
      LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(56));
      rowParams.setMargins(0, 0, 0, dp(6));
      sheet.addView(row, rowParams);
      if (first == null) first = row;
    }
    Button cancel =
        optionsRow(tr("Cancel", "إلغاء"), muted, Color.TRANSPARENT, accent, onAccent);
    cancel.setGravity(Gravity.CENTER);
    cancel.setOnClickListener(v -> dialog.dismiss());
    sheet.addView(cancel, new LinearLayout.LayoutParams(-1, dp(50)));

    dialog.setCanceledOnTouchOutside(true);
    // The sheet now opens while OK is still held: swallow that key's repeats
    // and its release so they cannot activate the focused row. A fresh press
    // (repeatCount 0) after release works normally.
    final boolean[] freshPress = {false};
    dialog.setOnKeyListener(
        (d, keyCode, event) -> {
          if (keyCode != KeyEvent.KEYCODE_ENTER
              && keyCode != KeyEvent.KEYCODE_DPAD_CENTER
              && keyCode != KeyEvent.KEYCODE_NUMPAD_ENTER
              && keyCode != KeyEvent.KEYCODE_SPACE) return false;
          if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            freshPress[0] = true;
            return false;
          }
          if (!freshPress[0]) return true;
          if (event.getAction() == KeyEvent.ACTION_UP) freshPress[0] = false;
          return false;
        });
    dialog.show();
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
      dialog.getWindow().setDimAmount(0.55f);
      int width =
          Math.min(dp(460), (int) (getResources().getDisplayMetrics().widthPixels * 0.92));
      dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    if (first != null) first.requestFocus();
    if (item != null) loadOptionsLogo(item, logo, dialog);
  }

  private Button optionsRow(String text, int ink, int fill, int accent, int onAccent) {
    Button row = new Button(this);
    row.setText(text);
    row.setTextSize(16.5f);
    row.setAllCaps(false);
    row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    row.setPadding(dp(18), 0, dp(18), 0);
    row.setStateListAnimator(null);
    android.graphics.drawable.StateListDrawable background =
        new android.graphics.drawable.StateListDrawable();
    int[][] states = {
      {android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}
    };
    int[] fills = {accent, accent, fill};
    for (int i = 0; i < states.length; i++) {
      android.graphics.drawable.GradientDrawable shape =
          new android.graphics.drawable.GradientDrawable();
      shape.setColor(fills[i]);
      shape.setCornerRadius(dp(14));
      if (i == 0) shape.setStroke(dp(2), onAccent);
      background.addState(states[i], shape);
    }
    row.setBackground(background);
    row.setTextColor(
        new android.content.res.ColorStateList(
            new int[][] {
              {android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}
            },
            new int[] {onAccent, onAccent, ink}));
    return row;
  }

  private void loadOptionsLogo(Provider.Item item, ImageView logo, AlertDialog dialog) {
    String cover = item.cover == null ? "" : item.cover.trim();
    if (cover.isEmpty() || api == null) return;
    String url = api.artworkUrl(cover);
    if (!url.startsWith("http://") && !url.startsWith("https://")) return;
    workers.submit(
        () -> {
          try {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(6000);
            connection.setRequestProperty("User-Agent", "SakanIPTV");
            try (InputStream in = connection.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
              byte[] buffer = new byte[8192];
              int count;
              while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                if (out.size() > 2 * 1024 * 1024) return;
              }
              android.graphics.Bitmap bitmap =
                  android.graphics.BitmapFactory.decodeByteArray(
                      out.toByteArray(), 0, out.size());
              if (bitmap != null)
                main.post(
                    () -> {
                      if (dialog.isShowing()) logo.setImageBitmap(bitmap);
                    });
            } finally {
              connection.disconnect();
            }
          } catch (Exception ignored) {
            // The initial-letter placeholder stays when a logo cannot load.
          }
        });
  }

  private void editItemLayout(String kind, Provider.Item item, boolean hide) {
    if (parental.manages()) {
      parental.require(() -> editItemLayout(kind, item, hide));
      return;
    }
    CatalogLayout value = layout(kind);
    String uid = (item.folder ? "folder:" : "item:") + item.id;
    if (hide) value.hide(false, uid, true);
    else {
      LinkedHashSet<String> ids = new LinkedHashSet<>();
      List<Provider.Item> all = cache.get(kind + ":*");
      if (all != null)
        for (Provider.Item current : all)
          ids.add((current.folder ? "folder:" : "item:") + current.id);
      else
        for (Map.Entry<String, Provider.Item> row : store.entrySet())
          if (row.getKey().startsWith(kind + ":"))
            ids.add((row.getValue().folder ? "folder:" : "item:") + row.getValue().id);
      ids.add(uid);
      List<String> ordered = value.ordered(false, ids);
      if (!ordered.isEmpty()) value.move(false, uid, ordered.get(0), ids);
    }
    saveLayout(kind, value);
    if (playerOverlay != null) closeOverlay();
    Toast.makeText(
            this,
            hide
                ? tr(
                    "Hidden. Restore it from Show / hide in Settings.",
                    "تم الإخفاء. يمكنك إظهاره من إظهار وإخفاء في الإعدادات.")
                : tr("Moved to the top.", "تم النقل للبداية."),
            0)
        .show();
  }

  private int catalogEpoch(String kind) {
    Integer value = catalogEpoch.get(kind);
    return value == null ? 0 : value;
  }

  private void registerArtwork(Provider.Item item) {
    Provider client = api;
    if (client == null) return;
    item.cover = client.artworkUrl(item.cover);
    if (!item.cover.isEmpty()) artwork.add(item.cover);
    item.parentCover = client.artworkUrl(item.parentCover);
    if (!item.parentCover.isEmpty()) artwork.add(item.parentCover);
  }

  private String favoriteStorageKey(String kind) {
    return accountKey() + (kind.equals("live") ? "" : ":" + kind);
  }

  private JSONObject savedFavorite(String uid) {
    return savedFavorite("live", uid);
  }

  private JSONObject savedFavorite(String kind, String uid) {
    try {
      JSONArray list =
          new JSONArray(
              getSharedPreferences("favorite_items", 0).getString(favoriteStorageKey(kind), "[]"));
      return WatchHistory.find(list, kind, uid);
    } catch (Exception ignored) {
    }
    return null;
  }

  private void favoriteChannelsChanged() {
    if (account == null) return;
    for (String kind : new String[] {"live", "vod", "series"}) favoriteItemsChanged(kind);
  }

  private void favoriteItemsChanged(String kind) {
    try {
      LinkedHashMap<String, Provider.Item> items = new LinkedHashMap<>();
      JSONArray saved =
          new JSONArray(
              getSharedPreferences("favorite_items", 0).getString(favoriteStorageKey(kind), "[]"));
      for (int i = 0; i < saved.length(); i++) {
        Provider.Item item = Provider.restored(saved.getJSONObject(i));
        items.put(key(kind, item), item);
      }
      JSONArray recent = history();
      for (int i = 0; i < recent.length(); i++) {
        JSONObject entry = recent.optJSONObject(i);
        if (entry != null && entry.optString("kind").equals(kind)) {
          Provider.Item item = Provider.restored(entry);
          items.put(key(kind, item), item);
        }
      }
      for (Map.Entry<String, Provider.Item> entry : store.entrySet())
        if (entry.getKey().startsWith(kind + ":")) items.put(entry.getKey(), entry.getValue());
      JSONArray persist = new JSONArray(), visible = new JSONArray();
      for (Provider.Item item : arrange(kind, new ArrayList<>(items.values())))
        if (favorite(kind, item)) {
          registerArtwork(item);
          JSONObject value = item.json(kind, true);
          persist.put(value);
          if (!blocked(kind, item) && !hidden(kind, item)) {
            visible.put(value);
            store.put(key(kind, item), item);
          }
        }
      getSharedPreferences("favorite_items", 0)
          .edit()
          .putString(favoriteStorageKey(kind), persist.toString())
          .apply();
      emit(
          kind.equals("live") ? "favoriteChannels" : "favoriteItems",
          json("items", visible).put("kind", kind));
    } catch (Exception ignored) {
    }
  }

  private void refreshSubscription() {
    Provider client = api;
    if (client == null) return;
    String key = accountKey();
    try {
      // Last known expiry for this account shows immediately; the live
      // refresh below replaces it when the provider answers.
      JSONObject shown = client.expiry.json();
      if (client.expiry.status.equals("unknown")) {
        String cached =
            getSharedPreferences("subscription_expiry", 0).getString(key, "");
        if (!cached.isEmpty()) shown = new JSONObject(cached);
      }
      emit("subscription", json("key", key).put("expiry", shown));
    } catch (Exception ignored) {
    }
    if (subscriptionRefreshing) return;
    subscriptionRefreshing = true;
    int generation = accountGeneration;
    workers.submit(
        () -> {
          try {
            client.refreshSubscription();
          } catch (Exception ignored) {
          }
          main.post(
              () -> {
                // Always clear the in-flight flag, even if the account
                // changed mid-refresh: a stuck flag silently blocked
                // every later expiry refresh (Home stayed "not supplied"
                // after app updates / account switches).
                subscriptionRefreshing = false;
                if (generation != accountGeneration || destroyed) return;
                try {
                  JSONObject shown = client.expiry.json();
                  if (!client.expiry.status.equals("unknown"))
                    getSharedPreferences("subscription_expiry", 0)
                        .edit()
                        .putString(key, shown.toString())
                        .apply();
                  else {
                    // Never overwrite a known date with "unknown".
                    String cached =
                        getSharedPreferences("subscription_expiry", 0).getString(key, "");
                    if (!cached.isEmpty()) shown = new JSONObject(cached);
                  }
                  emit(
                      "subscription",
                      new JSONObject().put("key", accountKey()).put("expiry", shown));
                } catch (Exception ignored) {
                }
              });
        });
  }

  /**
   * Background sidebar counts: persisted per account+section (6h TTL, same
   * as the catalogue cache) so reopening shows numbers immediately, then
   * refreshed silently. Progressive emits update the sidebar in place;
   * resolution pauses while a stream is playing so it never competes
   * with playback bandwidth.
   */
  private void resolveCategoryCounts(
      Provider client, String kind, List<String> ids, int generation) {
    String key = accountKey();
    JSONObject stored = new JSONObject();
    long savedAt = 0;
    try {
      String raw = getSharedPreferences("category_counts", 0).getString(key + ":" + kind, "");
      if (!raw.isEmpty()) {
        JSONObject parsed = new JSONObject(raw);
        savedAt = parsed.optLong("savedAt", 0);
        stored = parsed.optJSONObject("counts");
        if (stored == null) stored = new JSONObject();
      }
    } catch (Exception ignored) {
    }
    JSONObject cached = new JSONObject();
    List<String> missing = new ArrayList<>();
    for (String id : ids) {
      if (stored.has(id)) {
        try {
          cached.put(id, stored.optLong(id));
        } catch (Exception ignored) {
        }
      } else missing.add(id);
    }
    if (cached.length() > 0) emitCategoryCounts(kind, cached, generation);
    boolean fresh = System.currentTimeMillis() - savedAt < CatalogCache.TTL_MS;
    List<String> wanted = fresh ? missing : ids;
    if (wanted.isEmpty()) return;
    if (inPlayer && player != null && player.isPlaying()) {
      // Pause during playback; retry shortly (generation-guarded).
      main.postDelayed(
          () -> {
            if (generation == accountGeneration && !destroyed)
              resolveCategoryCounts(client, kind, ids, generation);
          },
          20000);
      return;
    }
    // Counts must not download the whole library in parallel with the
    // category load the user is waiting on — that contention helped large
    // categories time out. Tally a cached all-items copy when one exists;
    // otherwise wait for the in-flight catalogue load to finish first.
    List<Provider.Item> allCached = cache.get(kind + ":*");
    if ((allCached == null || allCached.isEmpty()) && !client.m3uMode) {
      CatalogCache.Entry disk = catalogCache().read(key, kind, "*");
      if (disk != null && !disk.items.isEmpty()) allCached = disk.items;
    }
    if (allCached != null && !allCached.isEmpty()) {
      Map<String, Long> tally = new HashMap<>();
      for (Provider.Item item : allCached) {
        Set<String> seen = new HashSet<>();
        List<String> itemIds = new ArrayList<>();
        itemIds.add(item.category);
        itemIds.addAll(item.categories);
        for (String raw : itemIds) {
          String id = raw == null ? "" : raw.trim();
          if (!id.isEmpty() && !id.equals("*") && seen.add(id))
            tally.merge(id, 1L, Long::sum);
        }
      }
      JSONObject counts = new JSONObject();
      try {
        for (String id : wanted) counts.put(id, tally.getOrDefault(id, 0L));
      } catch (Exception ignored) {
      }
      if (counts.length() > 0) emitCategoryCounts(kind, counts, generation);
      return;
    }
    for (String flight : catalogInFlight)
      if (flight.startsWith(kind + ":")) {
        main.postDelayed(
            () -> {
              if (generation == accountGeneration && !destroyed)
                resolveCategoryCounts(client, kind, ids, generation);
            },
            10000);
        return;
      }
    JSONObject base = stored;
    workers.submit(
        () -> {
          try {
            Map<String, Long> resolved = new ConcurrentHashMap<>();
            JSONObject batch = new JSONObject();
            if (!client.macMode || kind.equals("live")) {
              // One all-items pass counts everything; keep it as the cached
              // library so opening a category can derive from it instantly.
              List<Provider.Item> all = CatalogRetry.run(() -> client.items(kind, "*"));
              boolean complete = client.itemsComplete();
              if (generation == accountGeneration)
                rememberCatalog(client, key, kind, "*", categoryCache.get(kind), all, complete);
              Map<String, Long> tally = new HashMap<>();
              for (Provider.Item item : all) {
                Set<String> seen = new HashSet<>();
                List<String> itemIds = new ArrayList<>();
                itemIds.add(item.category);
                itemIds.addAll(item.categories);
                for (String raw : itemIds) {
                  String id = raw == null ? "" : raw.trim();
                  if (!id.isEmpty() && !id.equals("*") && seen.add(id))
                    tally.merge(id, 1L, Long::sum);
                }
              }
              for (String id : wanted) {
                long count = tally.getOrDefault(id, 0L);
                resolved.put(id, count);
                synchronized (batch) {
                  batch.put(id, count);
                }
              }
            } else client.categoryCounts(
                kind,
                wanted,
                (id, count) -> {
                  resolved.put(id, count);
                  synchronized (batch) {
                    try {
                      batch.put(id, count);
                      if (batch.length() >= 8) {
                        emitCategoryCounts(kind, new JSONObject(batch.toString()), generation);
                        List<String> sent = new ArrayList<>();
                        Iterator<String> keys = batch.keys();
                        while (keys.hasNext()) sent.add(keys.next());
                        for (String sentId : sent) batch.remove(sentId);
                      }
                    } catch (Exception ignored) {
                    }
                  }
                });
            synchronized (batch) {
              if (batch.length() > 0) emitCategoryCounts(kind, batch, generation);
            }
            if (!resolved.isEmpty() && generation == accountGeneration) {
              JSONObject merged = new JSONObject(base.toString());
              for (Map.Entry<String, Long> e : resolved.entrySet())
                merged.put(e.getKey(), e.getValue());
              getSharedPreferences("category_counts", 0)
                  .edit()
                  .putString(
                      key + ":" + kind,
                      new JSONObject()
                          .put("savedAt", System.currentTimeMillis())
                          .put("counts", merged)
                          .toString())
                  .apply();
            }
          } catch (Exception ignored) {
            // Counts are an optimisation; the sidebar keeps "…" on failure.
          }
        });
  }

  private void emitCategoryCounts(String kind, JSONObject counts, int generation) {
    if (generation != accountGeneration || destroyed) return;
    try {
      emit("categoryCounts", new JSONObject().put("kind", kind).put("counts", counts));
    } catch (Exception ignored) {
    }
  }

  private String tr(String en, String ar) {
    return language().equals("ar") ? ar : en;
  }

  private String accountKey() {
    return account == null ? "" : account.optString("key");
  }

  /** Last successful catalogue refresh per section, persisted per account. */
  private JSONObject refreshTimes(String key) {
    JSONObject times = new JSONObject();
    try {
      android.content.SharedPreferences prefs = getSharedPreferences("refresh_times", 0);
      for (String kind : new String[] {"live", "vod", "series"}) {
        long at = prefs.getLong(key + ":" + kind, 0);
        if (at > 0) times.put(kind, at);
      }
    } catch (Exception ignored) {
    }
    return times;
  }

  private void recordRefresh(String key, String kind) {
    if (key == null || key.isEmpty()) return;
    getSharedPreferences("refresh_times", 0)
        .edit()
        .putLong(key + ":" + kind, System.currentTimeMillis())
        .apply();
    try {
      emit("refreshTimes", new JSONObject().put("key", key).put("times", refreshTimes(key)));
    } catch (Exception ignored) {
    }
  }

  private android.content.SharedPreferences historyPrefs() {
    return getSharedPreferences("history", 0);
  }

  private JSONArray watchProgress() {
    try {
      return new JSONArray(getSharedPreferences("watch_progress", 0).getString(accountKey(), "[]"));
    } catch (Exception ignored) {
      return new JSONArray();
    }
  }

  private void clearWatchHistory(String kind) {
    if (!kind.equals("live") && !kind.equals("vod") && !kind.equals("series")) return;
    historyPrefs()
        .edit()
        .putString(accountKey(), WatchHistory.withoutKind(history(), kind).toString())
        .apply();
    if (kind.equals("live")) historyPrefs().edit().remove(accountKey() + ":last").apply();
    try {
      JSONArray progress =
          new JSONArray(getSharedPreferences("watch_progress", 0).getString(accountKey(), "[]"));
      getSharedPreferences("watch_progress", 0)
          .edit()
          .putString(accountKey(), WatchHistory.withoutKind(progress, kind).toString())
          .apply();
    } catch (Exception ignored) {
    }
    historyChanged();
  }

  private JSONArray history() {
    try {
      return new JSONArray(historyPrefs().getString(accountKey(), "[]"));
    } catch (Exception e) {
      return new JSONArray();
    }
  }

  /** Series poster for an episode history entry, from the in-memory catalogue if loaded. */
  private String seriesCoverFor(String parentId) {
    return seriesCoverFor(parentId, "");
  }

  private String seriesCoverFor(String parentId, String parentName) {
    if (parentId != null && !parentId.isEmpty()) {
      Provider.Item series = store.get("series:folder:" + parentId);
      if (series != null && series.cover != null && !series.cover.trim().isEmpty())
        return series.cover;
    }
    String byName = "";
    for (Map.Entry<String, List<Provider.Item>> entry : cache.entrySet()) {
      if (!entry.getKey().startsWith("series:") || entry.getValue() == null) continue;
      for (Provider.Item item : entry.getValue()) {
        if (!item.folder || item.cover == null || item.cover.trim().isEmpty()) continue;
        if (parentId != null && parentId.equals(item.id)) return item.cover;
        // Older history entries may lack parentId; the series name still matches.
        if (parentName != null && !parentName.isEmpty() && parentName.equals(item.name))
          byName = item.cover;
      }
    }
    if (!byName.isEmpty()) return byName;
    for (Map.Entry<String, Provider.Item> entry : store.entrySet()) {
      Provider.Item item = entry.getValue();
      if (entry.getKey().startsWith("series:folder:")
          && item.cover != null
          && !item.cover.trim().isEmpty()
          && parentName != null
          && parentName.equals(item.name)) return item.cover;
    }
    return "";
  }

  /**
   * If episode recents lack a series poster, load the series catalogue once in
   * the background after connecting so the poster heals without the user having
   * to open the Series section first. Silent on failure; history is per-account,
   * so entries from another account are never touched here.
   */
  private void maybeBackfillSeriesPosters(int generation) {
    Provider client = api;
    if (client == null || client.m3uMode) return;
    boolean needed = false;
    JSONArray recent = history();
    for (int i = 0; i < recent.length(); i++) {
      JSONObject e = recent.optJSONObject(i);
      if (e != null
          && "series".equals(e.optString("kind"))
          && e.optString("parentCover").trim().isEmpty()
          && (!e.optString("parentId").isEmpty() || !e.optString("parent").isEmpty())) {
        needed = true;
        break;
      }
    }
    if (!needed || cache.containsKey("series:*")) return;
    workers.submit(
        () -> {
          try {
            List<Provider.Item> list = client.items("series", "*");
            if (generation != accountGeneration) return;
            cache.put("series:*", list);
            for (Provider.Item item : list) {
              registerArtwork(item);
              store.put(key("series", item), item);
            }
            main.post(
                () -> {
                  if (generation == accountGeneration) historyChanged();
                });
          } catch (Exception ignored) {
          }
        });
  }

  private void historyChanged() {
    try {
      JSONArray recent = history(), out = new JSONArray();
      boolean backfilled = false;
      for (int i = 0; i < recent.length(); i++) {
        JSONObject e = recent.optJSONObject(i);
        if (e != null
            && !parental.locked(accountKey(), e.optString("kind"), e.optString("category"))
            && !layout(e.optString("kind")).hidden(true, e.optString("category"))
            && !layout(e.optString("kind")).hidden(false, e.optString("uid"))) {
          e.put("favorite", favorite(e.optString("kind"), Provider.restored(e)));
          {
            Provider.Item item = Provider.restored(e);
            if ("series".equals(e.optString("kind"))
                && (item.parentCover == null || item.parentCover.trim().isEmpty())) {
              String poster = seriesCoverFor(item.parentId, item.parent);
              if (!poster.isEmpty()) {
                item.parentCover = poster;
                backfilled = true;
              }
            }
            registerArtwork(item);
            e.put("cover", item.cover);
            e.put("parentCover", item.parentCover);
          }
          out.put(e);
        }
      }
      if (backfilled)
        historyPrefs().edit().putString(accountKey(), recent.toString()).apply();
      emit("history", new JSONObject().put("items", out).put("progress", watchProgress()));
    } catch (Exception ignored) {
    }
  }

  private void remember() {
    if (account == null || playing == null || player == null || !playerReady) return;
    try {
      JSONObject entry = playing.json(playingKind, favorite(playingKind, playing));
      long position = Math.max(0, player.getCurrentPosition()), duration = player.getDuration();
      if (duration <= 0 && playing.durationSeconds > 0) duration = playing.durationSeconds * 1000;
      entry
          .put("positionMs", playingKind.equals("live") ? 0 : position)
          .put("durationMs", duration > 0 ? duration : 0)
          .put(
              "resumable",
              !playingKind.equals("live") && WatchHistory.resumable(position, duration))
          .put("watchedAt", System.currentTimeMillis());
      if (!playingKind.equals("live"))
        getSharedPreferences("watch_progress", 0)
            .edit()
            .putString(
                accountKey(),
                WatchHistory.remember(
                        watchProgress(),
                        new JSONObject()
                            .put("kind", playingKind)
                            .put("uid", entry.getString("uid"))
                            .put("positionMs", position)
                            .put("durationMs", duration > 0 ? duration : 0)
                            .put("resumable", entry.optBoolean("resumable")),
                        2000)
                    .toString())
            .apply();
      historyPrefs()
          .edit()
          .putString(accountKey(), WatchHistory.remember(history(), entry, 100).toString())
          .apply();
      if (playingKind.equals("live") && !archivePlaying)
        historyPrefs().edit().putString(accountKey() + ":last", entry.toString()).apply();
    } catch (Exception ignored) {
    }
  }

  private final Runnable progressTick =
      new Runnable() {
        public void run() {
          if (!destroyed && inPlayer) {
            remember();
            if (player != null && playerReady && playerState != null)
              playerState.setText(
                  formatName(attemptUrl)
                      + " • "
                      + tr("Buffer ", "التخزين المؤقت ")
                      + Math.max(
                              0, player.getBufferedPosition() - player.getCurrentPosition())
                          / 1000
                      + "s");
            main.postDelayed(this, 10000);
          }
        }
      };

  private void historyPlay(String kind, String uid, boolean restart) {
    JSONObject entry = WatchHistory.find(history(), kind, uid);
    if (entry == null) entry = savedFavorite(kind, uid);
    if (entry == null) return;
    final JSONObject savedEntry = entry;
    Provider.Item cached = store.get(kind + ":" + uid);
    if (cached != null && (!api.macMode || !cached.cmd.isEmpty())) {
      if (restart) beginPlayback(cached, kind, 0, true);
      else startPlayback(cached, kind);
      return;
    }
    Provider client = api;
    int generation = accountGeneration;
    workers.submit(
        () -> {
          try {
            Provider.Item item = Provider.restored(savedEntry);
            if (client.macMode) {
              Provider.Item saved = item;
              item = null;
              if (kind.equals("series") && !saved.parentId.isEmpty()) {
                Provider.Item series =
                    new Provider.Item(
                        saved.parentId, saved.parent, saved.category, "", "mp4", true);
                series.cover = saved.parentCover;
                for (Provider.Item candidate : client.episodes(series))
                  if (candidate.id.equals(saved.id)
                      || candidate.season == saved.season
                          && candidate.episodeNumber == saved.episodeNumber
                          && saved.episodeNumber > 0) {
                    item = candidate;
                    break;
                  }
              }
              if (item == null)
                for (Provider.Item candidate :
                    client.items(kind, savedEntry.optString("category", "*")))
                  if (candidate.id.equals(savedEntry.optString("id"))) {
                    item = candidate;
                    break;
                  }
              if (item == null)
                throw new Exception(
                    tr(
                        "This item is no longer in the subscription.",
                        "هذا العنصر لم يعد موجودًا في الاشتراك."));
              if (item.cmd.isEmpty())
                throw new Exception(
                    tr(
                        "The portal did not supply a stream command.",
                        "البوابة لم ترجع أمر تشغيل للبث."));
            }
            Provider.Item selected = item;
            main.post(
                () -> {
                  if (generation != accountGeneration || destroyed) return;
                  store.put(key(kind, selected), selected);
                  if (restart) beginPlayback(selected, kind, 0, true);
                  else startPlayback(selected, kind);
                });
          } catch (Exception e) {
            if (generation == accountGeneration) error(safe(e), "history");
          }
        });
  }

  private boolean blocked(String kind, Provider.Item item) {
    return parental.locked(accountKey(), kind, item.category);
  }

  private void startPlayback(Provider.Item item, String kind) {
    if (blocked(kind, item)) {
      parental.require(() -> startPlayback(item, kind));
      return;
    }
    JSONObject saved =
        WatchHistory.find(watchProgress(), kind, (item.folder ? "folder:" : "item:") + item.id);
    if (saved == null)
      saved = WatchHistory.find(history(), kind, (item.folder ? "folder:" : "item:") + item.id);
    if (!kind.equals("live") && saved != null && saved.optBoolean("resumable")) {
      long position = saved.optLong("positionMs");
      new AlertDialog.Builder(this)
          .setTitle(tr("Continue watching", "أكمل المشاهدة"))
          .setMessage(item.name + "\n" + clockDuration(position))
          .setPositiveButton(
              tr("Resume", "استكمال"), (d, w) -> beginPlayback(item, kind, position, true))
          .setNeutralButton(
              tr("Start over", "من البداية"), (d, w) -> beginPlayback(item, kind, 0, true))
          .setNegativeButton(tr("Cancel", "إلغاء"), null)
          .show();
      return;
    }
    beginPlayback(item, kind, 0, true);
  }

  private String clockDuration(long millis) {
    long seconds = Math.max(0, millis / 1000);
    return String.format(
        Locale.ROOT, "%d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
  }

  private void preparePlayer(Provider.Item item, String kind, long position) {
    playing = item;
    playingKind = kind;
    urls = Collections.emptyList();
    initialSeek = position;
    attempt = 0;
    failures.clear();
    showingFailure = false;
    showPlayer();
    playerState.setText(tr("Preparing stream…", "جارٍ تجهيز البث…"));
  }

  private void preparationFailed(Exception failure) {
    if (streamLoading != null) streamLoading.setVisibility(View.GONE);
    showingFailure = true;
    new AlertDialog.Builder(this)
        .setTitle(tr("Could not prepare stream", "تعذر تجهيز البث"))
        .setMessage(safe(failure))
        .setPositiveButton(
            tr("Retry", "إعادة المحاولة"),
            (d, w) -> {
              showingFailure = false;
              retry();
            })
        .setNegativeButton(tr("Back", "رجوع"), (d, w) -> stopPlayer())
        .setOnCancelListener(d -> stopPlayer())
        .show();
  }

  private void beginPlayback(Provider.Item item, String kind, long position, boolean userAction) {
    if (blocked(kind, item)) {
      parental.require(() -> beginPlayback(item, kind, position, userAction));
      return;
    }
    Provider client = api;
    if (client == null) return;
    if (!kind.equals("live")) {
      previewMode = false;
      previewEligible = false;
    }
    remember();
    if (userAction) {
      playIntent = true;
      reconnectAttempt = 0;
      decodeRecoveryAttempt = 0;
      authRecoveryAttempt = 0;
      archivePlaying = false;
      archivedProgramme = null;
    }
    int current = ++playGeneration, generation = accountGeneration;
    preparePlayer(item, kind, position);
    workers.submit(
        () -> {
          try {
            List<String> links = client.streams(item, kind, prefs().getString("format", "auto"));
            if (links.isEmpty())
              throw new IOException(
                  tr("The provider did not supply a stream URL.", "المزوّد لم يرجع رابطًا للبث."));
            main.post(
                () -> {
                  if (current != playGeneration
                      || generation != accountGeneration
                      || destroyed
                      || !inPlayer) return;
                  urls = links;
                  openAttempt();
                });
          } catch (Exception e) {
            main.post(
                () -> {
                  if (current == playGeneration
                      && generation == accountGeneration
                      && inPlayer
                      && !destroyed) preparationFailed(e);
                });
          }
        });
  }

  private void startCatchup(Provider.Item channel, Programme programme) {
    beginCatchup(channel, programme, true);
  }

  private void beginCatchup(Provider.Item channel, Programme programme, boolean userAction) {
    if (blocked("live", channel)) {
      parental.require(() -> beginCatchup(channel, programme, userAction));
      return;
    }
    Provider client = api;
    if (client == null) return;
    previewMode = false;
    previewEligible = false;
    remember();
    if (userAction) {
      playIntent = true;
      reconnectAttempt = 0;
      decodeRecoveryAttempt = 0;
      authRecoveryAttempt = 0;
    }
    archivePlaying = true;
    archivedProgramme = programme;
    int current = ++playGeneration, generation = accountGeneration;
    preparePlayer(channel, "live", 0);
    workers.submit(
        () -> {
          try {
            String link = client.catchup(channel, programme);
            main.post(
                () -> {
                  if (current != playGeneration
                      || generation != accountGeneration
                      || destroyed
                      || !inPlayer) return;
                  urls = Collections.singletonList(link);
                  openAttempt();
                });
          } catch (Exception e) {
            main.post(
                () -> {
                  if (current == playGeneration
                      && generation == accountGeneration
                      && inPlayer
                      && !destroyed) preparationFailed(e);
                });
          }
        });
  }

  private void previewEvent() {
    try {
      emit(
          "previewState",
          new JSONObject()
              .put("key", accountKey())
              .put("uid", playing == null ? "" : "item:" + playing.id)
              .put("name", playing == null ? "" : playing.name)
              .put("fullscreen", !previewMode));
    } catch (Exception ignored) {
    }
  }

  private void previewBounds(JSONObject data) {
    previewRectVisible = data.optBoolean("visible");
    previewX = (float) data.optDouble("x", 0);
    previewY = (float) data.optDouble("y", 0);
    previewW = (float) data.optDouble("width", 0);
    previewH = (float) data.optDouble("height", 0);
    previewViewport = (float) data.optDouble("viewport", 0);
    layoutPreview();
  }

  private void layoutPreview() {
    if (!previewMode || !inPlayer || playerStage == null || webHost == null) return;
    int[] rect =
        previewRectVisible
            ? PreviewViewport.map(
                previewX,
                previewY,
                previewW,
                previewH,
                previewViewport,
                web.getWidth(),
                web.getHeight())
            : null;
    if (rect == null) {
      playerStage.setVisibility(View.GONE);
      return;
    }
    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(rect[2], rect[3], Gravity.TOP | Gravity.LEFT);
    params.leftMargin = rect[0];
    params.topMargin = rect[1];
    playerStage.setLayoutParams(params);
    playerStage.setVisibility(View.VISIBLE);
  }

  private void detachPreviewStage() {
    if (webHost != null && playerStage != null && playerStage.getParent() == webHost)
      webHost.removeView(playerStage);
  }

  private void showPreviewPlayer(boolean keepEngine) {
    main.removeCallbacks(hideControlsTask);
    consumeRevealKey = false;
    boolean first = !inPlayer;
    if (first) previousOrientation = getRequestedOrientation();
    if (keepEngine || (inPlayer && player != null)) {
      // Zapping reuses the engine; only the view/chrome is rebuilt.
      cancelReconnect();
      if (playerView != null) playerView.setPlayer(null);
      detachPreviewStage();
    } else release();
    inPlayer = true;
    previewMode = true;
    playerReady = keepEngine && player != null && player.getPlaybackState() == Player.STATE_READY;
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    immersivePlayer(false);
    playerChrome = null;
    playerHeader = null;
    channelBar = null;
    episodeBar = null;
    playerOverlay = null;
    playerState = new TextView(this);
    programmeText = new TextView(this);
    playerStage = new FrameLayout(this);
    playerStage.setBackgroundColor(Color.BLACK);
    playerView = new PlayerView(this);
    playerView.setFocusable(false);
    playerView.setUseController(false);
    playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
    playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
    playerStage.addView(playerView, new FrameLayout.LayoutParams(-1, -1));
    gestureOverlay = null;
    streamLoading = new ProgressBar(this);
    playerStage.addView(
        streamLoading, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER));
    Button expand = new Button(this);
    expand.setText("");
    expand.setBackgroundColor(Color.TRANSPARENT);
    expand.setFocusable(false);
    expand.setContentDescription(tr("Expand preview", "تكبير المعاينة"));
    expand.setOnClickListener(v -> expandPreview());
    playerStage.addView(expand, new FrameLayout.LayoutParams(-1, -1));
    webHost.addView(playerStage, new FrameLayout.LayoutParams(1, 1));
    if (webHost.getParent() == null) setContentView(webHost);
    if (!web.hasFocus()) web.requestFocus();
    if (keepEngine && player != null) {
      playerView.setPlayer(player);
      streamLoading.setVisibility(View.GONE);
    }
    layoutPreview();
    main.removeCallbacks(progressTick);
    main.postDelayed(progressTick, 10000);
    startMediaSession();
    mediaState();
    previewEvent();
    emit("requestPreviewBounds", new JSONObject());
  }

  private void expandPreview() {
    if (!inPlayer || !previewMode) return;
    previewMode = false;
    if (!television() && deviceMode().equals("tv"))
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    showFullPlayer(true);
    previewEvent();
    if (player != null) {
      playIntent = true;
      player.play();
    }
  }

  private void shrinkPreview() {
    if (!inPlayer || !previewEligible || !playingKind.equals("live")) return;
    previewMode = true;
    setRequestedOrientation(previousOrientation);
    showPreviewPlayer(true);
  }

  private void immersivePlayer(boolean active) {
    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), !active);
    androidx.core.view.WindowInsetsControllerCompat bars =
        androidx.core.view.WindowCompat.getInsetsController(
            getWindow(), getWindow().getDecorView());
    if (active) {
      bars.setSystemBarsBehavior(
          androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
      bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
    } else bars.show(androidx.core.view.WindowInsetsCompat.Type.navigationBars());
  }

  private boolean controlsVisible() {
    if (previewMode) return false;
    return playerChrome != null && playerChrome.getVisibility() == View.VISIBLE
        || playerView != null && playerView.isControllerFullyVisible();
  }

  private void scheduleControlsHide() {
    main.removeCallbacks(hideControlsTask);
    if (inPlayer && !previewMode && !pipActive())
      main.postDelayed(hideControlsTask, PlaybackNavigation.CONTROLS_TIMEOUT_MS);
  }

  private final Runnable hideControlsTask =
      new Runnable() {
        public void run() {
          if (!inPlayer || previewMode || pipActive()) return;
          if (foreground && !getWindow().getDecorView().hasWindowFocus()) {
            main.postDelayed(this, PlaybackNavigation.CONTROLS_TIMEOUT_MS);
            return;
          }
          hidePlayerControls();
        }
      };

  private void hidePlayerControls() {
    main.removeCallbacks(hideControlsTask);
    if (previewMode) return;
    if (playerChrome != null) playerChrome.setVisibility(View.GONE);
    if (episodeBar != null) episodeBar.setVisibility(View.GONE);
    if (playerView != null) {
      playerView.hideController();
      if (inPlayer && foreground && playerOverlay == null) playerView.requestFocus();
    }
  }

  private void showPlayerControls() {
    if (!inPlayer || previewMode || pipActive() || playerOverlay != null) return;
    if (playerChrome != null) playerChrome.setVisibility(View.VISIBLE);
    if (episodeBar != null) episodeBar.setVisibility(View.VISIBLE);
    if (playerView != null) {
      playerView.showController();
      playerView.post(
          () -> {
            styleExoControllerFocus();
            // Land focus on a visible control (play/pause) instead of
            // leaving it invisibly on the PlayerView.
            View current = getCurrentFocus();
            if ((television() || deviceMode().equals("tv"))
                && (current == null || current == playerView)) {
              View target = exoView("exo_play_pause");
              if (target == null || target.getVisibility() != View.VISIBLE) {
                View pause = exoView("exo_pause");
                target =
                    pause != null && pause.getVisibility() == View.VISIBLE
                        ? pause
                        : exoView("exo_play");
              }
              if (target != null) target.requestFocus();
            }
          });
    }
    scheduleControlsHide();
  }


  /**
   * Every player control gets the same unmistakable electric-blue
   * focus: centre ExoPlayer icons (prev/rewind/play/forward/next),
   * fullscreen, our top/bottom buttons and the seek bar. The
   * settings gear is removed (audio/subtitles live in the top
   * overflow menu).
   * Backgrounds are swapped directly on focus change (state lists
   * alone did not reach some controls on TV), exactly one indicator,
   * and DPAD traversal is wired explicitly row by row.
   */
  private View exoView(String name) {
    if (playerView == null) return null;
    int id = getResources().getIdentifier(name, "id", getPackageName());
    return id == 0 ? null : playerView.findViewById(id);
  }

  private void styleExoControllerFocus() {
    if (playerView == null) return;
    // No settings gear bottom-right (user request): audio track and
    // subtitles remain in the top overflow (playerMenu) button.
    View gear = exoView("exo_settings");
    if (gear != null) {
      gear.setVisibility(View.GONE);
      gear.setFocusable(false);
      gear.setFocusableInTouchMode(false);
    }
    String[] ids = {
      "exo_prev", "exo_rew", "exo_rew_with_amount", "exo_play_pause",
      "exo_play", "exo_pause", "exo_ffwd", "exo_ffwd_with_amount",
      "exo_next", "exo_fullscreen",
      "exo_minimal_fullscreen", "exo_vr", "exo_shuffle",
      "exo_repeat_toggle", "exo_subtitle"
    };
    for (String name : ids) {
      View control = exoView(name);
      if (control == null || styledPlayerControls.contains(control)) continue;
      styledPlayerControls.add(control);
      control.setFocusable(true);
      control.setFocusableInTouchMode(true);
      android.graphics.drawable.StateListDrawable bg =
          new android.graphics.drawable.StateListDrawable();
      bg.addState(
          new int[] {android.R.attr.state_focused}, playerFocusDrawable(true));
      android.graphics.drawable.GradientDrawable pressed =
          new android.graphics.drawable.GradientDrawable();
      pressed.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      pressed.setColor(0x6638bdf8);
      bg.addState(new int[] {android.R.attr.state_pressed}, pressed);
      bg.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0));
      control.setBackground(bg);
      control.setOnFocusChangeListener(
          (v, hasFocus) -> {
            v.setBackground(hasFocus ? playerFocusDrawable(true) : bg);
            if (v instanceof ImageView) {
              if (hasFocus) ((ImageView) v).setColorFilter(Color.WHITE);
              else ((ImageView) v).clearColorFilter();
            }
            v.setScaleX(hasFocus ? 1.28f : 1f);
            v.setScaleY(hasFocus ? 1.28f : 1f);
            v.setElevation(hasFocus ? dp(10) : 0);
            if (hasFocus) scheduleControlsHide();
          });
      // Styling can land after focus (controller shown first): apply
      // the treatment immediately so no icon misses its colour.
      if (control.hasFocus()) {
        control.setBackground(playerFocusDrawable(true));
        if (control instanceof ImageView)
          ((ImageView) control).setColorFilter(Color.WHITE);
        control.setScaleX(1.28f);
        control.setScaleY(1.28f);
        control.setElevation(dp(10));
      }
    }
    View seek = exoView("exo_progress");
    if (seek != null && !styledPlayerControls.contains(seek)) {
      styledPlayerControls.add(seek);
      seek.setFocusable(true);
      seek.setFocusableInTouchMode(true);
      final DefaultTimeBar bar =
          seek instanceof DefaultTimeBar ? (DefaultTimeBar) seek : null;
      if (bar != null) {
        bar.setPlayedColor(FOCUS_BLUE);
        bar.setScrubberColor(Color.WHITE);
        bar.setBufferedColor(0xff7dd3fc);
        bar.setUnplayedColor(0x99ffffff);
      }
      // No background panel/rectangle wash around the seek bar (user
      // asked to remove it) and no overlay disc floating over the
      // thumb: focus enlarges and colours the thumb itself, with a
      // modestly thicker track and emphasised time labels.
      seek.setBackground(new android.graphics.drawable.ColorDrawable(0));
      seek.setOnFocusChangeListener(
          (v, hasFocus) -> {
            v.setBackground(new android.graphics.drawable.ColorDrawable(0));
            v.setScaleY(hasFocus ? 1.35f : 1f);
            v.setElevation(0);
            // Emphasise the time labels while scrubbing.
            for (String labelId : new String[] {"exo_position", "exo_duration"}) {
              View label = exoView(labelId);
              if (label instanceof TextView) {
                ((TextView) label).setTextColor(hasFocus ? FOCUS_BLUE : Color.WHITE);
                ((TextView) label).setTextSize(hasFocus ? 16 : 14);
              }
            }
            styleSeekThumb(bar, hasFocus);
            if (hasFocus) scheduleControlsHide();
          });
    }
    wirePlayerFocusTraversal();
  }

  private List<View> focusRow(View... views) {
    List<View> row = new ArrayList<>();
    for (View v : views)
      if (v != null
          && v.getVisibility() == View.VISIBLE
          && v.isEnabled()
          && !row.contains(v)) row.add(v);
    return row;
  }

  /** Centre icons in logical order, both Media3 id spellings. */
  private List<View> centreControlRow() {
    return focusRow(
        exoView("exo_prev"),
        exoView("exo_rew_with_amount"),
        exoView("exo_rew"),
        exoView("exo_play_pause"),
        exoView("exo_play"),
        exoView("exo_pause"),
        exoView("exo_ffwd_with_amount"),
        exoView("exo_ffwd"),
        exoView("exo_next"));
  }

  private List<List<View>> playerControlRows() {
    List<List<View>> rows = new ArrayList<>();
    rows.add(childButtons(playerHeader));
    rows.add(centreControlRow());
    rows.add(childButtons(episodeBar != null ? episodeBar : channelBar));
    rows.add(
        focusRow(
            exoView("exo_progress"),
            exoView("exo_fullscreen"), exoView("exo_minimal_fullscreen")));
    rows.removeIf(List::isEmpty);
    return rows;
  }

  /**
   * Explicit DPAD movement between player controls, sorted by screen
   * x so left/right follow what the user sees in English and Arabic
   * RTL alike. nextFocus ids alone left focus stuck on the previous
   * icon when the styled-control ids were missing from the row.
   * Returns true when the key was consumed.
   */
  private boolean movePlayerFocus(int code) {
    View focused = getCurrentFocus();
    List<List<View>> rows = playerControlRows();
    boolean known = false;
    for (List<View> row : rows) if (row.contains(focused)) known = true;
    if (!known) {
      // Focus was lost (controls rebuilt, returning from background):
      // land deterministically on play/pause instead of letting Android's
      // geometric focus search jump somewhere unpredictable.
      View play = exoView("exo_play_pause");
      if (play == null && rows.size() > 1 && !rows.get(1).isEmpty()) play = rows.get(1).get(0);
      if (play != null) {
        play.requestFocus();
        scheduleControlsHide();
        return true;
      }
      return false;
    }
    for (int r = 0; r < rows.size(); r++) {
      List<View> row = rows.get(r);
      if (!row.contains(focused)) continue;
      boolean horizontal =
          code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
      if (horizontal) {
        // The seek bar keeps left/right for scrubbing.
        if (focused == exoView("exo_progress")) return false;
        List<View> sorted = new ArrayList<>(row);
        sorted.sort((a, b) -> Float.compare(centreX(a), centreX(b)));
        int at = sorted.indexOf(focused);
        int next = at + (code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
        if (next < 0 || next >= sorted.size()) return true; // stay at the end
        sorted.get(next).requestFocus();
        scheduleControlsHide();
        return true;
      }
      int targetRow = r + (code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
      if (targetRow < 0 || targetRow >= rows.size()) return true;
      View best = null;
      float bestDistance = Float.MAX_VALUE;
      for (View candidate : rows.get(targetRow)) {
        float distance = Math.abs(centreX(candidate) - centreX(focused));
        // The seek bar spans its row; prefer it unless fullscreen
        // is clearly nearer.
        if (candidate == exoView("exo_progress")) distance *= 0.5f;
        if (distance < bestDistance) {
          bestDistance = distance;
          best = candidate;
        }
      }
      if (best != null) {
        best.requestFocus();
        scheduleControlsHide();
      }
      return true;
    }
    return false;
  }

  private float centreX(View view) {
    int[] at = new int[2];
    view.getLocationOnScreen(at);
    return at[0] + view.getWidth() / 2f;
  }

  private List<View> childButtons(LinearLayout layout) {
    List<View> row = new ArrayList<>();
    if (layout == null) return row;
    for (int i = 0; i < layout.getChildCount(); i++) {
      View child = layout.getChildAt(i);
      if (child instanceof Button && child.getVisibility() == View.VISIBLE)
        row.add(child);
    }
    return row;
  }

  /**
   * Focused seek thumb: the thumb itself grows and turns electric
   * blue with a white ring, exactly on the track (the old overlay
   * disc sat offset above the real thumb and looked wrong).
   * DefaultTimeBar has no runtime scrubber-size/drawable setters,
   * so its scrubber fields are adjusted reflectively with a colour
   * fallback if that ever fails.
   */
  private void styleSeekThumb(DefaultTimeBar bar, boolean focused) {
    if (bar == null) return;
    bar.setScrubberColor(focused ? FOCUS_BLUE : Color.WHITE);
    setTimeBarField(bar, "scrubberEnabledSize", dp(focused ? 22 : 12));
    setTimeBarField(bar, "scrubberDraggedSize", dp(focused ? 26 : 16));
    setTimeBarField(
        bar, "scrubberDrawable", focused ? seekThumbDrawable() : null);
    bar.invalidate();
  }

  /** Blue thumb with a white ring and dark outline, drawn by the bar. */
  private android.graphics.drawable.Drawable seekThumbDrawable() {
    android.graphics.drawable.GradientDrawable outer =
        new android.graphics.drawable.GradientDrawable();
    outer.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    outer.setColor(FOCUS_DARK);
    android.graphics.drawable.GradientDrawable ring =
        new android.graphics.drawable.GradientDrawable();
    ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    ring.setColor(Color.WHITE);
    android.graphics.drawable.GradientDrawable fill =
        new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {FOCUS_BLUE, FOCUS_BLUE_DEEP});
    fill.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    android.graphics.drawable.LayerDrawable layers =
        new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[] {outer, ring, fill});
    layers.setLayerInset(1, dp(2), dp(2), dp(2), dp(2));
    layers.setLayerInset(2, dp(4), dp(4), dp(4), dp(4));
    // DefaultTimeBar repositions the scrubber drawable preserving its
    // current bounds size; a fresh LayerDrawable has empty bounds, so
    // without this the focused thumb was drawn at 0x0 and vanished.
    layers.setBounds(0, 0, dp(22), dp(22));
    return layers;
  }

  private void setTimeBarField(DefaultTimeBar bar, String name, Object value) {
    try {
      java.lang.reflect.Field field =
          DefaultTimeBar.class.getDeclaredField(name);
      field.setAccessible(true);
      field.set(bar, value);
    } catch (Exception ignored) {
      // Colour change above still marks the focused thumb.
    }
  }

  /**
   * Explicit DPAD wiring so focus can reach every control and never
   * gets lost on the invisible PlayerView: header row, centre icons,
   * episode/channel row, then seek bar + fullscreen. Left/right
   * move within a row (the seek bar scrubs with left/right while
   * focused, handled by DefaultTimeBar itself); up/down move to the
   * nearest column in the adjacent row.
   */
  private void wirePlayerFocusTraversal() {
    List<List<View>> rows = playerControlRows();
    for (int r = 0; r < rows.size(); r++) {
      List<View> row = rows.get(r);
      for (int i = 0; i < row.size(); i++) {
        View v = row.get(i);
        if (v.getId() == View.NO_ID) v.setId(View.generateViewId());
        boolean isSeek = v == exoView("exo_progress");
        // Seek bar keeps left/right for scrubbing; others move in-row.
        v.setNextFocusLeftId(
            isSeek ? v.getId() : row.get(Math.max(0, i - 1)).getId());
        v.setNextFocusRightId(
            isSeek ? v.getId() : row.get(Math.min(row.size() - 1, i + 1)).getId());
        if (r > 0) v.setNextFocusUpId(nearestInRow(rows.get(r - 1), i, row.size()));
        if (r < rows.size() - 1)
          v.setNextFocusDownId(nearestInRow(rows.get(r + 1), i, row.size()));
      }
    }
  }

  private int nearestInRow(List<View> target, int index, int sourceSize) {
    // The seek bar spans most of its row: land on it from anywhere
    // except the last column, which goes to fullscreen.
    if (target.get(0) == exoView("exo_progress") && sourceSize > 1) {
      View v = index < sourceSize - 1 ? target.get(0) : target.get(target.size() - 1);
      if (v.getId() == View.NO_ID) v.setId(View.generateViewId());
      return v.getId();
    }
    int mapped =
        sourceSize <= 1 || target.size() <= 1
            ? target.size() / 2
            : Math.round(index * (target.size() - 1f) / (sourceSize - 1f));
    View v = target.get(Math.max(0, Math.min(target.size() - 1, mapped)));
    if (v.getId() == View.NO_ID) v.setId(View.generateViewId());
    return v.getId();
  }

  private int resizeMode() {
    return prefs().getBoolean("fitVideo", false)
        ? AspectRatioFrameLayout.RESIZE_MODE_FIT
        : AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
  }

  private void toggleVideoFit() {
    boolean fit = playerView.getResizeMode() != AspectRatioFrameLayout.RESIZE_MODE_FIT;
    prefs().edit().putBoolean("fitVideo", fit).apply();
    playerView.setResizeMode(resizeMode());
    Toast.makeText(
            this,
            fit
                ? tr("Fit video · preserve all edges", "ملاءمة الفيديو · إظهار كل الأطراف")
                : tr("Fill screen · crop edges when needed", "ملء الشاشة · قص الأطراف عند الحاجة"),
            0)
        .show();
  }

  private void showPlayer() {
    if (previewMode) {
      showPreviewPlayer(false);
      return;
    }
    showFullPlayer(false);
  }

  private void showFullPlayer(boolean keepEngine) {
    boolean first = !inPlayer;
    if (first) {
      previousOrientation = getRequestedOrientation();
      if (!television() && deviceMode().equals("tv"))
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }
    if (keepEngine || (inPlayer && player != null)) {
      cancelReconnect();
      if (playerView != null) playerView.setPlayer(null);
      detachPreviewStage();
    } else release();
    inPlayer = true;
    playerReady = keepEngine && player != null && player.getPlaybackState() == Player.STATE_READY;
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    immersivePlayer(true);
    playerStage = new FrameLayout(this);
    playerStage.setBackgroundColor(Color.BLACK);
    playerStage.setLayoutDirection(
        language().equals("ar") ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
    playerView = new PlayerView(this);
    playerView.setFocusable(true);
    playerView.setResizeMode(resizeMode());
    playerView.setControllerAutoShow(false);
    playerView.setControllerShowTimeoutMs(PlaybackNavigation.CONTROLS_TIMEOUT_MS);
    playerView.setControllerHideOnTouch(true);
    playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
    playerStage.addView(playerView, new FrameLayout.LayoutParams(-1, -1));
    gestureOverlay = new TextView(this);
    gestureOverlay.setTextColor(Color.WHITE);
    gestureOverlay.setTextSize(22);
    gestureOverlay.setGravity(Gravity.CENTER);
    gestureOverlay.setPadding(dp(20), dp(12), dp(20), dp(12));
    android.graphics.drawable.GradientDrawable gestureBg =
        new android.graphics.drawable.GradientDrawable();
    gestureBg.setColor(0xd908101d);
    gestureBg.setCornerRadius(dp(14));
    gestureBg.setStroke(dp(2), FOCUS_BLUE);
    gestureOverlay.setBackground(gestureBg);
    gestureOverlay.setVisibility(View.GONE);
    playerStage.addView(
        gestureOverlay, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    streamLoading = new ProgressBar(this);
    streamLoading.setContentDescription(tr("Preparing stream", "تجهيز البث"));
    playerStage.addView(
        streamLoading, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
    playerChrome = new LinearLayout(this);
    playerChrome.setOrientation(1);
    android.graphics.drawable.GradientDrawable shade =
        new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {0xe608101d, 0xb008101d, 0x0008101d});
    playerChrome.setBackground(shade);
    playerChrome.setPadding(dp(10), dp(8), dp(10), dp(16));
    playerHeader = new LinearLayout(this);
    playerHeader.setGravity(Gravity.CENTER_VERTICAL);
    Button close = playerButton("×", this::stopPlayer);
    close.setTextSize(24);
    close.setContentDescription(tr("Return to library", "الرجوع للمكتبة"));
    playerHeader.addView(close, new LinearLayout.LayoutParams(dp(48), dp(44)));
    TextView title = new TextView(this);
    title.setText(playing.name + (archivePlaying ? " · " + tr("Catch-up", "إعادة") : ""));
    title.setTextColor(Color.WHITE);
    title.setTextSize(18);
    title.setSingleLine(true);
    title.setGravity(Gravity.CENTER_VERTICAL);
    title.setEllipsize(android.text.TextUtils.TruncateAt.END);
    title.setPadding(dp(8), 0, dp(8), 0);
    playerHeader.addView(title, new LinearLayout.LayoutParams(0, dp(44), 1));
    playerDownloadButton = null;
    if (deviceMode().equals("mobile")) {
      playerDownloadButton = playerButton("", this::playerDownload);
      playerDownloadButton.setTextSize(20);
      playerDownloadButton.setPadding(0, 0, 0, 0);
      playerDownloadButton.setCompoundDrawablePadding(0);
      playerHeader.addView(playerDownloadButton, new LinearLayout.LayoutParams(dp(48), dp(44)));
      updatePlayerDownloadButton();
    }
    Button rotate = playerButton("⟳", this::rotatePlayback);
    rotate.setTextSize(24);
    rotate.setContentDescription(tr("Rotate screen", "تدوير الشاشة"));
    playerHeader.addView(rotate, new LinearLayout.LayoutParams(dp(48), dp(44)));
    Button options = playerButton("⋮", this::playerMenu);
    options.setTextSize(24);
    options.setContentDescription(tr("Player options", "خيارات المشغل"));
    playerHeader.addView(options, new LinearLayout.LayoutParams(dp(48), dp(44)));
    playerChrome.addView(playerHeader);
    channelBar = null;
    if (playingKind.equals("live")) {
      channelBar = new LinearLayout(this);
      channelBar.addView(
          playerButton(tr("Previous", "السابق"), () -> switchChannel(-1)),
          new LinearLayout.LayoutParams(0, dp(42), 1));
      channelBar.addView(
          playerButton(tr("Channels", "القنوات"), this::showChannels),
          new LinearLayout.LayoutParams(0, dp(42), 1));
      channelBar.addView(
          playerButton(tr("Next", "التالي"), () -> switchChannel(1)),
          new LinearLayout.LayoutParams(0, dp(42), 1));
      playerChrome.addView(channelBar);
    }
    playerState = new TextView(this);
    playerState.setTextColor(Color.rgb(190, 190, 190));
    playerState.setTextSize(11);
    playerState.setPadding(dp(12), dp(2), dp(12), dp(2));
    playerChrome.addView(playerState);
    programmeText = new TextView(this);
    programmeText.setTextColor(Color.LTGRAY);
    programmeText.setTextSize(12);
    programmeText.setPadding(dp(12), dp(3), dp(12), dp(3));
    programmeText.setVisibility(View.GONE);
    programmeText.setOnClickListener(v -> showGuide(playing, ""));
    playerChrome.addView(programmeText);
    playerStage.addView(playerChrome, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
    episodeBar = null;
    if (playingKind.equals("series") && playing != null && !playing.folder) {
      episodeBar = buildEpisodeBar();
      FrameLayout.LayoutParams barParams =
          new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
      // Sit above the ExoPlayer seek/time controller so neither row
      // covers the other; both show/hide together with the controls.
      barParams.bottomMargin = dp(84);
      playerStage.addView(episodeBar, barParams);
      refreshEpisodeNextState();
    }
    playerView.setControllerVisibilityListener(
        (PlayerView.ControllerVisibilityListener)
            visibility -> {
              if (!inPlayer || previewMode || pipActive()) return;
              if (playerChrome != null) playerChrome.setVisibility(visibility);
              if (episodeBar != null) episodeBar.setVisibility(visibility);
              if (visibility == View.VISIBLE) scheduleControlsHide();
              else {
                main.removeCallbacks(hideControlsTask);
                if (playerOverlay == null && foreground) playerView.requestFocus();
              }
            });
    setContentView(playerStage);
    if (keepEngine && player != null) {
      playerView.setPlayer(player);
      streamLoading.setVisibility(View.GONE);
    }
    playerView.requestFocus();
    showPlayerControls();
    main.removeCallbacks(progressTick);
    main.postDelayed(progressTick, 10000);
    startMediaSession();
    mediaState();
  }


  /**
   * Mobile swipe gestures in the full player, handled at dispatch level:
   * the ExoPlayer controller overlay covers the video and swallows
   * touches, so a listener on PlayerView (1.19.2, and only installed in
   * the preview player) never saw them. Horizontal swipe seeks (right
   * forward, left back, commit on release); vertical swipe on the right
   * half adjusts volume, on the left half screen brightness. Taps and
   * touches starting on the header, episode bar or seek bar pass through
   * untouched; once a swipe is recognised the children get ACTION_CANCEL
   * so no button fires and controls do not toggle.
   */
  @Override
  public boolean dispatchTouchEvent(MotionEvent event) {
    if (!inPlayer
        || previewMode
        || pipActive()
        || player == null
        || playerOverlay != null
        || !deviceMode().equals("mobile")) {
      if (inPlayer && event.getActionMasked() == MotionEvent.ACTION_DOWN && controlsVisible())
        showPlayerControls();
      return super.dispatchTouchEvent(event);
    }
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        if (controlsVisible()) showPlayerControls();
        gestureDownX = event.getX();
        gestureDownY = event.getY();
        gestureMode = PlayerGestures.AXIS_NONE;
        gestureConsuming = false;
        gestureExcluded = gestureExcludedZone(event.getX(), event.getY());
        gestureStartPosition = Math.max(0, player.getCurrentPosition());
        gestureTarget = gestureStartPosition;
        gestureStartVolume = currentVolumePercent();
        gestureStartBrightness = currentBrightnessPercent();
        return super.dispatchTouchEvent(event);
      case MotionEvent.ACTION_POINTER_DOWN:
        if (gestureConsuming) {
          gestureMode = -1; // multi-touch cancels without committing seek
          hideGestureOverlay();
          return true;
        }
        gestureExcluded = true;
        return super.dispatchTouchEvent(event);
      case MotionEvent.ACTION_MOVE: {
        if (gestureExcluded) return super.dispatchTouchEvent(event);
        if (gestureMode == -1) return true;
        float dx = event.getX() - gestureDownX, dy = event.getY() - gestureDownY;
        if (gestureMode == PlayerGestures.AXIS_NONE) {
          gestureMode = PlayerGestures.axis(dx, dy, dp(24));
          if (gestureMode == PlayerGestures.AXIS_NONE)
            return super.dispatchTouchEvent(event);
          // Swipe recognised: cancel the press the children already got.
          MotionEvent cancel = MotionEvent.obtain(event);
          cancel.setAction(MotionEvent.ACTION_CANCEL);
          super.dispatchTouchEvent(cancel);
          cancel.recycle();
          gestureConsuming = true;
        }
        int width = getWindow().getDecorView().getWidth();
        int height = getWindow().getDecorView().getHeight();
        if (gestureMode == PlayerGestures.AXIS_HORIZONTAL) {
          if (playingKind.equals("live") && !archivePlaying) {
            showGestureOverlay(
                tr("Live TV cannot seek", "لا يمكن التقديم في البث المباشر"));
          } else {
            long duration = player.getDuration();
            gestureTarget =
                PlayerGestures.seekTargetMs(gestureStartPosition, dx, width, duration);
            showGestureOverlay(
                PlayerGestures.deltaLabel(gestureTarget - gestureStartPosition)
                    + "\n"
                    + PlayerGestures.timeLabel(gestureTarget)
                    + (duration > 0 ? " / " + PlayerGestures.timeLabel(duration) : ""));
          }
        } else if (PlayerGestures.verticalAction(gestureDownX, width)
            == PlayerGestures.VERTICAL_VOLUME) {
          int percent = PlayerGestures.volumePercent(gestureStartVolume, dy, height);
          setVolumePercent(percent);
          showGestureOverlay((percent == 0 ? "🔇 " : "🔊 ") + percent + "%");
        } else {
          int percent =
              PlayerGestures.brightnessPercent(gestureStartBrightness, dy, height);
          setBrightnessPercent(percent);
          showGestureOverlay("☀ " + percent + "%");
        }
        return true;
      }
      case MotionEvent.ACTION_UP:
        if (!gestureConsuming) return super.dispatchTouchEvent(event);
        if (gestureMode == PlayerGestures.AXIS_HORIZONTAL
            && !(playingKind.equals("live") && !archivePlaying)
            && gestureTarget != gestureStartPosition)
          player.seekTo(gestureTarget);
        gestureMode = PlayerGestures.AXIS_NONE;
        gestureConsuming = false;
        main.postDelayed(this::hideGestureOverlay, 500);
        return true;
      case MotionEvent.ACTION_CANCEL:
        if (!gestureConsuming) return super.dispatchTouchEvent(event);
        gestureMode = PlayerGestures.AXIS_NONE;
        gestureConsuming = false;
        hideGestureOverlay();
        return true;
      default:
        return super.dispatchTouchEvent(event);
    }
  }

  /** Touches starting on chrome bars or the seek bar are never gestures. */
  private boolean gestureExcludedZone(float x, float y) {
    if (insideVisible(playerChrome, x, y, 0)) return true;
    if (insideVisible(episodeBar, x, y, dp(8))) return true;
    if (insideVisible(channelBar, x, y, dp(8))) return true;
    return insideVisible(exoView("exo_progress"), x, y, dp(28));
  }

  private boolean insideVisible(View view, float x, float y, int pad) {
    if (view == null || view.getVisibility() != View.VISIBLE) return false;
    int[] loc = new int[2];
    view.getLocationOnScreen(loc);
    return x >= loc[0] - pad
        && x <= loc[0] + view.getWidth() + pad
        && y >= loc[1] - pad
        && y <= loc[1] + view.getHeight() + pad;
  }

  private int currentBrightnessPercent() {
    float value = getWindow().getAttributes().screenBrightness;
    if (value >= 0) return Math.round(value * 100f);
    try {
      int system =
          android.provider.Settings.System.getInt(
              getContentResolver(), android.provider.Settings.System.SCREEN_BRIGHTNESS);
      return Math.max(1, Math.round(system * 100f / 255f));
    } catch (Exception ignored) {
      return 50;
    }
  }

  private void setBrightnessPercent(int percent) {
    WindowManager.LayoutParams attrs = getWindow().getAttributes();
    attrs.screenBrightness = Math.max(0.01f, percent / 100f);
    getWindow().setAttributes(attrs);
  }

  private void restoreBrightness() {
    WindowManager.LayoutParams attrs = getWindow().getAttributes();
    if (attrs.screenBrightness >= 0) {
      attrs.screenBrightness = -1f;
      getWindow().setAttributes(attrs);
    }
  }

  private void showGestureOverlay(String text) {
    if (gestureOverlay == null) return;
    gestureOverlay.setText(text);
    gestureOverlay.setVisibility(View.VISIBLE);
    gestureOverlay.bringToFront();
  }

  private void hideGestureOverlay() {
    if (gestureOverlay != null) gestureOverlay.setVisibility(View.GONE);
  }

  private int currentVolumePercent() {
    AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
    if (audio == null) return 50;
    int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    if (max <= 0) return 50;
    return Math.round(
        audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max);
  }

  private void setVolumePercent(int percent) {
    AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
    if (audio == null) return;
    int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    audio.setStreamVolume(
        AudioManager.STREAM_MUSIC, Math.round(percent * max / 100f), 0);
  }

  /** Download state for the playing item: "", "active" or "done". */
  private String playerDownloadState() {
    if (playing == null || playingKind.equals("live")) return "";
    try {
      DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
      JSONArray records = downloadRecords();
      for (int i = records.length() - 1; i >= 0; i--) {
        JSONObject record = records.getJSONObject(i);
        if (!record.optString("kind").equals(playingKind)
            || !record.optString("uid").equals(("item:" + playing.id))) continue;
        try (android.database.Cursor cursor =
            manager.query(new DownloadManager.Query().setFilterById(record.optLong("id")))) {
          if (cursor != null && cursor.moveToFirst()) {
            String state =
                DownloadNames.state(
                    cursor.getInt(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)));
            if (state.equals("running") || state.equals("pending") || state.equals("paused"))
              return "active";
            if (state.equals("done")) return "done";
          }
        }
        return "";
      }
    } catch (Exception ignored) {
    }
    return "";
  }

  private void updatePlayerDownloadButton() {
    if (playerDownloadButton == null) return;
    String state = playerDownloadState();
    boolean live = playingKind.equals("live");
    if (state.isEmpty()) {
      playerDownloadButton.setText("");
      playerDownloadButton.setCompoundDrawablesRelativeWithIntrinsicBounds(
          R.drawable.ic_download, 0, 0, 0);
    } else {
      playerDownloadButton.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
      playerDownloadButton.setText(state.equals("done") ? "✓" : "⏳");
    }
    playerDownloadButton.setAlpha(live ? 0.45f : 1f);
    playerDownloadButton.setContentDescription(
        live
            ? tr("Live channels cannot be downloaded", "لا يمكن تحميل القنوات المباشرة")
            : state.equals("done")
                ? tr("Downloaded", "تم التحميل")
                : state.equals("active")
                    ? tr("Downloading", "جارٍ التحميل")
                    : tr("Download", "تحميل"));
  }

  /** Header download button (mobile): same flow as the card download. */
  private void playerDownload() {
    if (playing == null) return;
    if (playingKind.equals("live") || playing.folder) {
      Toast.makeText(
              this,
              tr("Live channels cannot be downloaded.", "لا يمكن تحميل القنوات المباشرة."),
              Toast.LENGTH_SHORT)
          .show();
      return;
    }
    String state = playerDownloadState();
    if (state.equals("active")) {
      Toast.makeText(this, tr("Already downloading…", "جارٍ التحميل بالفعل…"), Toast.LENGTH_SHORT)
          .show();
      return;
    }
    if (state.equals("done")) {
      Toast.makeText(
              this,
              tr(
                  "Already downloaded (Settings > Downloads).",
                  "تم تحميله بالفعل (الإعدادات ← التحميلات)."),
              Toast.LENGTH_SHORT)
          .show();
      return;
    }
    String kind = playingKind, uid = ("item:" + playing.id);
    new AlertDialog.Builder(this)
        .setTitle(tr("Download to phone", "تحميل على الموبايل"))
        .setMessage(
            playing.name
                + "\n"
                + tr(
                    "Saved to Downloads/SakanIPTV. Files are usually large; Wi-Fi is recommended.",
                    "سيتم التحميل في مجلد Downloads/SakanIPTV. الملفات كبيرة عادة، ويفضل استخدام الواي فاي."))
        .setPositiveButton(
            tr("Download", "تحميل"),
            (dialog, which) -> {
              startDownload(kind, uid);
              Toast.makeText(this, tr("Download started…", "بدأ التحميل…"), Toast.LENGTH_SHORT)
                  .show();
              main.postDelayed(this::updatePlayerDownloadButton, 1500);
            })
        .setNegativeButton(tr("Cancel", "إلغاء"), null)
        .show();
  }

  /** Bottom button row for series episodes: Episodes | Aspect | Speed | Next. */
  private LinearLayout buildEpisodeBar() {
    LinearLayout bar = new LinearLayout(this);
    bar.setOrientation(LinearLayout.HORIZONTAL);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(10), dp(8), dp(10), dp(8));
    android.graphics.drawable.GradientDrawable shade =
        new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,
            new int[] {0xe608101d, 0xb008101d, 0x0008101d});
    bar.setBackground(shade);
    Button episodes =
        playerButton("☰  " + tr("Episodes", "الحلقات"), this::showEpisodeList);
    episodeAspectButton = playerButton(aspectLabel(), () -> {
      toggleVideoFit();
      updateEpisodeBarLabels();
    });
    episodeSpeedButton =
        playerButton(speedLabel(), () -> chooseSpeed(this::updateEpisodeBarLabels));
    episodeNextButton =
        playerButton("⏭  " + tr("Next Episode", "الحلقة التالية"), this::playNextEpisode);
    Button[] buttons = {episodes, episodeAspectButton, episodeSpeedButton, episodeNextButton};
    for (Button button : buttons) {
      button.setTextSize(14);
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1);
      params.setMargins(dp(4), 0, dp(4), 0);
      bar.addView(button, params);
    }
    return bar;
  }

  private String aspectLabel() {
    boolean fit = prefs().getBoolean("fitVideo", false);
    return "⛶  "
        + tr("Aspect Ratio", "نسبة العرض")
        + " · "
        + (fit ? tr("Fit", "ملاءمة") : tr("Fill", "ملء"));
  }

  private String speedLabel() {
    return tr("Speed", "السرعة") + " (" + EpisodeNavigation.speedLabel(currentSpeed()) + ")";
  }

  private void updateEpisodeBarLabels() {
    if (episodeAspectButton != null) episodeAspectButton.setText(aspectLabel());
    if (episodeSpeedButton != null) episodeSpeedButton.setText(speedLabel());
  }

  private void loadEpisodes(java.util.function.Consumer<List<Provider.Item>> done) {
    Provider.Item current = playing;
    Provider client = api;
    if (current == null || client == null) {
      done.accept(Collections.emptyList());
      return;
    }
    List<Provider.Item> cached = cachedEpisodes;
    if (cached != null && current.parentId.equals(cachedEpisodesParentId) && !cached.isEmpty()) {
      done.accept(cached);
      return;
    }
    int generation = accountGeneration;
    String parentId = current.parentId;
    workers.submit(
        () -> {
          List<Provider.Item> episodes;
          try {
            Provider.Item series = store.get("series:folder:" + parentId);
            if (series == null) {
              series =
                  new Provider.Item(parentId, current.parent, current.category, "", "mp4", true);
              series.cover =
                  current.parentCover == null || current.parentCover.trim().isEmpty()
                      ? current.cover
                      : current.parentCover;
            }
            episodes = client.episodes(series);
          } catch (Exception e) {
            episodes = Collections.emptyList();
          }
          if (generation != accountGeneration) return;
          if (!episodes.isEmpty()) {
            cachedEpisodes = episodes;
            cachedEpisodesParentId = parentId;
          }
          List<Provider.Item> result = episodes;
          main.post(() -> done.accept(result));
        });
  }

  private void refreshEpisodeNextState() {
    loadEpisodes(
        episodes -> {
          if (episodeNextButton == null || playing == null) return;
          boolean hasNext = EpisodeNavigation.next(episodes, playing.id) != null;
          episodeNextButton.setEnabled(hasNext);
          episodeNextButton.setAlpha(hasNext ? 1f : 0.45f);
        });
  }

  private void showEpisodeList() {
    Provider.Item current = playing;
    if (current == null) return;
    loadEpisodes(
        episodes -> {
          if (!inPlayer || playing == null) return;
          List<Provider.Item> season =
              EpisodeNavigation.season(episodes, current.season);
          if (season.isEmpty()) {
            Toast.makeText(
                    this,
                    tr("No episodes available", "لا توجد حلقات متاحة"),
                    Toast.LENGTH_SHORT)
                .show();
            return;
          }
          String[] labels = new String[season.size()];
          int selected = -1;
          for (int i = 0; i < season.size(); i++) {
            String plot = season.get(i).plot == null ? "" : season.get(i).plot.trim();
            if (plot.length() > 110) plot = plot.substring(0, 110).trim() + "…";
            labels[i] =
                (season.get(i).id.equals(current.id) ? "▶ " : "")
                    + season.get(i).name
                    + (plot.isEmpty() ? "" : "\n" + plot);
            if (season.get(i).id.equals(current.id)) selected = i;
          }
          String title =
              (current.parent == null || current.parent.isEmpty()
                      ? tr("Episodes", "الحلقات")
                      : current.parent)
                  + (current.season > 0
                      ? " · " + tr("Season", "الموسم") + " " + current.season
                      : "");
          new AlertDialog.Builder(this)
              .setTitle(title)
              .setSingleChoiceItems(
                  labels,
                  selected,
                  (d, w) -> {
                    d.dismiss();
                    Provider.Item chosen = season.get(w);
                    if (!chosen.id.equals(current.id))
                      beginPlayback(chosen, "series", 0, true);
                  })
              .setNegativeButton(tr("Close", "إغلاق"), null)
              .show();
        });
  }

  private void playNextEpisode() {
    Provider.Item current = playing;
    if (current == null) return;
    loadEpisodes(
        episodes -> {
          if (!inPlayer || playing == null || !playing.id.equals(current.id)) return;
          Provider.Item next = EpisodeNavigation.next(episodes, current.id);
          if (next == null) {
            Toast.makeText(
                    this,
                    tr("No next episode", "لا توجد حلقة تالية"),
                    Toast.LENGTH_SHORT)
                .show();
            refreshEpisodeNextState();
            return;
          }
          beginPlayback(next, "series", 0, true);
        });
  }

  /**
   * Natural end of a series episode: start the next one immediately
   * (crossing seasons via EpisodeNavigation.next). Guarded so a repeated
   * STATE_ENDED, a manual pause/exit, or a failed next episode cannot loop.
   */
  private void autoPlayNextEpisode() {
    Provider.Item current = playing;
    if (current == null || current.id.equals(autoNextFromId)) return;
    autoNextFromId = current.id;
    loadEpisodes(
        episodes -> {
          if (!EpisodeNavigation.shouldAutoAdvance(
                  prefs().getBoolean("autoNextEpisode", true),
                  playingKind,
                  playIntent,
                  inPlayer,
                  previewMode,
                  archivePlaying)
              || playing == null
              || !playing.id.equals(current.id)) return;
          Provider.Item next = EpisodeNavigation.next(episodes, current.id);
          if (next == null || next.id.equals(current.id)) {
            Toast.makeText(
                    this,
                    tr("No next episode — series finished", "لا توجد حلقة تالية — انتهى المسلسل"),
                    Toast.LENGTH_LONG)
                .show();
            refreshEpisodeNextState();
            return;
          }
          Toast.makeText(
                  this,
                  tr("Next episode: ", "الحلقة التالية: ") + next.name,
                  Toast.LENGTH_SHORT)
              .show();
          // Same engine/settings: speed pref reapplies per attempt and the
          // reused player's track selection carries over; beginPlayback
          // records history for the finished episode, and remember() on
          // ready records the new one for recents/resume.
          beginPlayback(next, "series", 0, true);
        });
  }

  private void playerMenu() {
    List<String> labels = new ArrayList<>();
    List<String> icons = new ArrayList<>();
    List<Runnable> actions = new ArrayList<>();
    if (playingKind.equals("live")) {
      labels.add(tr("Previous channel", "القناة السابقة"));
      actions.add(this::previousChannel);
      labels.add(tr("Programme guide / Catch-up", "دليل البرامج والإعادة"));
      actions.add(() -> showGuide(playing, ""));
    }
    labels.add(tr("Audio track", "المسار الصوتي"));
    actions.add(() -> chooseTrack(C.TRACK_TYPE_AUDIO));
    labels.add(tr("Subtitles", "الترجمة"));
    actions.add(() -> chooseTrack(C.TRACK_TYPE_TEXT));
    labels.add(tr("Buffering", "التخزين المؤقت"));
    actions.add(this::chooseBuffer);
    if (!playingKind.equals("live") || archivePlaying) {
      labels.add(tr("Playback speed", "سرعة التشغيل"));
      actions.add(this::chooseSpeed);
    }
    labels.add(tr("Audio boost", "تضخيم الصوت") + " · " + currentAudioBoostPercent() + "%");
    actions.add(this::chooseAudioBoost);
    labels.add(
        sleepDeadlineMs > System.currentTimeMillis()
            ? tr("Sleep timer · on", "مؤقت النوم · يعمل")
            : tr("Sleep timer", "مؤقت النوم"));
    actions.add(this::chooseSleepTimer);
    labels.add(tr("Open in external player", "فتح بمشغل خارجي"));
    actions.add(this::openExternalPlayer);
    labels.add(tr("Floating player", "نافذة مشاهدة عائمة"));
    actions.add(this::enterFloating);
    labels.add(tr("Fit / fill screen", "ملاءمة / ملء الشاشة"));
    actions.add(this::toggleVideoFit);
    labels.add(tr("Stream format", "صيغة البث"));
    actions.add(this::chooseFormat);
    labels.add(tr("Connection test", "اختبار الاتصال"));
    actions.add(this::connectionTest);
    labels.add(tr("Toggle favorite", "إضافة / إزالة من المفضلة"));
    actions.add(
        () -> {
          try {
            dispatch(
                "favorite",
                new JSONObject().put("kind", playingKind).put("uid", "item:" + playing.id));
          } catch (Exception ignored) {
          }
        });
    new AlertDialog.Builder(this)
        .setTitle(tr("Player options", "خيارات المشغل"))
        .setItems(labels.toArray(new String[0]), (d, w) -> actions.get(w).run())
        .show();
  }

  private void closeOverlay() {
    if (playerOverlay != null && playerStage != null) {
      View focus = getCurrentFocus();
      if (focus != null)
        ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(focus.getWindowToken(), 0);
      playerStage.removeView(playerOverlay);
      playerOverlay = null;
      playerView.requestFocus();
    }
  }

  private void showChannels() {
    hidePlayerControls();
    List<Provider.Item> channels = cache.get("live:*");
    if (channels == null) {
      ensureLiveChannels(rows -> showChannels());
      return;
    }
    closeOverlay();
    playerOverlay = new LinearLayout(this);
    playerOverlay.setOrientation(1);
    playerOverlay.setPadding(dp(8), dp(8), dp(8), dp(8));
    playerOverlay.setBackgroundColor(Color.argb(246, 24, 57, 74));
    LinearLayout head = new LinearLayout(this);
    TextView name = new TextView(this);
    name.setText(tr("Channels", "القنوات"));
    name.setTextColor(Color.WHITE);
    head.addView(name, new LinearLayout.LayoutParams(0, dp(40), 1));
    head.addView(
        playerButton("×", this::closeOverlay), new LinearLayout.LayoutParams(dp(44), dp(40)));
    playerOverlay.addView(head);
    EditText query = new EditText(this);
    query.setSingleLine(true);
    query.setHint(tr("Search channels", "ابحث عن قناة"));
    query.setTextColor(Color.WHITE);
    query.setHintTextColor(Color.GRAY);
    playerOverlay.addView(query);
    ListView list = new ListView(this);
    playerOverlay.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    List<Provider.Item> visible = new ArrayList<>();
    Runnable filter =
        () -> {
          visible.clear();
          List<String> labels = new ArrayList<>();
          String q = query.getText().toString().toLowerCase(Locale.ROOT);
          for (Provider.Item channel : visibleChannels())
            if (channel.name.toLowerCase(Locale.ROOT).contains(q)) {
              visible.add(channel);
              labels.add((channel.id.equals(playing.id) ? "▶ " : "") + channel.name);
            }
          list.setAdapter(nativeAdapter(labels, true));
        };
    query.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int c, int n) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            filter.run();
          }

          public void afterTextChanged(android.text.Editable e) {}
        });
    list.setOnItemClickListener(
        (p, v, position, id) -> {
          Provider.Item selected = visible.get(position);
          closeOverlay();
          startPlayback(selected, "live");
        });
    list.setOnItemLongClickListener(
        (p, v, position, id) -> {
          showItemOptions(visible.get(position), "live");
          return true;
        });
    FrameLayout.LayoutParams layout =
        new FrameLayout.LayoutParams(
            Math.min(dp(340), (int) (getResources().getDisplayMetrics().widthPixels * .78)),
            -1,
            language().equals("ar") ? Gravity.RIGHT : Gravity.LEFT);
    playerStage.addView(playerOverlay, layout);
    filter.run();
    list.requestFocus();
  }

  private ArrayAdapter<String> nativeAdapter(List<String> labels) {
    return nativeAdapter(labels, false);
  }

  private ArrayAdapter<String> nativeAdapter(List<String> labels, boolean dark) {
    return new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
      @Override
      public View getView(int position, View convert, ViewGroup parent) {
        TextView v = (TextView) super.getView(position, convert, parent);
        v.setTextColor(dark ? Color.WHITE : Color.rgb(21, 61, 80));
        v.setTextSize(16);
        v.setMinHeight(dp(52));
        return v;
      }
    };
  }

  private void showGuide(Provider.Item channel, String day) {
    if (blocked("live", channel)) {
      parental.require(() -> showGuide(channel, day));
      return;
    }
    int generation = accountGeneration;
    Provider client = api;
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(1);
    content.setPadding(dp(10), dp(6), dp(10), dp(6));
    Spinner dates = new Spinner(this);
    List<String> dayValues = new ArrayList<>(), dayLabels = new ArrayList<>();
    java.text.SimpleDateFormat keyDate = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
    keyDate.setTimeZone(client.timeZone());
    Calendar date = Calendar.getInstance(client.timeZone());
    for (int n = 0; n < 8; n++) {
      dayValues.add(keyDate.format(date.getTime()));
      dayLabels.add(
          (n == 0
              ? tr("Today", "اليوم")
              : n == 1 ? tr("Yesterday", "أمس") : keyDate.format(date.getTime())));
      date.add(Calendar.DAY_OF_MONTH, -1);
    }
    dates.setAdapter(
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, dayLabels));
    content.addView(dates);
    TextView note = new TextView(this);
    note.setTextColor(Color.LTGRAY);
    note.setTextSize(12);
    note.setText(
        tr(
            "Catch-up appears only for recordings reported by your provider.",
            "الإعادة تظهر فقط للتسجيلات التي يؤكد مزودك توافرها."));
    content.addView(note);
    ListView list = new ListView(this);
    content.addView(list, new LinearLayout.LayoutParams(-1, dp(330)));
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(channel.name + " · EPG")
            .setView(content)
            .setNegativeButton(tr("Close", "إغلاق"), null)
            .create();
    final List<Programme> programmes = new ArrayList<>();
    dates.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          public void onNothingSelected(AdapterView<?> p) {}

          public void onItemSelected(AdapterView<?> p, View v, int position, long id) {
            String selected = dayValues.get(position);
            list.setAdapter(
                nativeAdapter(
                    Collections.singletonList(tr("Loading guide…", "جارٍ تحميل الدليل…"))));
            programmes.clear();
            workers.submit(
                () -> {
                  try {
                    List<Programme> result = client.epg(channel, true, selected);
                    main.post(
                        () -> {
                          if (generation != accountGeneration
                              || destroyed
                              || !dialog.isShowing()
                              || dates.getSelectedItemPosition() != position) return;
                          programmes.clear();
                          programmes.addAll(result);
                          List<String> labels = new ArrayList<>();
                          java.text.SimpleDateFormat f =
                              new java.text.SimpleDateFormat(
                                  "h:mm a", new Locale(language()));
                          long now = System.currentTimeMillis() / 1000;
                          for (Programme item : programmes)
                            labels.add(
                                f.format(new Date(item.start * 1000))
                                    + " – "
                                    + f.format(new Date(item.end * 1000))
                                    + "\n"
                                    + (item.archive
                                        ? "↶ "
                                        : item.start <= now && item.end > now ? "▶ " : "")
                                    + item.title);
                          if (labels.isEmpty())
                            labels.add(
                                tr(
                                    "No guide data supplied for this date.",
                                    "لا توجد بيانات دليل لهذا التاريخ من السيرفر."));
                          list.setAdapter(nativeAdapter(labels));
                        });
                  } catch (Exception e) {
                    main.post(
                        () -> {
                          if (dialog.isShowing())
                            list.setAdapter(
                                nativeAdapter(
                                    Collections.singletonList(
                                        tr("Guide unavailable: ", "الدليل غير متاح: ") + safe(e))));
                        });
                  }
                });
          }
        });
    list.setOnItemClickListener(
        (p, v, position, id) -> {
          if (position >= programmes.size()) return;
          Programme selected = programmes.get(position);
          if (selected.archive) {
            new AlertDialog.Builder(this)
                .setTitle(selected.title)
                .setMessage(selected.description)
                .setPositiveButton(
                    tr("Watch catch-up", "مشاهدة الإعادة"),
                    (d, w) -> {
                      dialog.dismiss();
                      startCatchup(channel, selected);
                    })
                .setNegativeButton(tr("Back", "رجوع"), null)
                .show();
          } else if (selected.start <= System.currentTimeMillis() / 1000
              && selected.end > System.currentTimeMillis() / 1000) {
            dialog.dismiss();
            if (!inPlayer || archivePlaying) {
              if (api.macMode && channel.cmd.isEmpty())
                historyPlay("live", "item:" + channel.id, true);
              else startPlayback(channel, "live");
            }
          } else
            new AlertDialog.Builder(this)
                .setTitle(selected.title)
                .setMessage(
                    selected.description.isEmpty()
                        ? tr(
                            "No recording is available for this programme.",
                            "لا يتوفر تسجيل لهذا البرنامج.")
                        : selected.description)
                .setPositiveButton(tr("Close", "إغلاق"), null)
                .show();
        });
    dialog.show();
    if (!day.isEmpty()) {
      int position = dayValues.indexOf(day);
      if (position >= 0) dates.setSelection(position);
    }
  }

  private void loadNowNext() {
    if (!playingKind.equals("live") || archivePlaying || playing == null) return;
    Provider client = api;
    Provider.Item channel = playing;
    int generation = playGeneration;
    workers.submit(
        () -> {
          try {
            // Let the stream build its cushion before EPG traffic.
            Thread.sleep(3000);
            if (generation != playGeneration) return;
            List<Programme> rows = client.epg(channel, false);
            main.post(
                () -> {
                  if (generation != playGeneration || !inPlayer) return;
                  int current = Programme.current(rows, System.currentTimeMillis() / 1000);
                  String value = "";
                  if (current >= 0) {
                    value = tr("Now: ", "الآن: ") + rows.get(current).title;
                    if (current + 1 < rows.size())
                      value += "   ·   " + tr("Next: ", "التالي: ") + rows.get(current + 1).title;
                  }
                  programmeText.setText(value);
                  programmeText.setVisibility(value.isEmpty() ? View.GONE : View.VISIBLE);
                });
          } catch (Exception ignored) {
          }
        });
  }

  private void connectionTest() {
    if (inPlayer && player != null) {
      Format video = player.getVideoFormat(), audio = player.getAudioFormat();
      String text =
          tr("Current player connection", "اتصال المشغل الحالي")
              + "\n"
              + tr("Buffer: ", "التخزين المؤقت: ")
              + Math.max(0, player.getBufferedPosition() - player.getCurrentPosition()) / 1000
              + " s\n"
              + (video == null
                  ? ""
                  : video.width + "×" + video.height + " · " + video.sampleMimeType + "\n")
              + (audio == null ? "" : audio.sampleMimeType + "\n")
              + tr(
                  "Using the active playback connection; no second stream is opened.",
                  "يُفحص الاتصال الحالي دون فتح بث ثانٍ.");
      new AlertDialog.Builder(this)
          .setTitle(tr("Connection test", "اختبار الاتصال"))
          .setMessage(text)
          .setPositiveButton(tr("Close", "إغلاق"), null)
          .show();
      return;
    }
    Provider client = api;
    if (client == null) {
      Toast.makeText(this, tr("Connect an account first.", "اتصل بحساب أولًا."), 0).show();
      return;
    }
    Provider.Item sample = inPlayer ? playing : null;
    AlertDialog progress =
        new AlertDialog.Builder(this)
            .setTitle(tr("Connection test", "اختبار الاتصال"))
            .setMessage(
                tr("Testing login and a stream response…", "جارٍ اختبار الدخول واستجابة بث…"))
            .setNegativeButton(tr("Close", "إغلاق"), null)
            .create();
    progress.show();
    workers.submit(
        () -> {
          String report;
          long started = System.currentTimeMillis();
          try {
            Provider probe = client;
            probe.categories("live");
            long login = System.currentTimeMillis() - started;
            Provider.Item selected = sample;
            if (selected == null) {
              List<Provider.Item> channels = probe.items("live", "*");
              for (Provider.Item c : channels)
                if (!blocked("live", c)) {
                  selected = c;
                  break;
                }
            }
            if (selected == null)
              throw new Exception(
                  tr(
                      "No unlocked channel was available to test.",
                      "لا توجد قناة مفتوحة متاحة للاختبار."));
            String kind = sample != null ? playingKind : "live";
            List<String> links = probe.streams(selected, kind, prefs().getString("format", "auto"));
            List<String> results = new ArrayList<>();
            for (String link : links) {
              try {
                HttpURLConnection response =
                    StreamConnection.open(link, probe.playbackHeaders(link), 0, 1024);
                try {
                  String type = response.getContentType();
                  try (InputStream in = response.getInputStream()) {
                    byte[] b = new byte[1024];
                    int count = in.read(b);
                    if (count <= 0) throw new IOException("Empty stream response");
                    if (type != null
                        && (type.contains("text/html") || type.contains("application/json")))
                      results.add(
                          formatName(link)
                              + ": "
                              + tr(
                                  "Server returned a web/error response.",
                                  "السيرفر رجع صفحة ويب أو رسالة خطأ."));
                    else
                      results.add(
                          formatName(link)
                              + ": HTTP "
                              + response.getResponseCode()
                              + " · "
                              + (type == null ? "stream" : type));
                  }
                } finally {
                  response.disconnect();
                }
              } catch (Exception e) {
                results.add(formatName(link) + ": " + safe(e));
              }
            }
            report =
                tr("Account API accessible in ", "واجهة الاشتراك متاحة خلال ")
                    + login
                    + " ms\n\n"
                    + android.text.TextUtils.join("\n", results)
                    + "\n\n"
                    + tr(
                        "This checks transport response, not video decoding. No passwords or stream"
                            + " URLs are shown.",
                        "الاختبار يفحص استجابة الاتصال، ولا يثبت فك ترميز الفيديو. لا تظهر كلمات"
                            + " مرور أو روابط البث.");
          } catch (Exception e) {
            report = tr("Connection test failed: ", "فشل اختبار الاتصال: ") + safe(e);
          }
          String finalReport = report;
          main.post(
              () -> {
                if (destroyed || !progress.isShowing()) return;
                progress.setMessage(finalReport);
              });
        });
  }

  private boolean pipActive() {
    return Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode();
  }

  private boolean television() {
    return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)
        == Configuration.UI_MODE_TYPE_TELEVISION;
  }

  private void enterFloating() {
    if (!inPlayer || player == null) return;
    if (Build.VERSION.SDK_INT < 26
        || television()
        || !getPackageManager()
            .hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
      Toast.makeText(
              this,
              tr(
                  "Floating playback is available on supported Android phones and tablets.",
                  "النافذة العائمة متاحة على هواتف وتابلت أندرويد المدعومة."),
              1)
          .show();
      return;
    }
    try {
      enterPictureInPictureMode(
          new PictureInPictureParams.Builder()
              .setAspectRatio(new android.util.Rational(16, 9))
              .build());
    } catch (Exception e) {
      Toast.makeText(
              this,
              tr(
                  "Floating playback is disabled or unsupported on this device.",
                  "المشاهدة العائمة غير متاحة أو غير مسموحة على الجهاز."),
              1)
          .show();
    }
  }

  @Override
  public void onUserLeaveHint() {
    super.onUserLeaveHint();
    if (inPlayer
        && !previewMode
        && player != null
        && player.isPlaying()
        && prefs().getBoolean("pip", true)) enterFloating();
  }

  @Override
  public void onPictureInPictureModeChanged(boolean active, Configuration configuration) {
    super.onPictureInPictureModeChanged(active, configuration);
    hidePlayerControls();
    if (playerView != null) {
      playerView.setUseController(!active);
      playerView.setResizeMode(active ? AspectRatioFrameLayout.RESIZE_MODE_FIT : resizeMode());
      if (active && player != null) player.play();
    }
    if (active) closeOverlay();
    else {
      if (inPlayer) immersivePlayer(true);
      if (updates != null) main.post(updates::showPending);
    }
  }

  private void startMediaSession() {
    if (mediaSession != null) mediaSession.release();
    mediaSession = new android.media.session.MediaSession(this, "SakanIPTV");
    mediaSession.setCallback(
        new android.media.session.MediaSession.Callback() {
          @Override
          public void onPlay() {
            playIntent = true;
            if (player != null) player.play();
            else if (inPlayer) retry();
          }

          @Override
          public void onPause() {
            playIntent = false;
            cancelReconnect();
            if (player != null) player.pause();
          }
        });
    mediaSession.setMetadata(
        new android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, playing.name)
            .build());
    mediaSession.setActive(true);
  }

  private void mediaState() {
    if (mediaSession != null && player != null)
      mediaSession.setPlaybackState(
          new android.media.session.PlaybackState.Builder()
              .setActions(
                  android.media.session.PlaybackState.ACTION_PLAY
                      | android.media.session.PlaybackState.ACTION_PAUSE
                      | android.media.session.PlaybackState.ACTION_PLAY_PAUSE)
              .setState(
                  player.isPlaying()
                      ? android.media.session.PlaybackState.STATE_PLAYING
                      : android.media.session.PlaybackState.STATE_PAUSED,
                  player.getCurrentPosition(),
                  player.isPlaying() ? player.getPlaybackParameters().speed : 0)
              .build());
  }

  private int errorHttp(Throwable error) {
    for (Throwable t = error; t != null; t = t.getCause())
      if (t instanceof StreamConnection.Status) return ((StreamConnection.Status) t).code;
    return 0;
  }

  private boolean scheduleReconnect(String reason) {
    long delay = ReconnectPolicy.delay(reconnectAttempt);
    if (!playIntent || !prefs().getBoolean("smartReconnect", true) || !lastTransient || delay < 0)
      return false;
    remember();
    long resume =
        playingKind.equals("live")
            ? 0
            : Math.max(initialSeek, player == null ? 0 : player.getCurrentPosition());
    if (api != null) api.invalidateLink(playing, playingKind);
    stopEngine();
    int generation = playGeneration;
    int next = ++reconnectAttempt;
    playerState.setText(tr("Reconnecting ", "إعادة الاتصال ") + next + "/3 · " + reason);
    reconnectTask =
        () -> {
          if (generation != playGeneration || !inPlayer || destroyed) return;
          if (archivePlaying && archivedProgramme != null) {
            beginCatchup(playing, archivedProgramme, false);
          } else beginPlayback(playing, playingKind, resume, false);
        };
    main.postDelayed(reconnectTask, delay);
    return true;
  }

  private void cancelReconnect() {
    if (reconnectTask != null) main.removeCallbacks(reconnectTask);
    reconnectTask = null;
    if (stallTask != null) main.removeCallbacks(stallTask);
    stallTask = null;
    if (stableTask != null) main.removeCallbacks(stableTask);
    stableTask = null;
  }

  private final Player.Listener engineListener =
      new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int state) {
          if (attemptGeneration != playGeneration || attemptIndex != attempt) return;
          if (state == Player.STATE_READY) {
            clearWatchdog();
            if (stallTask != null) main.removeCallbacks(stallTask);
            playerReady = true;
            if (playingKind.equals("live") && !archivePlaying)
              channelRecall.ready(key("live", playing));
            if (!seekApplied) {
              seekApplied = true;
              if (initialSeek > 0
                  && !playingKind.equals("live")
                  && player.isCurrentMediaItemSeekable()) {
                long duration = player.getDuration();
                if (duration <= 0 || initialSeek < duration - 10000) player.seekTo(initialSeek);
              }
              loadNowNext();
            }
            remember();
            if (previewMode) historyChanged();
            mediaState();
            playerState.setText(
                formatName(attemptUrl)
                    + " • "
                    + (archivePlaying
                        ? tr("Catch-up", "إعادة")
                        : playingKind.equals("live")
                            ? tr("Live stream", "بث مباشر")
                            : tr("Playback", "تشغيل")));
            if (stableTask != null) main.removeCallbacks(stableTask);
            stableTask =
                () -> {
                  if (attemptGeneration == playGeneration && inPlayer) {
                    reconnectAttempt = 0;
                    decodeRecoveryAttempt = 0;
                    authRecoveryAttempt = 0;
                  }
                };
            main.postDelayed(stableTask, 30000);
          } else if (state == Player.STATE_BUFFERING
              && playerReady
              && player.getPlayWhenReady()) {
            if (stallTask != null) main.removeCallbacks(stallTask);
            stallTask =
                () -> {
                  if (attemptGeneration == playGeneration
                      && inPlayer
                      && player != null
                      && player.getPlaybackState() == Player.STATE_BUFFERING
                      && player.getPlayWhenReady()) {
                    lastTransient = true;
                    lastAuthFailure = false;
                    failed(tr("Stream stalled", "توقف وصول البث"));
                  }
                };
            main.postDelayed(stallTask, 12000);
          } else if (state == Player.STATE_ENDED) {
            if (playingKind.equals("live") && !archivePlaying) {
              lastTransient = true;
              lastAuthFailure = false;
              failed(tr("Live stream ended unexpectedly", "البث المباشر توقف بشكل غير متوقع"));
            } else {
              remember();
              historyChanged();
              if (EpisodeNavigation.shouldAutoAdvance(
                  prefs().getBoolean("autoNextEpisode", true),
                  playingKind,
                  playIntent,
                  inPlayer,
                  previewMode,
                  archivePlaying)) autoPlayNextEpisode();
            }
          }
        }
      
        @Override
        public void onAudioSessionIdChanged(int audioSessionId) {
          if (attemptGeneration == playGeneration && attemptIndex == attempt) applyAudioBoost(false);
        }
      
        @Override
        public void onPlayWhenReadyChanged(boolean value, int reason) {
          if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) playIntent = value;
        }
      
        @Override
        public void onIsPlayingChanged(boolean value) {
          mediaState();
        }
      
        @Override
        public void onPlayerError(PlaybackException error) {
          if (attemptGeneration != playGeneration || attemptIndex != attempt || !inPlayer) return;
          lastTransient =
              error.errorCode >= 2000
                  && error.errorCode < 3000
                  && ReconnectPolicy.transientHttp(errorHttp(error));
          lastStaleSession = ReconnectPolicy.staleSession(error.errorCode);
          lastAuthFailure = ReconnectPolicy.authHttp(errorHttp(error));
          failed(diagnose(error));
        }
      };

  /** Stops playback but keeps the engine for the next zap/attempt. */
  private void stopEngine() {
    clearWatchdog();
    if (player != null) {
      player.stop();
      player.clearMediaItems();
    }
    playerReady = false;
  }

  /**
   * Builds the ExoPlayer once and reuses it across zaps and attempts;
   * rebuilding renderers/decoders per channel was a visible part of zap
   * time. Rebuilt only when the account or buffer profile changes.
   */
  private void ensurePlayer() {
    BufferProfile buffering = BufferProfile.of(prefs().getString("bufferProfile", "balanced"));
    if (player != null && engineApi == api && engineProfile.equals(buffering.id)) return;
    releaseEngine();
    DefaultExtractorsFactory extractors =
        new DefaultExtractorsFactory()
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
                    | DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS);
    DefaultMediaSourceFactory sources =
        new DefaultMediaSourceFactory(() -> new StreamDataSource(api), extractors);
    DefaultLoadControl loadControl =
        new DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                buffering.minimum, buffering.maximum, buffering.start, buffering.rebuffer)
            .setTargetBufferBytes(buffering.targetBytes)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build();
    DefaultRenderersFactory renderers =
        new DefaultRenderersFactory(this) {
          @Override
          protected AudioSink buildAudioSink(
              Context context,
              boolean enableFloatOutput,
              boolean enableAudioTrackPlaybackParams) {
            // Float output skips custom processors in Media3, which would
            // silently disable the software audio boost.
            return new DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(new AudioProcessor[] {audioGain})
                .build();
          }
        };
    renderers.setEnableDecoderFallback(true);
    player =
        new ExoPlayer.Builder(this, renderers)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(sources)
            .build();
    player.addListener(engineListener);
    engineApi = api;
    engineProfile = buffering.id;
  }

  private void openAttempt() {
    if (playingKind.equals("live")) {
      openResolvedAttempt(null);
      return;
    }
    stopEngine();
    if (!inPlayer || attempt >= urls.size()) return;
    if (streamLoading != null) streamLoading.setVisibility(View.VISIBLE);
    Provider client = api;
    String url = urls.get(attempt);
    int generation = playGeneration, index = attempt;
    playerState.setText(tr("Checking media response…", "جارٍ فحص استجابة الفيديو…"));
    workers.submit(
        () -> {
          try {
            String mime = PlaybackProbe.inspect(url, client.playbackHeaders(url));
            main.post(
                () -> {
                  if (generation == playGeneration && index == attempt && inPlayer && !destroyed)
                    openResolvedAttempt(mime);
                });
          } catch (Exception e) {
            main.post(
                () -> {
                  if (generation != playGeneration || index != attempt || !inPlayer || destroyed)
                    return;
                  if (streamLoading != null) streamLoading.setVisibility(View.GONE);
                  int probeStatus =
                      e instanceof StreamConnection.Status
                          ? ((StreamConnection.Status) e).code
                          : 0;
                  lastTransient =
                      !(e instanceof PlaybackProbe.NotVideo)
                          && ReconnectPolicy.transientHttp(probeStatus);
                  lastAuthFailure =
                      !(e instanceof PlaybackProbe.NotVideo)
                          && ReconnectPolicy.authHttp(probeStatus);
                  failed(
                      e instanceof PlaybackProbe.NotVideo
                          ? tr(
                              "The provider returned a web/error page instead of video. Check the"
                                  + " subscription or ask the provider about this title.",
                              "المزوّد رجع صفحة ويب أو خطأ بدل الفيديو. راجع الاشتراك أو تواصل مع"
                                  + " المزوّد بخصوص هذا العنوان.")
                          : safe(e));
                });
          }
        });
  }

  private void openResolvedAttempt(String detectedMime) {
    stopEngine();
    if (!inPlayer || attempt >= urls.size()) return;
    if (streamLoading != null) streamLoading.setVisibility(View.GONE);
    String url = urls.get(attempt);
    int current = playGeneration;
    int thisAttempt = attempt;
    seekApplied = false;
    playerReady = false;
    playerState.setText(
        l("جارٍ الاتصال · ")
            + formatName(url)
            + l(" · محاولة ")
            + (attempt + 1)
            + " / "
            + urls.size());
    attemptGeneration = current;
    attemptIndex = thisAttempt;
    attemptUrl = url;
    ensurePlayer();
    playerView.setPlayer(player);
    player.setAudioAttributes(
        new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build(),
        true);
    player.setPlaybackSpeed(playingKind.equals("live") && !archivePlaying ? 1f : currentSpeed());
    applyAudioBoost(false);
    MediaItem.Builder media = new MediaItem.Builder().setUri(url);
    String mime = detectedMime == null ? Provider.mime(url) : detectedMime;
    if (mime != null) media.setMimeType(mime);
    player.setMediaItem(media.build());
    player.prepare();
    showPlayerControls();
    if (playIntent && (foreground || pipActive())) player.play();
    watchdog =
        () -> {
          if (inPlayer
              && current == playGeneration
              && thisAttempt == attempt
              && player != null
              && player.getPlaybackState() != Player.STATE_READY
              && player.getPlayWhenReady()) {
            lastTransient = true;
            lastAuthFailure = false;
            failed(l("انتهت مهلة بدء البث · TIMEOUT"));
          }
        };
    main.postDelayed(watchdog, 15000);
  }

  private String formatName(String url) {
    String mime = Provider.mime(url);
    return mime == null
        ? (playingKind.equals("live") ? l("MPEG-TS / مباشر") : l("فيديو"))
        : mime.contains("mpegURL") ? "HLS" : "DASH";
  }

  private void failed(String reason) {
    if (api != null) api.invalidateLink(playing, playingKind);
    remember();
    clearWatchdog();
    if (stableTask != null) main.removeCallbacks(stableTask);
    if (stallTask != null) main.removeCallbacks(stallTask);
    failures.add(formatName(urls.get(attempt)) + ": " + reason);
    if (attempt + 1 < urls.size()) {
      attempt++;
      openAttempt();
      return;
    }
    if (scheduleReconnect(reason)) return;
    if (recoverStaleSession()) return;
    if (recoverAuthFailure()) return;
    stopEngine();
    if (pipActive()) {
      playerState.setText(reason);
      return;
    }
    if (showingFailure || isFinishing()) return;
    showingFailure = true;
    playerState.setText(l("تعذر بدء البث"));
    String message =
        lastAuthFailure
            ? tr(
                "The server refused playback. Check your subscription with your provider,"
                    + " or try another channel.",
                "السيرفر رفض التشغيل. راجع اشتراكك مع المزوّد، أو جرّب قناة أخرى.")
            : reason
                + "\n\n"
                + android.text.TextUtils.join("\n", failures)
                + l(
                    "\n\n"
                        + "لم نتمكن من تشغيل الصيغ المتاحة. جرّب قناة أخرى؛ لو تكرر نفس الكود ابعت"
                        + " صورة الرسالة.");
    new AlertDialog.Builder(this)
        .setTitle(l("تشخيص التشغيل"))
        .setMessage(message)
        .setPositiveButton(
            l("إعادة الاتصال"),
            (d, w) -> {
              showingFailure = false;
              retry();
            })
        .setNeutralButton(
            l("الصيغة"),
            (d, w) -> {
              showingFailure = false;
              chooseFormat();
            })
        .setNegativeButton(
            l("رجوع"),
            (d, w) -> {
              showingFailure = false;
              stopPlayer();
            })
        .setOnCancelListener(
            d -> {
              showingFailure = false;
              stopPlayer();
            })
        .show();
  }

  /**
   * A decoding failure after the app was closed/backgrounded is usually a
   * stale codec/surface in the reused engine or a dead portal link, not an
   * unplayable stream. Rebuild the engine (fresh decoders), drop the cached
   * link, renew the MAC session when needed and re-resolve a fresh URL —
   * up to twice — before the diagnostics dialog is shown.
   */
  private boolean recoverStaleSession() {
    if (!lastStaleSession || !playIntent || !inPlayer || destroyed) return false;
    if (decodeRecoveryAttempt >= 2) return false;
    decodeRecoveryAttempt++;
    lastStaleSession = false;
    remember();
    long resume =
        playingKind.equals("live") && !archivePlaying
            ? 0
            : Math.max(initialSeek, player == null ? 0 : player.getCurrentPosition());
    if (api != null) api.invalidateLink(playing, playingKind);
    releaseEngine();
    failures.clear();
    playerState.setText(
        tr("Reconnecting with a fresh session…", "إعادة الاتصال بجلسة جديدة…"));
    Provider.Item item = playing;
    String kind = playingKind;
    if (archivePlaying && archivedProgramme != null) {
      beginCatchup(item, archivedProgramme, false);
    } else if (api != null && api.macMode) {
      Provider client = api;
      int g = playGeneration;
      workers.submit(
          () -> {
            try {
              client.login();
            } catch (Exception ignored) {
              // Fresh create_link may still work; playback errors surface normally.
            }
            main.post(
                () -> {
                  if (g == playGeneration && inPlayer && !destroyed)
                    beginPlayback(item, kind, resume, false);
                });
          });
    } else beginPlayback(item, kind, resume, false);
    return true;
  }

  /**
   * HTTP 401/403 from the stream URL usually means the playback link or
   * portal session expired, not that the subscription ended. Renew the
   * session (MAC handshake + fresh create_link, Xtream re-login and URL
   * rebuild, M3U playlist re-read), drop the rejected cached link and
   * retry with a fresh URL — up to twice, keeping the resume position —
   * before any dialog. A persistent refusal exhausts the budget and
   * stops, so a genuinely dead subscription does not loop.
   */
  private boolean recoverAuthFailure() {
    if (!lastAuthFailure || !playIntent || !inPlayer || destroyed) return false;
    if (authRecoveryAttempt >= ReconnectPolicy.MAX_AUTH_RECOVERY) return false;
    authRecoveryAttempt++;
    long resume =
        playingKind.equals("live") && !archivePlaying
            ? 0
            : Math.max(initialSeek, player == null ? 0 : player.getCurrentPosition());
    if (api != null) api.invalidateLink(playing, playingKind);
    stopEngine();
    failures.clear();
    playerState.setText(
        tr("Renewing the session and retrying…", "تجديد الجلسة وإعادة المحاولة…"));
    Provider client = api;
    Provider.Item item = playing;
    String kind = playingKind;
    boolean catchup = archivePlaying && archivedProgramme != null;
    Programme programme = archivedProgramme;
    int g = playGeneration;
    workers.submit(
        () -> {
          if (client != null) client.refreshPlaybackSession(item, kind);
          main.post(
              () -> {
                if (g != playGeneration || !inPlayer || destroyed) return;
                if (catchup) beginCatchup(item, programme, false);
                else beginPlayback(item, kind, resume, false);
              });
        });
    return true;
  }

  private String diagnose(PlaybackException e) {
    int status = 0;
    for (Throwable t = e; t != null; t = t.getCause())
      if (t instanceof StreamConnection.Status) {
        status = ((StreamConnection.Status) t).code;
        break;
      }
    String code = e.getErrorCodeName();
    for (Throwable t = e; t != null; t = t.getCause()) {
      if (t instanceof java.net.UnknownHostException)
        return l("تعذر العثور على عنوان سيرفر البث · DNS · ") + code;
      if (t instanceof java.net.SocketTimeoutException)
        return l("السيرفر لم يرسل بيانات في المهلة المحددة · TIMEOUT · ") + code;
      if (t instanceof javax.net.ssl.SSLException)
        return l(ConnectionDiagnostics.tls(e)) + " · TLS · " + code;
    }
    if (ReconnectPolicy.authHttp(status))
      return tr(
          "The server refused playback. Check your subscription with your provider,"
              + " or try another channel.",
          "السيرفر رفض التشغيل. راجع اشتراكك مع المزوّد، أو جرّب قناة أخرى.");
    if (status != 0) {
      String message = l(ConnectionDiagnostics.http(status));
      return message + " · HTTP " + status + " · " + code;
    }
    if (e.errorCode >= 4000 && e.errorCode < 6000)
      return l("ترميز الصوت أو الفيديو تعذر تشغيله على الجهاز · ") + code;
    if (e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
        || e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)
      return l("رد السيرفر ليس صيغة فيديو مدعومة أو البث غير صالح · ") + code;
    if (e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
      return l("مهلة الاتصال انتهت · ") + code;
    if (e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
      return l("تعذر الاتصال بعنوان البث · ") + code;
    return l("تعذر قراءة أو تشغيل البث · ") + code;
  }

  private void retry() {
    Provider.Item item = playing;
    String kind = playingKind;
    boolean catchup = archivePlaying && archivedProgramme != null;
    Programme programme = archivedProgramme;
    long resume =
        kind.equals("live") && !catchup
            ? 0
            : Math.max(initialSeek, player == null ? 0 : player.getCurrentPosition());
    authRecoveryAttempt = 0;
    Provider client = api;
    int g = playGeneration;
    playerState.setText(tr("Renewing the session…", "تجديد الجلسة…"));
    workers.submit(
        () -> {
          if (client != null) client.refreshPlaybackSession(item, kind);
          main.post(
              () -> {
                if (g != playGeneration || !inPlayer || destroyed) return;
                if (catchup) beginCatchup(item, programme, false);
                else beginPlayback(item, kind, resume, false);
              });
        });
  }

  private void chooseFormat() {
    if (archivePlaying) {
      Toast.makeText(
              this,
              tr(
                  "Catch-up format is supplied by your provider.",
                  "صيغة الإعادة يحددها مزود الخدمة."),
              1)
          .show();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(l("صيغة البث المفضلة"))
        .setItems(
            new String[] {l("تلقائي · HLS ثم TS"), l("HLS أولًا"), l("MPEG-TS أولًا")},
            (d, w) -> {
              prefs().edit().putString("format", new String[] {"auto", "hls", "ts"}[w]).apply();
              retry();
            })
        .show();
  }

  private CatalogLayout layout(String kind) {
    return new CatalogLayout(
        getSharedPreferences("library_layout", 0).getString(accountKey() + ":" + kind, "{}"));
  }

  private void saveLayout(String kind, CatalogLayout value) {
    getSharedPreferences("library_layout", 0)
        .edit()
        .putString(accountKey() + ":" + kind, value.toString())
        .apply();
    emit("libraryReset", new JSONObject());
    historyChanged();
    favoriteChannelsChanged();
  }

  private boolean hidden(String kind, Provider.Item item) {
    return hidden(layout(kind), item);
  }

  private boolean hidden(CatalogLayout value, Provider.Item item) {
    return value.hidden(true, item.category)
        || value.hidden(false, (item.folder ? "folder:" : "item:") + item.id);
  }

  private List<Provider.Item> arrange(String kind, List<Provider.Item> items) {
    LinkedHashMap<String, Provider.Item> mapped = new LinkedHashMap<>();
    for (Provider.Item i : items) mapped.put((i.folder ? "folder:" : "item:") + i.id, i);
    List<Provider.Item> out = new ArrayList<>();
    for (String id : layout(kind).ordered(false, mapped.keySet())) out.add(mapped.get(id));
    return out;
  }

  private interface ChannelsReady {
    void run(List<Provider.Item> channels);
  }

  private void ensureLiveChannels(ChannelsReady ready) {
    if (!inPlayer || !playingKind.equals("live") || api == null) return;
    if (cache.containsKey("live:*")) {
      ready.run(visibleChannels());
      return;
    }
    if (loadingLiveChannels) return;
    loadingLiveChannels = true;
    Provider client = api;
    int accountId = accountGeneration, playId = playGeneration;
    Toast.makeText(this, tr("Loading channels…", "جارٍ تحميل القنوات…"), 0).show();
    workers.submit(
        () -> {
          try {
            List<Provider.Item> list = client.items("live", "*");
            main.post(
                () -> {
                  if (accountId != accountGeneration || destroyed) return;
                  loadingLiveChannels = false;
                  cache.put("live:*", list);
                  for (Provider.Item item : list) store.put(key("live", item), item);
                  if (inPlayer && playId == playGeneration && playingKind.equals("live"))
                    ready.run(visibleChannels());
                });
          } catch (Exception e) {
            main.post(
                () -> {
                  if (accountId != accountGeneration || destroyed) return;
                  loadingLiveChannels = false;
                  Toast.makeText(this, safe(e), 1).show();
                });
          }
        });
  }

  private void switchChannel(int direction) {
    ensureLiveChannels(
        live -> {
          List<String> ids = new ArrayList<>();
          for (Provider.Item item : live) ids.add(item.id);
          int at = ChannelNavigator.adjacent(ids, playing == null ? "" : playing.id, direction);
          if (at < 0) {
            Toast.makeText(
                    this,
                    tr(
                        "No visible unlocked channels are available.",
                        "لا توجد قنوات ظاهرة ومفتوحة متاحة."),
                    0)
                .show();
            return;
          }
          Provider.Item next = live.get(at);
          if (playing == null || !next.id.equals(playing.id) || archivePlaying) {
            closeOverlay();
            startPlayback(next, "live");
          }
        });
  }

  private List<Provider.Item> visibleChannels() {
    List<Provider.Item> source = cache.get("live:*");
    List<Provider.Item> out = new ArrayList<>();
    if (source != null) {
      CatalogLayout value = layout("live");
      for (Provider.Item i : arrange("live", source))
        if (!hidden(value, i) && !blocked("live", i)) out.add(i);
    }
    return out;
  }

  private void previousChannel() {
    Provider.Item item = store.get(channelRecall.previous());
    if (item == null || hidden("live", item)) {
      Toast.makeText(
              this,
              tr(
                  "No previous visible channel yet. Play two channels first.",
                  "لا توجد قناة سابقة ظاهرة. شغّل قناتين أولًا."),
              1)
          .show();
      return;
    }
    startPlayback(item, "live");
  }

  private float currentSpeed() {
    try {
      float value = Float.parseFloat(prefs().getString("playbackSpeed", "1"));
      return value >= 0.5f && value <= 2f ? value : 1f;
    } catch (Exception e) {
      return 1f;
    }
  }

  private void chooseSpeed() {
    chooseSpeed(null);
  }

  private void chooseSpeed(Runnable after) {
    float[] values = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
    String[] labels = new String[values.length];
    int selected = 2;
    for (int i = 0; i < values.length; i++) {
      labels[i] = values[i] + "x";
      if (values[i] == currentSpeed()) selected = i;
    }
    new AlertDialog.Builder(this)
        .setTitle(tr("Playback speed", "سرعة التشغيل"))
        .setSingleChoiceItems(
            labels,
            selected,
            (d, w) -> {
              prefs().edit().putString("playbackSpeed", String.valueOf(values[w])).apply();
              if (player != null) player.setPlaybackSpeed(values[w]);
              mediaState();
              if (after != null) after.run();
              d.dismiss();
            })
        .setNegativeButton(tr("Close", "إغلاق"), null)
        .show();
  }

  private int currentAudioBoostPercent() {
    return AudioBoost.nearestChoice(prefs().getInt("audioBoostPercent", 100));
  }

  private void chooseAudioBoost() {
    int[] values = AudioBoost.CHOICES;
    String[] labels = new String[values.length];
    int selected = 0;
    for (int i = 0; i < values.length; i++) {
      labels[i] = values[i] + "%" + (values[i] == 100 ? " · " + tr("Normal", "طبيعي") : "");
      if (values[i] == currentAudioBoostPercent()) selected = i;
    }
    new AlertDialog.Builder(this)
        .setTitle(tr("Audio boost", "تضخيم الصوت"))
        .setMessage(
            tr(
                "Pick a boost level. It applies right away; already-loud audio may"
                    + " distort a little at the higher levels.",
                "اختر نسبة التضخيم وستُطبق فورًا. الأصوات العالية أصلًا قد تتشوه"
                    + " قليلًا عند النسب العالية."))
        .setSingleChoiceItems(
            labels,
            selected,
            (d, w) -> {
              prefs().edit().putInt("audioBoostPercent", values[w]).apply();
              applyAudioBoost(true);
              d.dismiss();
            })
        .setNegativeButton(tr("Close", "إغلاق"), null)
        .show();
  }

  /**
   * Applies the persisted boost as software PCM gain (see GainAudioProcessor). This replaced the
   * device LoudnessEnhancer, which failed or silently did nothing on some TV boxes, so the chosen
   * percent now takes effect regardless of device audio effects. (Encoded passthrough audio
   * that a device decodes outside the app still bypasses PCM gain, as with any in-player gain.)
   */
  private void applyAudioBoost(boolean notify) {
    int percent = currentAudioBoostPercent();
    audioGain.setPercent(percent);
    if (!notify) return;
    Toast.makeText(
            this,
            percent <= 100
                ? tr("Audio boost off (100%)", "تم إيقاف تضخيم الصوت (100%)")
                : tr(
                    "Audio boost applied: " + percent + "%",
                    "تم تطبيق تضخيم الصوت: " + percent + "%"),
            Toast.LENGTH_SHORT)
        .show();
  }

  private void releaseAudioBoost() {
    audioGain.setPercent(100);
  }

  private void chooseSleepTimer() {
    int[] minutes = {0, 15, 30, 45, 60, 90};
    String[] labels = new String[minutes.length];
    labels[0] = tr("Off", "إيقاف");
    for (int i = 1; i < minutes.length; i++) labels[i] = minutes[i] + " " + tr("minutes", "دقيقة");
    int selected = 0;
    if (sleepDeadlineMs > System.currentTimeMillis()) {
      long remaining = (sleepDeadlineMs - System.currentTimeMillis() + 59999) / 60000;
      for (int i = 1; i < minutes.length; i++)
        if (remaining <= minutes[i]) {
          selected = i;
          break;
        }
    }
    new AlertDialog.Builder(this)
        .setTitle(tr("Sleep timer", "مؤقت النوم"))
        .setSingleChoiceItems(
            labels,
            selected,
            (d, w) -> {
              setSleepTimer(minutes[w]);
              d.dismiss();
            })
        .setNegativeButton(tr("Close", "إغلاق"), null)
        .show();
  }

  private void setSleepTimer(int minutes) {
    if (sleepTask != null) main.removeCallbacks(sleepTask);
    sleepTask = null;
    sleepDeadlineMs = 0;
    if (minutes <= 0) {
      Toast.makeText(this, tr("Sleep timer off", "تم إيقاف مؤقت النوم"), 0).show();
      return;
    }
    sleepDeadlineMs = System.currentTimeMillis() + minutes * 60000L;
    sleepTask =
        () -> {
          sleepTask = null;
          sleepDeadlineMs = 0;
          playIntent = false;
          if (player != null) player.pause();
          mediaState();
          Toast.makeText(this, tr("Sleep timer stopped playback", "أوقف مؤقت النوم التشغيل"), 1)
              .show();
        };
    main.postDelayed(sleepTask, minutes * 60000L);
    Toast.makeText(
            this,
            tr("Playback stops in ", "سيتوقف التشغيل بعد ")
                + minutes
                + " "
                + tr("minutes", "دقيقة"),
            0)
        .show();
  }

  private void openExternalPlayer() {
    if (urls == null || attempt < 0 || attempt >= urls.size()) {
      Toast.makeText(this, tr("Wait for the stream to load first.", "انتظر تحميل البث أولًا."), 0)
          .show();
      return;
    }
    String url = urls.get(attempt);
    remember();
    playIntent = false;
    if (player != null) player.pause();
    mediaState();
    Intent intent = new Intent(Intent.ACTION_VIEW);
    String mime = Provider.mime(url);
    intent.setDataAndType(android.net.Uri.parse(url), mime == null ? "video/*" : mime);
    if (playing != null) intent.putExtra("title", playing.name);
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try {
      startActivity(Intent.createChooser(intent, tr("Open in external player", "فتح بمشغل خارجي")));
    } catch (ActivityNotFoundException e) {
      Toast.makeText(
              this,
              tr(
                  "No external player app was found. Install VLC or MX Player.",
                  "لم يتم العثور على مشغل خارجي. ثبّت VLC أو MX Player."),
              1)
          .show();
    }
  }

  private static final String[] BACKUP_PREF_FILES = {
    "options",
    "favorites",
    "favorite_items",
    "history",
    "watch_progress",
    "library_layout",
    "parental",
    "updater"
  };

  private JSONObject backupPayload() throws Exception {
    JSONObject payload = new JSONObject();
    payload
        .put("format", "sakan-backup-payload")
        .put("version", 1)
        .put("exportedAt", System.currentTimeMillis());
    payload.put("accounts", new JSONArray(accounts.toString()));
    JSONObject allPrefs = new JSONObject();
    for (String file : BACKUP_PREF_FILES) {
      JSONObject entries = new JSONObject();
      for (Map.Entry<String, ?> entry : getSharedPreferences(file, 0).getAll().entrySet()) {
        if (file.equals("updater") && !entry.getKey().equals("repository")) continue;
        Object value = entry.getValue();
        JSONObject encoded = new JSONObject();
        if (value instanceof String) encoded.put("t", "s").put("v", value);
        else if (value instanceof Boolean) encoded.put("t", "b").put("v", value);
        else if (value instanceof Set) {
          JSONArray array = new JSONArray();
          for (Object item : (Set<?>) value) array.put(String.valueOf(item));
          encoded.put("t", "ss").put("v", array);
        } else continue;
        entries.put(entry.getKey(), encoded);
      }
      allPrefs.put(file, entries);
    }
    payload.put("prefs", allPrefs);
    return payload;
  }

  private void restoreBackup(JSONObject payload) throws Exception {
    if (!"sakan-backup-payload".equals(payload.optString("format"))
        || payload.optInt("version", 0) != 1)
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    JSONArray restoredAccounts = payload.optJSONArray("accounts");
    if (restoredAccounts == null)
      throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
    for (int i = 0; i < restoredAccounts.length(); i++) {
      JSONObject item = restoredAccounts.optJSONObject(i);
      if (item == null
          || item.optString("key").isEmpty()
          || item.optString("url").isEmpty()
          || !Arrays.asList("XTREAM", "MAC", "M3U").contains(item.optString("mode")))
        throw new Exception("هذا الملف ليس نسخة احتياطية صالحة من Sakan IPTV");
      new Provider(new JSONObject(item.toString()));
    }
    JSONObject allPrefs = payload.optJSONObject("prefs");
    if (inPlayer) stopPlayer();
    accounts = new JSONArray(restoredAccounts.toString());
    persist();
    if (allPrefs != null)
      for (String file : BACKUP_PREF_FILES) {
        JSONObject entries = allPrefs.optJSONObject(file);
        if (entries == null) continue;
        android.content.SharedPreferences.Editor editor = getSharedPreferences(file, 0).edit();
        editor.clear();
        Iterator<String> keys = entries.keys();
        while (keys.hasNext()) {
          String key = keys.next();
          JSONObject encoded = entries.optJSONObject(key);
          if (encoded == null) continue;
          if (file.equals("updater") && !key.equals("repository")) continue;
          String type = encoded.optString("t");
          if (type.equals("s")) editor.putString(key, encoded.optString("v"));
          else if (type.equals("b")) editor.putBoolean(key, encoded.optBoolean("v"));
          else if (type.equals("ss")) {
            JSONArray array = encoded.optJSONArray("v");
            Set<String> set = new HashSet<>();
            if (array != null) for (int i = 0; i < array.length(); i++) set.add(array.optString(i));
            editor.putStringSet(key, set);
          }
        }
        editor.apply();
      }
    accountGeneration++;
    api = null;
    account = null;
    cache.clear();
    cacheComplete.clear();
    store.clear();
    artwork.clear();
    channelRecall.clear();
    applyNativeLocale();
    applyDeviceMode();
    if (updates != null)
      updates.configure(
          getSharedPreferences("updater", 0).getString("repository", updates.repository()),
          updates.automatic());
    state();
    JSONObject selected = find(prefs().getString("selected", ""));
    if (selected != null && !deviceMode().isEmpty()) connect(selected, false);
    else {
      emit("disconnected", new JSONObject());
      historyChanged();
      favoriteChannelsChanged();
    }
  }

  private EditText backupPasswordField(String hint) {
    EditText field = new EditText(this);
    field.setHint(l(hint));
    field.setSingleLine(true);
    field.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
    return field;
  }

  // ---- Local sync phone/TV over the same Wi-Fi via QR (1.18.0) ----
  // Per-server scope: only the chosen server account's data moves, matched
  // by identity on the receiver; other servers are never touched.

  private String syncDeviceName() {
    String name = "";
    try {
      name = android.provider.Settings.Global.getString(getContentResolver(), "device_name");
    } catch (Exception ignored) {
    }
    if (name == null || name.trim().isEmpty()) name = Build.MODEL;
    return name == null || name.trim().isEmpty() ? "Sakan IPTV" : name.trim();
  }

  private String syncKindLabel(boolean tv) {
    return tv ? tr("the TV", "الشاشة") : tr("the phone", "الموبايل");
  }

  private boolean syncIsTv() {
    return deviceMode().equals("tv");
  }

  private String localIpAddress() {
    String fallback = "";
    try {
      Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
      while (interfaces.hasMoreElements()) {
        NetworkInterface iface = interfaces.nextElement();
        if (!iface.isUp() || iface.isLoopback()) continue;
        Enumeration<InetAddress> addresses = iface.getInetAddresses();
        while (addresses.hasMoreElements()) {
          InetAddress address = addresses.nextElement();
          if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
            String ip = address.getHostAddress();
            String name = iface.getName().toLowerCase(java.util.Locale.US);
            if (name.startsWith("wlan") || name.startsWith("eth")) return ip;
            if (fallback.isEmpty()) fallback = ip;
          }
        }
      }
    } catch (Exception ignored) {
    }
    return fallback;
  }

  private String syncSummaryText(JSONObject summary) {
    if (summary == null) summary = new JSONObject();
    String name = summary.optString("accountName");
    boolean exists =
        AccountSync.findByIdentityHash(accounts, summary.optString("identityHash")) != null;
    return tr(
        "Server: "
            + name
            + "\nFavorites: "
            + summary.optInt("favorites")
            + " · History entries: "
            + summary.optInt("history")
            + " · Resume points: "
            + summary.optInt("progress")
            + "\n"
            + (exists
                ? "This server already exists on this device; only its data will be replaced."
                : "This server is not on this device yet; only this one account will be added.")
            + "\nOther servers on this device will not be touched."
            + (summary.optBoolean("includeSettings")
                ? "\nGlobal settings are included."
                : "\nGlobal settings are not included."),
        "السيرفر: "
            + name
            + "\nالمفضلة: "
            + summary.optInt("favorites")
            + " · عناصر آخر المشاهدات: "
            + summary.optInt("history")
            + " · نقاط الاستكمال: "
            + summary.optInt("progress")
            + "\n"
            + (exists
                ? "السيرفر ده موجود أصلًا على هذا الجهاز؛ بياناته بس هي اللي هتتستبدل."
                : "السيرفر ده مش موجود على هذا الجهاز؛ الحساب ده بس هو اللي هيتضاف.")
            + "\nباقي السيرفرات على هذا الجهاز مش هتتلمس."
            + (summary.optBoolean("includeSettings")
                ? "\nالإعدادات العامة مشمولة."
                : "\nالإعدادات العامة غير مشمولة."));
  }

  private void closeSyncDialog() {
    // Capture the dialog to dismiss NOW. Posting a runnable that reads
    // the syncDialog field later raced with callers that immediately
    // assign a new dialog (showSyncQr, syncMessage, ...): the posted
    // runnable then dismissed the NEW dialog, so the QR screen opened
    // and closed within a second on the TV.
    AlertDialog target = syncDialog;
    syncDialog = null;
    if (target == null) return;
    main.post(
        () -> {
          if (target.isShowing()) target.dismiss();
        });
  }

  /** Sync failure that stays on screen with a retry, instead of vanishing. */
  private void syncErrorRetry(String message, Runnable retry) {
    main.post(
        () -> {
          if (destroyed) return;
          closeSyncDialog();
          syncDialog =
              new AlertDialog.Builder(this)
                  .setTitle(tr("Sync with another device", "المزامنة مع جهاز آخر"))
                  .setMessage(message)
                  .setCancelable(false)
                  .setPositiveButton(tr("Retry", "حاول مرة أخرى"), (d, w) -> retry.run())
                  .setNegativeButton(tr("Cancel", "إلغاء"), null)
                  .show();
        });
  }

  private void syncMessage(String message) {
    main.post(
        () -> {
          if (destroyed) return;
          closeSyncDialog();
          syncDialog =
              new AlertDialog.Builder(this)
                  .setTitle(tr("Sync with another device", "المزامنة مع جهاز آخر"))
                  .setMessage(message)
                  .setPositiveButton(tr("OK", "حسنًا"), null)
                  .show();
        });
  }

  private void showSyncProgress(String text, Runnable cancel) {
    main.post(
        () -> {
          if (destroyed) return;
          closeSyncDialog();
          LinearLayout layout = new LinearLayout(this);
          layout.setOrientation(LinearLayout.VERTICAL);
          layout.setPadding(dp(24), dp(16), dp(24), dp(8));
          ProgressBar bar = new ProgressBar(this);
          layout.addView(bar);
          syncStatusText = new TextView(this);
          syncStatusText.setText(text);
          syncStatusText.setTextSize(16);
          layout.addView(syncStatusText);
          AlertDialog.Builder builder =
              new AlertDialog.Builder(this)
                  .setTitle(tr("Sync with another device", "المزامنة مع جهاز آخر"))
                  .setView(layout)
                  .setCancelable(false);
          if (cancel != null)
            builder.setNegativeButton(tr("Cancel", "إلغاء"), (d, w) -> cancel.run());
          syncDialog = builder.show();
        });
  }

  private void updateSyncStatus(String text) {
    main.post(
        () -> {
          if (syncStatusText != null) syncStatusText.setText(text);
        });
  }

  /** Blocking confirmation shown on the receiving/sending device; called off the main thread. */
  private boolean confirmSyncDialog(String title, String message, String positiveLabel) {
    CountDownLatch latch = new CountDownLatch(1);
    boolean[] answer = {false};
    main.post(
        () -> {
          if (destroyed) {
            latch.countDown();
            return;
          }
          closeSyncDialog();
          syncDialog =
              new AlertDialog.Builder(this)
                  .setTitle(title)
                  .setMessage(message)
                  .setCancelable(false)
                  .setPositiveButton(
                      positiveLabel,
                      (d, w) -> {
                        answer[0] = true;
                        latch.countDown();
                      })
                  .setNegativeButton(
                      tr("Cancel", "إلغاء"),
                      (d, w) -> latch.countDown())
                  .show();
        });
    try {
      latch.await(120, TimeUnit.SECONDS);
    } catch (InterruptedException ignored) {
    }
    return answer[0];
  }

  private interface SyncChoice {
    void chosen(int index, boolean includeSettings);
  }

  /**
   * Picks which single server to sync (default: the active one) and whether global settings are
   * included (default off). Options carry a display label only.
   */
  private void chooseSyncServer(String title, List<String> labels, int defaultIndex,
      SyncChoice choice) {
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(24), dp(8), dp(24), 0);
    TextView note = new TextView(this);
    note.setText(
        tr(
            "Sync works per server: only the chosen server's favorites, history and"
                + " organisation move. Other servers stay untouched.",
            "المزامنة بتتم لكل سيرفر لوحده: مفضلة وآخر مشاهدات وتنظيم السيرفر المختار بس هما"
                + " اللي بيتنقلوا. باقي السيرفرات مش هتتلمس."));
    layout.addView(note);
    RadioGroup group = new RadioGroup(this);
    for (int i = 0; i < labels.size(); i++) {
      RadioButton button = new RadioButton(this);
      button.setText(labels.get(i));
      button.setId(i + 1);
      button.setTextSize(16);
      group.addView(button);
    }
    group.check(Math.max(0, Math.min(defaultIndex, labels.size() - 1)) + 1);
    ScrollView scroll = new ScrollView(this);
    scroll.addView(group);
    layout.addView(scroll);
    CheckBox settings = new CheckBox(this);
    settings.setText(
        tr(
            "Also sync global settings (theme, language, buffering, PIN)",
            "مزامنة الإعدادات العامة أيضًا (المظهر، اللغة، التخزين المؤقت، الرقم السري)"));
    settings.setChecked(false);
    layout.addView(settings);
    closeSyncDialog();
    syncDialog =
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton(
                tr("Sync", "مزامنة"),
                (d, w) -> choice.chosen(group.getCheckedRadioButtonId() - 1, settings.isChecked()))
            .setNegativeButton(tr("Cancel", "إلغاء"), null)
            .show();
  }

  private SyncEngine.Listener syncListener() {
    return new SyncEngine.Listener() {
      @Override
      public String deviceName() {
        return syncDeviceName();
      }

      @Override
      public JSONArray accountsInfo() throws Exception {
        String active = accountKey();
        if (active.isEmpty()) active = prefs().getString("selected", "");
        return AccountSync.accountsInfo(accounts, active);
      }

      @Override
      public String createEnvelope(String secret, JSONObject request) throws Exception {
        JSONObject account =
            AccountSync.findByIdentityHash(accounts, request.optString("identityHash"));
        if (account == null) throw new Exception("account not found");
        JSONObject payload =
            AccountSync.extract(
                backupPayload(),
                account.optString("key"),
                request.optBoolean("includeSettings"));
        return BackupCrypto.encrypt(secret.toCharArray(), payload.toString());
      }

      @Override
      public boolean confirmReceive(String peerName, JSONObject summary) {
        boolean ok =
            confirmSyncDialog(
                tr("Receive sync data?", "استقبال بيانات المزامنة؟"),
                tr(
                    peerName + " wants to sync one server to this device.\n",
                    peerName + " عاوز يزامن سيرفر واحد إلى هذا الجهاز.\n")
                    + syncSummaryText(summary),
                tr("Sync this server", "مزامنة هذا السيرفر"));
        if (ok)
          showSyncProgress(
              tr("Syncing… keep both devices on the same Wi-Fi.", "جارٍ المزامنة… خلي الجهازين على نفس الواي فاي."),
              null);
        return ok;
      }

      @Override
      public boolean confirmSend(String peerName, JSONObject request) {
        JSONObject account =
            AccountSync.findByIdentityHash(accounts, request.optString("identityHash"));
        if (account == null) return false;
        boolean ok =
            confirmSyncDialog(
                tr("Send sync data?", "إرسال بيانات المزامنة؟"),
                tr(
                    peerName
                        + " wants this server's data: "
                        + account.optString("name")
                        + "\nOnly this server's favorites, history and organisation will be sent"
                        + (request.optBoolean("includeSettings")
                            ? ", plus global settings."
                            : ". Global settings are not included."),
                    peerName
                        + " عاوز بيانات السيرفر ده: "
                        + account.optString("name")
                        + "\nمفضلة وآخر مشاهدات وتنظيم السيرفر ده بس هيتبعتوا"
                        + (request.optBoolean("includeSettings")
                            ? "، بالإضافة للإعدادات العامة."
                            : ". الإعدادات العامة غير مشمولة.")),
                tr("Send", "إرسال"));
        if (ok)
          showSyncProgress(
              tr("Syncing… keep both devices on the same Wi-Fi.", "جارٍ المزامنة… خلي الجهازين على نفس الواي فاي."),
              null);
        return ok;
      }

      @Override
      public void applyPayload(JSONObject payload) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Exception[] failure = {null};
        main.post(
            () -> {
              try {
                AccountSync.MergeResult merged = AccountSync.merge(backupPayload(), payload);
                restoreBackup(merged.payload);
              } catch (Exception e) {
                failure[0] = e;
              } finally {
                latch.countDown();
              }
            });
        latch.await(60, TimeUnit.SECONDS);
        if (failure[0] != null) throw failure[0];
      }

      @Override
      public void status(String stage, String peerName) {
        if (stage.equals("paired")) {
          updateSyncStatus(
              tr(
                  "Connected to " + peerName + ". Choose the sync direction on that device.",
                  "اتصل بـ " + peerName + ". اختر اتجاه المزامنة من ذلك الجهاز."));
        } else if (stage.equals("done")) {
          syncMessage(
              tr(
                  "Sync complete. The chosen server's data is up to date; other servers were"
                      + " not touched.",
                  "اكتملت المزامنة. بيانات السيرفر المختار محدّثة؛ باقي السيرفرات لم تُلمس."));
        } else if (stage.equals("rejected")) {
          syncMessage(tr("Sync was cancelled on this device.", "أُلغيت المزامنة من هذا الجهاز."));
        } else if (stage.equals("expired")) {
          syncMessage(
              tr(
                  "The sync code expired. Show a fresh QR code and try again.",
                  "انتهت صلاحية كود المزامنة. اعرض رمز QR جديدًا وحاول مرة أخرى."));
        }
      }
    };
  }

  private void showSyncQr() {
    String ip = localIpAddress();
    if (ip.isEmpty()) {
      syncMessage(
          tr(
              "This device is not connected to a Wi-Fi network. Connect the TV and the phone"
                  + " to the same Wi-Fi, then try again.",
              "هذا الجهاز غير متصل بشبكة واي فاي. وصّل الشاشة والموبايل على نفس الواي فاي ثم"
                  + " حاول مرة أخرى."));
      return;
    }
    syncCancelled = false;
    if (syncEngine == null) syncEngine = new SyncEngine();
    SyncPairing.Session session = SyncPairing.Session.create(System.currentTimeMillis());
    int port;
    try {
      port = syncEngine.startServer(session, syncListener());
    } catch (Exception e) {
      syncErrorRetry(
          tr(
              "Could not start the local sync server on this device. ("
                  + e.getClass().getSimpleName()
                  + ") Check the Wi-Fi connection and try again.",
              "تعذر بدء خادم المزامنة المحلي على هذا الجهاز. ("
                  + e.getClass().getSimpleName()
                  + ") راجع اتصال الواي فاي وحاول مرة أخرى."),
          this::showSyncQr);
      return;
    }
    String qrText;
    android.graphics.Bitmap bitmap;
    try {
      qrText =
          SyncPairing.encode(ip, port, session.token, syncDeviceName(), session.expiresAt);
      com.google.zxing.common.BitMatrix matrix =
          new com.google.zxing.qrcode.QRCodeWriter()
              .encode(qrText, com.google.zxing.BarcodeFormat.QR_CODE, 640, 640);
      bitmap =
          android.graphics.Bitmap.createBitmap(640, 640, android.graphics.Bitmap.Config.RGB_565);
      for (int y = 0; y < 640; y++)
        for (int x = 0; x < 640; x++)
          bitmap.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
    } catch (Exception e) {
      syncEngine.stop();
      syncErrorRetry(
          tr(
              "Could not create the sync QR code. (" + e.getClass().getSimpleName() + ")",
              "تعذر إنشاء رمز QR للمزامنة. (" + e.getClass().getSimpleName() + ")"),
          this::showSyncQr);
      return;
    }
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setGravity(Gravity.CENTER_HORIZONTAL);
    layout.setPadding(dp(24), dp(12), dp(24), dp(4));
    TextView note = new TextView(this);
    note.setText(
        tr(
            "On the phone: Settings → Sync with another device → Scan QR. Both devices must be"
                + " on the same Wi-Fi. The code works once and expires in 5 minutes.",
            "على الموبايل: الإعدادات ← المزامنة مع جهاز آخر ← مسح QR. لازم الجهازين يكونوا على"
                + " نفس الواي فاي. الكود بيشتغل مرة واحدة وصلاحيته 5 دقائق."));
    note.setTextSize(15);
    layout.addView(note);
    ImageView image = new ImageView(this);
    image.setImageBitmap(bitmap);
    image.setBackgroundColor(Color.WHITE);
    image.setPadding(dp(10), dp(10), dp(10), dp(10));
    int size = dp(syncIsTv() ? 300 : 260);
    LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(size, size);
    imageParams.topMargin = dp(12);
    layout.addView(image, imageParams);
    TextView manual = new TextView(this);
    manual.setText(
        tr(
            "No camera? Enter manually on the phone:\nAddress "
                + ip
                + ":"
                + port
                + " · Code "
                + session.code,
            "مفيش كاميرا؟ أدخل يدويًا على الموبايل:\nالعنوان "
                + ip
                + ":"
                + port
                + " · الكود "
                + session.code));
    manual.setTextSize(15);
    manual.setGravity(Gravity.CENTER);
    layout.addView(manual);
    syncStatusText = new TextView(this);
    syncStatusText.setText(
        tr("Waiting for the phone to scan…", "في انتظار مسح الموبايل للرمز…"));
    syncStatusText.setTextSize(15);
    syncStatusText.setGravity(Gravity.CENTER);
    layout.addView(syncStatusText);
    closeSyncDialog();
    syncDialog =
        new AlertDialog.Builder(this)
            .setTitle(tr("Show QR for sync", "عرض QR للمزامنة"))
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton(tr("New code", "كود جديد"), (d, w) -> showSyncQr())
            .setNegativeButton(
                tr("Cancel", "إلغاء"),
                (d, w) -> {
                  syncCancelled = true;
                  if (syncEngine != null) syncEngine.stop();
                })
            .show();
  }

  private void scanSyncQr() {
    if (checkSelfPermission(android.Manifest.permission.CAMERA)
        == android.content.pm.PackageManager.PERMISSION_GRANTED) {
      startActivityForResult(new Intent(this, QrScanActivity.class), REQUEST_SYNC_SCAN);
    } else {
      requestPermissions(
          new String[] {android.Manifest.permission.CAMERA}, REQUEST_SYNC_CAMERA);
    }
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(requestCode, permissions, results);
    if (requestCode != REQUEST_SYNC_CAMERA) return;
    if (results.length > 0
        && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
      startActivityForResult(new Intent(this, QrScanActivity.class), REQUEST_SYNC_SCAN);
    } else {
      // Camera denied: manual address + code entry still pairs the devices.
      manualSyncEntry();
    }
  }

  private void manualSyncEntry() {
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(dp(24), dp(8), dp(24), 0);
    TextView note = new TextView(this);
    note.setText(
        tr(
            "Enter the address and code shown under the QR code on the TV. Both devices must"
                + " be on the same Wi-Fi.",
            "أدخل العنوان والكود الظاهرين تحت رمز QR على الشاشة. لازم الجهازين يكونوا على نفس"
                + " الواي فاي."));
    layout.addView(note);
    EditText address = new EditText(this);
    address.setHint(tr("Address, e.g. 192.168.1.20:54321", "العنوان، مثال 192.168.1.20:54321"));
    address.setSingleLine(true);
    layout.addView(address);
    EditText code = new EditText(this);
    code.setHint(tr("6-digit code", "الكود من 6 أرقام"));
    code.setSingleLine(true);
    code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    layout.addView(code);
    closeSyncDialog();
    syncDialog =
        new AlertDialog.Builder(this)
            .setTitle(tr("Enter sync code manually", "إدخال كود المزامنة يدويًا"))
            .setView(layout)
            .setPositiveButton(
                tr("Connect", "اتصال"),
                (d, w) -> {
                  String value = address.getText().toString().trim();
                  String secret = code.getText().toString().trim();
                  int colon = value.lastIndexOf(':');
                  int port = -1;
                  try {
                    if (colon > 0) port = Integer.parseInt(value.substring(colon + 1).trim());
                  } catch (Exception ignored) {
                  }
                  if (colon <= 0 || port < 1 || port > 65535 || secret.length() < 6) {
                    syncMessage(
                        tr(
                            "Enter the address as shown on the TV, including the port, and the"
                                + " 6-digit code.",
                            "أدخل العنوان كما هو ظاهر على الشاشة شاملًا رقم المنفذ، والكود من 6"
                                + " أرقام."));
                    return;
                  }
                  try {
                    startClientSync(
                        new JSONObject()
                            .put("host", value.substring(0, colon).trim())
                            .put("port", port)
                            .put("token", secret)
                            .put("name", ""));
                  } catch (Exception e) {
                    syncMessage(tr("Could not start sync.", "تعذر بدء المزامنة."));
                  }
                })
            .setNegativeButton(tr("Cancel", "إلغاء"), null)
            .show();
  }

  private String syncErrorText(Exception e) {
    if (syncCancelled) return tr("Sync cancelled.", "أُلغيت المزامنة.");
    if (e instanceof SyncEngine.SyncException) {
      String code = ((SyncEngine.SyncException) e).code;
      if (code.equals("expired"))
        return tr(
            "The sync code expired. Show a fresh QR code on the TV and scan it again.",
            "انتهت صلاحية كود المزامنة. اعرض رمز QR جديدًا على الشاشة وامسحه مرة أخرى.");
      if (code.equals("unauthorized"))
        return tr(
            "The code was not accepted. Check the code shown on the TV and try again.",
            "الكود غير مقبول. راجع الكود الظاهر على الشاشة وحاول مرة أخرى.");
      if (code.equals("used"))
        return tr(
            "This sync code was already used. Show a fresh QR code on the TV.",
            "كود المزامنة ده اتستخدم خلاص. اعرض رمز QR جديدًا على الشاشة.");
      if (code.equals("rejected"))
        return tr("Sync was cancelled on the other device.", "أُلغيت المزامنة من الجهاز الآخر.");
      if (code.equals("version"))
        return tr(
            "The other device uses an incompatible app version. Update Sakan IPTV on both"
                + " devices and try again.",
            "الجهاز الآخر بيستخدم إصدار تطبيق غير متوافق. حدّث Sakan IPTV على الجهازين وحاول"
                + " مرة أخرى.");
    }
    if (e instanceof ConnectException
        || e instanceof SocketTimeoutException
        || e instanceof UnknownHostException)
      return tr(
          "Could not reach the other device. Make sure both devices are on the same Wi-Fi and"
              + " the QR code is still showing on the TV.",
          "تعذر الوصول إلى الجهاز الآخر. تأكد أن الجهازين على نفس الواي فاي وأن رمز QR لسه"
              + " ظاهر على الشاشة.");
    return tr("Sync failed. Try again.", "فشلت المزامنة. حاول مرة أخرى.");
  }

  private void startClientSync(JSONObject pairing) {
    syncCancelled = false;
    if (syncEngine == null) syncEngine = new SyncEngine();
    String host = pairing.optString("host");
    int port = pairing.optInt("port");
    String secret = pairing.optString("token");
    showSyncProgress(
        tr("Connecting to the other device…", "جارٍ الاتصال بالجهاز الآخر…"),
        () -> {
          syncCancelled = true;
          if (syncEngine != null) syncEngine.cancelClient();
        });
    workers.submit(
        () -> {
          try {
            JSONObject hello = syncEngine.hello(host, port, secret, syncDeviceName());
            String peerName = hello.optString("name", tr("the other device", "الجهاز الآخر"));
            JSONArray peerAccounts = hello.optJSONArray("accounts");
            main.post(
                () -> {
                  if (destroyed || syncCancelled) return;
                  closeSyncDialog();
                  boolean tv = syncIsTv();
                  syncDialog =
                      new AlertDialog.Builder(this)
                          .setTitle(
                              tr(
                                  "Connected to " + peerName,
                                  "اتصلت بـ " + peerName))
                          .setMessage(
                              tr(
                                  "Which way should the sync go? It moves one server's data"
                                      + " only, and the receiving device confirms first.",
                                  "المزامنة تكون في أي اتجاه؟ بتتنقل بيانات سيرفر واحد بس،"
                                      + " والجهاز المستقبِل بيأكد الأول."))
                          .setCancelable(false)
                          .setPositiveButton(
                              tr(
                                  "From " + syncKindLabel(tv) + " to " + syncKindLabel(!tv),
                                  "من " + syncKindLabel(tv) + " إلى " + syncKindLabel(!tv)),
                              (d, w) -> chooseOwnServer(host, port, secret, peerName))
                          .setNegativeButton(
                              tr(
                                  "From " + syncKindLabel(!tv) + " to " + syncKindLabel(tv),
                                  "من " + syncKindLabel(!tv) + " إلى " + syncKindLabel(tv)),
                              (d, w) ->
                                  choosePeerServer(host, port, secret, peerName, peerAccounts))
                          .setNeutralButton(tr("Cancel", "إلغاء"), null)
                          .show();
                });
          } catch (Exception e) {
            if (!syncCancelled) syncMessage(syncErrorText(e));
            else closeSyncDialog();
          }
        });
  }

  private void chooseOwnServer(String host, int port, String secret, String peerName) {
    if (accounts.length() == 0) {
      syncMessage(
          tr(
              "There is no server account on this device to sync.",
              "مفيش حساب سيرفر على هذا الجهاز للمزامنة."));
      return;
    }
    List<String> labels = new ArrayList<>();
    int defaultIndex = 0;
    String active = accountKey();
    if (active.isEmpty()) active = prefs().getString("selected", "");
    for (int i = 0; i < accounts.length(); i++) {
      JSONObject account = accounts.optJSONObject(i);
      labels.add(account.optString("name") + " · " + account.optString("mode"));
      if (account.optString("key").equals(active)) defaultIndex = i;
    }
    chooseSyncServer(
        tr("Which server to sync?", "أي سيرفر تتم مزامنته؟"),
        labels,
        defaultIndex,
        (index, includeSettings) -> {
          JSONObject account = accounts.optJSONObject(index);
          clientPush(host, port, secret, peerName, account.optString("key"), includeSettings);
        });
  }

  private void choosePeerServer(
      String host, int port, String secret, String peerName, JSONArray peerAccounts) {
    if (peerAccounts == null || peerAccounts.length() == 0) {
      syncMessage(
          tr(
              "There is no server account on " + peerName + " to sync.",
              "مفيش حساب سيرفر على " + peerName + " للمزامنة."));
      return;
    }
    List<String> labels = new ArrayList<>();
    int defaultIndex = 0;
    for (int i = 0; i < peerAccounts.length(); i++) {
      JSONObject account = peerAccounts.optJSONObject(i);
      labels.add(account.optString("name") + " · " + account.optString("mode"));
      if (account.optBoolean("active")) defaultIndex = i;
    }
    chooseSyncServer(
        tr("Which server to sync?", "أي سيرفر تتم مزامنته؟"),
        labels,
        defaultIndex,
        (index, includeSettings) -> {
          JSONObject account = peerAccounts.optJSONObject(index);
          clientPull(
              host,
              port,
              secret,
              peerName,
              account.optString("identityHash"),
              includeSettings);
        });
  }

  private void clientPush(
      String host,
      int port,
      String secret,
      String peerName,
      String accountKey,
      boolean includeSettings) {
    syncCancelled = false;
    showSyncProgress(
        tr(
            "Waiting for confirmation on " + peerName + "…",
            "في انتظار التأكيد على " + peerName + "…"),
        () -> {
          syncCancelled = true;
          if (syncEngine != null) syncEngine.cancelClient();
        });
    workers.submit(
        () -> {
          try {
            JSONObject payload =
                AccountSync.extract(backupPayload(), accountKey, includeSettings);
            String envelope = BackupCrypto.encrypt(secret.toCharArray(), payload.toString());
            syncEngine.push(
                host, port, secret, syncDeviceName(), envelope, AccountSync.summary(payload));
            syncMessage(
                tr(
                    "Sync complete. " + peerName + " now has this server's data; its other"
                        + " servers were not touched.",
                    "اكتملت المزامنة. بقى عند " + peerName + " بيانات السيرفر ده؛ باقي"
                        + " سيرفراته لم تُلمس."));
          } catch (Exception e) {
            if (!syncCancelled) syncMessage(syncErrorText(e));
            else closeSyncDialog();
          }
        });
  }

  private void clientPull(
      String host,
      int port,
      String secret,
      String peerName,
      String identityHash,
      boolean includeSettings) {
    syncCancelled = false;
    showSyncProgress(
        tr(
            "Waiting for confirmation on " + peerName + "…",
            "في انتظار التأكيد على " + peerName + "…"),
        () -> {
          syncCancelled = true;
          if (syncEngine != null) syncEngine.cancelClient();
        });
    workers.submit(
        () -> {
          try {
            JSONObject response =
                syncEngine.pull(host, port, secret, syncDeviceName(), identityHash, includeSettings);
            JSONObject payload =
                new JSONObject(
                    BackupCrypto.decrypt(secret.toCharArray(), response.optString("envelope")));
            if (!AccountSync.FORMAT.equals(payload.optString("format"))
                || payload.optInt("version", 0) != 1)
              throw new SyncEngine.SyncException("version");
            JSONObject summary = AccountSync.summary(payload);
            boolean ok =
                confirmSyncDialog(
                    tr("Receive sync data?", "استقبال بيانات المزامنة؟"),
                    tr(
                        peerName + " sent one server's data.\n",
                        peerName + " بعت بيانات سيرفر واحد.\n")
                        + syncSummaryText(summary),
                    tr("Sync this server", "مزامنة هذا السيرفر"));
            if (!ok) {
              syncMessage(tr("Sync cancelled. Nothing changed.", "أُلغيت المزامنة. لم يتغير شيء."));
              return;
            }
            CountDownLatch latch = new CountDownLatch(1);
            Exception[] failure = {null};
            main.post(
                () -> {
                  try {
                    AccountSync.MergeResult merged = AccountSync.merge(backupPayload(), payload);
                    restoreBackup(merged.payload);
                  } catch (Exception e) {
                    failure[0] = e;
                  } finally {
                    latch.countDown();
                  }
                });
            latch.await(60, TimeUnit.SECONDS);
            if (failure[0] != null) throw failure[0];
            syncMessage(
                tr(
                    "Sync complete. The chosen server's data is up to date; other servers were"
                        + " not touched.",
                    "اكتملت المزامنة. بيانات السيرفر المختار محدّثة؛ باقي السيرفرات لم تُلمس."));
          } catch (Exception e) {
            if (!syncCancelled) syncMessage(syncErrorText(e));
            else closeSyncDialog();
          }
        });
  }

  private void promptBackup(boolean export) {
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    int padding = dp(20);
    layout.setPadding(padding, dp(8), padding, 0);
    TextView note = new TextView(this);
    note.setText(
        l(
            export
                ? "ستُحفظ الحسابات والمفضلة والإعدادات في ملف مشفر بكلمة مرور تختارها. احتفظ بها،"
                    + " فلا يمكن استعادة الملف بدونها."
                : "اختر ملف النسخة الاحتياطية ثم أدخل كلمة المرور التي حُفظ بها. سيتم استبدال"
                    + " الحسابات والإعدادات الحالية."));
    layout.addView(note);
    EditText password = backupPasswordField("كلمة مرور النسخة الاحتياطية");
    layout.addView(password);
    EditText confirm = export ? backupPasswordField("تأكيد كلمة المرور") : null;
    if (confirm != null) layout.addView(confirm);
    new AlertDialog.Builder(this)
        .setTitle(l(export ? "تصدير نسخة احتياطية مشفرة" : "استيراد نسخة احتياطية"))
        .setView(layout)
        .setPositiveButton(
            l(export ? "اختيار مكان الحفظ" : "اختيار الملف"),
            (dialog, which) -> {
              String value = password.getText().toString();
              if (value.length() < 6) {
                Toast.makeText(this, l("اختر كلمة مرور للنسخة الاحتياطية من 6 أحرف على الأقل"), 1)
                    .show();
                return;
              }
              if (export && !value.equals(confirm.getText().toString())) {
                Toast.makeText(this, l("كلمتا المرور غير متطابقتين"), 1).show();
                return;
              }
              pendingBackupPassphrase = value.toCharArray();
              Intent intent;
              if (export) {
                intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/octet-stream");
                intent.putExtra(Intent.EXTRA_TITLE, "sakan-backup.sakanbackup");
              } else {
                intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
              }
              try {
                startActivityForResult(
                    intent, export ? REQUEST_EXPORT_BACKUP : REQUEST_IMPORT_BACKUP);
              } catch (ActivityNotFoundException e) {
                java.util.Arrays.fill(pendingBackupPassphrase, '\0');
                pendingBackupPassphrase = null;
                Toast.makeText(
                        this, l("لا يوجد تطبيق ملفات على هذا الجهاز لاختيار النسخة الاحتياطية"), 1)
                    .show();
              }
            })
        .setNegativeButton(l("إلغاء"), null)
        .show();
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode == REQUEST_SYNC_SCAN) {
      if (resultCode == RESULT_OK && data != null) {
        if (data.getBooleanExtra(QrScanActivity.EXTRA_MANUAL, false)) {
          manualSyncEntry();
          return;
        }
        JSONObject pairing = SyncPairing.parse(data.getStringExtra(QrScanActivity.EXTRA_QR));
        if (pairing != null) {
          if (SyncPairing.expired(pairing, System.currentTimeMillis()))
            syncMessage(
                tr(
                    "This QR code has expired. Show a fresh one on the other device and scan"
                        + " again.",
                    "انتهت صلاحية رمز QR. اعرض رمزًا جديدًا على الجهاز الآخر وامسحه مرة أخرى."));
          else startClientSync(pairing);
          return;
        }
      }
      if (resultCode == RESULT_OK)
        syncMessage(
            tr(
                "That was not a Sakan IPTV sync QR code.",
                "هذا ليس رمز QR للمزامنة من Sakan IPTV."));
      return;
    }
    if (requestCode == REQUEST_PICK_M3U) {
      if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
      android.net.Uri uri = data.getData();
      workers.submit(
          () -> {
            try {
              String displayName = "";
              try (android.database.Cursor cursor =
                  getContentResolver()
                      .query(
                          uri,
                          new String[] {android.provider.OpenableColumns.DISPLAY_NAME},
                          null,
                          null,
                          null)) {
                if (cursor != null && cursor.moveToFirst()) displayName = cursor.getString(0);
              } catch (Exception ignored) {
              }
              if (displayName == null) displayName = "";
              byte[] bytes;
              try (InputStream in = getContentResolver().openInputStream(uri);
                  ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                if (in == null) throw new Exception("read");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                  out.write(buffer, 0, count);
                  if (out.size() > 64 * 1024 * 1024) throw new Exception("too-large");
                }
                bytes = out.toByteArray();
              }
              if (bytes.length == 0) throw new Exception("empty");
              M3uPlaylist parsed =
                  M3uPlaylist.parse(
                      new java.io.BufferedReader(
                          new java.io.StringReader(new String(bytes, "UTF-8"))));
              if (parsed.entries.isEmpty()) throw new Exception("not-m3u");
              java.io.File dir = Provider.playlistDir;
              if (dir == null) throw new Exception("read");
              //noinspection ResultOfMethodCallIgnored
              dir.mkdirs();
              String pendingName = "pending-" + UUID.randomUUID() + ".m3u";
              try (OutputStream out =
                  new java.io.FileOutputStream(new java.io.File(dir, pendingName))) {
                out.write(bytes);
              }
              JSONObject picked = new JSONObject();
              picked.put("file", pendingName);
              picked.put("displayName", displayName);
              picked.put("count", parsed.entries.size());
              emit("m3uFilePicked", picked);
            } catch (Exception e) {
              String code = e.getMessage() == null ? "" : e.getMessage();
              String message =
                  code.equals("empty")
                      ? tr("The chosen file is empty.", "الملف المختار فاضي.")
                      : code.equals("not-m3u")
                          ? tr(
                              "This file has no channels. It is not a valid M3U playlist.",
                              "الملف ده ما فيهوش قنوات، ومش قائمة M3U صالحة.")
                          : code.equals("too-large")
                              ? tr(
                                  "The M3U file is larger than the supported limit.",
                                  "ملف M3U أكبر من الحد المدعوم.")
                              : tr(
                                  "Could not read the chosen M3U file. Try again.",
                                  "تعذر قراءة ملف M3U المختار. جرّب مرة أخرى.");
              emit("m3uFileError", json("message", message));
            }
          });
      return;
    }
    boolean export = requestCode == REQUEST_EXPORT_BACKUP;
    if (!export && requestCode != REQUEST_IMPORT_BACKUP) return;
    char[] passphrase = pendingBackupPassphrase;
    pendingBackupPassphrase = null;
    if (resultCode != RESULT_OK || data == null || data.getData() == null || passphrase == null) {
      if (passphrase != null) java.util.Arrays.fill(passphrase, '\0');
      return;
    }
    android.net.Uri uri = data.getData();
    workers.submit(
        () -> {
          try {
            if (export) {
              String envelope = BackupCrypto.encrypt(passphrase, backupPayload().toString());
              try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new Exception("تعذر كتابة ملف النسخة الاحتياطية");
                out.write(envelope.getBytes("UTF-8"));
              }
              main.post(
                  () -> {
                    if (!destroyed)
                      Toast.makeText(this, l("تم حفظ النسخة الاحتياطية المشفرة"), 1).show();
                  });
            } else {
              String envelope;
              try (InputStream in = getContentResolver().openInputStream(uri);
                  ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                if (in == null) throw new Exception("تعذر قراءة ملف النسخة الاحتياطية");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                  out.write(buffer, 0, count);
                  if (out.size() > 32 * 1024 * 1024)
                    throw new Exception("ملف النسخة الاحتياطية أكبر من الحد المدعوم");
                }
                envelope = out.toString("UTF-8");
              }
              JSONObject payload = new JSONObject(BackupCrypto.decrypt(passphrase, envelope));
              main.post(
                  () -> {
                    try {
                      if (destroyed) return;
                      restoreBackup(payload);
                      Toast.makeText(this, l("تمت استعادة النسخة الاحتياطية"), 1).show();
                    } catch (Exception e) {
                      Toast.makeText(
                              this,
                              l(
                                  e.getMessage() == null
                                      ? "تعذرت استعادة النسخة الاحتياطية"
                                      : e.getMessage()),
                              1)
                          .show();
                    }
                  });
            }
          } catch (Exception e) {
            String message = e.getMessage();
            main.post(
                () -> {
                  if (!destroyed)
                    Toast.makeText(
                            this, l(message == null ? "تعذرت عملية النسخة الاحتياطية" : message), 1)
                        .show();
                });
          } finally {
            java.util.Arrays.fill(passphrase, '\0');
          }
        });
  }

  private void chooseBuffer() {
    String[] ids = {"fast", "balanced", "stable"};
    int selected =
        Arrays.asList(ids)
            .indexOf(BufferProfile.of(prefs().getString("bufferProfile", "balanced")).id);
    new AlertDialog.Builder(this)
        .setTitle(
            tr("Buffering · applies to the next stream", "التخزين المؤقت · يُطبق على البث التالي"))
        .setSingleChoiceItems(
            new String[] {
              tr("Fast · shorter wait", "سريع · انتظار أقل"),
              tr("Balanced · recommended", "متوازن · موصى به"),
              tr("Stable · longer buffer and wait", "ثبات · تخزين وانتظار أطول")
            },
            selected,
            (d, w) -> {
              prefs().edit().putString("bufferProfile", ids[w]).apply();
              state();
              d.dismiss();
            })
        .setNegativeButton(tr("Close", "إغلاق"), null)
        .show();
  }

  private void chooseTrack(int type) {
    final ExoPlayer engine = player;
    if (engine == null) return;
    List<String> labels = new ArrayList<>();
    List<Tracks.Group> groups = new ArrayList<>();
    List<Integer> indices = new ArrayList<>();
    labels.add(tr("Automatic", "تلقائي"));
    if (type == C.TRACK_TYPE_TEXT) labels.add(tr("Off", "إيقاف"));
    int base = labels.size(),
        selected = engine.getTrackSelectionParameters().disabledTrackTypes.contains(type) ? 1 : 0;
    boolean hasOverride = false;
    for (TrackSelectionOverride override : engine.getTrackSelectionParameters().overrides.values())
      if (override.getType() == type) hasOverride = true;
    for (Tracks.Group group : engine.getCurrentTracks().getGroups())
      if (group.getType() == type)
        for (int i = 0; i < group.length; i++)
          if (group.isTrackSupported(i)) {
            Format f = group.getTrackFormat(i);
            String language =
                f.language == null || f.language.equals("und")
                    ? tr("Unknown language", "لغة غير محددة")
                    : new Locale(f.language).getDisplayLanguage(new Locale(language()));
            String name =
                (f.label == null || f.label.isEmpty() ? language : f.label + " · " + language);
            if (f.channelCount > 0) name += " · " + f.channelCount + tr(" ch", " قنوات");
            if (f.sampleMimeType != null) name += " · " + f.sampleMimeType;
            name += " · " + (groups.size() + 1);
            labels.add(name);
            groups.add(group);
            indices.add(i);
            if (hasOverride && group.isTrackSelected(i)) selected = labels.size() - 1;
          }
    if (groups.isEmpty()) {
      new AlertDialog.Builder(this)
          .setTitle(
              type == C.TRACK_TYPE_AUDIO
                  ? tr("Audio track", "المسار الصوتي")
                  : tr("Subtitles", "الترجمة"))
          .setMessage(
              tr(
                  "No supported tracks were supplied yet. Try again after playback starts."
                      + " Available languages depend on the stream.",
                  "لم تصل مسارات مدعومة حتى الآن. جرّب بعد بدء التشغيل. اللغات المتاحة يحددها"
                      + " البث."))
          .setPositiveButton(tr("Close", "إغلاق"), null)
          .show();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(
            type == C.TRACK_TYPE_AUDIO
                ? tr("Audio track", "المسار الصوتي")
                : tr("Subtitles", "الترجمة"))
        .setSingleChoiceItems(
            labels.toArray(new String[0]),
            selected,
            (d, w) -> {
              if (player != engine) {
                d.dismiss();
                return;
              }
              TrackSelectionParameters.Builder parameters =
                  engine
                      .getTrackSelectionParameters()
                      .buildUpon()
                      .clearOverridesOfType(type)
                      .setTrackTypeDisabled(type, type == C.TRACK_TYPE_TEXT && w == 1);
              if (w >= base) {
                Tracks.Group group = groups.get(w - base);
                boolean present = false;
                for (Tracks.Group now : engine.getCurrentTracks().getGroups())
                  if (now.getMediaTrackGroup().equals(group.getMediaTrackGroup())) present = true;
                if (!present) {
                  d.dismiss();
                  chooseTrack(type);
                  return;
                }
                parameters.addOverride(
                    new TrackSelectionOverride(group.getMediaTrackGroup(), indices.get(w - base)));
              }
              engine.setTrackSelectionParameters(parameters.build());
              d.dismiss();
            })
        .setNegativeButton(tr("Cancel", "إلغاء"), null)
        .show();
  }

  private void organizeMenu(String requestedKind) {
    if (api == null) {
      Toast.makeText(this, tr("Connect an account first.", "اتصل بحساب أولًا."), 0).show();
      return;
    }
    String kind =
        Arrays.asList("live", "vod", "series").contains(requestedKind) ? requestedKind : "live";
    if (kind.equals("series") && api.m3uMode) kind = "live";
    new ShowHideEditor(kind, true).show();
  }

  /**
   * Screenshot-style show/hide screen: section + categories/channels selectors, search, Show all /
   * Hide all, and one-tap eye toggles. Long-press a row to reorder. Every change saves immediately
   * through the existing per-account {@link CatalogLayout}, so hidden categories keep excluding
   * their channels from the catalogue, search, favorites, the in-player drawer and channel up/down.
   */
  private final class ShowHideEditor {
    private final int generation = accountGeneration;
    private final boolean dark = prefs().getString("theme", "light").equals("dark");
    private final Map<String, LinkedHashMap<String, String>> loaded = new HashMap<>();
    private final List<String> visible = new ArrayList<>();
    private String kind;
    private boolean categories;
    private LinkedHashMap<String, String> names = new LinkedHashMap<>();
    private CatalogLayout value;
    private int loadToken = 0;
    private boolean loading = false;
    private AlertDialog dialog;
    private EditText query;
    private TextView counts;
    private ListView list;
    private Button showAllButton;
    private Button hideAllButton;
    private final Map<String, Button> sectionButtons = new HashMap<>();
    private final Button[] typeButtons = new Button[2];
    private BaseAdapter adapter;

    ShowHideEditor(String kind, boolean categories) {
      this.kind = kind;
      this.categories = categories;
      this.value = layout(kind);
    }

    private int ink() {
      return dark ? Color.WHITE : Color.rgb(21, 61, 80);
    }

    private int mutedInk() {
      return dark ? Color.rgb(176, 190, 205) : Color.rgb(90, 110, 125);
    }

    private int accent() {
      return dark ? Color.rgb(255, 193, 7) : Color.rgb(49, 95, 169);
    }

    private Button toggleButton(String label, Runnable action) {
      Button button = new Button(MainActivity.this);
      button.setText(label);
      button.setTextSize(15);
      button.setAllCaps(false);
      button.setFocusable(true);
      button.setOnClickListener(v -> action.run());
      return button;
    }

    private void styleToggles() {
      for (Map.Entry<String, Button> entry : sectionButtons.entrySet()) {
        boolean selected = entry.getKey().equals(kind);
        Button button = entry.getValue();
        String label = (String) button.getTag();
        button.setText((selected ? "● " : "") + label);
        button.setTextColor(selected ? accent() : mutedInk());
        button.setTypeface(null, selected ? android.graphics.Typeface.BOLD : 0);
      }
      for (int i = 0; i < typeButtons.length; i++) {
        boolean selected = (i == 0) == categories;
        Button button = typeButtons[i];
        button.setText((selected ? "● " : "") + button.getTag());
        button.setTextColor(selected ? accent() : mutedInk());
        button.setTypeface(null, selected ? android.graphics.Typeface.BOLD : 0);
      }
      typeButtons[1].setText(
          (categories ? "" : "● ")
              + (kind.equals("live") ? tr("Channels", "القنوات") : tr("Titles", "العناوين")));
    }

    void show() {
      LinearLayout content = new LinearLayout(MainActivity.this);
      content.setOrientation(1);
      content.setPadding(dp(12), dp(6), dp(12), dp(6));

      LinearLayout sections = new LinearLayout(MainActivity.this);
      sections.setOrientation(0);
      String[][] sectionDefs = {
        {"live", tr("Live TV", "البث المباشر")},
        {"vod", tr("Movies", "الأفلام")},
        {"series", tr("Series", "المسلسلات")}
      };
      for (String[] def : sectionDefs) {
        String target = def[0];
        Button button = toggleButton(def[1], () -> switchTo(target, categories));
        button.setTag(def[1]);
        sectionButtons.put(target, button);
        sections.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
      }
      content.addView(sections);

      LinearLayout types = new LinearLayout(MainActivity.this);
      types.setOrientation(0);
      typeButtons[0] = toggleButton(tr("Categories", "الباقات"), () -> switchTo(kind, true));
      typeButtons[0].setTag(tr("Categories", "الباقات"));
      typeButtons[1] = toggleButton(tr("Channels", "القنوات"), () -> switchTo(kind, false));
      typeButtons[1].setTag(tr("Channels", "القنوات"));
      types.addView(typeButtons[0], new LinearLayout.LayoutParams(0, -2, 1));
      types.addView(typeButtons[1], new LinearLayout.LayoutParams(0, -2, 1));
      content.addView(types);

      query = new EditText(MainActivity.this);
      query.setSingleLine(true);
      query.setHint(
          tr(
              "Search · tap a row to show/hide · long-press to reorder",
              "بحث · اضغط على صف للإظهار/الإخفاء · اضغط مطولًا للترتيب"));
      query.setTextColor(ink());
      query.setHintTextColor(mutedInk());
      content.addView(query);

      counts = new TextView(MainActivity.this);
      counts.setTextColor(mutedInk());
      counts.setTextSize(14);
      counts.setPadding(0, dp(4), 0, dp(4));
      content.addView(counts);

      LinearLayout bulk = new LinearLayout(MainActivity.this);
      bulk.setOrientation(0);
      showAllButton = toggleButton(tr("Show all", "إظهار الكل"), this::showAll);
      hideAllButton = toggleButton(tr("Hide all", "إخفاء الكل"), this::confirmHideAll);
      bulk.addView(showAllButton, new LinearLayout.LayoutParams(0, -2, 1));
      bulk.addView(hideAllButton, new LinearLayout.LayoutParams(0, -2, 1));
      content.addView(bulk);

      list = new ListView(MainActivity.this);
      list.setChoiceMode(ListView.CHOICE_MODE_NONE);
      content.addView(list, new LinearLayout.LayoutParams(-1, dp(320)));
      adapter =
          new BaseAdapter() {
            @Override
            public int getCount() {
              return visible.size();
            }

            @Override
            public Object getItem(int position) {
              return visible.get(position);
            }

            @Override
            public long getItemId(int position) {
              return position;
            }

            @Override
            public View getView(int position, View convert, ViewGroup parent) {
              LinearLayout row;
              TextView name;
              TextView eye;
              if (convert instanceof LinearLayout) {
                row = (LinearLayout) convert;
                name = (TextView) row.getChildAt(0);
                eye = (TextView) row.getChildAt(1);
              } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(0);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(6), dp(10), dp(6));
                row.setMinimumHeight(dp(56));
                name = new TextView(MainActivity.this);
                name.setTextSize(16);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                eye = new TextView(MainActivity.this);
                eye.setTextSize(20);
                eye.setPadding(dp(12), 0, dp(4), 0);
                row.addView(eye);
              }
              String id = visible.get(position);
              boolean hidden = value.hidden(categories, id);
              name.setText((hidden ? tr("[Hidden] ", "[مخفي] ") : "") + nameOf(id));
              name.setTextColor(hidden ? mutedInk() : ink());
              name.setPaintFlags(
                  hidden
                      ? name.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                      : name.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
              eye.setText(hidden ? "🙈" : "👁");
              eye.setTextColor(hidden ? mutedInk() : accent());
              row.setAlpha(hidden ? 0.55f : 1f);
              row.setContentDescription(
                  nameOf(id)
                      + " · "
                      + (hidden
                          ? tr("hidden, tap to show", "مخفي، اضغط للإظهار")
                          : tr("visible, tap to hide", "ظاهر، اضغط للإخفاء")));
              return row;
            }
          };
      list.setAdapter(adapter);
      list.setOnItemClickListener(
          (parent, view, position, rowId) -> {
            if (loading || position >= visible.size() || generation != accountGeneration) return;
            String id = visible.get(position);
            value.hide(categories, id, !value.hidden(categories, id));
            save();
            refresh();
            list.setSelection(position);
          });
      list.setOnItemLongClickListener(
          (parent, view, position, rowId) -> {
            if (loading || position >= visible.size() || generation != accountGeneration)
              return true;
            reorderMenu(visible.get(position), position);
            return true;
          });
      query.addTextChangedListener(
          new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int n) {}

            public void afterTextChanged(android.text.Editable e) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {
              refresh();
            }
          });

      AlertDialog.Builder builder =
          new AlertDialog.Builder(
              MainActivity.this,
              dark
                  ? android.R.style.Theme_Material_Dialog_Alert
                  : android.R.style.Theme_Material_Light_Dialog_Alert);
      dialog =
          builder
              .setTitle(tr("Show / hide categories and channels", "إظهار وإخفاء الباقات والقنوات"))
              .setView(content)
              .setPositiveButton(tr("Done", "تم"), null)
              .setNeutralButton(tr("Reset", "استعادة الافتراضي"), null)
              .create();
      dialog.setOnShowListener(
          d ->
              dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> confirmReset()));
      dialog.show();
      styleToggles();
      load();
    }

    private String sectionLabel(String target) {
      return target.equals("live")
          ? tr("Live TV", "البث المباشر")
          : target.equals("vod") ? tr("Movies", "الأفلام") : tr("Series", "المسلسلات");
    }

    private String listLabel() {
      return categories
          ? tr("categories", "الباقات")
          : kind.equals("live") ? tr("channels", "القنوات") : tr("titles", "العناوين");
    }

    private String nameOf(String id) {
      String name = names.get(id);
      return name == null ? id : name;
    }

    private void switchTo(String targetKind, boolean targetCategories) {
      if (generation != accountGeneration) return;
      if (targetKind.equals("series") && api != null && api.m3uMode) {
        Toast.makeText(MainActivity.this, l("المسلسلات غير متاحة لقوائم M3U حاليًا"), 1).show();
        return;
      }
      if (targetKind.equals(kind) && targetCategories == categories && !names.isEmpty()) return;
      kind = targetKind;
      categories = targetCategories;
      value = layout(kind);
      styleToggles();
      load();
    }

    private void load() {
      String key = kind + ":" + categories;
      LinkedHashMap<String, String> cached = loaded.get(key);
      if (cached != null) {
        names = cached;
        loading = false;
        refresh();
        return;
      }
      loading = true;
      names = new LinkedHashMap<>();
      refresh();
      int token = ++loadToken;
      String loadKind = kind;
      boolean loadCategories = categories;
      Provider client = api;
      workers.submit(
          () -> {
            try {
              LinkedHashMap<String, String> rows = new LinkedHashMap<>();
              if (loadCategories) {
                rows.putAll(client.categories(loadKind));
                rows.remove("*");
              } else {
                List<Provider.Item> items = cache.get(loadKind + ":*");
                if (items == null) items = client.items(loadKind, "*");
                for (Provider.Item item : items)
                  rows.put((item.folder ? "folder:" : "item:") + item.id, item.name);
              }
              main.post(
                  () -> {
                    if (token != loadToken
                        || generation != accountGeneration
                        || destroyed
                        || !dialog.isShowing()) return;
                    loaded.put(key, rows);
                    names = rows;
                    loading = false;
                    refresh();
                  });
            } catch (Exception e) {
              main.post(
                  () -> {
                    if (token != loadToken
                        || generation != accountGeneration
                        || destroyed
                        || !dialog.isShowing()) return;
                    loading = false;
                    counts.setText(safe(e));
                    Toast.makeText(MainActivity.this, safe(e), 1).show();
                    refreshCountsOnly();
                  });
            }
          });
    }

    private void refreshCountsOnly() {
      int hidden = value.hiddenCount(categories, names.keySet());
      counts.setText(
          tr("Visible ", "ظاهر ")
              + (names.size() - hidden)
              + tr(" · Hidden ", " · مخفي ")
              + hidden
              + tr(" · Total ", " · الكل ")
              + names.size());
    }

    private void refresh() {
      visible.clear();
      String q = query == null ? "" : query.getText().toString().trim().toLowerCase(Locale.ROOT);
      for (String id : value.ordered(categories, names.keySet())) {
        String name = nameOf(id);
        if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) visible.add(id);
      }
      if (adapter != null) adapter.notifyDataSetChanged();
      if (loading) {
        counts.setText(tr("Loading your library…", "جارٍ تحميل مكتبتك…"));
      } else {
        refreshCountsOnly();
        if (!q.isEmpty())
          counts.setText(
              counts.getText() + tr(" · Showing ", " · المعروض بالبحث ") + visible.size());
      }
      showAllButton.setEnabled(!loading && !names.isEmpty());
      hideAllButton.setEnabled(!loading && !names.isEmpty());
    }

    private void save() {
      if (generation == accountGeneration) saveLayout(kind, value);
    }

    private void showAll() {
      if (loading || generation != accountGeneration) return;
      value.showAll(categories);
      save();
      refresh();
      showAllButton.requestFocus();
    }

    private void confirmHideAll() {
      if (loading || names.isEmpty() || generation != accountGeneration) return;
      new AlertDialog.Builder(
              MainActivity.this,
              dark
                  ? android.R.style.Theme_Material_Dialog_Alert
                  : android.R.style.Theme_Material_Light_Dialog_Alert)
          .setTitle(tr("Hide all", "إخفاء الكل"))
          .setMessage(
              tr(
                  "Hide all "
                      + names.size()
                      + " "
                      + listLabel()
                      + " in "
                      + sectionLabel(kind)
                      + ", including ones not matching your search? You can show them again"
                      + " here at any time.",
                  "إخفاء كل "
                      + listLabel()
                      + " ("
                      + names.size()
                      + ") في "
                      + sectionLabel(kind)
                      + "، بما فيها غير المطابقة لبحثك؟ يمكنك إظهارها مجددًا من هنا في أي وقت."))
          .setPositiveButton(
              tr("Hide all", "إخفاء الكل"),
              (d, w) -> {
                if (generation != accountGeneration) return;
                value.hideAll(categories, names.keySet());
                save();
                refresh();
                hideAllButton.requestFocus();
              })
          .setNegativeButton(tr("Cancel", "إلغاء"), null)
          .show();
    }

    private void confirmReset() {
      if (generation != accountGeneration) return;
      new AlertDialog.Builder(
              MainActivity.this,
              dark
                  ? android.R.style.Theme_Material_Dialog_Alert
                  : android.R.style.Theme_Material_Light_Dialog_Alert)
          .setMessage(
              tr(
                  "Restore provider order and show all entries in this list?",
                  "استعادة ترتيب المزوّد وإظهار كل عناصر هذه القائمة؟"))
          .setPositiveButton(
              tr("Reset", "استعادة الافتراضي"),
              (confirm, w) -> {
                if (generation != accountGeneration) return;
                value.reset(categories);
                save();
                refresh();
              })
          .setNegativeButton(tr("Cancel", "إلغاء"), null)
          .show();
    }

    private void reorderMenu(String id, int position) {
      new AlertDialog.Builder(
              MainActivity.this,
              dark
                  ? android.R.style.Theme_Material_Dialog_Alert
                  : android.R.style.Theme_Material_Light_Dialog_Alert)
          .setTitle(nameOf(id))
          .setItems(
              new String[] {
                tr("Move up", "نقل لأعلى"),
                tr("Move down", "نقل لأسفل"),
                tr("Move to top", "نقل للبداية")
              },
              (d, action) -> {
                if (generation != accountGeneration) return;
                List<String> ordered = value.ordered(categories, names.keySet());
                int at = ordered.indexOf(id);
                if (action == 0 && at > 0)
                  value.move(categories, id, ordered.get(at - 1), names.keySet());
                else if (action == 1 && at >= 0 && at < ordered.size() - 1)
                  value.move(
                      categories,
                      id,
                      at + 2 < ordered.size() ? ordered.get(at + 2) : null,
                      names.keySet());
                else if (action == 2 && !ordered.isEmpty())
                  value.move(categories, id, ordered.get(0), names.keySet());
                save();
                refresh();
                list.requestFocus();
                list.setSelection(Math.min(position, Math.max(0, visible.size() - 1)));
              })
          .setNegativeButton(tr("Cancel", "إلغاء"), null)
          .show();
    }
  }

  private void clearWatchdog() {
    if (watchdog != null) main.removeCallbacks(watchdog);
    watchdog = null;
  }

  private void releaseEngine() {
    clearWatchdog();
    releaseAudioBoost();
    if (playerView != null) playerView.setPlayer(null);
    if (player != null) {
      player.release();
      player = null;
    }
    engineApi = null;
    engineProfile = "";
    playerReady = false;
  }

  private void release() {
    if (sleepTask != null) main.removeCallbacks(sleepTask);
    sleepTask = null;
    sleepDeadlineMs = 0;
    main.removeCallbacks(hideControlsTask);
    consumeRevealKey = false;
    cancelReconnect();
    main.removeCallbacks(progressTick);
    releaseEngine();
    if (mediaSession != null) {
      mediaSession.release();
      mediaSession = null;
    }
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    detachPreviewStage();
  }

  private void stopPlayer() {
    restoreBrightness();
    remember();
    playGeneration++;
    release();
    inPlayer = false;
    immersivePlayer(false);
    showingFailure = false;
    setRequestedOrientation(previousOrientation);
    if (webHost.getParent() == null) setContentView(webHost);
    previewMode = false;
    previewEligible = false;
    web.requestFocus();
    emit("previewClosed", new JSONObject());
    emit("playbackClosed", new JSONObject());
    historyChanged();
  }

  @Override
  public void onBackPressed() {
    if (inPlayer) {
      switch (PlaybackNavigation.back(playerOverlay != null, controlsVisible())) {
        case CLOSE_OVERLAY:
          closeOverlay();
          hidePlayerControls();
          return;
        case HIDE_CONTROLS:
          hidePlayerControls();
          return;
        default:
          if (!previewMode && previewEligible && playingKind.equals("live") && !archivePlaying)
            shrinkPreview();
          else stopPlayer();
          return;
      }
    }
    web.evaluateJavascript(
        "window.onNativeBack&&window.onNativeBack()",
        value -> {
          if ("false".equals(value))
            new AlertDialog.Builder(this)
                .setMessage(l("إغلاق Sakan IPTV؟"))
                .setPositiveButton(l("إغلاق"), (d, w) -> finish())
                .setNegativeButton(l("رجوع"), null)
                .show();
        });
  }

  private boolean videoHasFocus() {
    View focus = getCurrentFocus();
    while (focus != null) {
      if (focus == playerView) return true;
      android.view.ViewParent parent = focus.getParent();
      focus = parent instanceof View ? (View) parent : null;
    }
    return false;
  }

  @Override
  public boolean dispatchKeyEvent(KeyEvent event) {
    int code = event.getKeyCode();
    if (inPlayer && code == KeyEvent.KEYCODE_BACK) {
      if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) onBackPressed();
      return true;
    }
    if (inPlayer
        && consumeRevealKey
        && (code == KeyEvent.KEYCODE_DPAD_CENTER
            || code == KeyEvent.KEYCODE_ENTER
            || code == KeyEvent.KEYCODE_DPAD_LEFT
            || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
      if (event.getAction() == KeyEvent.ACTION_UP) consumeRevealKey = false;
      return true;
    }
    if (inPlayer && !previewMode && playerOverlay == null && playerView != null) {
      if (controlsVisible()) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
          showPlayerControls();
          if ((code == KeyEvent.KEYCODE_DPAD_LEFT
                  || code == KeyEvent.KEYCODE_DPAD_RIGHT
                  || code == KeyEvent.KEYCODE_DPAD_UP
                  || code == KeyEvent.KEYCODE_DPAD_DOWN)
              && movePlayerFocus(code)) return true;
        }
      } else if (event.getAction() == KeyEvent.ACTION_DOWN
          && event.getRepeatCount() == 0
          && (code == KeyEvent.KEYCODE_DPAD_CENTER
              || code == KeyEvent.KEYCODE_ENTER
              || code == KeyEvent.KEYCODE_DPAD_LEFT
              || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
        consumeRevealKey = true;
        showPlayerControls();
        return true;
      }
      if (playingKind.equals("live")
          && !controlsVisible()
          && videoHasFocus()
          && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN)) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
          switchChannel(code == KeyEvent.KEYCODE_DPAD_UP ? 1 : -1);
        return true;
      }
    }
    return super.dispatchKeyEvent(event);
  }

  @Override
  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus && inPlayer && !previewMode && !pipActive()) {
      immersivePlayer(true);
      if (controlsVisible()) scheduleControlsHide();
    }
  }

  @Override
  public boolean onKeyDown(int code, KeyEvent event) {
    if (inPlayer) {
      if (playingKind.equals("live")
          && (code == KeyEvent.KEYCODE_CHANNEL_UP
              || code == KeyEvent.KEYCODE_CHANNEL_DOWN
              || code == KeyEvent.KEYCODE_MEDIA_NEXT
              || code == KeyEvent.KEYCODE_MEDIA_PREVIOUS)) {
        if (event.getRepeatCount() == 0)
          switchChannel(
              code == KeyEvent.KEYCODE_CHANNEL_UP || code == KeyEvent.KEYCODE_MEDIA_NEXT ? 1 : -1);
        return true;
      }
      if (code == KeyEvent.KEYCODE_LAST_CHANNEL && playingKind.equals("live")) {
        if (event.getRepeatCount() == 0) previousChannel();
        return true;
      }
      if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && player != null) {
        if (player.isPlaying()) player.pause();
        else player.play();
        return true;
      }
    }
    return super.onKeyDown(code, event);
  }

  @Override
  protected void onStart() {
    super.onStart();
    foreground = true;
    if (updates != null) updates.opened();
    long awayMs = backgroundedAtMs == 0 ? 0 : System.currentTimeMillis() - backgroundedAtMs;
    backgroundedAtMs = 0;
    if (awayMs > 20000 && !destroyed) {
      // After sitting closed/backgrounded, cached portal links and the
      // reused decoder/surface go stale and the same stream then fails
      // with ERROR_CODE_DECODING_FAILED. Start clean instead.
      if (api != null) api.clearLinks();
      if (inPlayer && playing != null && !pipActive()) {
        long resume =
            playingKind.equals("live") && !archivePlaying
                ? 0
                : Math.max(initialSeek, player == null ? 0 : player.getCurrentPosition());
        decodeRecoveryAttempt = 0;
        authRecoveryAttempt = 0;
        releaseEngine();
        if (archivePlaying && archivedProgramme != null)
          beginCatchup(playing, archivedProgramme, false);
        else beginPlayback(playing, playingKind, resume, false);
      } else if (player != null) {
        releaseEngine();
      }
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (updates != null) updates.resume();
  }

  @Override
  protected void onStop() {
    remember();
    backgroundedAtMs = System.currentTimeMillis();
    foreground = false;
    if (inPlayer) hidePlayerControls();
    super.onStop();
    if (player != null) player.pause();
  }

  @Override
  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
  }

  @Override
  protected void onDestroy() {
    if (pendingBackupPassphrase != null) {
      java.util.Arrays.fill(pendingBackupPassphrase, '\0');
      pendingBackupPassphrase = null;
    }
    if (updates != null) updates.close();
    if (syncEngine != null) syncEngine.stop();
    remember();
    destroyed = true;
    accountGeneration++;
    playGeneration++;
    release();
    workers.shutdownNow();
    if (web != null) {
      web.removeJavascriptInterface("Sakan");
      web.destroy();
    }
    super.onDestroy();
  }
}
