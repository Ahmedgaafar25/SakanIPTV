# Sakan IPTV

Android IPTV player for phones, Android TV and Google TV. Supports Xtream Codes (live, movies, series), common Stalker/Ministra MAC portals (live and movies), M3U/M3U8 playlists with optional XMLTV guide, English/Arabic with RTL layouts and playback rotation.

## App updates
The app checks this repository's latest **published, stable release** on every foreground opening, without blocking use, and through Settings > App updates. A release must contain a signed APK and `update.json`. It verifies the manifest SHA-256, file size, package ID, newer version code and the existing app's signing certificate before opening the Android installer. Android asks the user to confirm installation and may require allowing installation from Sakan IPTV.

The repository's releases must be public for anonymous device access. Private repositories and draft releases are not served by the updater. No GitHub token belongs in the APK, source, manifests or repository settings fields.

## Build
JDK 17 or 21, Android SDK platform 35, Gradle wrapper 8.11.1.
```
./gradlew assembleRelease testDebugUnitTest
```
The workflow runs tests and produces an **unsigned** build artifact. It is not a distributable update. Production APKs must be signed with the original private key, which is deliberately excluded from GitHub. Preserve your private signing backup separately.

## Publish an already signed update
After incrementing versionCode/versionName and signing locally with the original key:
```
python3 scripts/publish-release.py --repository Ahmedgaafar25/SakanIPTV --apk SakanIPTV-X.Y.apk --version X.Y --version-code N
```
The script uses your existing `gh` login and creates the checksum manifest. Add `--draft` to stage without publishing. A release is visible to devices only after publication in a public repository.

## Validation and scope
Java protocol, language and update-metadata tests and DOM behavior checks are included. Real provider subscriptions, physical Android/TV installation, download/installer permissions and full OTA operation require device testing. The player has no bundled subscription or channels.

Cairo font uses SIL OFL; AndroidX/Media3 use Apache 2.0. License notices are included in the project.

## Version 1.5 — viewing features
- Provider EPG with current/next programme, date browsing and archive availability. Xtream uses `get_short_epg`/`get_simple_data_table`; Stalker uses `itv/get_short_epg` and `epg/get_simple_data_table`.
- Catch-up for past programmes that the provider reports as recorded: Xtream timeshift URLs using server timezone and Stalker `tv_archive/create_link` with the provider programme ID. A missing guide, archive flag or archive entitlement cannot be created by the player. Only dates returned by the provider are available.
- Account-scoped recently watched history and movie/episode resume positions; completed entries leave Continue watching. History is kept in private app storage, cleared through the UI, and never committed or uploaded.
- In-player channel drawer, search and channel switching without returning to the dashboard.
- Smart reconnect with 2/4/8-second delays and a three-attempt limit per unstable period. Auth/permission errors and nonstandard 488/511 refusals are not blindly retried. Stable playback resets the counter. User pause is respected. Archive playback may restart from its provider URL where seeking is unsupported.
- Optional last-channel startup; provider metadata for plot, cast, genre, year, director and duration when supplied.
- Local parental PIN with salted PBKDF2, attempt cooldown, five-minute unlock session, section/category locks and protected account/settings changes. This is a local viewing control, not DRM or protection against clearing app data/root access. Keep your PIN; no cloud recovery service is used.
- Connection testing checks account API access and sample transport responses while idle; during playback it inspects the active stream/buffer/codecs without opening a second concurrent stream. Transport success does not prove codec playback. Diagnostics redact URLs and credential fields.
- Floating playback on supported Android 8+ phones/tablets, including media-session play/pause. TV PiP is intentionally not used for video playback. Rotation, language, existing accounts/favorites and verified app updates are preserved.

### Validation limits
Mock-provider tests cover guide parsing, base64/timezones, archive eligibility, Xtream and MAC archive requests, metadata, watch-history rules, PIN hashing, retry bounds and diagnostic redaction. DOM tests cover history/resume, guide access, metadata escaping, protected-section routing and settings. Compilation and these tests do not establish physical-device PiP, playback, native dialogs, seeking or remote behavior. Those still require device and subscription testing. No real provider credentials were available or used during development.

## Version 1.6 — playback and library controls
- Settings > Buffering (also in the player's options) offers Fast, Balanced and Stable profiles. The new profile applies when the next stream opens; it does not interrupt current playback. Media3 uses respective start/rebuffer thresholds of 0.75/1.5, 2.5/5 and 5/10 seconds, with a 64 MiB buffer target. Actual buffering depends on bitrate, available data and memory; larger buffers may increase live delay and cannot compensate for insufficient bandwidth.
- Player options > Audio track / Subtitles lists supported tracks actually reported by the current stream. Choose a track, automatic selection or subtitles off. Choices apply to the current player; a newly opened stream starts with its defaults. The app does not download external subtitles or manufacture extra audio languages.
- The live player has a Previous channel button (↩), a matching menu action and support for the remote's LAST_CHANNEL key. Only successfully prepared live channels enter this session's two-channel recall; retries, catch-up and failed requests do not replace it. Account switches clear recall. Hidden channels are skipped, and parental checks still apply.
- Settings > Organize channels and categories, or the catalogue's edit button, opens account-specific ordering and visibility controls for live TV, movies and series where supported. Search, move up/down/to top, hide/show, and reset work with touch or the remote. Changes save immediately. Hidden entries remain accessible in the organizer for restoration. Filtering/order also apply to home, favorites, history, the in-player drawer and channel up/down. This is a local display preference, not access control; parental PIN protection remains separate.
- Additional JVM tests cover buffer constraints, confirmed-channel recall, order restoration, provider list changes, visibility persistence and resets. Interface tests cover both organizer entry points and English/Arabic buffer-setting round trips. Physical-device track changes, remote controls and provider playback still require device testing.

## Version 1.7 — automatic checks on every opening
The app now checks for a newer stable release whenever it opens or returns from the background, regardless of a legacy disabled automatic-update preference. No 24-hour cooldown remains. The check runs on a worker; no-update and offline failures stay silent. A newer release shows a Download/Later prompt. A result received while hidden or in PiP is retained and offered when the main app is visible again. Duplicate prompts and prompts during an active update download are suppressed. Empty legacy repository settings fall back to the public Sakan IPTV repository. Download and Android installation still require the user's action.

Devices with older installed builds retain their old check schedule until they install 1.7. They can obtain 1.7 immediately through Settings > App updates > Check now or the signed release APK. JVM tests exercise background-result retention, foreground revisit reminders, duplicate suppression, active downloads, repository reset and already-installed versions. Physical-device lifecycle and installer interaction still require device testing.

## Version 1.8 — minimal interface and direct channel switching
- Home contains exactly three text-only sections: Live TV, Series, Movies (Arabic: مباشر، مسلسلات، أفلام). It uses static CSS gradients, with larger headings and a visible keyboard/remote focus outline. English remains the default; Arabic keeps the sidebar on the right.
- Removed the promotional hero, dashboard shelves, fake progress decorations, posters/logos, blur effects and their unused UI code. Deleted the bundled stadium artwork. No provider artwork is requested; CSP and native WebView interception block image/external subresource requests. Required Android launcher/banner identity assets are retained.
- Each library loads when opened, instead of fetching three catalogues at startup. Favorites fetch the needed libraries on demand; history and resume stay accessible from Recent. Provider text, real resume progress, details, parental controls and update checks remain available.
- The live player now has Previous / Channels / Next buttons. CHANNEL_UP/DOWN and MEDIA_NEXT/PREVIOUS work directly; DPAD up/down changes channels when video has focus and player controls are hidden. With controls visible, arrows retain their normal focus behavior. Hidden/locked channels are skipped and both ends wrap. Live channels can load on demand after starting from history, so switching does not require first returning to the catalogue.
- Validation: JVM navigation tests cover wrapping, unavailable current IDs and empty/single-item lists; DOM checks cover the three-section home in both languages, per-section loading, escaped text and image-free cards/details. Build and mock tests do not establish physical TV remote, playback or visual device behavior.

## Version 1.9 — mobile channel grid and account overview
- Home displays local date/time, three section buttons with individual Refresh content actions, provider subscription expiry, Recent channels and Favorite channels. No promotional art or movie posters were restored.
- Live channels use compact logo tiles: two columns on narrow phones, three on wider mobile/landscape layouts and four on larger screens. Logos load lazily with text fallbacks. Native WebView requests remain restricted to registered provider channel-art URLs; no account cookies or bearer headers are added to image requests.
- Live TV has All / Favorite channels / Recent channels filters, plus a mobile category dropdown and larger-screen category chips with counts from the loaded, visible library. Favorites/history remain local and account-specific. Saved favorites can appear and play before loading the full catalogue; older favorites gain their metadata when Live TV is loaded once.
- Refresh clears all cached categories for that section and requests fresh categories/content, with API cache bypass, loading/error feedback and obsolete-response protection. It also refreshes available subscription metadata. Unsupported MAC series stays clearly unavailable. The app can retrieve only content actually exposed by the provider.
- Subscription expiry comes from authenticated Xtream user info or optional MAC account/profile expiry fields. Unknown and explicit unlimited values are distinguished. No dates are guessed from phone numbers or account credentials. Only the normalized date/status is sent to the interface.
- Tests cover expiry parsing/whitelisting, optional MAC account data, safe logo URLs, actual account refresh requests, home date/time, section refresh/error recovery, stale-response handling, category/filter behavior, logo fallbacks and favorites available before catalogue loading. Mock tests and compilation do not establish real-provider metadata accuracy or physical phone/TV rendering and remote behavior.

## Version 1.9.1 — home cleanup
Removed Recent channels from Home. Recent viewing remains available in the sidebar and the Live TV Recent channels filter. Home favorites, clock/date, subscription expiry and section refresh controls remain available.

## Version 1.9.2 — clean home with outline symbols
Removed Favorite channels from Home. Favorites remain accessible through the sidebar and the Live TV Favorite channels filter. The three home sections now have simple inline SVG outline symbols for Live TV, Movies and Series, with no new image files or image downloads. Clock/date, expiry and section refresh controls are retained.

## Version 1.9.3 — full-screen playback and channel actions
- Playback now uses a match-parent video surface. Title, channel buttons, status and programme information are overlays; they no longer reserve space above the video. Android system bars hide during playback and return on exit. Phones enter landscape when playback first opens; the rotation button remains available. Fill/crop is the initial video resize mode, with Fit available in player options.
- Controls appear briefly when playback opens, then hide after three seconds of inactivity, including while paused. Tap video or press remote OK to reveal them. Back first closes a channel panel or hides visible controls, then returns to the library when controls are already hidden. The explicit close button exits playback directly. PiP keeps all controls hidden.
- Channel cards use compact neutral panels with larger logos and separate corner actions. Directional navigation focuses the playback target; the menu is reachable with a long OK press, Context Menu, Shift+F10, long touch, or the visible three-dot button. A long remote press opens its menu on release so the release does not activate a dialog option accidentally. Dragging/scrolling cancels long touch.
- Options include Watch, favorite toggle, guide/catch-up, open category, move to top, hide with confirmation, and parental controls. Existing parental checks and account-local ordering/visibility apply. Favorites and history remain outside Home.
- Validation includes native back-priority policy tests and DOM input tests for short OK, held OK, long touch, scroll cancellation, trailing-click suppression and quick actions. Compilation/mock tests do not establish physical Android TV immersive layout, timing or remote event behavior; those still require device testing.

## Version 1.9.4 — vertical browser, preview, posters and VOD resolution
- Live TV now has vertical category and channel lists with a preview pane. First activation starts a native Media3 preview; selecting the same channel again or pressing Full screen expands the same player. Back hides controls first, then returns to preview; another Back stops preview. Changing pages or opening a web form stops preview. Phones use a stacked layout with a native category dropdown.
- The native preview is positioned from a validated browser rectangle scaled to physical WebView pixels. Full/preview transitions detach and reattach the player view without setting a new media item or opening a second playback connection. Native full-screen controls remain hidden after three seconds.
- Movies and episodes now normalize empty/null extensions, refresh VOD identity fields from `movie_data`, and retain episode direct sources, parent IDs and metadata-provided container extensions. Restored episodes can refresh their parent metadata.
- Before a movie/episode attempt, a bounded 1 KiB range probe closes before playback starts. It distinguishes HLS/DASH/progressive responses and rejects HTML/JSON error documents without showing their bodies. This handles manifests behind generic file URLs and makes provider error responses explicit. It does not bypass expired subscriptions, unsupported device codecs or unavailable provider files.
- Provider posters are restored for movie/series cards and details, with inherited episode artwork. Every playable movie/episode has a real watch-progress bar; unwatched items start at zero. Resume positions are stored privately per account, separately from short recent history, for up to 2,000 titles. Clearing history also clears these positions. Legacy history remains a fallback.
- Tests cover metadata/extension repairs and direct sources, restored episode metadata, response format detection, TV/phone preview coordinates, first/second channel activation, poster rendering and saved watch progress. Real-provider files, native preview rendering and device decoder behavior still require physical-device/subscription verification.

## Version 1.9.5 — section collections and account-only startup
- Removed shared Recently watched and Favorites sidebar entries. Live TV, Movies and Series each contain their own All/Favorites/Recently watched filters. Series history contains watched episodes; series favorites can contain shows or episodes. Items with the same provider ID in different sections remain separate.
- Favorites metadata is persisted privately per account and section, including restored series-folder identity and artwork. Existing live favorites keep their storage key. Previously saved movie/show favorite flags are recovered as their catalogues are loaded.
- Clearing recent history from Movies or Series clears only that section's history and resume positions, preserving other sections and favorites.
- Until a server login succeeds, the application renders only the account setup/selection page. Navigation and library content are hidden from the initial HTML; failed login keeps the setup page and entered values. Saved accounts reconnect without exposing the library until success. Active account deletion returns to setup, and Back cannot reveal an empty library.
- Validation includes DOM tests for per-section isolation, scoped clear requests, account setup, failed login, restored-account login and disconnect; JVM tests cover scoped history removal and restored show-folder identity. Device layout remains to be verified on Android TV and phones.

## Version 1.9.6 — TV focus, compact posters and section search
- Card focus is drawn on the card boundary with a high-contrast border and inset highlight, including movie/show posters and secondary actions. Focus identity includes section, item and action; catalogue/history updates preserve focused cards, inputs, filters and scroll positions. Player and preview returns restore the selected title instead of forcing sidebar focus. Modal metadata refreshes preserve the return target.
- The application name is static text, outside keyboard/remote navigation. The global header search and category-search field were removed.
- Live TV, Movies, Series and episode lists each have an always-visible search field. Live search spans all available channels irrespective of the previously chosen category/filter. Movie and series searches similarly span their own section. Search text is retained separately while switching sections and cleared on account changes.
- Poster grids use smaller cards, compact title/actions and viewport-scaled artwork height to target two visible rows on TV. Posters keep their full image within the smaller artwork region. Phones use three compact columns. Exact visible rows depend on display dimensions and system font scaling and require device verification.
- Validation adds DOM coverage for focus retention through background updates, preview and playback returns, modal metadata refresh, static branding, cross-category live search and separate queries per section. These tests do not establish actual TV focus rendering; physical remote/display verification remains necessary.


## Version 1.10.0 — HYPERX-reference interface
- Replaces the dark rail-based presentation with the supplied reference's sky background, frosted dashboard panels, compact top navigation, time/date pills and circular account/settings actions.
- Live TV retains the vertical category/channel browser and native preview. Movies/series use a scrollable category column and compact poster grid; history/favorites stay within each section.
- First-run accounts and Xtream/MAC forms follow the reference's split branding/form composition, with a stacked phone layout. Details/settings use matching translucent panels. The app remains Sakan IPTV and retains its original package/signature and playback implementation.
- Reference provenance and verification limits are documented in `docs/reference-design.md`. No reference APK, decompiled service code, hosts or credentials are distributed.

## Version 1.11.0 — device choice and black/yellow landscape interface
- First run requires an explicit Mobile or TV choice before account setup or saved-account auto-connect. The choice is stored in private app preferences, remains independent of accounts, and can be changed in Settings.
- Either selected mode requests Android sensor-landscape orientation on startup; Mobile uses compact touch spacing and TV retains prominent remote focus outlines. Player rotation remains available and returning from playback restores the landscape browser orientation. Android's multiwindow/device orientation rules can affect the actual window.
- Replaces the sky image with a CSS black/charcoal/yellow theme. The reference-inspired three-panel dashboard and split login forms are kept; channels use a category panel and logo grid on both device layouts. Selecting a channel reveals the native preview; selecting it again expands playback. Per-section favorites/history, artwork, search and resume remain intact.
- Device-mode DOM tests cover the first-run gate, acknowledgement before connecting, saved-account startup order, preference replay, settings changes and Arabic. Local Chromium rendering covers the chooser, mobile landscape login/home/grid/preview, TV and RTL category placement. Physical Android orientation/remote behavior and real-provider playback still need device checks.

## Version 1.12.0 — compact reference menus and reliable last-account startup
- Search is a small toolbar icon. Activating it opens a compact inline field; Back/Enter collapses it. Each section retains its own query and live search still spans all categories. Movie/series All/Favorites/Recently watched filters sit in the category panel, matching the reference-style list structure; the arrangement menu uses a three-dot icon.
- Startup waits for persisted native state before displaying setup. With a saved device mode and accounts, it signs in once to the last successfully selected account without flashing the account picker. Connection failure presents the actual error plus Retry/Edit/Another account. Only successful native login updates the selected account and persists newly entered account data.
- Xtream login rejects missing account/auth data, wrong credentials, inactive subscriptions and wrong endpoint/HTTP responses with separate error categories. MAC login rejects missing/empty/unauthorized profiles even after a handshake token. Errors do not echo credentials. Invalid local URL syntax is marked before submitting; native login errors mark the relevant fields while retaining entered values.
- Validation adds mocked-HTTP JVM tests for login rejection/acceptance and DOM tests for last-account startup, a single automatic attempt, failure recovery, input error markers and compact search. Chromium visual checks cover these states and the category menus on TV and mobile landscape. Actual subscriptions and physical Android startup remain device checks.

## Version 1.13.0 — reference-style inner layouts and lighter colors

- Uses a light teal/blue CSS background, frosted dashboard cards and petrol category panels.
- Live TV keeps vertical categories, compact channel rows and preview visible in three columns. The preview expands on second activation.
- Movies and series use a full-height category sidebar and five frameless poster columns in landscape, with visible remote focus and retained watch progress. Artwork failures keep a readable title.
- Search remains an icon; the section overflow menu offers refresh and organization. Back controls return to Home without adding navigation tabs inside the content. Arabic mirrors the layout.
- Last-account startup, provider validation, per-section collections and device choice are retained.
- Validation: DOM behavior tests, Chromium layout checks for TV/mobile and Arabic, Android release build and JVM tests. No physical-TV or live-subscription testing was performed for this release.

## Version 1.14.0 — single-stop poster navigation and direct playback

- Movies and episodes now request playback on a short press; series folders still open their episode list. Long press opens metadata, watch/start-over and favorite controls. Poster cards contain one focusable button, with no nested Details or favorite buttons.
- Replaces the cyan background and spheres with neutral silver/gray surfaces and muted blue accents.
- DOM regression checks cover direct movie/episode play, retained resume progress, one-button cards and long-press details. Provider playback still depends on a working subscription/source; no live subscription or physical-TV playback was tested.

## Version 1.15.0 — approved Sakan icon

- Adds the approved silver/blue S and white play logo to Android launcher/adaptive icons, TV banner and in-app branding.
- Keeps application ID and production signing certificate for upgrading installed accounts without reinstalling.

## Version 1.16.0 — M3U playlists, player extras, encrypted backup, dark theme

- **M3U/M3U8 accounts** alongside Xtream and MAC: enter a playlist URL (query-string/token URLs
  accepted) and an optional XMLTV guide URL; a playlist `x-tvg-url` header is used when no guide
  URL is entered. Playlists are parsed as a stream with bounded size/entry caps, redirects and
  gzip are handled, categories come from `group-title`, and logos from `tvg-logo`. Entries that
  clearly are movies/episodes (URL extension, `/movie/` or `/series/` paths, movie/series groups,
  `SxxExx` names) appear under Movies and play directly; everything else is live TV. The Series
  section stays Xtream-only because M3U has no reliable season structure. XMLTV programmes are
  matched by `tvg-id` with a display-name fallback and shown in the existing guide and now/next
  strip; catch-up/archive is not available for M3U. Accounts persist in the same encrypted Vault.
- **Player additions**: playback speed 0.5x–2x for movies/episodes and catch-up (remembered,
  live TV stays 1x), a sleep timer (off/15/30/45/60/90 minutes, pauses playback), and
  open-in-external-player (system chooser, e.g. VLC/MX) for the current stream. Provider headers
  cannot be passed to external players, so header-protected MAC streams may not play externally.
- **Encrypted backup**: Settings can export accounts, favorites, history, layout, parental and
  other settings to a `.sakanbackup` file encrypted with a user-chosen passphrase
  (PBKDF2-HMAC-SHA256, 210k iterations, AES-256-GCM) through the Android document picker, and
  import it on another device. Import replaces current accounts/settings after validation.
  Plaintext credentials are never written to the backup file. Some TV boxes without a documents
  UI cannot pick files; the app reports that instead of failing silently.
- **Dark theme and font size** in Settings (light/dark; small/normal/large/extra-large),
  persisted and applied immediately, with high-contrast remote focus in dark mode.
- **Code health**: Java sources formatted with google-java-format and WebView assets with
  Prettier (no intended behaviour change), release builds now minify and shrink resources with
  keep rules for the WebView bridge, and `targetSdk` is raised to 35 with window-inset padding
  for the WebView host.
- Validation: new JVM tests for M3U parsing/classification, XMLTV parsing/timezones and backup
  crypto round-trip/tamper rejection, plus a DOM test for the M3U form, theme/font settings and
  backup actions. Real playlist/XMLTV providers, external-player hand-off, document-picker
  behaviour on TV boxes and dark-theme rendering still require physical-device testing.

## Version 1.16.1 — show / hide categories and channels

- Settings now has a prominent **Show / hide categories and channels** screen (also reachable
  from each section's ⋮ menu, opening on that section). It replaces the buried multi-dialog
  organizer with one screen: Live TV / Movies / Series selector, Categories / Channels (Titles)
  toggle, search, visible/hidden/total counts, **Show all** and **Hide all** buttons, and a
  one-tap eye toggle on every row. Hidden rows are dimmed and struck through but stay listed so
  they can be shown again. Hide all and Reset ask for confirmation first and act on the whole
  current list, including entries filtered out by search. Long-press a row to move it up, down
  or to the top. Changes save immediately, per account and section, in the existing layout
  storage, so previously hidden/ordered entries survive the update.
- Works for Xtream, Stalker/MAC and M3U accounts (M3U categories are the playlist
  `group-title` values; Series remains Xtream-only with an explanatory message). Hidden
  categories continue to exclude their channels from All, search, favorites, the in-player
  channel drawer and channel up/down. The parental PIN gate still protects the screen, and the
  dialog follows the light/dark theme with readable contrast and remote focus retention.
- Validation: new JVM tests cover bulk hide/show-all persistence, scoping and ordering
  preservation; the DOM suite checks the new Settings/catalog entry labels and section payload.
  Physical-device remote behaviour still requires device testing.

## Version 1.16.2 — home recently watched and audio boost

- The home page now shows a **Recently watched** row under the section tiles, mixing live
  channels, movies and series episodes newest-first (de-duplicated, capped at 15), with
  artwork/logo, a kind badge, watch progress and remaining time for resumable titles. One
  tap/OK plays through the existing history path (resume position preserved); long-press
  keeps the existing details/options behaviour. The row is account-scoped, omitted when
  history is empty, and hidden-category or parental-locked entries never appear because it
  renders only the already-filtered history the native side emits. No catalogue fetch is
  triggered from Home.
- Player options gained **Audio boost** (100/125/150/175/200%), an MX-Player-style loudness
  gain applied with Android `LoudnessEnhancer` on the player's audio session
  (200% amplitude ≈ +6.02 dB / 602 mB). The choice persists, applies to live, movies,
  episodes, catch-up and preview, and is re-applied when the audio session changes or
  playback reconnects. Devices/TV boxes without the effect degrade gracefully with a
  message instead of failing playback. High boost may distort already-loud audio.
- Validation: JVM tests cover the percent→millibel conversion and clamping; DOM tests cover
  home recents ordering/de-duplication/cap, badges/progress, the history-play payload and
  the empty state. Physical-device loudness behaviour still requires device testing, as
  `LoudnessEnhancer` support and strength vary by hardware.

## Version 1.16.3 — TV fixes: refresh strip, settings remote navigation, series seasons

- Home: the per-section refresh control is now a separate pill button below its tile with a clear gap, readable in light and dark themes, with a strong focus outline/glow on TV. Refresh status text sits in flow above Recently watched instead of overlapping it.
- Settings remote navigation fixed: a focused dropdown no longer swallows every arrow key. Up/Down move through all settings controls in order (language, theme and font size included, modal scrolls with focus), Left/Right cycle the focused dropdown's value, and focus rings are visible in both themes.
- Series opens reliably on the first activation: large catalogues render progressively from the first chunk instead of waiting for the full list, focus moves to the content when loading completes, and a stale catalogue request is re-issued instead of blocking the section.
- Season picker: multi-season series show Season 1/2/… chips above the episode list (defaulting to the last-watched season), filtering episodes per season; single-season series show no picker. Episode season numbers are serialized with history/favorites, with legacy `S<n> ·` titles still understood.

## Version 1.16.4 — Cleaner channel list, long-press options sheet, reliable OTA check

- Channel rows no longer show a ⋮ button; the row is clean and full-width.
  Channel options open by long-press instead: holding remote OK/Enter
  (~600 ms), touch long-press, or mouse long-press/right-click. A short press
  still plays, releasing after a long-press never starts playback, and
  scrolling cancels the gesture. The catalogue header ⋮ (refresh / show-hide)
  is a different control and remains.
- The options menu is now a polished sheet: header with the channel logo and
  name, icon+label rows (watch, favorite, programme guide/catch-up, open
  category, move to top, hide, parental controls), clear focus highlight in
  light and dark themes, and Back/outside tap returns focus to the channel.

- Home: under each section's refresh pill, the last successful refresh time
  is shown per section and account (e.g. "آخر تحديث: اليوم 22:45" / "Last
  updated: today 22:45"; yesterday and older dates are labelled too, and
  "لم يتم التحديث بعد / Not updated yet" before the first refresh). It is
  persisted natively, survives restarts, and updates immediately after a
  successful refresh.
- The update check now downloads the latest release's `update.json` directly
  (`releases/latest/download/update.json`) instead of calling
  `api.github.com/repos/.../releases/latest`. Unauthenticated API checks are
  rate-limited per network; when the limit was hit the automatic check failed
  silently and a TV could stay on an old version with no update prompt.
- The APK URL is derived from the concrete release tag the manifest redirect
  lands on, so manifest and APK always belong to the same release. Package,
  size, SHA-256 and signing-certificate verification are unchanged.
- A failed automatic check retries once quietly after 60 seconds, covering TVs
  whose network is not ready in the first seconds after the app opens.

## Version 1.16.5 — First-category focus, category long-press options, single focus frame

- Entering Live TV / Movies / Series from home now lands remote focus on the
  first real category (below All / Favorites / Recently watched), respecting
  hidden categories and custom order. It applies as soon as the progressive
  catalogue first renders, never steals focus after the user starts moving,
  and mobile entry is not forced. Returning from episodes keeps prior focus.
- Long-pressing a real category (remote OK ~600 ms, touch, or right-click)
  opens the same polished options sheet as channels: open, move up/down/to
  top, hide (with confirmation), lock/unlock with the parental PIN, and a
  show/hide-categories shortcut. Hide/move reuse the per-account layout
  storage of the organize screen; focus returns to the moved category or the
  next visible one after a hide. Pseudo-rows (All/Favorites/Recently
  watched) have no sheet. Locked categories show a 🔒 in the list and ask
  for the PIN when opened; creating/toggling a lock re-locks the session so
  it applies immediately (5-minute unlock session semantics unchanged).
- Focus styling unified to a single clean frame per card/row: the nested
  inner-button outline on recently-watched/poster/channel cards is removed,
  keeping one prominent frame (yellow in dark theme, accent in light).

## Version 1.20.0 — New home screen

- Home redesigned from the approved reference: dark navy, clock on the
  left, SAKAN IPTV PLAYER logo centred, subscription expiry on the
  right; a large Live TV tile on the left beside a 3x2 grid (Movies,
  Series, Settings, Programme Guide, Accounts, Refresh), each icon in
  its own neon colour with a soft glow and Arabic+English labels.
- Recently watched posters are smaller — about seven across on a wide
  screen — with a progress bar and percentage, scrollable by remote
  and touch. Favorites and Recent pills sit beside the row title.
- Per-section refresh stays as a small round button on the Live /
  Movies / Series tiles with its last-updated state under the title;
  the Refresh tile refreshes everything. Search, theme, accounts and
  settings remain in the header.
- DPAD rows are deterministic: grid rows, then pills, then the first
  recent poster; Down from the tall Live tile goes to the pills.
  Electric-blue focus frame unchanged. Portrait phones stack the Live
  tile over a 2-column grid.

## Version 1.19.3 — Scroll, long-press and gesture regressions fixed

- List scrolling restored: 1.19.2 registered a document scroll
  listener on every card, so large catalogues froze while scrolling.
  There is now one shared scroll timestamp; the options sheet opens
  only on a ~600 ms stationary hold and never during/after a scroll,
  a fling, a scroll-stop pause, multi-touch or WebView's own
  long-touch `contextmenu` (including when it reports button 2).
- Mobile player gestures actually work in the full player (1.19.2
  wired them only into the preview player): horizontal swipe seeks,
  vertical swipe on the right half adjusts volume, vertical swipe on
  the left half adjusts screen brightness, each with an overlay.
  Taps still toggle controls; header/episode/seek-bar touches are
  never gestures. Live TV keeps volume/brightness and shows a
  cannot-seek message.
- Player download button uses a proper large download icon instead
  of a small text arrow (⏳ while downloading, ✓ when done).

## Version 1.19.2 — Long-press only on deliberate hold

- Mobile player swipe gestures: horizontal swipe seeks (right
  forward, left back, proportional to distance, overlay shows
  +/-seconds and target time, committed on release); vertical swipe
  adjusts volume with a % overlay. Live TV keeps volume and shows a
  cannot-seek message. Taps still toggle controls.
- Mobile player header gains a visible ⬇ download button for the
  playing movie/episode (confirm dialog, same DownloadManager flow
  to Downloads/SakanIPTV, ⏳ while downloading, ✓ when done; live
  channels show a clear cannot-download message).
- Scrolling channel/category/movie lists no longer pops the options
  sheet: a touch long-press now needs a ~600 ms stationary hold, and
  movement over 10 px, any list scroll, a second finger or
  pointer-cancel kills it for that gesture. Android WebView's own
  long-touch `contextmenu` event is ignored while a touch is active,
  so pausing mid-scroll cannot open the sheet. Normal taps still open
  the item, deliberate holds still open options while held, and TV
  remote OK-hold is unchanged.

## Version 1.19.1 — Choose another server on sign-in failure

- When sign-in fails (timeout, unreachable, auth) and two or more
  accounts are saved, the failure screen shows a prominent
  "Choose another server" button opening the account list to switch
  and sign in, plus an "Add a new account" option. Back also opens
  the account chooser, so a down server no longer traps the app.

## Version 1.19.0 — IMDb ratings and mobile downloads

- Movie/series/episode cards show an "IMDb ★ x.x" badge when the
  server actually sends an IMDb rating field (Stalker
  `rating_imdb`, or Xtream `rating_imdb`/`imdb_rating` in catalogue
  or get_vod_info/get_series_info). A generic rating (Kinopoisk or
  plain Xtream `rating`) is shown as a plain "★ x.x" and is never
  relabelled as IMDb. The details screen and series overview show
  the same distinction ("IMDb rating" vs "Rating").
- Mobile mode only: download button on movie/episode cards and in
  the details screen. Downloads run through Android DownloadManager
  into Downloads/SakanIPTV with a readable filename
  ("Series S01E02 - Episode.ext"), progress in the notification
  and in Settings -> Downloads, with play/cancel/delete. Xtream,
  MAC create_link and M3U direct URLs are supported; HLS playlist
  streams are refused with an explanation. No storage permission
  is needed (scoped storage).

## Version 1.18.9 — Recents landing, border and seek thumb fixes

- DPAD down/up into Recently watched now lands on the first card
  (leftmost in English, first in RTL order) instead of the nearest
  card by centre, which dropped focus on the second card.
- The recents row's inline padding and scroll padding now exceed the
  focus outline, so the first card's electric-blue border is fully
  visible instead of clipped on the left by the scroll container.
- Focused seek thumb no longer disappears: the white-ring drawable
  now gets explicit bounds before assignment (DefaultTimeBar
  repositions it preserving its bounds size, and empty bounds drew
  it at 0x0). The thumb itself stays bigger and electric blue with
  a white ring while focused, normal white otherwise.

## Version 1.18.8 — One electric-blue focus identity

- Focus colour unified app-wide to the user-chosen electric blue
  gradient (#38bdf8 -> #0ea5e9, white ring): home cards/pills,
  Recently watched, categories, settings, dialogs and every player
  control. The yellow web focus and magenta-pink player focus are
  gone; recents progress bars match the blue.
- Player settings gear (bottom-right) removed. Audio track and
  subtitles remain in the top overflow (⋮) menu.
- Seek bar focus now enlarges and colours the thumb itself
  (electric blue, white ring, exactly on the track) instead of an
  overlay disc floating above it. No background wash.

## Version 1.18.7 — Deterministic home row navigation

- Home DPAD up/down now moves row by row (section tiles, refresh
  pills, Recently watched, dashboard shortcuts), landing on the
  nearest card by horizontal centre. Pure geometry scoring let the
  wide Programme guide pill beat the narrower recents cards, so
  Down from "Refresh content" skipped Recently watched. An empty
  recents row is skipped cleanly; up/down are symmetric in English
  and Arabic RTL.
- Player focus is now vivid magenta-pink (distinct from the blue
  UI) on every control. Media3 styled controls use
  `exo_play_pause` and `exo_rew/ffwd_with_amount` ids, which were
  previously unstyled and unwired — play/pause got no focus colour
  and DPAD right stuck on the previous icon. All id spellings are
  styled, and DPAD movement between player rows is explicit,
  sorted by screen x so it follows the visible order in RTL too.

## Version 1.18.6 — Strong cyan player focus on every control

- Player focus is no longer yellow: a vivid cyan/sky fill with a
  white ring inside a dark outline, scale and elevation, readable
  over bright video in both themes.
- Focus backgrounds are swapped directly on focus change (state
  lists alone left some TV controls with no visible indicator), and
  DPAD traversal is wired explicitly row by row — header buttons,
  centre prev/rewind/play/forward/next icons, episode/channel row,
  seek bar plus settings gear/fullscreen — so focus can reach every
  control and lands on play/pause when controls appear on TV.
- The seek bar gets cyan played/scrubber colours, a strong focus
  ring, a big cyan-ring thumb highlight tracking the position,
  and emphasised time labels; left/right scrub while it is
  focused, up/down leave the row.

## Version 1.18.5 — MAC expiry month-name text in phone field

- Diagnostics v3 solved it: the real portal's `get_main_info`
  returns `phone = "January 27? 2027? 12:59 am"` — the expiry as
  month-name text (`?` is a comma/encoding artifact), while
  `expire_billing_date` is a zero date. Month-name dates are now
  parsed from free text in English (full/abbreviated) and Arabic,
  either order, with `, ? . - /` separators and optional time, so
  Home shows the expiry date and days remaining. Diagnostics show
  the phone field's parse result.

## Version 1.18.4 — MAC expiry in phone/comment text

- Diagnostics v2 proved the real portal returns
  `expire_billing_date = 0000-00-00 00:00:00`, `tariff_expired_date`
  null and `tariff_plan_id = 0`, while `get_main_info` returns only
  `{mac, phone}` — yet other players show the expiry. The date is
  now also read when embedded in `phone`/`comment`/`name`/`fname`
  text in any common format (`27.01.2027`, `27/01/2027`,
  `2027-01-27`, keyword-adjacent epoch); real phone numbers never
  false-positive.
- The expiry walk also tries `account_info/get_billing_info`,
  `billing/get_billing_info` and `stb/get_modules`.
- Expiry diagnostics v3 show the `phone`/`comment` values (your own
  account text, labelled) and the captured handshake reply's field
  names/date-like values; host/MAC/token/passwords never appear.

## Version 1.18.3 — MAC expiry from tariff plan / phone field

- Diagnostics on 1.18.2 still showed `expire_billing_date` len=19
  unparsed with `tariff_expired_date` null, i.e. a zero date; the real
  expiry lives elsewhere. The expiry walk now also tries the tariff
  plan record by `tariff_plan_id` (`get_tariff_plan`/`get_tariff_plans`),
  subscription endpoints, and account info by profile id, and accepts
  a date-like value stashed in the `phone`/`comment` fields (bare
  phone numbers are never mistaken for a date).
- Player remote focus is now unmistakable over bright video: focused
  controls (centre prev/rewind/play/forward/next, top-right buttons,
  gear, seek bar, Episodes/Aspect/Speed/Next row) get a solid
  app-yellow fill/ring with dark outline and a slight scale.
- Expiry diagnostics now also show the actual values of date/id
  fields only (`expire_billing_date`, `tariff_expired_date`, `created`,
  `last_active`, `tariff_plan_id`, date-like `phone`/`comment`) so the
  exact portal value can be shared; host/MAC/token/passwords never
  appear.

## Version 1.18.2 — MAC expiry datetime parsing

- Real-portal diagnostics showed `expire_billing_date` as a 19-character
  `yyyy-MM-dd HH:mm:ss` string that strict date parsing still rejected
  (a component out of strict range), while `tariff_expired_date` was
  null, so Home showed no expiry. Expiry datetimes are now parsed by
  components with tolerant normalisation: `T` separator, missing
  seconds, swapped month/day, end-of-day `24:00:00`, Arabic-Indic
  digits and non-breaking-space separators. Impossible dates
  (Feb 30, month 13 with day 40, all-zero) still stay unknown.
  Diagnostics now report `parsed=2027-01-27` for that portal shape.

## Version 1.18.1 — QR screen stays open, MAC expiry reaches Home

- TV sync settings show only **Show QR for sync** (TVs have no camera);
  phone sync settings show only **Scan QR** (manual entry remains the
  camera-denied fallback).
- Fixed the TV **Show QR for sync** screen opening and closing within a
  second: dismissing the previous sync dialog was posted asynchronously
  and raced with assigning the new one, so it dismissed the QR dialog
  itself. The dialog to dismiss is now captured up front. If the local
  sync server or QR creation fails, the error stays on screen with a
  **Retry** button instead of silently closing.
- MAC subscription expiry now reaches Home reliably: the expiry walk
  asks `stb/get_profile` first (the endpoint that actually carries
  `tariff_expired_date`), Home requests an expiry refresh on every open
  (not only on fresh connect), a stuck in-flight flag no longer blocks
  later refreshes after account switches, and a known date is never
  overwritten by a later "unknown".

## Version 1.18.0 — Local QR sync between phone and TV

- Settings gains **Sync with another device** (المزامنة مع جهاز آخر). On the
  TV choose **Show QR for sync** (عرض QR للمزامنة); on the phone choose
  **Scan QR** (مسح QR) and point the camera at the TV. Both devices must be
  on the same Wi-Fi; there is no cloud account.
- After pairing, the phone asks the direction first — **from phone to TV**
  or **from TV to phone** — then which single server to sync (default: the
  active one) when the sender has several. Sync is per server only:
  accounts match by type + host + username/MAC, and only that server's
  favorites, history/resume, hidden/locked categories and organisation
  move. The receiving device shows a summary naming the server profile
  and must confirm first; if that server is not on the receiver yet, only
  that one account is added. Other servers on the receiver are never
  touched. Global settings (theme, language, buffering, PIN) sync only
  when the user opts in separately; the default is off.
- The QR code carries a one-time random token and expires in 5 minutes;
  the TV runs a temporary local server only while the sync screen is open
  and stops after one transfer, cancel, or expiry. The payload crosses the
  LAN as the same AES-GCM encrypted backup envelope, keyed by the pairing
  token, so credentials are never sent in plaintext.
- If the camera is unavailable or permission is denied, the phone can enter
  the address and 6-digit code shown under the QR code manually. Expired or
  already-used codes, wrong codes, unreachable devices (different Wi-Fi)
  and incompatible app versions show a clear message with a retry path.
- MAC expiry from real-portal diagnostics: `get_profile` may carry
  `tariff_expired_date` next to an empty/zero `expire_billing_date`; the
  parser now evaluates every expiry candidate across nested blocks,
  prefers `tariff_expired_date` (the subscription end other players show)
  over the billing-cycle date, skips empty/0/null/false values, and
  accepts compact `yyyyMMdd` and dotted spellings. Expiry diagnostics now
  also show each expiry field's value shape (type, length, `####-##-##`
  pattern) and parse result, still without credentials/host/MAC/token.
- Home clock (and last-updated / guide times) now use 12-hour format
  with ص/م in Arabic and AM/PM in English instead of 24-hour.
- JVM tests cover the QR payload, token expiry/single-use/attempt lock,
  direction and receiver-confirm gating over a localhost server, and the
  encrypted round-trip; DOM tests cover the settings actions and the
  TV/phone default button order. A real two-device sync still needs device
  testing.

## Version 1.17.6 — Bottom line root cause, MAC expiry diagnostics, header refresh

- The stray line along the bottom of Home is fixed at the root: it was
  the recently-watched cards' watch-progress bar escaping to the page
  bottom because the card was not a containing block. The card now
  clips its own progress bar, and in-page scrollbars are fully hidden
  (`scrollbar-width: none` everywhere).
- MAC/Stalker expiry: account replies wrapped in `data`/`result`,
  double-encoded JSON strings, and differently-cased field names now
  parse; `get_profile` sends the full MAG parameter set (`ver`,
  `num_banks`, …), the cookie MAC is sent plain like a MAG box, and a
  failed walk retries after a fresh handshake and on the sibling
  portal path (`server/load.php` vs `portal.php`). Settings gains
  **Expiry date diagnostics**: which account endpoints responded and
  which field *names* they carried (never values, host, MAC or token),
  copyable for support.
- Multi-select category mode is fully remote-navigable: Down from the
  last category (or Down with nothing below in the poster pane) enters
  the bottom action bar, Left/Right walk the actions, Up returns to
  the same category, Back exits the mode. New **Move up / Move down**
  bulk actions step the selected categories one place (non-contiguous
  selections keep relative order, edges are no-ops) and stay in select
  mode so the move can repeat; the single-category sheet's
  move up/down/top is unchanged.
- Catalog header spacing: the section title (Live TV / Movies /
  Series) now sits clear of the logo and SAKAN IPTV PLAYER name on TV
  and mobile in both directions, with long titles truncating.
- Header actions are distinct: the profile pill opens the account
  switcher, and the circular refresh icon now actually refreshes all
  sections' content in place (spinning while refreshing) instead of
  also opening accounts.

## Version 1.17.5 — MAC expiry, background counts, no green line

- MAC/Stalker subscription expiry now shows on Home for portals where it
  previously read "Not supplied by provider" while other players showed
  the date. The refresh walks the known account endpoints in order
  (`account_info/get_main_info`, `stb/get_profile`,
  `account_info/get_account_info`, `tariff/get_tariff_plan`,
  `stb/get_main_info`), parses every known expiry field (including
  tariff/subscription blocks and remaining-days counters) and date
  spelling (epoch s/ms, ISO, dotted/slashed/month-name), and caches the
  last known expiry per account so it shows immediately on reconnect.
- Sidebar category counts resolve in the background for every category
  without opening each one: one page-1 `total_items` request per MAC
  movie/series category (4-way bounded parallelism, a 429 stops further
  requests and keeps partial results), one complete tally for MAC live
  and Xtream/M3U. Counts persist per account+section for 6 hours, so
  reopening shows numbers immediately and refreshes silently; updates
  land progressively without scroll jumps or focus theft, and
  resolution pauses during playback. Unknown still renders "…", never
  a false 0.
- Removed the stray green/teal line along the bottom of the home
  screen: WebView overlay scrollbars are disabled, the page no longer
  scrolls horizontally, in-page scrollbars are hidden, and the teal
  progress/focus colours are replaced with the accent/yellow palette.

## Version 1.17.4 — Movie, series and episode synopsis

- Every movie/series/episode card now has a visible ⓘ info button
  (long-press still works): it opens details with the synopsis
  («نبذة») as provided by the server, backdrop/poster, year, ★ rating,
  genre, duration, director and cast, plus Play/Resume and Favorite.
  Xtream info is lazy-fetched (`get_vod_info`/`get_series_info`) with a
  loading state and cached per item; MAC/Stalker metadata comes from
  the catalogue row (`description`, `actors`, `director`, `year`,
  `genres_str`, `rating_imdb`/`rating_kinopoisk`, `time`,
  `screenshot_uri`). When the server sends no synopsis the details say
  so («لا يوجد تعريف متاح من السيرفر.») instead of inventing text.
- The episodes screen shows the series overview under the season
  dropdown (poster, year/rating/genre, synopsis clamped to 3 lines
  with Show more/less, director/cast), and each episode card shows a
  short 2-line synopsis under its title when the server provides one
  (Xtream episode `info.plot`, MAC episode `description`); the ⓘ
  button shows the full episode synopsis without playing. The
  in-player episode list also appends a short synopsis per episode.
  Closing details returns remote focus to the originating card.

## Version 1.17.3 — Honest category counts

- Sidebar counts no longer show a false 0 beside a category that has
  content (e.g. a full movie grid labelled 0). Counts were tallied only
  from the all-items library, which may still be streaming (MAC pages),
  may have ended partial (portal deadline/429), or may be a stale
  disk-cache snapshot, while the opened category loads separately.
  Now: known counts appear as soon as items arrive and grow
  progressively, an opened category contributes its own loaded length,
  category ids are compared normalized (number vs string, stray
  spaces) and multi-category items (`category_ids`) count in each of
  their categories, and an unknown count shows "…" — 0 appears only
  when the catalogue is complete (or that category loaded) and truly
  empty. Live/Movies/Series, including All/Favorites, behave the same.
- MAC rows whose category is spelled `genre_id`/`category` (or omitted)
  no longer fall back to counting under "all"; partial MAC lists are
  flagged through memory/disk cache and the UI, and the silent
  background refresh of a disk-cached library is now pushed to the UI
  instead of leaving the stale snapshot (and its counts) all session.

## Version 1.17.2 — Season dropdown

- The episodes screen no longer stacks one pill per season (a 20-season
  series filled the screen). Seasons are now a single compact dropdown
  showing the current season and the total (e.g. «الموسم 6 · من 6 مواسم» /
  "Season 6 of 6 seasons"). Activating it opens a scrollable grid of all
  seasons with episode counts; the current season is checkmarked and
  focused first, remote/touch can walk every entry, Back closes without
  changing, and selecting a season loads its episodes and focuses the
  first one. The last-watched-season default is unchanged, and
  single-season series show no dropdown at all.
- The category sidebar (Movies/Series, mobile and TV) no longer jumps
  back to the top while scrolling: its scroll position — like the results
  grid's — is preserved across background re-renders (progressive
  catalogue appends, count updates, history/poster backfill), with the
  focused/selected category kept. Scrolling into view happens only on
  explicit remote navigation.
- Category long-press sheet gained «تحديد متعدد / Select multiple»:
  multi-select mode in the Live/Movies/Series sidebar with checkmarks
  (starting category pre-selected, pseudo-rows excluded), a bulk bar with
  the selected count and Select all, and bulk actions applied atomically
  to all selected — Hide (with confirmation), Lock with PIN, Remove PIN
  lock, and Move to top (relative order preserved) — via the existing
  hidden/locked/order storage and PIN rules. Back or Cancel exits without
  changes. Hidden categories are shown again from Show / hide in Settings
  as before.

## Version 1.17.1 — Back returns to the same category

- Opening a series from a category (e.g. Egyptian series), Favorites,
  Recently watched, or search now remembers that exact list — category,
  filter, search text, page size and scroll position. Back from the
  episodes screen restores it with focus on the series that was opened,
  instead of dropping back to the all-series list. Fresh entry from Home
  still focuses the first real category as before.

## Version 1.17.0 — Faster zapping, less cutting

- The ExoPlayer engine is built once and reused across channel zaps and
  format attempts (rebuilt only when the account or buffer profile
  changes), instead of recreating renderers/decoders for every channel.
- Buffer profiles start much sooner (balanced: 0.75 s start, 1.5 s
  rebuffer, was 2.5 s / 5 s) while keeping a 20–40 s cushion once playing,
  and time thresholds now take priority over the byte cap so high-bitrate
  channels keep their cushion. Fast/stable keep their meanings with the
  same faster starts.
- MAC `create_link` results are cached for 3 minutes per channel/episode,
  so zapping back or retrying skips a portal round-trip; a failed link is
  invalidated immediately and never retried blindly.
- Fully consumed HTTP bodies (HLS segments) return their socket to the
  keep-alive pool instead of disconnecting, avoiding a fresh handshake per
  segment; connect timeout is 8 s and read timeout 20 s.
- Reconnect backoff is 1 s / 2 s / 4 s (was 2/4/8), the stall watchdog is
  12 s and the start watchdog 15 s, so a dead attempt fails over sooner.
- Category lists are cached in memory per section (Refresh content still
  refetches), silent catalogue refresh no longer runs while a stream is
  playing, and now/next EPG loads a few seconds after the stream is ready
  instead of competing with its first buffer.
- The player status line shows the live buffer cushion in seconds.
- The active profile/account name is written beside the account icon in
  the home header (truncated gracefully, updates on account switch), with
  the subscription expiry date and days remaining under it for Xtream and
  MAC accounts (robust MAC field/date parsing; M3U shows nothing when the
  provider supplies no date), warning-coloured inside the last week. The GitHub repository field in
  Settings is read-only and skipped by remote navigation (no keyboard),
  while Check for updates remains reachable.

## Version 1.16.9 — Fast MAC libraries

- MAC (Stalker) Movies/Series no longer wait for the whole library before
  showing anything. Portal pages (about 14 rows each) are fetched with
  bounded parallelism and streamed to the screen in page order as they
  land, so the first results appear after roughly one portal round-trip
  instead of hundreds of sequential requests — the cause of series
  "loading forever" and very slow movie lists on large MAC servers.
- The last good MAC Movies/Series catalogue is cached on disk per account
  (6-hour TTL, size-bounded): reopening is instant and refreshes silently
  in the background, while Refresh content always streams live data.
- Portal spelling fallbacks for MAC lists: category `*` / `0` / omitted,
  series lists with or without movie/season parameters, and sortby
  variants; a rejected page triggers one token re-handshake, rate limits
  keep partial results, and errors still name the portal stage.

## Version 1.16.8 — MAC/Stalker series, poster healing, mobile portrait

- Series now work on MAC (Stalker/Ministra) accounts, not only Xtream:
  series categories and lists via the portal series module
  (`type=series get_categories` / `get_ordered_list` with
  movie_id/season_id/episode_id), seasons and episodes mapped into the
  existing season picker, next-episode, history and recents, and playback
  via `create_link` with the episode number. Older portals without a series
  module fall back to VOD entries flagged `is_series` with a `series`
  episode-number array. M3U series remain unsupported.
- Episode recents posters heal reliably: the series catalogue arriving now
  triggers the poster backfill immediately, and after connecting the app
  loads the series catalogue once in the background when episode recents
  lack a poster — no need to open Series manually first. Older entries
  without a series id match by series name.
- Mobile mode rotates freely between portrait and landscape (TV mode stays
  landscape); portrait layouts are usable and rotation during playback does
  not restart the stream.

## Version 1.16.7 — Series poster in Recently watched

- Episode cards in Recently watched now show the parent series poster.
  Episodes carry the series cover (`parentCover`) into watch history, and
  the card falls back episode artwork → series poster → clean placeholder.
- Broken artwork URLs no longer leave a blank blue box: recent-card images
  are covered by the image error handler, retry with the series poster, and
  otherwise show an initial-letter placeholder.
- Existing episode history entries are backfilled with the series poster
  from the loaded catalogue (matched by series id) and the backfill is
  persisted, so they heal once the series list has been opened.

## Version 1.16.6 — Single focus frame fix, header theme toggle, hold-to-open options

- The double yellow focus frame on recently-watched cards is really fixed:
  1.16.5's inner-button suppression lost on CSS specificity in dark theme
  (`html[data-theme="dark"] .open-card:focus` and the poster variant outranked
  it), so the inner button still drew a second frame inside the card outline.
  Dark variants now outrank every earlier rule and suppress the inner
  outline, shadow and border; exactly one frame shows in both themes.
- A moon/sun button in the home header, beside Settings, toggles dark/light
  mode in one press. It persists the same theme preference as the Settings
  select (they stay in sync) and is remote-focusable with a clear frame.
- Long-press options now appear while the key/touch is still held (~600 ms),
  instead of waiting for release — for channels, categories and other
  long-press items. The trailing release/click is suppressed, key repeats do
  not reopen or activate a sheet row (the native sheet swallows the
  still-held key's repeats and release), and short presses are unchanged.
- Series episode playback now shows a bottom button row with the player
  controls: Episodes (current-season list, tap to play, Back returns),
  Aspect Ratio (fit/fill with current mode shown), Speed (current value in
  the label, e.g. Speed (1x), opens the 0.5x–2x picker) and Next Episode
  (crosses into the next season, disabled when there is none). The row
  auto-hides/shows with the existing controls and is remote/touch friendly.
