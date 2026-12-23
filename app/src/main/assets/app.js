"use strict";
const icons = {
  camera:
    '<path fill="currentColor" stroke="none" d="M3 9h12a2 2 0 0 1 2 2v8H3a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2Zm15 3 5-3v11l-5-3Z"/><circle cx="6" cy="5" r="3"/><circle cx="13" cy="5" r="3"/>',
  clapper:
    '<path d="m2 6 18-4 2 5L4 11Z"/><path fill="currentColor" stroke="none" d="M3 11h19v10H3Zm8 2v6l5-3Z"/><path d="m6 5 3 4m4-6 3 4"/>',
  phone:
    '<rect x="6" y="2" width="12" height="20" rx="2"/><path d="M10 18h4"/>',
  stack:
    '<rect x="6" y="8" width="15" height="13" rx="2"/><path d="M17 4H5a2 2 0 0 0-2 2v11m8-4h5m-5 4h7"/>',
  home: '<path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z"/>',
  tv: '<rect x="3" y="7" width="18" height="14" rx="3"/><path d="m8 2 4 5 4-5m-7 10 5-3-5-3Z"/>',
  film: '<rect x="3" y="3" width="18" height="18" rx="2"/><path d="M7 3v18M17 3v18M3 8h4M3 16h4m10-8h4m-4 8h4M7 12h10"/>',
  series:
    '<rect x="3" y="4" width="18" height="14" rx="2"/><path d="M8 22h8M9 8h8m-8 3h8m-8 3h5"/>',
  star: '<path d="m12 2 3.1 6.3 6.9 1-5 4.9 1.2 6.8-6.2-3.2L5.8 21 7 14.2 2 9.3l6.9-1Z"/>',
  user: '<circle cx="12" cy="7" r="4"/><path d="M4 22v-3a8 8 0 0 1 16 0v3"/>',
  settings:
    '<path d="m9 3 .8-2h4.4l.8 2 2 .9 2.1-.4 2.2 3.8-1.3 1.8V12l1.3 1.8-2.2 3.8-2.1-.4-2 .9-.8 2H9.8L9 18.1l-2-.9-2.1.4-2.2-3.8L4 12V9.1L2.7 7.3l2.2-3.8L7 3.9Z"/><circle cx="12" cy="10.5" r="3"/>',
  search: '<circle cx="10" cy="10" r="7"/><path d="m15 15 6 6"/>',
  wifi: '<path d="M2 7a16 16 0 0 1 20 0M5 11a11 11 0 0 1 14 0m-11 4a6 6 0 0 1 8 0"/><circle cx="12" cy="19" r=".8"/>',
  refresh: '<path d="M20 7a9 9 0 1 0 1 9M20 2v6h-6"/>',
  play: '<path d="m8 4 12 8-12 8Z"/>',
  plus: '<path d="M12 4v16M4 12h16"/>',
  back: '<path d="m9 5 7 7-7 7"/>',
  edit: '<path d="m4 16 12-12 4 4L8 20H4Zm10-10 4 4"/>',
  trash: '<path d="M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7"/>',
  check: '<path d="m5 12 4 4L20 5"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><circle cx="12" cy="8" r=".8" fill="currentColor"/>',
  moon: '<path d="M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5Z"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M4.9 4.9l1.4 1.4m11.4 11.4 1.4 1.4m0-14.2-1.4 1.4M6.3 17.7l-1.4 1.4"/>',
  download: '<path d="M12 3v12m0 0 5-5m-5 5-5-5"/><path d="M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2"/>',
  calendar:
    '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4M7 14h.01M12 14h.01M17 14h.01M7 17.5h.01M12 17.5h.01M17 17.5h.01"/>',
  heart:
    '<path d="M12 20.5S3.5 15.5 3.5 9.6A4.6 4.6 0 0 1 12 6.7a4.6 4.6 0 0 1 8.5 2.9c0 5.9-8.5 10.9-8.5 10.9Z"/>',
  swap: '<path d="M7 4 3.5 7.5 7 11M3.5 7.5H17M17 13l3.5 3.5L17 20M20.5 16.5H7"/>',
  popcorn:
    '<path d="M5 10h14l-1.6 11H6.6Z"/><path d="M8.5 10 10 21M15.5 10 14 21M12 10v11"/><path d="M6 10a3 3 0 0 1 1-5.8A3.5 3.5 0 0 1 12 3a3.5 3.5 0 0 1 5 1.2A3 3 0 0 1 18 10"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.5 2"/>',
  folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z"/>',
};
const $ = (s) => document.querySelector(s),
  esc = (s) =>
    String(s == null ? "" : s).replace(
      /[&<>"']/g,
      (c) =>
        ({
          "&": "&amp;",
          "<": "&lt;",
          ">": "&gt;",
          '"': "&quot;",
          "'": "&#39;",
        })[c],
    );
function icon(n) {
  return (
    '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
    (icons[n] || icons.tv) +
    "</svg>"
  );
}
document
  .querySelectorAll("[data-icon]")
  .forEach((e) => (e.innerHTML = icon(e.dataset.icon)));
function safeLogo(value) {
  try {
    const u = new URL(value);
    return /^https?:$/.test(u.protocol) && !u.username && !u.password
      ? u.href
      : "";
  } catch (e) {
    return "";
  }
}
const state = {
  nativeReady: false,
  startupPending: false,
  lastLoginKey: "",
  searchOpen: false,
  deviceMode: "",
  suggestedDeviceMode: "mobile",
  accounts: [],
  selected: "",
  connected: null,
  page: "home",
  category: "*",
  query: "",
  format: "auto",
  bufferProfile: "balanced",
  agent: "vlc",
  language: "en",
  theme: "light",
  fontSize: "normal",
  history: [],
  progress: [],
  previewUid: "",
  previewName: "",
  queries: {},
  playbackFocus: null,
  favoriteChannels: [],
  favoriteItems: {},
  expiry: { status: "unknown", at: 0 },
  liveFilter: "all",
  refreshing: {},
  refreshError: {},
  lastRefresh: {},
  lockedKinds: [],
  parentalEnabled: false,
  parentalUnlocked: true,
  openLastChannel: false,
  smartReconnect: true,
  autoNextEpisode: true,
  pip: true,
  detailItem: null,
  detailLoading: false,
  detailError: "",
  updateRepository: "",
  automaticUpdates: true,
  libraries: {},
  libraryComplete: {},
  categories: {},
  categoryCounts: {},
  countsRequested: {},
  pending: {},
  requests: {},
  errors: {},
  episodes: null,
  episodeTitle: "",
  episodeSeason: null,
  episodeSeasons: [],
  episodeSeasonCounts: {},
  seasonPickerSig: "",
  episodeParentId: "",
  episodeSeries: null,
  episodeOverviewExpanded: false,
  pendingAt: {},
  pendingCategoryFocus: null,
  episodeReturn: null,
  categorySelect: null,
  pendingItemFocus: null,
  limit: 72,
  modal: null,
  formMode: "XTREAM",
  connecting: false,
  hasAutoconnected: false,
  downloads: [],
};
function applyAppearance() {
  document.documentElement.dataset.theme =
    state.theme === "dark" ? "dark" : "light";
  const themeButton = $("#themeButton");
  if (themeButton) {
    const dark = state.theme === "dark";
    themeButton.innerHTML = icon(dark ? "sun" : "moon");
    themeButton.setAttribute(
      "aria-label",
      dark
        ? state.language === "ar"
          ? "الوضع الفاتح"
          : "Light mode"
        : state.language === "ar"
          ? "الوضع الداكن"
          : "Dark mode",
    );
    themeButton.setAttribute("aria-pressed", dark ? "true" : "false");
  }
  document.documentElement.style.setProperty(
    "--font-scale",
    { small: 0.9, normal: 1, large: 1.15, xlarge: 1.3 }[state.fontSize] || 1,
  );
}
function call(action, data = {}) {
  if (window.Sakan && typeof Sakan.call === "function") {
    Sakan.call(action, JSON.stringify(data));
  } else if (window.PreviewBridge) {
    PreviewBridge(action, data);
  } else if (action !== "ready") {
    toast("أضف بيانات اشتراكك داخل التطبيق");
  }
}
let toastTimer;
function toast(message) {
  $("#toast").textContent = message;
  I18n.apply($("#toast"));
  $("#toast").classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => $("#toast").classList.remove("show"), 4200);
}
function loading(text) {
  $("#loadingText").textContent = text;
  I18n.apply($("#loader"));
  $("#loader").classList.remove("hidden");
}
function idle() {
  $("#loader").classList.add("hidden");
}
function expiryLabel() {
  if (!state.connected) return "";
  if (state.expiry.status === "unlimited")
    return state.language === "ar" ? "غير محدد المدة" : "No expiry date";
  if (
    state.expiry.status !== "dated" ||
    !Number.isFinite(Number(state.expiry.at)) ||
    Number(state.expiry.at) <= 0
  )
    return "";
  const at = Number(state.expiry.at);
  const date = new Date(at).toLocaleDateString(
    state.language === "ar" ? "ar" : "en-GB",
    { year: "numeric", month: "short", day: "numeric", calendar: "gregory" },
  );
  const days = Math.ceil((at - Date.now()) / 86400000);
  const remain =
    days < 0
      ? state.language === "ar"
        ? "منتهي"
        : "expired"
      : state.language === "ar"
        ? "متبقي " + days + " يوم"
        : days + "d left";
  return date + " · " + remain;
}
function renderProfileExpiry() {
  const el = $("#profileExpiry");
  if (!el) return;
  const label = expiryLabel();
  el.textContent = label;
  const at = Number(state.expiry.at) || 0;
  el.classList.toggle(
    "expiry-warn",
    state.expiry.status === "dated" && at > 0 && at - Date.now() < 7 * 86400000,
  );
}
function setConnected() {
  const c = state.connected;
  $("#profileName").toggleAttribute("data-provider", !!c);
  const profileLabel = c && c.name ? c.name : "حساباتي";
  $("#profileName").textContent = profileLabel;
  $("#profileName").title = profileLabel;
  $("#connectionLabel").textContent = c ? "متصل" : "غير متصل";
  $("#connectionLabel").style.color = c ? "#146779" : "#657d86";
  renderProfileExpiry();
}
function library(kind, cat = "*") {
  return state.libraries[kind + ":" + cat];
}
function normCategoryId(id) {
  return id == null ? "" : String(id).trim();
}
function libraryIsComplete(kind, cat = "*") {
  const k = kind + ":" + cat;
  return !!state.libraryComplete[k] && !state.pending[k];
}
// Sidebar counts. The all-items ("*") library may still be streaming
// (MAC pages), may have ended partial (portal deadline/429), or may not
// have loaded at all while a single category has — counting only from
// it showed a false 0 beside categories whose grid was full. Known
// counts show immediately (they only grow), a category opened on its
// own contributes its loaded length, ids are compared normalized
// (number vs string, stray spaces, multi-category items), and an
// unknown count renders "…" — 0 only once emptiness is actually known.
function categoryCounter(kind) {
  const all = library(kind),
    counts = Object.create(null);
  if (all)
    for (const item of all) {
      const seen = new Set();
      for (const raw of [
        item.category,
        ...(Array.isArray(item.categories) ? item.categories : []),
      ]) {
        const id = normCategoryId(raw);
        if (id && id !== "*" && !seen.has(id)) {
          seen.add(id);
          counts[id] = (counts[id] || 0) + 1;
        }
      }
    }
  const completeAll = libraryIsComplete(kind);
  const resolved = state.categoryCounts[kind] || {};
  return (categoryId) => {
    const id = normCategoryId(categoryId);
    if (id === "*")
      return all && (all.length || completeAll) ? all.length : "…";
    const own = library(kind, id);
    const n = Math.max(counts[id] || 0, own ? own.length : 0);
    // Background-resolved total (portal total_items / complete tally,
    // persisted natively): authoritative even when the all-items
    // library is still partial, so counts appear without opening
    // every category. A resolved 0 is a known-empty category.
    if (Object.prototype.hasOwnProperty.call(resolved, id))
      return Math.max(Number(resolved[id]) || 0, n);
    if (n > 0) return n;
    if (completeAll || (own && libraryIsComplete(kind, id))) return 0;
    return "…";
  };
}
// Ask native to resolve sidebar counts in the background (one cheap
// page-1 total per MAC category, bounded parallelism, persisted cache).
// Once per section per session; a catalogue refresh re-arms it.
function requestCategoryCounts(kind) {
  if (!state.connected) return;
  const categories = state.categories[kind] || [];
  const ids = categories.map((c) => normCategoryId(c.id)).filter((id) => id && id !== "*");
  if (!ids.length) return;
  const signature = ids.join(",");
  if (state.countsRequested[kind] === signature) return;
  state.countsRequested[kind] = signature;
  call("categoryCounts", { kind, categories: ids });
}
function requestLibrary(kind, cat = "*", refresh = false) {
  if (!state.connected) return;
  if (refresh) {
    for (const key of Object.keys(state.libraries))
      if (key.startsWith(kind + ":")) delete state.libraries[key];
    for (const key of Object.keys(state.libraryComplete))
      if (key.startsWith(kind + ":")) delete state.libraryComplete[key];
    for (const key of Object.keys(state.pending))
      if (key.startsWith(kind + ":")) {
        delete state.requests[state.pending[key]];
        delete state.pending[key];
      }
  }
  const k = kind + ":" + cat;
  if (state.pending[k] && !refresh) {
    // A request that never completed (dropped event / hung provider) must not
    // block the section forever: re-issue it once it is clearly stale.
    if (Date.now() - (state.pendingAt[k] || 0) < 30000) return;
    delete state.requests[state.pending[k]];
    delete state.pending[k];
  }
  const request =
    k + ":" + Date.now() + ":" + Math.random().toString(36).slice(2);
  state.pending[k] = request;
  state.pendingAt[k] = Date.now();
  state.libraryComplete[k] = false;
  state.requests[request] = { kind, category: cat, items: [], refresh };
  delete state.errors[k];
  call("catalog", { kind, category: cat, request, refresh });
}
function openPage(page, refresh = false, focusFirstCategory = true) {
  if (!state.connected) {
    showAccounts();
    return;
  }
  if (
    state.parentalEnabled &&
    !state.parentalUnlocked &&
    state.lockedKinds.includes(page)
  ) {
    call("unlockSection", { kind: page });
    return;
  }
  if (
    page === "series" &&
    state.connected &&
    state.connected.mode === "M3U"
  ) {
    toast("المسلسلات غير متاحة لقوائم M3U حاليًا");
    return;
  }
  if (state.page === "live" && page !== "live") stopLivePreview();
  state.page = page;
  state.searchOpen = false;
  state.category = "*";
  state.liveFilter = "all";
  state.query = state.queries[page] || "";
  state.episodes = null;
  state.episodeSeason = null;
  state.episodeParentId = "";
  state.limit = 72;
  state.episodeReturn = null;
  state.categorySelect = null;
  state.pendingItemFocus = null;
  state.pendingCategoryFocus =
    focusFirstCategory && ["live", "vod", "series"].includes(page)
      ? { kind: page, category: null, initial: true }
      : null;
  $("#main").scrollTop = 0;
  if (["live", "vod", "series"].includes(page) && !library(page))
    requestLibrary(page);
  // Home shows the subscription expiry: refresh it on every Home open
  // (not only on fresh connect), so an app update or a stale cached
  // "unknown" heals itself instead of sticking at "not supplied".
  if (page === "home") call("subscription");
  render();
  if (refresh && ["live", "vod", "series"].includes(page))
    requestLibrary(page, "*", true);
}
function stopLivePreview() {
  if (state.previewUid) {
    state.previewUid = "";
    state.previewName = "";
    call("stopPreview");
  }
}
function selectLive(item) {
  state.playbackFocus = { page: "live", kind: "live", uid: item.uid };
  if (state.previewUid === item.uid) {
    call("expandPreview");
    return;
  }
  state.previewUid = item.uid;
  state.previewName = item.name;
  render();
  reportPreviewBounds();
  call("play", { kind: "live", uid: item.uid, preview: true });
}
function reportPreviewBounds() {
  if (state.page !== "live" || state.modal || !state.previewUid) return;
  const slot = $("#previewSlot");
  if (!slot) return;
  const r = slot.getBoundingClientRect();
  if (r.width <= 0 || r.height <= 0) return;
  call("previewBounds", {
    visible:
      r.top >= 0 &&
      r.bottom <= innerHeight + 1 &&
      r.left >= 0 &&
      r.right <= innerWidth + 1,
    x: r.left,
    y: r.top,
    width: r.width,
    height: r.height,
    viewport: innerWidth,
  });
}
function realCategoryButtons() {
  return [
    ...document.querySelectorAll(
      ".category-rows [data-category], .categories > [data-category]",
    ),
  ].filter((b) => b.dataset.category !== "*");
}
function applyPendingCategoryFocus() {
  const pending = state.pendingCategoryFocus;
  if (!pending || state.modal || state.page !== pending.kind) return false;
  if (state.deviceMode !== "tv") {
    state.pendingCategoryFocus = null;
    return false;
  }
  const buttons = realCategoryButtons();
  if (!buttons.length) {
    // Categories may not have arrived yet (progressive catalogue); keep
    // waiting unless we know this section only has the pseudo-rows.
    if (state.categories[pending.kind]) state.pendingCategoryFocus = null;
    return false;
  }
  const target =
    buttons.find((b) => b.dataset.category === pending.category) || buttons[0];
  state.pendingCategoryFocus = null;
  target.focus({ preventScroll: true });
  target.scrollIntoView({ block: "nearest" });
  return true;
}
function applyPendingItemFocus() {
  const pending = state.pendingItemFocus;
  if (!pending || state.modal || state.page !== pending.page) return false;
  const target = [...document.querySelectorAll("[data-open]")].find(
    (e) => e.dataset.open === pending.uid && e.dataset.kind === pending.kind,
  );
  if (!target) return false;
  state.pendingItemFocus = null;
  target.focus({ preventScroll: true });
  target.scrollIntoView({ block: "nearest" });
  return true;
}
function backFromEpisodes() {
  const ctx = state.episodeReturn;
  state.episodeReturn = null;
  if (!ctx || ctx.page !== "series") {
    openPage(ctx && ctx.page === "home" ? "home" : "series", false, false);
    if (ctx)
      state.pendingItemFocus = { page: ctx.page, kind: "series", uid: ctx.uid };
    render();
    return;
  }
  // Restore the exact list the series was opened from (category, filter,
  // search, page size, scroll) instead of openPage(), which resets the
  // category to All.
  state.page = "series";
  state.searchOpen = false;
  state.category = ctx.category;
  state.liveFilter = ctx.liveFilter;
  state.query = ctx.query;
  state.queries.series = ctx.query;
  state.episodes = null;
  state.episodeSeason = null;
  state.episodeParentId = "";
  state.episodeSeries = null;
  state.limit = ctx.limit;
  state.pendingCategoryFocus = null;
  const items = sectionItems("series");
  const at = items.findIndex((i) => i.uid === ctx.uid);
  if (at >= state.limit) state.limit = at + 72;
  if (!library("series", ctx.category) && !ctx.query.trim())
    requestLibrary("series", ctx.category);
  state.pendingItemFocus = { page: "series", kind: "series", uid: ctx.uid };
  render();
  $("#main").scrollTop = ctx.scrollTop;
  const results = $(".catalog-results");
  if (results) results.scrollTop = ctx.resultsScrollTop;
  applyPendingItemFocus();
}
function categoryLockHTML(c) {
  return c.locked
    ? '<span class="category-lock" aria-label="' +
        esc(I18n.translate("مقفل برمز")) +
        '">🔒</span>'
    : "";
}
function categorySelectMode() {
  return state.categorySelect && state.categorySelect.kind === state.page
    ? state.categorySelect
    : null;
}
function categoryCheckHTML(id) {
  const mode = categorySelectMode();
  if (!mode || id === "*") return "";
  const on = mode.selected.includes(id);
  return (
    '<span class="cat-check ' +
    (on ? "on" : "") +
    '" aria-hidden="true">' +
    (on ? "✓" : "") +
    "</span>"
  );
}
function categoryChipClass(id, active) {
  const mode = categorySelectMode();
  return (
    "chip " +
    (active ? "active " : "") +
    (mode && mode.selected.includes(id) ? "cat-selected" : "")
  );
}
function categorySelectBarHTML() {
  const mode = categorySelectMode();
  if (!mode) return "";
  const ar = state.language === "ar",
    n = mode.selected.length,
    dis = n ? "" : " disabled";
  const btn = (action, label, extra) =>
    '<button type="button" class="bulk-action" data-bulk-action="' +
    action +
    '"' +
    (extra || "") +
    ">" +
    label +
    "</button>";
  return (
    '<div class="category-select-bar" role="toolbar" aria-label="' +
    (ar ? "تحديد الأقسام" : "Select categories") +
    '"><span class="bulk-count">' +
    (ar ? "تم تحديد " + n : n + " selected") +
    "</span>" +
    btn("all", ar ? "تحديد الكل" : "Select all") +
    btn("hide", ar ? "إخفاء" : "Hide", dis) +
    btn("lock", ar ? "قفل برمز" : "Lock with PIN", dis) +
    btn("unlock", ar ? "إلغاء القفل" : "Remove PIN lock", dis) +
    btn("top", ar ? "نقل للبداية" : "Move to top", dis) +
    btn("up", ar ? "تحريك فوق" : "Move up", dis) +
    btn("down", ar ? "تحريك تحت" : "Move down", dis) +
    btn("cancel", ar ? "إلغاء" : "Cancel") +
    "</div>"
  );
}
function exitCategorySelect(focusCategory) {
  const mode = state.categorySelect;
  state.categorySelect = null;
  render();
  if (mode && focusCategory) {
    state.pendingCategoryFocus = {
      kind: mode.kind,
      category: focusCategory,
      initial: false,
    };
    if (!applyPendingCategoryFocus()) {
      const target = [...document.querySelectorAll("[data-category]")].find(
        (b) => b.dataset.category === focusCategory,
      );
      target?.focus({ preventScroll: true });
      state.pendingCategoryFocus = null;
    }
  }
}
function bulkCategoryAction(action) {
  const mode = categorySelectMode();
  if (!mode) return;
  const ar = state.language === "ar";
  if (action === "cancel") {
    exitCategorySelect(mode.selected[0]);
    return;
  }
  if (action === "all") {
    mode.selected = (state.categories[state.page] || [])
      .map((c) => c.id)
      .filter((id) => id !== "*");
    render();
    document.querySelector('[data-bulk-action="all"]')?.focus({ preventScroll: true });
    return;
  }
  if (!mode.selected.length) return;
  if (action === "up" || action === "down") {
    // Step-move the selection and stay in select mode to repeat it.
    // Reorder locally for instant feedback; native persists the same
    // order and the catalogue refresh confirms it.
    const cats = state.categories[state.page] || [];
    const selected = new Set(mode.selected);
    const step = (i, j) => {
      const tmp = cats[i];
      cats[i] = cats[j];
      cats[j] = tmp;
    };
    if (action === "up") {
      for (let i = 1; i < cats.length; i++)
        if (selected.has(cats[i].id) && !selected.has(cats[i - 1].id))
          step(i, i - 1);
    } else {
      for (let i = cats.length - 2; i >= 0; i--)
        if (selected.has(cats[i].id) && !selected.has(cats[i + 1].id))
          step(i, i + 1);
    }
    call("categoryBulk", {
      kind: mode.kind,
      action,
      categories: mode.selected.slice(),
      visible: cats.map((c) => c.id).filter((id) => id !== "*"),
    });
    render();
    document
      .querySelector('[data-bulk-action="' + action + '"]')
      ?.focus({ preventScroll: true });
    return;
  }
  const dispatch = () => {
    const selected = mode.selected.slice();
    call("categoryBulk", {
      kind: mode.kind,
      action,
      categories: selected,
      visible: (state.categories[state.page] || [])
        .map((c) => c.id)
        .filter((id) => id !== "*"),
    });
    exitCategorySelect(selected[0]);
  };
  if (action === "hide") {
    showModal(
      "bulk-hide",
      "<h2>" +
        (ar ? "إخفاء الأقسام المحددة؟" : "Hide selected categories?") +
        "</h2><p>" +
        (ar
          ? "سيتم إخفاء " + mode.selected.length + " قسم. يمكنك إظهارها مجددًا من الإعدادات ← إظهار وإخفاء الباقات والقنوات."
          : mode.selected.length + " categories will be hidden. Restore them through Settings > Show / hide categories and channels.") +
        '</p><div class="form-actions"><button class="primary" id="confirmBulkHide">' +
        (ar ? "إخفاء" : "Hide") +
        '</button><button class="secondary" id="cancelBulkHide">' +
        (ar ? "إلغاء" : "Cancel") +
        "</button></div>",
    );
    $("#confirmBulkHide").onclick = () => {
      closeModal();
      dispatch();
    };
    $("#cancelBulkHide").onclick = closeModal;
    return;
  }
  dispatch();
}
function liveBrowserHTML() {
  const all = library("live"),
    categories = state.categories.live || [{ id: "*", name: "كل التصنيفات" }],
    count = categoryCounter("live");
  const searching = !!state.query.trim();
  let items = searching
    ? all || []
    : state.liveFilter === "recent"
      ? state.history
          .filter((i) => i.kind === "live")
          .map((i) => Object.assign({}, i, { history: true }))
      : state.liveFilter === "favorites"
        ? (all || state.favoriteChannels).filter((i) => i.favorite)
        : library("live", state.category) || [];
  if (!searching && state.liveFilter !== "all" && state.category !== "*")
    items = items.filter((i) => i.category === state.category);
  if (state.query.trim())
    items = items.filter((i) =>
      i.name
        .toLocaleLowerCase()
        .includes(state.query.trim().toLocaleLowerCase()),
    );
  const k = "live:" + (searching ? "*" : state.category);
  let body = "";
  if (!state.connected)
    body = emptyHTML(
      "مكتبتك في انتظارك",
      "أضف بيانات اشتراكك لتظهر القنوات والأفلام هنا.",
    );
  else if (state.pending[k] && !items.length)
    body =
      '<div class="section-empty"><span class="spinner"></span> جارٍ تحميل القنوات…</div>';
  else if (state.errors[k] && !items.length)
    body = emptyHTML("تعذر تحميل المكتبة", state.errors[k]);
  else if (!items.length)
    body = emptyHTML("لا توجد نتائج", "جرّب اسمًا أو تصنيفًا آخر.");
  else
    body =
      '<div class="grid live-grid">' +
      items
        .slice(0, state.limit)
        .map((i) => card(i, "live"))
        .join("") +
      "</div>" +
      (items.length > state.limit
        ? '<button class="secondary more" id="loadMore">عرض المزيد</button>'
        : "");
  return (
    '<div class="catalog-head"><h1>البث المباشر</h1><span class="count">' +
    items.length +
    ' عنصر</span><button class="round-button" id="organizeCatalog" aria-label="إظهار وإخفاء الباقات والقنوات">' +
    icon("edit") +
    '</button><button class="round-button" id="refreshLibrary" aria-label="تحديث">' +
    icon("refresh") +
    "</button></div>" +
    sectionSearchHTML() +
    '<div class="live-shell ' +
    (state.previewUid ? "has-preview" : "") +
    '"><aside class="live-category-pane"><div class="live-special">' +
    [
      ["all", "كل القنوات"],
      ["favorites", "القنوات المفضلة"],
      ["recent", "آخر القنوات المشغّلة"],
    ]
      .map(
        ([filter, label]) =>
          '<button class="chip ' +
          (state.liveFilter === filter &&
          (filter !== "all" || state.category === "*")
            ? "active"
            : "") +
          '" data-live-filter="' +
          filter +
          '" ' +
          (filter === "all" ? 'data-category="*" ' : "") +
          'aria-pressed="' +
          (state.liveFilter === filter &&
            (filter !== "all" || state.category === "*")) +
          '">' +
          label +
          "<small data-provider>" +
          (filter === "all"
            ? count("*")
            : filter === "favorites"
              ? (all || state.favoriteChannels).filter((i) => i.favorite)
                  .length ||
                (libraryIsComplete("live") || state.favoriteChannels.length
                  ? 0
                  : "…")
              : state.history.filter((i) => i.kind === "live").length) +
          "</small></button>",
      )
      .join("") +
    '</div><div class="field category-select"><label for="categorySelect">الباقات والتصنيفات</label><select id="categorySelect">' +
    categories
      .map(
        (c) =>
          '<option data-provider value="' +
          esc(c.id) +
          '" ' +
          (c.id === state.category ? "selected" : "") +
          ">" +
          esc(c.id === "*" ? I18n.translate(c.name) : c.name) +
          "</option>",
      )
      .join("") +
    '</select></div><div class="category-rows">' +
    categories
      .filter((c) => c.id !== "*")
      .map(
        (c) =>
          '<button class="' +
          categoryChipClass(
            c.id,
            state.liveFilter === "all" && c.id === state.category,
          ) +
          '" data-category="' +
          esc(c.id) +
          '">' +
          categoryCheckHTML(c.id) +
          '<span ' +
          (c.id === "*" ? "" : "data-provider") +
          ">" +
          esc(c.name) +
          "</span>" +
          categoryLockHTML(c) +
          "<small>" +
          count(c.id) +
          "</small>" +
          "</button>",
      )
      .join("") +
    '</div></aside><section class="live-channel-pane">' +
    body +
    '</section><aside class="preview-pane"><div class="preview-slot" id="previewSlot"><span>' +
    (state.previewUid ? "جارٍ تشغيل المعاينة…" : "اختر قناة للمعاينة") +
    '</span></div><button class="secondary" id="expandPreview" ' +
    (!state.previewUid ? "disabled" : "") +
    ">ملء الشاشة</button><h2 data-provider>" +
    esc(state.previewName) +
    "</h2><p>اضغط القناة مرة أخرى أو اضغط المعاينة لملء الشاشة.</p></aside></div>" +
    categorySelectBarHTML()
  );
}
function watchEntry(item, kind) {
  return (
    state.progress.find((i) => i.kind === kind && i.uid === item.uid) ||
    state.history.find((i) => i.kind === kind && i.uid === item.uid) ||
    item
  );
}
function timeLabel(ms) {
  const total = Math.max(0, Math.floor(ms / 1000));
  return Math.floor(total / 60) + ":" + String(total % 60).padStart(2, "0");
}
function watchBar(item, kind, showPercent) {
  if (kind === "live" || item.folder) return "";
  const saved = watchEntry(item, kind),
    position = Math.max(0, Number(saved.positionMs) || 0),
    duration = Math.max(
      0,
      Number(saved.durationMs) || Number(item.durationSeconds) * 1000 || 0,
    ),
    value =
      duration > 0
        ? Math.min(1000, Math.round((position / duration) * 1000))
        : 0;
  return (
    '<div class="watch-status"><progress class="watch-progress" value="' +
    value +
    '" max="1000" aria-label="' +
    (state.language === "ar" ? "تقدم المشاهدة" : "Watch progress") +
    '"></progress><small data-provider>' +
    esc(
      position > 0
        ? timeLabel(position) + (duration ? " / " + timeLabel(duration) : "")
        : I18n.translate("لم تبدأ المشاهدة"),
    ) +
    "</small>" +
    (showPercent && duration > 0
      ? '<small class="watch-percent" data-provider>' +
        Math.round(value / 10) +
        "%</small>"
      : "") +
    "</div>"
  );
}
function episodeSeasonOf(item) {
  const n = Number(item && item.season);
  if (Number.isFinite(n) && n > 0) return n;
  const m = /^S(\d+)\s*·\s*/.exec((item && item.name) || "");
  return m ? Number(m[1]) : 0;
}
function displayName(item, kind) {
  if (kind === "series" && !item.folder && episodeSeasonOf(item))
    return item.name.replace(/^S\d+\s*·\s*/, "");
  return item.name;
}
function validRating(value) {
  const n = Number(String(value == null ? "" : value).replace(",", "."));
  return Number.isFinite(n) && n > 0 && n <= 10 ? n.toFixed(1) : "";
}
// IMDb label only when the server sent a real IMDb rating field; a generic
// (e.g. Kinopoisk) rating is shown as a plain star, never relabelled.
function ratingText(item) {
  const imdb = validRating(item && item.imdbRating);
  if (imdb) return "IMDb \u2605 " + imdb;
  const generic = validRating(item && item.rating);
  return generic ? "\u2605 " + generic : "";
}
function ratingBadge(item, kind) {
  if (kind !== "vod" && kind !== "series") return "";
  const text = ratingText(item);
  return text
    ? '<span class="rating-badge" dir="ltr">' + esc(text) + "</span>"
    : "";
}
function confirmDownload(item, kind) {
  showModal(
    "download-confirm",
    "<h2>تحميل على الموبايل</h2><p data-provider>" +
      esc((item.parent ? item.parent + " · " : "") + displayName(item, kind)) +
      '</p><p class="settings-note">سيتم التحميل في مجلد Downloads/SakanIPTV. الملفات كبيرة عادة، ويفضل استخدام الواي فاي.</p><div class="form-actions"><button class="primary" id="confirmDownload">تحميل</button><button class="secondary" id="cancelDownload">إلغاء</button></div>',
  );
  $("#confirmDownload").onclick = () => {
    closeModal();
    call("download", { kind, uid: item.uid });
    toast("بدأ التحميل…");
  };
  $("#cancelDownload").onclick = closeModal;
}
function card(item, kind) {
  const artwork = safeLogo(item.cover),
    attrs =
      ' data-history="' +
      (item.history ? "1" : "0") +
      '" data-open="' +
      esc(item.uid) +
      '" data-kind="' +
      kind +
      '" aria-label="' +
      esc(displayName(item, kind)) +
      '"';
  let art =
    kind === "live"
      ? '<span class="logo-slot">' +
        (artwork
          ? '<img class="channel-logo" src="' +
            esc(artwork) +
            '" alt="" loading="lazy" decoding="async" referrerpolicy="no-referrer">'
          : '<span class="logo-fallback" data-provider>' +
            esc((item.name || "?").slice(0, 1)) +
            "</span>") +
        "</span>"
      : '<span class="poster-art">' +
        (artwork
          ? '<img class="poster-image" src="' +
            esc(artwork) +
            '" alt="" loading="lazy" decoding="async" referrerpolicy="no-referrer">'
          : '<span class="poster-fallback">' +
            icon(item.folder ? "series" : "film") +
            "</span>") +
        "</span>";
  return (
    '<article class="text-card ' +
    (kind === "live"
      ? "channel" + (item.uid === state.previewUid ? " selected-channel" : "")
      : "poster" +
        (artwork ? " has-artwork" : "") +
        (kind === "series" && !item.folder ? " episode-card" : "")) +
    '"><button class="open-card"' +
    attrs +
    ">" +
    art +
    (kind === "live"
      ? '<span class="channel-description"><span class="content-name" data-provider>' +
        esc(displayName(item, kind)) +
        "</span><small>" +
        I18n.translate("دليل البرامج") +
        "</small></span>"
      : '<span class="content-name" data-provider>' +
        esc(displayName(item, kind)) +
        "</span>" +
        (kind === "series" && !item.folder && item.plot
          ? '<span class="episode-synopsis" data-provider>' +
            esc(item.plot) +
            "</span>"
          : "")) +
    "</button>" +
    ratingBadge(item, kind) +
    (state.deviceMode === "mobile" &&
    (kind === "vod" || kind === "series") &&
    !item.folder
      ? '<button type="button" class="card-download" data-download="' +
        esc(item.uid) +
        '" data-kind="' +
        kind +
        '" aria-label="تحميل">' +
        icon("download") +
        "</button>"
      : "") +
    (kind === "vod" || kind === "series"
      ? '<span class="card-tools"><button type="button" class="card-info" data-details="' +
        esc(item.uid) +
        '" data-kind="' +
        kind +
        '" aria-label="التعريف">' +
        icon("info") +
        "</button></span>"
      : "") +
    watchBar(item, kind) +
    "</article>"
  );
}
function sectionName(kind) {
  return { live: "البث المباشر", series: "المسلسلات", vod: "الأفلام" }[kind];
}
function subscriptionHTML() {
  let value = "غير متاح من المزوّد";
  if (!state.connected) value = "أضف حسابك أولًا";
  else if (state.expiry.status === "unlimited") value = "غير محدد المدة";
  else if (
    state.expiry.status === "dated" &&
    Number.isFinite(Number(state.expiry.at)) &&
    Number(state.expiry.at) > 0
  )
    value = expiryLabel();
  return (
    '<div class="subscription-line"><span>انتهاء الاشتراك</span><strong data-provider>' +
    esc(I18n.translate(value)) +
    "</strong></div>"
  );
}
function homeRecents() {
  const seen = new Set(),
    items = [];
  const sorted = [...(state.history || [])].sort(
    (a, b) => (Number(b.watchedAt) || 0) - (Number(a.watchedAt) || 0),
  );
  for (const item of sorted) {
    if (!item || !["live", "vod", "series"].includes(item.kind)) continue;
    if (!item.uid || !item.name || item.folder) continue;
    const key = item.kind + ":" + item.uid;
    if (seen.has(key)) continue;
    seen.add(key);
    items.push(item);
    if (items.length >= 15) break;
  }
  return items;
}
function recentBadge(kind) {
  return { live: "قناة", vod: "فيلم", series: "حلقة" }[kind] || "";
}
function recentCard(item) {
  const kind = item.kind,
    artwork = safeLogo(item.cover) || safeLogo(item.parentCover),
    fallbackArtwork =
      safeLogo(item.parentCover) && safeLogo(item.parentCover) !== artwork
        ? safeLogo(item.parentCover)
        : "",
    saved = watchEntry(item, kind),
    position = Math.max(0, Number(saved.positionMs) || 0),
    duration = Math.max(
      0,
      Number(saved.durationMs) || Number(item.durationSeconds) * 1000 || 0,
    ),
    remaining =
      kind !== "live" && saved.resumable && duration > position
        ? '<small class="recent-remaining">' +
          I18n.translate("المتبقي") +
          " " +
          timeLabel(duration - position) +
          "</small>"
        : "";
  const art =
    '<span class="recent-art">' +
    (artwork
      ? '<img class="recent-image" src="' +
        esc(artwork) +
        '"' +
        (fallbackArtwork
          ? ' data-fallback-src="' + esc(fallbackArtwork) + '"'
          : "") +
        ' data-fallback-title="' +
        esc(item.parent || item.name || "") +
        '" alt="" loading="lazy" decoding="async" referrerpolicy="no-referrer">'
      : kind === "live"
        ? '<span class="logo-fallback" data-provider>' +
          esc((item.name || "?").slice(0, 1)) +
          "</span>"
        : '<span class="poster-fallback">' +
          icon(kind === "series" ? "series" : "film") +
          "</span>") +
    '<span class="recent-badge">' +
    recentBadge(kind) +
    "</span></span>";
  return (
    '<article class="text-card recent-card recent-' +
    kind +
    '"><button class="open-card" data-history="1" data-open="' +
    esc(item.uid) +
    '" data-kind="' +
    kind +
    '" aria-label="' +
    esc(item.name) +
    '">' +
    art +
    '<span class="content-name" data-provider>' +
    esc(item.name) +
    "</span>" +
    (item.parent
      ? '<small class="recent-parent" data-provider>' +
        esc(item.parent) +
        "</small>"
      : "") +
    "</button>" +
    watchBar(item, kind, true) +
    remaining +
    "</article>"
  );
}
function homeRecentsHTML() {
  const items = homeRecents();
  return (
    '<section class="home-recents" aria-label="آخر المشاهدات"><div class="home-recents-head"><h2 class="home-recents-title">' +
    icon("play") +
    "<span>آخر المشاهدات</span></h2>" +
    '<div class="home-pills"><button class="home-pill" data-dashboard-action="favorites">' +
    icon("heart") +
    "<span>المفضلة</span></button>" +
    '<button class="home-pill" data-dashboard-action="recent">' +
    icon("clock") +
    "<span>آخر المشاهدات</span></button></div></div>" +
    (items.length
      ? '<div class="home-recents-row">' +
        items.map(recentCard).join("") +
        "</div>"
      : '<p class="home-recents-empty">لا توجد مشاهدات أخيرة بعد</p>') +
    "</section>"
  );
}
function formatClockTime(when, ar) {
  const hours = when.getHours();
  const hour12 = hours % 12 === 0 ? 12 : hours % 12;
  const suffix = ar ? (hours < 12 ? "ص" : "م") : hours < 12 ? "AM" : "PM";
  return hour12 + ":" + String(when.getMinutes()).padStart(2, "0") + " " + suffix;
}
function lastRefreshLabel(kind) {
  const at = Number(state.lastRefresh[kind]) || 0,
    ar = state.language === "ar";
  if (!at) return ar ? "لم يتم التحديث بعد" : "Not updated yet";
  const when = new Date(at),
    now = new Date(),
    day = (d) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime(),
    days = Math.round((day(now) - day(when)) / 86400000),
    time = formatClockTime(when, ar),
    date =
      days === 0
        ? ar
          ? "اليوم"
          : "today"
        : days === 1
          ? ar
            ? "أمس"
            : "yesterday"
          : when.toLocaleDateString(ar ? "ar" : "en-GB", {
              day: "numeric",
              month: "short",
              ...(when.getFullYear() !== now.getFullYear() ? { year: "numeric" } : {}),
            });
  return (ar ? "آخر تحديث: " : "Last updated: ") + date + " " + time;
}
function homeTileHTML(kind) {
  const pending = !!state.refreshing[kind],
    unsupported =
      kind === "series" && state.connected && state.connected.mode === "M3U",
    ar = state.language === "ar",
    sub = ar
      ? { live: "Live TV", vod: "Movies", series: "Series" }[kind]
      : { live: "البث المباشر", vod: "الأفلام", series: "المسلسلات" }[kind];
  return (
    '<section class="home-section tile-wrap-' +
    kind +
    '"><button class="home-tile tile-' +
    kind +
    '" data-section="' +
    kind +
    '"><span class="home-symbol" aria-hidden="true">' +
    icon(kind === "live" ? "tv" : kind === "vod" ? "clapper" : "popcorn") +
    '</span><span class="home-title">' +
    sectionName(kind) +
    '</span><span class="home-subtitle" data-provider>' +
    sub +
    '</span></button><button class="section-refresh" data-refresh-kind="' +
    kind +
    '" aria-label="' +
    (ar ? "تحديث المحتوى" : "Refresh content") +
    '" title="' +
    (ar ? "تحديث المحتوى" : "Refresh content") +
    '" ' +
    (pending || unsupported ? "disabled" : "") +
    ">" +
    icon("refresh") +
    "<span>" +
    (pending ? "جارٍ التحديث…" : "تحديث المحتوى") +
    '</span></button><small class="refresh-state" role="status" data-refresh-state="' +
    kind +
    '" data-provider>' +
    (state.refreshError[kind]
      ? esc(state.refreshError[kind])
      : unsupported
        ? "المسلسلات غير متاحة لقوائم M3U حاليًا"
        : esc(lastRefreshLabel(kind))) +
    "</small></section>"
  );
}
function homeActionTileHTML(action, iconName, label, subAr, subEn, cls) {
  const ar = state.language === "ar";
  return (
    '<button class="home-tile home-action-tile ' +
    cls +
    '" data-dashboard-action="' +
    action +
    '"><span class="home-symbol" aria-hidden="true">' +
    icon(iconName) +
    '</span><span class="home-title">' +
    label +
    '</span><span class="home-subtitle" data-provider>' +
    (ar ? subEn : subAr) +
    "</span></button>"
  );
}
function homeHTML() {
  let html =
    '<section class="home-clock" aria-label="' +
    (state.language === "ar" ? "التاريخ والوقت" : "Date and time") +
    '"><time id="homeTime" data-provider></time><time id="homeDate" data-provider></time></section><div class="home-menu" aria-label="' +
    (state.language === "ar" ? "الأقسام" : "Sections") +
    '">' +
    homeTileHTML("live") +
    '<div class="home-grid">' +
    homeTileHTML("vod") +
    homeTileHTML("series") +
    homeActionTileHTML("settings", "settings", "الإعدادات", "الإعدادات", "Settings", "tile-settings") +
    homeActionTileHTML("guide", "calendar", "دليل البرامج", "دليل البرامج", "Programme Guide", "tile-guide") +
    homeActionTileHTML("accounts", "swap", "حساباتي", "الحسابات", "Accounts", "tile-accounts") +
    homeActionTileHTML("refresh", "refresh", "تحديث المحتوى", "تحديث المحتوى", "Refresh", "tile-refresh-all") +
    "</div></div>" +
    homeRecentsHTML() +
    '<footer class="dashboard-footer">' +
    subscriptionHTML() +
    '<span class="logged-user"><span>الحساب المتصل</span><strong data-provider>' +
    esc(state.connected?.name || "") +
    "</strong></span></footer>";
  return html;
}
function refreshAllContent() {
  if (!state.connected) {
    toast("أضف حسابك أولًا");
    return;
  }
  // Header refresh icon: refresh every section's content in place.
  // It must not open accounts — that is the profile pill's job.
  for (const kind of ["live", "vod", "series"]) {
    if (kind === "series" && state.connected.mode === "M3U") continue;
    state.refreshing[kind] = true;
    state.refreshError[kind] = "";
    requestLibrary(kind, "*", true);
  }
  toast("جارٍ التحديث…");
  render();
}
function refreshSection(kind) {
  if (!state.connected) {
    showAccounts();
    return;
  }
  if (kind === "series" && state.connected.mode === "M3U") {
    toast("المسلسلات غير متاحة لقوائم M3U حاليًا");
    return;
  }
  state.refreshing[kind] = true;
  state.refreshError[kind] = "";
  requestLibrary(kind, "*", true);
  render();
}
function emptyHTML(title, message) {
  return (
    '<div class="empty-full">' +
    icon("tv") +
    "<h2>" +
    esc(title) +
    "</h2><p>" +
    esc(message) +
    "</p>" +
    (!state.connected
      ? '<button class="primary" id="startAccount">إضافة حساب</button>'
      : "") +
    "</div>"
  );
}
function sectionSearchHTML() {
  const labels = {
      live: "ابحث في جميع القنوات...",
      vod: "ابحث في الأفلام...",
      series: "ابحث في المسلسلات...",
      episodes:
        state.episodeSeasonsCount > 1
          ? "ابحث في حلقات هذا الموسم..."
          : "ابحث في الحلقات...",
    },
    label = labels[state.page] || "ابحث بالاسم...";
  return (
    '<div id="sectionSearchRegion" class="searchbox section-search ' +
    (state.searchOpen ? "" : "hidden") +
    '" role="search">' +
    icon("search") +
    '<input id="sectionSearch" type="search" aria-label="' +
    esc(I18n.translate(label)) +
    '" placeholder="' +
    esc(I18n.translate(label)) +
    '" value="' +
    esc(state.query) +
    '"></div>'
  );
}
function sectionItems(kind) {
  if (state.query.trim()) return library(kind) || [];
  if (state.liveFilter === "recent")
    return state.history
      .filter((i) => i.kind === kind)
      .map((i) => Object.assign({}, i, { history: true }));
  if (state.liveFilter === "favorites") {
    const items = new Map();
    for (const i of [
      ...(state.favoriteItems[kind] || []),
      ...(library(kind) || []),
      ...(kind === "series" ? state.episodes || [] : []),
    ]) {
      if (i.favorite) items.set(i.uid, i);
      else items.delete(i.uid);
    }
    return [...items.values()];
  }
  return library(kind, state.category) || [];
}
function seriesOverviewHTML() {
  const item = state.episodeSeries;
  if (!item) return "";
  const meta = [
    item.year,
    ratingText(item),
    item.genre,
    item.duration,
  ]
    .filter(Boolean)
    .join(" · ");
  const plot = (item.plot || "").trim(),
    long = plot.length > 220,
    expanded = state.episodeOverviewExpanded;
  const people = [
    item.director
      ? 'المخرج: <span data-provider>' + esc(item.director) + "</span>"
      : "",
    item.cast ? 'الممثلون: <span data-provider>' + esc(item.cast) + "</span>" : "",
  ]
    .filter(Boolean)
    .join(" · ");
  return (
    '<section class="series-overview" aria-label="نبذة المسلسل">' +
    (safeLogo(item.cover)
      ? '<img class="series-overview-poster" src="' +
        esc(safeLogo(item.cover)) +
        '" alt="" referrerpolicy="no-referrer">'
      : "") +
    '<div class="series-overview-body">' +
    (meta
      ? '<p class="series-overview-meta" data-provider>' + esc(meta) + "</p>"
      : "") +
    (plot
      ? '<p class="series-overview-plot' +
        (long && !expanded ? " clamped" : "") +
        '" data-provider>' +
        esc(plot) +
        "</p>" +
        (long
          ? '<button type="button" class="quiet overview-toggle" id="overviewToggle" aria-expanded="' +
            expanded +
            '">' +
            (expanded ? "عرض أقل" : "عرض المزيد") +
            "</button>"
          : "")
      : '<p class="series-overview-plot muted">لا يوجد تعريف متاح من السيرفر.</p>') +
    (people ? '<p class="series-overview-people">' + people + "</p>" : "") +
    "</div></section>"
  );
}
function catalogHTML() {
  if (state.page === "live") return liveBrowserHTML();
  const page = state.page,
    episodes = page === "episodes",
    recent = state.liveFilter === "recent",
    fav = state.liveFilter === "favorites";
  let items = episodes ? state.episodes || [] : sectionItems(page);
  if (
    !state.query.trim() &&
    !episodes &&
    state.category !== "*" &&
    (recent || fav)
  )
    items = items.filter((i) => i.category === state.category);
  // Season picker: group episodes by their season number when available.
  let seasons = [];
  if (episodes) {
    seasons = [...new Set(items.map(episodeSeasonOf).filter((n) => n > 0))].sort(
      (a, b) => a - b,
    );
    state.episodeSeasons = seasons;
    state.episodeSeasonCounts = {};
    for (const i of items) {
      const n = episodeSeasonOf(i);
      if (n > 0) state.episodeSeasonCounts[n] = (state.episodeSeasonCounts[n] || 0) + 1;
    }
    if (seasons.length > 1) {
      if (!seasons.includes(state.episodeSeason)) {
        const last = [...state.history]
          .sort((a, b) => (Number(b.watchedAt) || 0) - (Number(a.watchedAt) || 0))
          .find(
            (i) =>
              i.kind === "series" &&
              ((state.episodeParentId && i.parentId === state.episodeParentId) ||
                i.parent === state.episodeTitle) &&
              seasons.includes(episodeSeasonOf(i)),
          );
        state.episodeSeason = last ? episodeSeasonOf(last) : seasons[0];
      }
      items = items.filter((i) => episodeSeasonOf(i) === state.episodeSeason);
    } else {
      state.episodeSeason = seasons[0] || null;
    }
  }
  state.episodeSeasonsCount = seasons.length;
  const query = state.query.trim().toLocaleLowerCase();
  if (query)
    items = items.filter(
      (i) =>
        i.name.toLocaleLowerCase().includes(query) ||
        displayName(i, "series").toLocaleLowerCase().includes(query),
    );
  let html =
    '<div class="catalog-head">' +
    (episodes
      ? '<button class="round-button" id="backSeries" aria-label="رجوع">' +
        icon("back") +
        "</button>"
      : "") +
    "<h1 " +
    (episodes ? "data-provider" : "") +
    ">" +
    esc(
      episodes
        ? state.episodeTitle
        : { vod: "الأفلام", series: "المسلسلات" }[page] || "",
    ) +
    '</h1><span class="count">' +
    items.length +
    " " +
    (episodes ? "حلقة" : "عنصر") +
    "</span>" +
    (!episodes
      ? '<button class="round-button" id="organizeCatalog" aria-label="إظهار وإخفاء الباقات والقنوات">' +
        icon("edit") +
        '</button><button class="round-button" id="refreshLibrary" aria-label="تحديث">' +
        icon("refresh") +
        "</button>"
      : "") +
    (recent && !episodes
      ? '<button class="round-button" id="clearHistory" aria-label="مسح السجل">' +
        icon("trash") +
        "</button>"
      : "") +
    "</div>";
  if (!episodes)
    html +=
      '<div class="live-filters section-filters">' +
      [
        ["all", "الكل"],
        ["favorites", "المفضلة"],
        ["recent", "آخر مشاهدة"],
      ]
        .map(
          ([value, label]) =>
            '<button class="chip ' +
            (state.liveFilter === value ? "active" : "") +
            '" data-section-filter="' +
            value +
            '" aria-pressed="' +
            (state.liveFilter === value) +
            '">' +
            label +
            "</button>",
        )
        .join("") +
      "</div>";
  html += sectionSearchHTML();
  if (episodes && seasons.length > 1) {
    const ar = state.language === "ar";
    html +=
      '<div class="season-picker"><button type="button" class="season-dropdown" id="seasonDropdown" aria-haspopup="dialog" aria-label="' +
      (ar ? "اختر الموسم" : "Choose a season") +
      '"><span class="season-dropdown-label">' +
      (ar ? "الموسم " : "Season ") +
      state.episodeSeason +
      '</span><span class="season-dropdown-total">' +
      (ar ? "من " + seasons.length + " مواسم" : "of " + seasons.length + " seasons") +
      '</span><span class="season-chevron" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="m5 9 7 7 7-7"/></svg></span></button></div>';
  }
  if (episodes) html += seriesOverviewHTML();
  if (!episodes) {
    const categories = state.categories[page] || [
        { id: "*", name: "كل التصنيفات" },
      ],
      count = categoryCounter(page);
    html +=
      '<div class="category-select field"><label for="categorySelect">الباقات والتصنيفات</label><select id="categorySelect">' +
      categories
        .map(
          (c) =>
            '<option data-provider value="' +
            esc(c.id) +
            '" ' +
            (c.id === state.category ? "selected" : "") +
            ">" +
            esc(c.id === "*" ? I18n.translate(c.name) : c.name) +
            " (" +
            count(c.id) +
            ")" +
            "</option>",
        )
        .join("") +
      '</select></div><div class="categories">' +
      categories
        .filter((c) => c.id !== "*")
        .map(
          (c) =>
            '<button class="' +
            categoryChipClass(c.id, c.id === state.category) +
            '" data-category="' +
            esc(c.id) +
            '">' +
            categoryCheckHTML(c.id) +
            '<span ' +
            (c.id === "*" ? "" : "data-provider") +
            ">" +
            esc(c.name) +
            "</span>" +
            categoryLockHTML(c) +
            "<small>" +
            count(c.id) +
            "</small>" +
            "</button>",
        )
        .join("") +
      "</div>";
  }
  const k = page + ":" + (state.query.trim() ? "*" : state.category);
  if (state.pending[k] && !items.length && !recent)
    return (
      html +
      '<div class="section-empty"><span class="spinner"></span> جارٍ تحميل المحتوى…</div>'
    );
  if (state.errors[k] && !items.length && !recent)
    return (
      html +
      emptyHTML("تعذر تحميل المكتبة", state.errors[k]) +
      '<button class="primary more" id="refreshLibrary">إعادة المحاولة</button>'
    );
  if (!items.length)
    return (
      html +
      emptyHTML(
        fav
          ? "لم تضف مفضلة بعد"
          : recent
            ? "لا توجد مشاهدات بعد"
            : "لا توجد نتائج",
        fav
          ? "أضف عناصر من هذا القسم إلى المفضلة."
          : recent
            ? "ستظهر مشاهدات هذا القسم هنا."
            : "جرّب اسمًا أو تصنيفًا آخر.",
      )
    );
  html +=
    '<div class="grid poster-grid">' +
    items
      .slice(0, state.limit)
      .map((i) => card(i, i.kind || (episodes ? "series" : page)))
      .join("") +
    "</div>";
  if (items.length > state.limit)
    html += '<button class="secondary more" id="loadMore">عرض المزيد</button>';
  return html + categorySelectBarHTML();
}
function layoutCatalog() {
  if (!["vod", "series"].includes(state.page)) return;
  const categories = $("#content .categories");
  if (!categories) return;
  const layout = document.createElement("div");
  layout.className = "catalog-layout";
  categories.before(layout);
  layout.appendChild(categories);
  const filters = $("#content .section-filters");
  if (filters) categories.prepend(filters);
  const sideHead = document.createElement("div");
  sideHead.className = "category-panel-header";
  sideHead.innerHTML =
    '<span class="side-brand"><img class="brand-logo" src="brand.png" alt=""><span>SAKAN<small>IPTV PLAYER</small></span></span><button id="catalogHome" aria-label="' +
    I18n.translate("رجوع") +
    '">×</button>';
  categories.prepend(sideHead);
  const results = document.createElement("section");
  results.className = "catalog-results";
  while (layout.nextSibling) results.appendChild(layout.nextSibling);
  layout.appendChild(results);
}
function configureReferenceLayout() {
  const h = $("#content .catalog-head h1");
  if (h && ["vod", "series"].includes(state.page)) {
    const category = (state.categories[state.page] || []).find(
      (c) => c.id === state.category,
    );
    h.textContent =
      category && category.id !== "*" ? category.name : I18n.translate("الكل");
    h.toggleAttribute("data-provider", !!category && category.id !== "*");
  }
  $("#catalogHome") && ($("#catalogHome").onclick = () => openPage("home"));
}
function showCatalogMenu() {
  showModal(
    "catalog-menu",
    '<h2>خيارات العرض</h2><div class="catalog-menu-options"><button class="secondary" id="catalogRefresh">' +
      icon("refresh") +
      'تحديث المحتوى</button><button class="secondary" id="catalogArrange">' +
      icon("edit") +
      "إظهار وإخفاء الباقات والقنوات</button></div>",
  );
  $("#catalogRefresh").onclick = () => {
    closeModal();
    requestLibrary(state.page, state.category, true);
    render();
  };
  $("#catalogArrange").onclick = () => call("organize", { kind: state.page });
}
function focusIdentity(node) {
  if (!node || !node.matches || !node.matches("button,input,select"))
    return null;
  if (node.id) return { id: node.id };
  for (const attr of [
    "data-open",
    "data-favorite",
    "data-details",
    "data-category",
    "data-live-filter",
    "data-section-filter",
    "data-section",
    "data-dashboard-action",
    "data-refresh-kind",
    "data-bulk-action",
    "data-page",
    "data-season",
  ])
    if (node.hasAttribute(attr))
      return {
        attr,
        value: node.getAttribute(attr),
        kind: node.dataset.kind || "",
      };
  return null;
}
let lastFocusIdentity = null;
document.addEventListener("focusin", (e) => {
  const identity = focusIdentity(e.target);
  if (identity) lastFocusIdentity = identity;
});
function focusTarget(identity) {
  if (!identity) return null;
  if (identity.id) return document.getElementById(identity.id);
  return [...document.querySelectorAll("[" + identity.attr + "]")].find(
    (e) =>
      e.getAttribute(identity.attr) === identity.value &&
      (!identity.kind || e.dataset.kind === identity.kind),
  );
}
function restorePlaybackFocus() {
  if (state.modal || !state.connected) return;
  const saved = state.playbackFocus;
  if (saved && saved.page === state.page) {
    const target = [...document.querySelectorAll("[data-open]")].find(
      (e) => e.dataset.open === saved.uid && e.dataset.kind === saved.kind,
    );
    if (target) {
      target.focus({ preventScroll: true });
      return;
    }
  }
  const current = document.activeElement;
  if (current && current !== document.body && document.body.contains(current))
    return;
  const target =
    document.querySelector("#content [data-open]") ||
    document.querySelector("#content button") ||
    document.querySelector(".nav.active");
  target?.focus({ preventScroll: true });
}
function showStartup() {
  showModal(
    "startup",
    '<div class="startup-status"><span class="spinner"></span><h2>' +
      (state.nativeReady ? "جارٍ الدخول إلى حسابك…" : "جارٍ فتح التطبيق…") +
      "</h2><p>يتم استعادة آخر حساب تم الدخول إليه بنجاح.</p></div>",
  );
}
function connectAccount(key) {
  state.lastLoginKey = key;
  state.connecting = true;
  state.startupPending = true;
  state.connected = null;
  setConnected();
  render();
  call("connect", { key });
}
function showConnectionFailure(d) {
  state.startupPending = false;
  const multiple = (state.accounts || []).length >= 2;
  showModal(
    "connection-error",
    '<h2>تعذر تسجيل الدخول</h2><p class="login-failure" role="alert">' +
      esc(d.message || "راجع رابط السيرفر وبيانات الدخول.") +
      '</p><div class="form-actions"><button class="primary" id="retryLogin">إعادة المحاولة</button>' +
      (multiple
        ? '<button class="secondary" id="chooseAccount">اختيار سيرفر آخر</button>'
        : "") +
      '<button class="secondary" id="editLogin">تعديل البيانات</button><button class="secondary" id="addAccount">إضافة حساب جديد</button></div>',
  );
  $("#retryLogin").onclick = () => connectAccount(state.lastLoginKey);
  $("#editLogin").onclick = () => call("edit", { key: state.lastLoginKey });
  if (multiple) $("#chooseAccount").onclick = showAccounts;
  $("#addAccount").onclick = showAccounts;
}
function installSearchToggle() {
  const head = $("#content .catalog-head"),
    region = $("#sectionSearchRegion");
  if (!head || !region) return;
  const toggle = document.createElement("button");
  toggle.id = "toggleSectionSearch";
  toggle.className =
    "round-button search-toggle" + (state.query ? " has-query" : "");
  toggle.setAttribute("aria-label", I18n.translate("البحث"));
  toggle.setAttribute("aria-controls", "sectionSearchRegion");
  toggle.setAttribute("aria-expanded", String(state.searchOpen));
  toggle.innerHTML = icon("search");
  head.appendChild(toggle);
  head.appendChild(region);
  const menu = $("#organizeCatalog");
  if (menu) {
    menu.textContent = "⋮";
    menu.classList.add("catalog-more");
    head.appendChild(menu);
  }
  toggle.onclick = () => {
    state.pendingCategoryFocus = null;
    state.searchOpen = !state.searchOpen;
    render();
    if (state.searchOpen) $("#sectionSearch")?.focus();
    else $("#toggleSectionSearch")?.focus();
  };
}
function showDeviceChoice() {
  showModal(
    "device-mode",
    '<div class="device-heading"><div class="eyebrow">مرحبًا بك في Sakan IPTV</div><h2>اختر نوع الجهاز</h2><p>اختر طريقة العرض المناسبة لجهازك.</p></div><div class="device-options"><button class="device-option" data-device-mode="mobile">' +
      icon("phone") +
      '<strong>موبايل</strong><span>واجهة لمس بالعرض</span></button><button class="device-option" data-device-mode="tv">' +
      icon("tv") +
      '<strong>شاشة</strong><span>واجهة مناسبة للريموت</span></button></div><p class="device-note">يمكنك تغيير نوع الجهاز لاحقًا من الإعدادات.</p>',
  );
  document
    .querySelectorAll("[data-device-mode]")
    .forEach(
      (b) =>
        (b.onclick = () => call("deviceMode", { mode: b.dataset.deviceMode })),
    );
}
function render() {
  const refreshButton = $("#refreshButton");
  if (refreshButton)
    refreshButton.classList.toggle(
      "spinning",
      Object.values(state.refreshing || {}).some(Boolean),
    );
  document.body.dataset.device = state.deviceMode || "setup";
  document.body.classList.toggle(
    "choosing-device",
    state.nativeReady && !state.deviceMode,
  );
  document
    .querySelector(".app")
    .classList.toggle(
      "hidden",
      !state.connected || !state.deviceMode || state.startupPending,
    );
  document.body.classList.toggle(
    "onboarding",
    !state.connected || !state.deviceMode || state.startupPending,
  );
  if (!state.nativeReady || state.startupPending) {
    $("#content").innerHTML = "";
    showStartup();
    return;
  }
  if (!state.deviceMode) {
    $("#content").innerHTML = "";
    showDeviceChoice();
    return;
  }
  if (!state.connected) {
    $("#content").innerHTML = "";
    if (!state.modal) showAccounts();
    I18n.apply();
    return;
  }
  const keep = $("#main").scrollTop,
    channelScroll = $(".live-channel-pane")?.scrollTop || 0,
    categoryScroll = $(".live-category-pane")?.scrollTop || 0,
    catalogScroll =
      state.renderedPage === state.page
        ? $(".catalog-results")?.scrollTop || 0
        : 0,
    // The vod/series category sidebar is rebuilt on every render; without
    // preserving its scroll, background catalogue appends/count updates
    // yanked it back to the top while the user was scrolling it.
    sidebarScroll =
      state.renderedPage === state.page
        ? $("#content .categories")?.scrollTop || 0
        : 0,
    recentsScroll = $(".home-recents-row")?.scrollLeft || 0,
    active = document.activeElement,
    inside = $("#content").contains(active),
    identity = focusIdentity(active),
    focusIndex = inside
      ? [...$("#content").querySelectorAll("button,input,select")].indexOf(active)
      : -1,
    selection =
      active && active.tagName === "INPUT"
        ? { start: active.selectionStart, end: active.selectionEnd }
        : null;
  document
    .querySelectorAll(".nav[data-page]")
    .forEach((b) =>
      b.classList.toggle(
        "active",
        b.dataset.page === (state.page === "episodes" ? "series" : state.page),
      ),
    );
  document.body.classList.toggle("home-page", state.page === "home");
  document.body.classList.toggle("episode-page", state.page === "episodes");
  document.body.classList.toggle("catalog-page", state.page !== "home");
  document.body.classList.toggle("live-page", state.page === "live");
  document.body.classList.toggle(
    "poster-page",
    ["vod", "series"].includes(state.page),
  );
  document.body.classList.toggle("searching", state.searchOpen);
  $("#content").innerHTML = state.page === "home" ? homeHTML() : catalogHTML();
  $("#main").scrollTop = keep;
  if ($(".live-channel-pane"))
    $(".live-channel-pane").scrollTop = channelScroll;
  if ($(".live-category-pane"))
    $(".live-category-pane").scrollTop = categoryScroll;
  wireContent();
  if ($(".catalog-results")) $(".catalog-results").scrollTop = catalogScroll;
  if ($("#content .categories"))
    $("#content .categories").scrollTop = sidebarScroll;
  if ($(".home-recents-row")) $(".home-recents-row").scrollLeft = recentsScroll;
  I18n.apply();
  if (inside && !state.modal) {
    const target = focusTarget(identity);
    if (target) {
      target.focus({ preventScroll: true });
      if (selection && target.tagName === "INPUT")
        try {
          target.setSelectionRange(selection.start, selection.end);
        } catch (e) {}
    } else if (focusIndex >= 0) {
      const items = [...$("#content").querySelectorAll("button,input,select")];
      const near = items[Math.min(focusIndex, items.length - 1)];
      if (near) near.focus({ preventScroll: true });
      else restorePlaybackFocus();
    } else restorePlaybackFocus();
  }
  if (
    state.modal === "seasons" &&
    state.page === "episodes" &&
    seasonPickerSignature() !== state.seasonPickerSig
  )
    showSeasonPicker(true);
  if (!applyPendingItemFocus()) applyPendingCategoryFocus();
  state.renderedPage = state.page;
  clock();
  reportPreviewBounds();
}
function selectCategory(category) {
  state.pendingCategoryFocus = null;
  if (state.page === "live") state.liveFilter = "all";
  if (state.parentalEnabled && !state.parentalUnlocked) {
    call("unlockCategory", { kind: state.page, category });
    return;
  }
  state.category = category;
  state.limit = 72;
  if (!library(state.page, category)) requestLibrary(state.page, category);
  render();
}
function itemOptions(kind, uid) {
  call("itemOptions", { kind, uid });
}
function wireContent() {
  layoutCatalog();
  installSearchToggle();
  configureReferenceLayout();
  document.querySelectorAll("[data-dashboard-action]").forEach(
    (b) =>
      (b.onclick = () => {
        const action = b.dataset.dashboardAction;
        if (action === "settings") showSettings();
        else if (action === "accounts") showAccounts();
        else if (action === "refresh") refreshAllContent();
        else if (action === "favorites") {
          if (!state.connected) {
            showAccounts();
            return;
          }
          openPage("live");
          state.liveFilter = "favorites";
          state.category = "*";
          render();
        } else if (action === "recent") {
          const first = document.querySelector(".home-recents-row .open-card");
          if (first) {
            first.focus();
            first.scrollIntoView({ block: "nearest", inline: "start" });
          } else toast("لا توجد مشاهدات أخيرة بعد");
        } else {
          openPage("live");
          toast("اختر قناة لعرض دليل البرامج من خياراتها.");
        }
      }),
  );
  document.querySelectorAll("[data-section-filter]").forEach(
    (b) =>
      (b.onclick = () => {
        state.liveFilter = b.dataset.sectionFilter;
        state.category = "*";
        state.limit = 72;
        render();
      }),
  );
  $("#expandPreview") &&
    ($("#expandPreview").onclick = () => call("expandPreview"));
  document
    .querySelectorAll("[data-refresh-kind]")
    .forEach((b) => (b.onclick = () => refreshSection(b.dataset.refreshKind)));
  document.querySelectorAll("[data-live-filter]").forEach(
    (b) =>
      (b.onclick = () => {
        state.liveFilter = b.dataset.liveFilter;
        state.category = "*";
        state.limit = 72;
        if (!library("live")) requestLibrary("live");
        render();
      }),
  );
  $("#categorySelect") &&
    ($("#categorySelect").onchange = (e) => selectCategory(e.target.value));
  document.querySelectorAll("[data-section]").forEach(
    (b) =>
      (b.onclick = () => {
        if (!state.connected) {
          showAccounts();
          return;
        }
        openPage(b.dataset.section);
      }),
  );
  $("#seasonDropdown") &&
    ($("#seasonDropdown").onclick = () => showSeasonPicker());
  $("#overviewToggle") &&
    ($("#overviewToggle").onclick = () => {
      state.episodeOverviewExpanded = !state.episodeOverviewExpanded;
      render();
      $("#overviewToggle")?.focus({ preventScroll: true });
    });
  $("#organizeCatalog") && ($("#organizeCatalog").onclick = showCatalogMenu);
  document
    .querySelectorAll("[data-guide]")
    .forEach(
      (b) => (b.onclick = () => call("guide", { uid: b.dataset.guide })),
    );
  document.querySelectorAll("[data-download]").forEach(
    (b) =>
      (b.onclick = (e) => {
        e.stopPropagation();
        const item = findItem(b.dataset.kind, b.dataset.download);
        if (item) confirmDownload(item, b.dataset.kind);
      }),
  );
  document.querySelectorAll("[data-details]").forEach(
    (b) =>
      (b.onclick = () => {
        const item = findItem(b.dataset.kind, b.dataset.details);
        if (item) showDetails(item, b.dataset.kind);
      }),
  );
  $("#clearHistory") &&
    ($("#clearHistory").onclick = () => {
      showModal(
        "clear-history",
        '<h2>مسح سجل المشاهدة؟</h2><p>سيتم مسح السجل ونقاط الاستكمال لهذا القسم فقط.</p><div class="form-actions"><button class="primary" id="confirmClearHistory">مسح السجل</button><button class="secondary" id="cancelClearHistory">رجوع</button></div>',
      );
      $("#confirmClearHistory").onclick = () => {
        call("clearHistory", { kind: state.page });
        closeModal();
      };
      $("#cancelClearHistory").onclick = closeModal;
    });
  document
    .querySelectorAll("#startAccount")
    .forEach((b) => (b.onclick = () => showAccounts()));
  document
    .querySelectorAll("[data-all]")
    .forEach((b) => (b.onclick = () => openPage(b.dataset.all)));
  document.querySelectorAll("[data-open]").forEach((b) => {
    b.onclick = () => {
      const i = findItem(b.dataset.kind, b.dataset.open);
      if (i) {
        state.playbackFocus = {
          page: state.page,
          kind: b.dataset.kind,
          uid: b.dataset.open,
        };
        if (b.dataset.kind === "live" && state.page === "live") {
          selectLive(i);
        } else if (b.dataset.history === "1") {
          loading("جارٍ تجهيز الفيديو…");
          call("historyPlay", { kind: b.dataset.kind, uid: b.dataset.open });
        } else openItem(i, b.dataset.kind);
      }
    };
    attachLongPress(b, () => {
      if (b.dataset.kind === "live")
        itemOptions(b.dataset.kind, b.dataset.open);
      else {
        const item = findItem(b.dataset.kind, b.dataset.open);
        if (item) showDetails(item, b.dataset.kind);
      }
    });
  });
  document
    .querySelectorAll("[data-favorite]")
    .forEach(
      (b) =>
        (b.onclick = () => toggleFavorite(b.dataset.kind, b.dataset.favorite)),
    );
  document.querySelectorAll("[data-bulk-action]").forEach(
    (b) => (b.onclick = () => bulkCategoryAction(b.dataset.bulkAction)),
  );
  document.querySelectorAll("[data-category]").forEach((b) => {
    b.onclick = () => {
      const mode = categorySelectMode();
      if (mode) {
        if (b.dataset.category === "*") return;
        const at = mode.selected.indexOf(b.dataset.category);
        if (at >= 0) mode.selected.splice(at, 1);
        else mode.selected.push(b.dataset.category);
        render();
        return;
      }
      selectCategory(b.dataset.category);
    };
    // Real categories get long-press options (hide / move / PIN lock).
    // Pseudo-rows (All / Favorites / Recently watched) keep short-press only.
    if (b.dataset.category !== "*")
      attachLongPress(b, () => {
        if (categorySelectMode()) return;
        const categories = (state.categories[state.page] || []).filter(
          (c) => c.id !== "*",
        );
        const found = categories.find((c) => c.id === b.dataset.category);
        call("categoryOptions", {
          kind: state.page,
          category: b.dataset.category,
          name: found ? found.name : "",
          visible: categories.map((c) => c.id),
        });
      });
  });
  $("#refreshLibrary") &&
    ($("#refreshLibrary").onclick = () => {
      requestLibrary(state.page, state.category, true);
      render();
    });
  $("#loadMore") &&
    ($("#loadMore").onclick = () => {
      state.limit += 72;
      render();
    });
  $("#backSeries") &&
    ($("#backSeries").onclick = backFromEpisodes);
  $("#sectionSearch") &&
    ($("#sectionSearch").onkeydown = (e) => {
      if (e.key === "Enter") {
        e.preventDefault();
        state.searchOpen = false;
        render();
        $("#content [data-open]")?.focus();
      }
    });
  $("#sectionSearch") &&
    ($("#sectionSearch").oninput = (e) => {
      state.query = e.target.value;
      state.queries[state.page] = state.query;
      state.limit = 72;
      if (state.query.trim() && state.page !== "episodes") {
        state.category = "*";
        state.liveFilter = "all";
        if (!library(state.page)) requestLibrary(state.page);
      }
      renderSearch(e.target);
    });
}
function renderSearch(input) {
  const pos = input.selectionStart,
    id = input.id;
  render();
  const next = $("#" + id);
  if (next) {
    next.focus();
    try {
      next.setSelectionRange(pos, pos);
    } catch (e) {}
  }
}
function findItem(kind, uid) {
  const favoriteItem = (state.favoriteItems[kind] || []).find(
    (i) => i.uid === uid,
  );
  if (favoriteItem) return favoriteItem;
  if (kind === "live") {
    const favorite = state.favoriteChannels.find((i) => i.uid === uid);
    if (favorite) return favorite;
  }
  const saved = state.history.find((i) => i.kind === kind && i.uid === uid);
  if (saved) {
    for (const key of Object.keys(state.libraries))
      if (key.startsWith(kind + ":")) {
        const known = state.libraries[key].find((i) => i.uid === uid);
        if (known) return known;
      }
    return saved;
  }
  if (state.episodes) {
    const e = state.episodes.find((i) => i.uid === uid);
    if (e && kind === "series") return e;
  }
  for (const k of Object.keys(state.libraries))
    if (k.startsWith(kind + ":")) {
      const item = state.libraries[k].find((i) => i.uid === uid);
      if (item) return item;
    }
  return null;
}
function toggleFavorite(kind, uid) {
  call("favorite", { kind, uid });
}
function openItem(item, kind) {
  if (item.folder) {
    if (state.page !== "episodes")
      state.episodeReturn = {
        page: state.page,
        category: state.category,
        liveFilter: state.liveFilter,
        query: state.page === "series" ? state.query : "",
        limit: state.limit,
        scrollTop: $("#main") ? $("#main").scrollTop : 0,
        resultsScrollTop: $(".catalog-results")
          ? $(".catalog-results").scrollTop
          : 0,
        uid: item.uid,
      };
    state.page = "episodes";
    state.episodes = [];
    state.episodeSeason = null;
    state.episodeParentId = item.id || "";
    state.playbackFocus = { page: "series", kind: "series", uid: item.uid };
    state.episodeTitle = item.name;
    state.episodeSeries = item;
    state.episodeOverviewExpanded = false;
    state.query = state.queries.episodes || "";
    const request = "episodes:" + Date.now();
    state.requests[request] = { kind: "series", items: [], episodes: true };
    loading("جارٍ تحميل الحلقات…");
    call("episodes", { uid: item.uid, request });
    render();
    return;
  }
  if (kind === "live") {
    if (state.page === "live") selectLive(item);
    else {
      loading("جارٍ تجهيز البث…");
      call("play", { kind, uid: item.uid });
    }
    return;
  }
  loading("جارٍ تجهيز الفيديو…");
  call("play", { kind, uid: item.uid });
}
function showDetails(item, kind, fetch = true) {
  state.playbackFocus = { page: state.page, kind, uid: item.uid };
  state.detailItem = { uid: item.uid, kind };
  if (fetch) {
    state.detailLoading = true;
    state.detailError = "";
  }
  const saved = watchEntry(item, kind);
  const fields = [
    ["السنة", item.year],
    validRating(item.imdbRating)
      ? ["تقييم IMDb", "★ " + validRating(item.imdbRating)]
      : ["التقييم", ratingText(item)],
    ["النوع", item.genre],
    ["المدة", item.duration],
    ["المخرج", item.director],
    ["الممثلون", item.cast],
  ].filter((pair) => pair[1]);
  const plot = (item.plot || "").trim();
  const plotHTML = plot
    ? '<p class="detail-plot" data-provider>' + esc(plot) + "</p>"
    : state.detailLoading
      ? '<p class="detail-plot muted"><span class="spinner"></span> جارٍ تحميل التعريف…</p>'
      : '<p class="detail-plot muted">لا يوجد تعريف متاح من السيرفر.</p>';
  showModal(
    "details",
    (safeLogo(item.backdrop)
      ? '<img class="detail-backdrop" src="' +
        esc(safeLogo(item.backdrop)) +
        '" alt="" referrerpolicy="no-referrer">'
      : "") +
      '<div class="eyebrow">' +
      (item.parent
        ? "<span data-provider>" + esc(item.parent) + "</span>"
        : kind === "series"
          ? item.folder
            ? "مسلسل"
            : "حلقة"
          : "من مكتبتك") +
      "</div><h2 data-provider>" +
      esc(displayName(item, kind)) +
      '</h2><div class="detail-art">' +
      (safeLogo(item.cover)
        ? '<img class="detail-poster poster-image" src="' +
          esc(safeLogo(item.cover)) +
          '" alt="" referrerpolicy="no-referrer">'
        : "") +
      '<div><h3 class="detail-plot-title">نبذة</h3>' +
      plotHTML +
      (state.detailLoading && plot
        ? '<p class="detail-loading muted"><span class="spinner"></span> جارٍ تحميل التعريف…</p>'
        : "") +
      (state.detailError
        ? '<p class="detail-error" role="alert" data-provider>' +
          esc(state.detailError) +
          "</p>"
        : "") +
      '<dl class="details-facts">' +
      fields
        .map(
          ([label, value]) =>
            "<div><dt>" +
            label +
            "</dt><dd data-provider>" +
            esc(value) +
            "</dd></div>",
        )
        .join("") +
      '</dl><div class="detail-actions"><button class="primary" id="playDetail">' +
      icon("play") +
      (item.folder
        ? " الحلقات"
        : saved && saved.resumable
          ? " استكمال المشاهدة"
          : " شاهد الآن") +
      "</button>" +
      (!item.folder && saved && saved.resumable
        ? '<button class="secondary" id="startOver">من البداية</button>'
        : "") +
      (state.deviceMode === "mobile" && !item.folder && kind !== "live"
        ? '<button class="secondary" id="downloadDetail">' +
          icon("download") +
          " تحميل</button>"
        : "") +
      '</div><button class="quiet" id="favoriteDetail">' +
      (item.favorite ? "★ في المفضلة" : "☆ إضافة إلى المفضلة") +
      "</button></div></div>",
  );
  // Back/close returns focus to the originating card, not the info button
  // (a touch tap may not focus the info button first).
  const cardButton = [...document.querySelectorAll("[data-open]")].find(
    (e) => e.dataset.open === item.uid && e.dataset.kind === kind,
  );
  if (cardButton) {
    previousFocus = cardButton;
    previousFocusIdentity = focusIdentity(cardButton);
  }
  $("#playDetail").onclick = () => {
    closeModal();
    if (item.folder) {
      openItem(item, kind);
      return;
    }
    loading("جارٍ تجهيز الفيديو…");
    call("play", { kind, uid: item.uid });
  };
  $("#startOver") &&
    ($("#startOver").onclick = () => {
      closeModal();
      loading("جارٍ تجهيز الفيديو…");
      call("play", { kind, uid: item.uid, restart: true });
    });
  $("#favoriteDetail").onclick = () => toggleFavorite(kind, item.uid);
  $("#downloadDetail") &&
    ($("#downloadDetail").onclick = () => confirmDownload(item, kind));
  if (fetch) call("details", { kind, uid: item.uid });
}
function seasonPickerSignature() {
  return (
    (state.episodeSeasons || []).join(",") +
    "|" +
    state.episodeSeason +
    "|" +
    (state.episodeSeasons || [])
      .map((n) => state.episodeSeasonCounts[n] || 0)
      .join(",")
  );
}
function showSeasonPicker(refresh) {
  const seasons = state.episodeSeasons || [];
  if (seasons.length < 2) return;
  const ar = state.language === "ar";
  state.seasonPickerSig = seasonPickerSignature();
  showModal(
    "seasons",
    "<h2>" +
      (ar ? "اختر الموسم" : "Choose a season") +
      '</h2><div class="season-grid" role="group" aria-label="' +
      (ar ? "اختر الموسم" : "Choose a season") +
      '">' +
      seasons
        .map((n) => {
          const count = state.episodeSeasonCounts[n] || 0,
            current = n === state.episodeSeason;
          return (
            '<button type="button" class="season-option ' +
            (current ? "active" : "") +
            '" data-season="' +
            n +
            '" aria-pressed="' +
            current +
            '"' +
            (current ? ' aria-current="true"' : "") +
            '><span class="season-option-label">' +
            (current ? '<span class="season-check" aria-hidden="true">✓</span>' : "") +
            (ar ? "الموسم " : "Season ") +
            n +
            '</span><small>' +
            count +
            " " +
            (ar ? "حلقة" : count === 1 ? "episode" : "episodes") +
            "</small></button>"
          );
        })
        .join("") +
      "</div>",
  );
  document.querySelectorAll("#modalBody [data-season]").forEach(
    (b) =>
      (b.onclick = () => {
        state.episodeSeason = Number(b.dataset.season);
        state.limit = 72;
        closeModal();
        render();
        // Land on the first episode of the chosen season (dropdown if none).
        const first = $("#content .episode-card .open-card");
        (first || $("#seasonDropdown"))?.focus({ preventScroll: true });
      }),
  );
  if (!refresh)
    setTimeout(() => {
      if (state.modal !== "seasons") return;
      document
        .querySelector('#modalBody [data-season="' + state.episodeSeason + '"]')
        ?.focus();
    }, 90);
}
let previousFocus, previousFocusIdentity;
function showModal(type, html) {
  stopLivePreview();
  const same = state.modal === type,
    modalFocus = same ? focusIdentity(document.activeElement) : null;
  if (!state.modal) {
    previousFocus = document.activeElement;
    previousFocusIdentity = focusIdentity(previousFocus);
  }
  const modalScroll = same ? $(".modal-card")?.scrollTop || 0 : 0;
  state.modal = type;
  $("#modalBody").innerHTML = html;
  if (same && $(".modal-card")) $(".modal-card").scrollTop = modalScroll;
  $("#modal").classList.remove("hidden");
  I18n.apply();
  setTimeout(() => {
    if (state.modal !== type) return;
    const target =
      focusTarget(modalFocus) ||
      $("#modalBody button, #modalBody input, #modalBody select") ||
      $("#closeModal");
    target && target.focus();
  }, 70);
}
function closeModal() {
  if (state.startupPending) return;
  if (!state.deviceMode) {
    showDeviceChoice();
    return;
  }
  if (!state.connected) {
    showAccounts();
    return;
  }
  state.modal = null;
  $("#modal").classList.add("hidden");
  $("#modalBody").innerHTML = "";
  const target =
    previousFocus && document.body.contains(previousFocus)
      ? previousFocus
      : focusTarget(previousFocusIdentity);
  if (target) target.focus({ preventScroll: true });
  else restorePlaybackFocus();
}
function showAccounts() {
  state.startupPending = false;
  if (!state.nativeReady) {
    showStartup();
    return;
  }
  if (!state.deviceMode) {
    showDeviceChoice();
    return;
  }
  showModal(
    "accounts",
    '<div class="eyebrow">كل اشتراكاتك في مكان واحد</div><h2>' +
      (!state.connected ? "إضافة السيرفر" : "حساباتي") +
      "</h2><p>اختر حسابًا أو أضف اشتراكك باستخدام Xtream أو بوابة MAC أو قائمة M3U.</p><div>" +
      state.accounts
        .map(
          (a) =>
            '<div class="account-row"><button class="account-open" data-connect="' +
            esc(a.key) +
            '"><span class="account-icon">' +
            icon(
              a.mode === "MAC" ? "tv" : a.mode === "M3U" ? "stack" : "user",
            ) +
            "</span><span>" +
            "<b data-provider>" +
            esc(a.name) +
            "</b><small>" +
            esc(a.mode) +
            " " +
            (state.connected && state.connected.key === a.key ? "· متصل" : "") +
            '</small></span></button><button class="round-button" data-edit="' +
            esc(a.key) +
            '" aria-label="تعديل الحساب">' +
            icon("edit") +
            '</button><button class="round-button" data-delete="' +
            esc(a.key) +
            '" aria-label="حذف الحساب">' +
            icon("trash") +
            "</button></div>",
        )
        .join("") +
      '</div><div class="form-actions"><button class="primary" id="addXtream">' +
      icon("plus") +
      ' Xtream Codes</button><button class="secondary" id="addM3u">' +
      icon("plus") +
      ' M3U Playlist</button><button class="secondary" id="addMac">' +
      icon("plus") +
      ' MAC Portal</button></div><div class="form-message" id="formMessage"></div>',
  );
  document
    .querySelectorAll("[data-connect]")
    .forEach((b) => (b.onclick = () => connectAccount(b.dataset.connect)));
  document
    .querySelectorAll("[data-edit]")
    .forEach((b) => (b.onclick = () => call("edit", { key: b.dataset.edit })));
  document
    .querySelectorAll("[data-delete]")
    .forEach((b) => (b.onclick = () => confirmDelete(b.dataset.delete)));
  $("#addXtream").onclick = () => showForm("XTREAM");
  $("#addMac").onclick = () => showForm("MAC");
  $("#addM3u").onclick = () => showForm("M3U");
}
function confirmDelete(key) {
  const a = state.accounts.find((a) => a.key === key);
  showModal(
    "delete",
    "<h2>حذف الحساب؟</h2><p>" +
      esc(a ? a.name : "") +
      ' — سيُحذف من هذا الجهاز.</p><div class="form-actions"><button class="primary" id="confirmDelete">حذف</button><button class="secondary" id="cancelDelete">رجوع</button></div>',
  );
  $("#confirmDelete").onclick = () => {
    call("delete", { key });
    showAccounts();
  };
  $("#cancelDelete").onclick = showAccounts;
}
function input(
  name,
  label,
  placeholder,
  value = "",
  type = "text",
  ar = false,
) {
  return (
    '<div class="field"><label for="f_' +
    name +
    '">' +
    label +
    '</label><input autocomplete="off" autocapitalize="none" spellcheck="false" class="' +
    (ar ? "ar" : "") +
    '" id="f_' +
    name +
    '" name="' +
    name +
    '" type="' +
    type +
    '" placeholder="' +
    esc(placeholder) +
    '" value="' +
    esc(value) +
    '"></div>'
  );
}
function showForm(mode, p = {}) {
  state.formMode = mode;
  const mac = mode === "MAC",
    m3u = mode === "M3U";
  showModal(
    "form",
    '<div class="eyebrow">ربط اشتراكك</div><h2>' +
      ((p.key ? "تعديل حساب " : "إضافة حساب ") +
        (mac ? "MAC Portal" : m3u ? "M3U Playlist" : "Xtream Codes")) +
      "</h2><p>" +
      (mac
        ? "استخدم رابط البوابة وعنوان MAC المسجّل لدى مزودك."
        : m3u
          ? "أدخل رابط قائمة M3U أو M3U8 من مزودك، أو اختر ملف M3U من الجهاز. الأفلام والحلقات الواضحة في القائمة تظهر في قسم الأفلام."
          : "أدخل بيانات الاشتراك التي حصلت عليها من مزود الخدمة.") +
      '</p><form id="accountForm">' +
      input("name", "اسم الحساب", "اشتراكي", p.name || "", "text", true) +
      input(
        "url",
        mac ? "رابط البوابة" : m3u ? "رابط قائمة M3U" : "رابط السيرفر",
        m3u
          ? "http://server/get.php?username=...&type=m3u_plus"
          : "http://server:port" + (mac ? "/c/" : ""),
        p.url || "",
      ) +
      (mac
        ? input("mac", "عنوان MAC", "00:1A:79:XX:XX:XX", p.mac || "") +
          '<div class="form-grid">' +
          input("serial", "Serial · اختياري", "حسب مزودك", p.serial || "") +
          input("device", "Device ID · اختياري", "حسب مزودك", p.device || "") +
          "</div>"
        : m3u
          ? '<div class="field"><button type="button" class="secondary m3u-file-button" id="pickM3uFile">' +
            icon("folder") +
            " اختيار ملف M3U من الجهاز</button>" +
            '<small class="m3u-file-selected" id="m3uFileSelected" role="status">' +
            (p.playlistFile
              ? "تم اختيار ملف محفوظ على الجهاز"
              : "أو اختر ملف .m3u / .m3u8 بدل الرابط") +
            "</small></div>" +
            input(
              "epg",
              "رابط دليل البرامج XMLTV · اختياري",
              "http://server/epg.xml",
              p.epg || "",
            )
          : input("user", "اسم المستخدم", "Username", p.user || "") +
            input(
              "pass",
              "كلمة المرور",
              "Password",
              p.pass || "",
              "password",
            )) +
      '<div class="form-message" id="formMessage"></div><div class="form-actions"><button type="submit" class="primary" id="saveAccount">اتصال وحفظ ' +
      icon("check") +
      '</button><button type="button" class="secondary" id="cancelForm">رجوع</button></div></form>',
  );
  $("#accountForm")
    .querySelectorAll("input")
    .forEach(
      (input) =>
        (input.oninput = () => {
          input.removeAttribute("aria-invalid");
          input.classList.remove("invalid");
        }),
    );
  $("#cancelForm").onclick = showAccounts;
  state.pickedM3uFile = m3u && p.playlistFile ? p.playlistFile : "";
  if (m3u && $("#pickM3uFile"))
    $("#pickM3uFile").onclick = () => call("pickM3uFile", {});
  $("#accountForm").onsubmit = (e) => {
    e.preventDefault();
    if (state.connecting) return;
    const values = { mode, key: p.key || "" };
    $("#accountForm")
      .querySelectorAll("input")
      .forEach((i) => (values[i.name] = i.value));
    if (m3u && state.pickedM3uFile) values.playlistFile = state.pickedM3uFile;
    if (
      (!values.url.trim() && !(m3u && state.pickedM3uFile)) ||
      (mac
        ? !values.mac.trim()
        : m3u
          ? false
          : !values.user.trim() || !values.pass)
    ) {
      $("#formMessage").textContent = "أكمل بيانات الاتصال أولًا";
      return;
    }
    try {
      if (m3u && state.pickedM3uFile && !values.url.trim()) throw "file-only";
      const raw = values.url.trim(),
        url = new URL(
          /^[a-z][a-z0-9+.-]*:\/\//i.test(raw) ? raw : "http://" + raw,
        );
      if (
        !/^https?:$/.test(url.protocol) ||
        !url.hostname ||
        url.username ||
        url.password
      )
        throw new Error();
    } catch (e) {
      if (e !== "file-only") {
      $("#formMessage").textContent = I18n.translate(
        "رابط السيرفر غير صحيح. راجع الهوست والمنفذ.",
      );
      $("#f_url").setAttribute("aria-invalid", "true");
      $("#f_url").classList.add("invalid");
      $("#f_url").focus();
      return;
      }
    }
    if (m3u && values.epg && values.epg.trim()) {
      try {
        const epgRaw = values.epg.trim(),
          epgUrl = new URL(
            /^[a-z][a-z0-9+.-]*:\/\//i.test(epgRaw)
              ? epgRaw
              : "http://" + epgRaw,
          );
        if (
          !/^https?:$/.test(epgUrl.protocol) ||
          !epgUrl.hostname ||
          epgUrl.username ||
          epgUrl.password
        )
          throw new Error();
      } catch (e) {
        $("#formMessage").textContent = I18n.translate(
          "رابط دليل البرامج غير صحيح.",
        );
        $("#f_epg").setAttribute("aria-invalid", "true");
        $("#f_epg").classList.add("invalid");
        $("#f_epg").focus();
        return;
      }
    }
    state.connecting = true;
    state.startupPending = false;
    state.connected = null;
    setConnected();
    render();
    $("#saveAccount").disabled = true;
    $("#formMessage").textContent = "";
    loading("جارٍ التحقق من الاشتراك…");
    call("save", values);
  };
}
function downloadStateLabel(d) {
  const ar = state.language === "ar";
  if (d.state === "done") return ar ? "اكتمل" : "Done";
  if (d.state === "failed") return ar ? "فشل" : "Failed";
  if (d.state === "paused") return ar ? "متوقف مؤقتًا" : "Paused";
  if (d.state === "pending") return ar ? "في الانتظار" : "Pending";
  const pct = Number(d.percent);
  return (ar ? "جارٍ التحميل" : "Downloading") + (pct >= 0 ? " " + pct + "%" : "…");
}
function renderDownloads() {
  const box = $("#downloadsList");
  if (!box) return;
  const items = state.downloads || [];
  box.innerHTML = items.length
    ? items
        .map(
          (d) =>
            '<div class="download-row"><div class="download-meta"><strong data-provider>' +
            esc((d.parent ? d.parent + " · " : "") + (d.title || d.fileName || "")) +
            '</strong><small data-provider>' +
            esc(downloadStateLabel(d)) +
            '</small></div><div class="download-actions">' +
            (d.state === "done"
              ? '<button type="button" class="secondary" data-dl-play="' +
                d.id +
                '">تشغيل</button>'
              : "") +
            (d.state === "running" || d.state === "pending" || d.state === "paused"
              ? '<button type="button" class="secondary" data-dl-cancel="' +
                d.id +
                '">إلغاء</button>'
              : '<button type="button" class="secondary" data-dl-delete="' +
                d.id +
                '">حذف</button>') +
            "</div></div>",
        )
        .join("")
    : '<p class="settings-note">لا توجد تحميلات بعد. افتح فيلمًا أو حلقة واضغط تحميل.</p>';
  box.querySelectorAll("[data-dl-play]").forEach(
    (b) => (b.onclick = () => call("downloadPlay", { id: Number(b.dataset.dlPlay) })),
  );
  box.querySelectorAll("[data-dl-cancel]").forEach(
    (b) =>
      (b.onclick = () => call("downloadCancel", { id: Number(b.dataset.dlCancel) })),
  );
  box.querySelectorAll("[data-dl-delete]").forEach(
    (b) =>
      (b.onclick = () => call("downloadDelete", { id: Number(b.dataset.dlDelete) })),
  );
  I18n.apply(box);
}
function showSettings() {
  showModal(
    "settings",
    '<div class="eyebrow">مشاهدة تناسب جهازك</div><h2>إعدادات التشغيل</h2><div class="field"><label for="deviceMode">نوع الجهاز</label><select id="deviceMode"><option value="mobile">موبايل</option><option value="tv">شاشة</option></select></div><div class="feature-options"><label><input type="checkbox" id="openLastChannel"> فتح آخر قناة عند تشغيل التطبيق</label><label><input type="checkbox" id="smartReconnect"> إعادة الاتصال الذكية عند انقطاع البث</label><label><input type="checkbox" id="autoNextEpisode"> تشغيل الحلقة التالية تلقائيًا</label><label><input type="checkbox" id="pip"> نافذة عائمة تلقائيًا عند مغادرة المشغل</label><div class="form-actions"><button class="secondary" id="parentalButton">الرقابة الأبوية</button><button class="secondary" id="connectionButton">اختبار الاتصال</button><button class="secondary" id="expiryDiagButton">تشخيص تاريخ الانتهاء</button></div><button class="quiet" id="lockNow">قفل الأقسام الآن</button></div><div class="field"><label for="bufferProfile">التخزين المؤقت</label><select id="bufferProfile"><option value="fast">سريع · انتظار أقل</option><option value="balanced">متوازن · موصى به</option><option value="stable">ثبات · تخزين وانتظار أطول</option></select></div><p class="settings-note">يُطبق على البث التالي. التخزين الأكبر قد يزيد تأخير البث ولا يعالج نقص سرعة الإنترنت.</p><button class="secondary" id="organizeLibrary">إظهار وإخفاء الباقات والقنوات</button><div class="field"><label for="language">لغة الواجهة</label><select id="language"><option value="en">English</option><option value="ar">العربية</option></select></div><div class="field"><label for="theme">مظهر الواجهة</label><select id="theme"><option value="light">فاتح</option><option value="dark">داكن</option></select></div><div class="field"><label for="fontSize">حجم الخط</label><select id="fontSize"><option value="small">صغير</option><option value="normal">عادي</option><option value="large">كبير</option><option value="xlarge">كبير جدًا</option></select></div><p>لو قناة لا تعمل، غيّر صيغة البث أو تعريف المشغّل ثم جرّبها مرة أخرى.</p><div class="field"><label for="format">صيغة قنوات Xtream</label><select id="format"><option value="auto">تلقائي — HLS ثم TS</option><option value="hls">HLS أولًا</option><option value="ts">MPEG-TS أولًا</option></select></div><div class="field"><label for="agent">تعريف المشغّل للسيرفر</label><select id="agent"><option value="vlc">VLC — توافق موسّع</option><option value="sakan">Sakan IPTV</option></select></div><p class="settings-note">يتم تجربة الصيغة البديلة تلقائيًا عند فشل تشغيل قنوات Xtream. روابط MAC تُطلب مباشرة من البوابة. تفاصيل الخطأ الفعلية تظهر عند تعذّر التشغيل.</p>' + '<div class="update-settings"><h3>المزامنة مع جهاز آخر</h3><p class="settings-note">زامن سيرفر واحد بين الموبايل والشاشة على نفس الواي فاي برمز QR، من غير سحابة. على الشاشة اعرض الرمز، وعلى الموبايل امسحه، وبعدين اختر اتجاه المزامنة والسيرفر. باقي السيرفرات مش هتتلمس.</p><div class="form-actions">' + (state.deviceMode === "tv" ? '<button type="button" class="secondary" id="syncShowQr">عرض QR للمزامنة</button>' : '<button type="button" class="secondary" id="syncScanQr">مسح QR</button>') + '</div></div>' +
    (state.deviceMode === "mobile"
      ? '<div class="update-settings"><h3>التحميلات</h3><p class="settings-note">الأفلام والحلقات المحملة على الموبايل في مجلد Downloads/SakanIPTV.</p><div id="downloadsList"></div><div class="form-actions"><button type="button" class="secondary" id="refreshDownloads">تحديث القائمة</button></div></div>'
      : "") +
    '<div class="update-settings"><h3>النسخة الاحتياطية</h3><p class="settings-note">احفظ الحسابات والمفضلة والإعدادات في ملف مشفر بكلمة مرور، أو استعدها على جهاز آخر. الاستيراد يستبدل البيانات الحالية.</p><div class="form-actions"><button type="button" class="secondary" id="exportBackup">تصدير نسخة مشفرة</button><button type="button" class="secondary" id="importBackup">استيراد نسخة</button></div></div><div class="update-settings"><h3>تحديثات التطبيق</h3><div class="field"><label for="updateRepository">مستودع GitHub العام</label><input id="updateRepository" placeholder="owner/repository" readonly tabindex="-1" aria-readonly="true" autocomplete="off" autocapitalize="none" spellcheck="false"></div><p class="settings-note">يتم فحص التحديثات تلقائيًا في الخلفية كل مرة تفتح فيها التطبيق، ويظهر تنبيه عند توفر إصدار أحدث.</p><button type="button" class="secondary" id="checkUpdates">فحص التحديثات الآن</button><p class="settings-note">يجب أن يحتوي آخر إصدار منشور على APK موقّع وملف update.json. ستؤكد التثبيت في أندرويد بعد التحقق من التوقيع.</p></div><div class="form-actions"><button class="primary" id="saveSettings">حفظ الإعدادات</button><button class="secondary" id="manageAccounts">إدارة الحسابات</button></div><p class="quiet">Sakan IPTV 1.20.2 · بيانات دخولك محفوظة مشفّرة على جهازك</p>',
  );
  $("#deviceMode").value = state.deviceMode;
  renderDownloads();
  $("#refreshDownloads") &&
    ($("#refreshDownloads").onclick = () => call("downloadsList"));
  if (state.deviceMode === "mobile") call("downloadsList");
  $("#openLastChannel").checked = state.openLastChannel;
  $("#smartReconnect").checked = state.smartReconnect;
  $("#autoNextEpisode").checked = state.autoNextEpisode;
  $("#pip").checked = state.pip;
  $("#parentalButton").onclick = () =>
    call("parental", {
      kind: ["live", "vod", "series"].includes(state.page)
        ? state.page
        : "live",
      category: state.category,
    });
  $("#connectionButton").onclick = () => call("diagnostics");
  $("#expiryDiagButton").onclick = () => {
    showModal(
      "expiry-diagnostics",
      "<h2>تشخيص تاريخ الانتهاء</h2><p class=\"settings-note\">جارٍ سؤال السيرفر…</p>",
    );
    call("expiryDiagnostics");
  };
  $("#lockNow").onclick = () => {
    call("lockNow");
    closeModal();
  };
  $("#updateRepository").value = state.updateRepository;
  $("#checkUpdates").onclick = () =>
    call("checkUpdates", {
      repository: $("#updateRepository").value,
      automatic: true,
    });
  $("#organizeLibrary").onclick = () => call("organize");
  $("#bufferProfile").value = state.bufferProfile;
  $("#language").value = state.language;
  $("#theme").value = state.theme;
  $("#fontSize").value = state.fontSize;
  if ($("#syncShowQr")) $("#syncShowQr").onclick = () => call("syncShowQr");
  if ($("#syncScanQr")) $("#syncScanQr").onclick = () => call("syncScanQr");
  $("#exportBackup").onclick = () => call("exportBackup");
  $("#importBackup").onclick = () => call("importBackup");
  $("#format").value = state.format;
  $("#agent").value = state.agent;
  $("#saveSettings").onclick = () => {
    state.language = $("#language").value;
    state.theme = $("#theme").value;
    state.fontSize = $("#fontSize").value;
    I18n.setLanguage(state.language);
    applyAppearance();
    call("settings", {
      deviceMode: $("#deviceMode").value,
      bufferProfile: $("#bufferProfile").value,
      format: $("#format").value,
      agent: $("#agent").value,
      language: state.language,
      theme: state.theme,
      fontSize: state.fontSize,
      updateRepository: $("#updateRepository").value,
      automaticUpdates: true,
      openLastChannel: $("#openLastChannel").checked,
      smartReconnect: $("#smartReconnect").checked,
      autoNextEpisode: $("#autoNextEpisode").checked,
      pip: $("#pip").checked,
    });
    closeModal();
    render();
  };
  $("#manageAccounts").onclick = showAccounts;
}

function showExpiryDiagnostics(diag) {
  const lines = [];
  const ar = state.language === "ar";
  lines.push(
    (ar ? "نوع الحساب: " : "Account type: ") + (diag.accountType || "?"),
  );
  lines.push(
    (ar ? "حالة الانتهاء: " : "Expiry status: ") + (diag.status || "unknown"),
  );
  for (const ep of diag.endpoints || []) {
    lines.push("");
    lines.push(
      ep.endpoint +
        " — " +
        (ep.ok ? (ar ? "رد" : "responded") : ar ? "لا رد" : "no response") +
        (ep.error ? " (" + ep.error + ")" : ""),
    );
    lines.push(
      (ar ? "حقل انتهاء موجود: " : "Expiry field present: ") +
        (ep.expiryFieldFound ? (ar ? "نعم" : "yes") : ar ? "لا" : "no"),
    );
    lines.push(
      (ar ? "الحقول: " : "Fields: ") + ((ep.fields || []).join(", ") || "—"),
    );
    for (const shape of ep.expiryFields || []) lines.push("  " + shape);
  }
  const text = lines.join("\n");
  showModal(
    "expiry-diagnostics",
    "<h2>تشخيص تاريخ الانتهاء</h2>" +
      '<p class="settings-note">أسماء الحقول وشكل قيم الانتهاء فقط، بدون بيانات حساب. صوّر الشاشة أو انسخ النص وابعته للمطوّر.</p>' +
      '<pre class="expiry-diag" dir="ltr" data-provider>' +
      esc(text) +
      '</pre><div class="form-actions"><button type="button" class="secondary" id="copyExpiryDiag">نسخ التشخيص</button></div>',
  );
  $("#copyExpiryDiag").onclick = () => {
    call("copyText", { text });
    toast("تم نسخ التشخيص");
  };
}
window.NativeEvents = function (raw) {
  let event;
  try {
    event = typeof raw === "string" ? JSON.parse(raw) : raw;
  } catch (e) {
    return;
  }
  const d = event.data || {},
    type = event.type;
  if (type === "state") {
    state.nativeReady = true;
    if (state.modal === "startup" && !state.startupPending) {
      state.modal = null;
      $("#modal").classList.add("hidden");
      $("#modalBody").innerHTML = "";
    }
    if (Object.prototype.hasOwnProperty.call(d, "deviceMode"))
      state.deviceMode = ["mobile", "tv"].includes(d.deviceMode)
        ? d.deviceMode
        : "";
    state.suggestedDeviceMode =
      d.suggestedDeviceMode || state.suggestedDeviceMode;
    if (state.deviceMode && state.modal === "device-mode") {
      state.modal = null;
      $("#modal").classList.add("hidden");
      $("#modalBody").innerHTML = "";
    }
    state.bufferProfile = d.bufferProfile || "balanced";
    state.lockedKinds = d.lockedKinds || [];
    state.parentalEnabled = !!d.parentalEnabled;
    state.parentalUnlocked = d.parentalUnlocked !== false;
    state.openLastChannel = !!d.openLastChannel;
    state.smartReconnect = d.smartReconnect !== false;
    state.autoNextEpisode = d.autoNextEpisode !== false;
    state.pip = d.pip !== false;
    state.language = d.language === "ar" ? "ar" : "en";
    state.theme = d.theme === "dark" ? "dark" : "light";
    state.fontSize = ["small", "normal", "large", "xlarge"].includes(d.fontSize)
      ? d.fontSize
      : "normal";
    I18n.setLanguage(state.language);
    applyAppearance();
    state.updateRepository = d.updateRepository || "";
    state.automaticUpdates = d.automaticUpdates !== false;
    state.accounts = d.accounts || [];
    state.selected = d.selected || "";
    state.format = d.format || "auto";
    state.agent = d.agent || "vlc";
    if (!state.deviceMode) {
      render();
      return;
    }
    if (!state.hasAutoconnected) {
      state.hasAutoconnected = true;
      if (state.accounts.length) {
        connectAccount(
          state.accounts.some((a) => a.key === state.selected)
            ? state.selected
            : state.accounts[0].key,
        );
        return;
      }
    }
    if (state.modal === "accounts") showAccounts();
    render();
  } else if (type === "connected") {
    state.startupPending = false;
    state.connected = d;
    state.history = [];
    state.progress = [];
    state.previewUid = "";
    state.previewName = "";
    state.favoriteChannels = [];
    state.favoriteItems = {};
    state.expiry = { status: "unknown", at: 0 };
    state.refreshing = {};
    state.refreshError = {};
    state.lastRefresh = d.refreshTimes || {};
    state.connecting = false;
    state.libraries = {};
    state.libraryComplete = {};
    state.requests = {};
    state.pending = {};
    state.errors = {};
    state.categories = {};
    state.categoryCounts = {};
    state.countsRequested = {};
    idle();
    closeModal();
    setConnected();
    state.page = "home";
    state.query = "";
    state.queries = {};
    state.playbackFocus = null;
    state.episodeReturn = null;
    state.pendingItemFocus = null;
    render();
    $("[data-section=live]")?.focus({ preventScroll: true });
  } else if (type === "disconnected") {
    state.startupPending = false;
    state.connected = null;
    state.playbackFocus = null;
    state.queries = {};
    state.libraries = {};
    state.libraryComplete = {};
    state.pending = {};
    state.requests = {};
    state.history = [];
    state.progress = [];
    state.favoriteItems = {};
    state.favoriteChannels = [];
    state.previewUid = "";
    state.previewName = "";
    state.connecting = false;
    state.page = "home";
    state.modal = null;
    idle();
    setConnected();
    showAccounts();
    render();
  } else if (type === "catalogStart" || type === "episodesStart") {
    let r = state.requests[d.request];
    if (!r && d.update && d.kind && d.category) {
      // Silent background refresh of a disk-cached library: native pushes
      // the fresh copy so counts/content stop showing the stale snapshot.
      r = state.requests[d.request] = {
        kind: d.kind,
        category: d.category,
        items: [],
        update: true,
      };
    }
    if (r) {
      r.items = [];
      r.categories = d.categories || r.categories || [];
      if (!r.episodes && r.categories.length) {
        state.categories[r.kind] = r.categories;
        requestCategoryCounts(r.kind);
        if (state.page === r.kind && !state.modal) render();
      }
      if (!r.episodes)
        state.libraryComplete[r.kind + ":" + r.category] = false;
    }
  } else if (type === "catalogChunk" || type === "episodesChunk") {
    const r = state.requests[d.request];
    if (r) {
      r.items.push(...(d.items || []));
      // Render progressively: a large first catalogue (series especially)
      // used to show only a spinner until every chunk arrived, which looked
      // like the section had not opened at all.
      if (!r.episodes && (state.page === r.kind || r.update)) {
        const k = r.kind + ":" + r.category;
        if (state.pending[k] === d.request || r.update) {
          state.libraries[k] = [...r.items];
          if (r.categories) state.categories[r.kind] = r.categories;
          // MAC libraries stream in small pages: repaint on the first
          // batch, then as enough new items land or time passes, without
          // stealing focus on every page.
          if (
            !r.renderedAt ||
            r.items.length - r.renderedAt >= 200 ||
            Date.now() - (r.renderedAtTime || 0) >= 1500
          ) {
            r.renderedAt = r.items.length;
            r.renderedAtTime = Date.now();
            if (state.page === r.kind) render();
          }
        }
      }
    }
  } else if (type === "catalogEnd" || type === "episodesEnd") {
    const r = state.requests[d.request];
    if (!r) return;
    if (r.episodes) {
      idle();
      if (state.page === "episodes") state.episodes = r.items;
    } else {
      const k = r.kind + ":" + r.category;
      if (state.pending[k] === d.request || r.update) {
        delete state.pending[k];
        delete state.pendingAt[k];
        state.libraries[k] = r.items;
        // A partial catalogue (MAC deadline/429) must not let unknown
        // category counts collapse to a false 0.
        state.libraryComplete[k] = d.complete !== false;
        if (r.categories && r.categories.length)
          state.categories[r.kind] = r.categories;
        if (r.refresh) delete state.countsRequested[r.kind];
        requestCategoryCounts(r.kind);
        if (r.refresh) {
          state.refreshing[r.kind] = false;
          state.lastRefresh[r.kind] = Date.now();
          state.refreshError[r.kind] = "";
        }
      }
    }
    delete state.requests[d.request];
    if (!r.update || state.page === r.kind) render();
    // Entering a section focuses its first real category (below Favorites /
    // Recently watched). Only when there is no such category does focus fall
    // back to the first content card, as before.
    if (!applyPendingCategoryFocus() && !state.pendingCategoryFocus) {
      const active = document.activeElement;
      if (
        !state.modal &&
        (state.page === r.kind || (r.episodes && state.page === "episodes")) &&
        (!active ||
          active === document.body ||
          ["organizeCatalog", "refreshLibrary", "backSeries"].includes(active.id))
      )
        document.querySelector("#content [data-open]")?.focus({
          preventScroll: true,
        });
    }
  } else if (type === "categoryCounts") {
    if (d.kind && d.counts) {
      const known = state.categoryCounts[d.kind] || (state.categoryCounts[d.kind] = {});
      let changed = false;
      for (const [id, value] of Object.entries(d.counts)) {
        const n = Number(value);
        if (Number.isFinite(n) && known[id] !== n) {
          known[id] = n;
          changed = true;
        }
      }
      // Progressive in-place update; render() preserves sidebar scroll
      // and focus, so counts landing never jump the list.
      if (changed && state.page === d.kind && !state.modal) render();
    }
  } else if (type === "refreshTimes") {
    if (state.connected && d.key === state.connected.key) {
      state.lastRefresh = d.times || state.lastRefresh;
      if (state.page === "home") render();
    }
  } else if (type === "expiryDiagnostics") {
    showExpiryDiagnostics(d);
  } else if (type === "subscription") {
    if (state.connected && d.key === state.connected.key) {
      const incoming = d.expiry || { status: "unknown", at: 0 };
      // A known date is never overwritten by a later "unknown".
      if (!(incoming.status === "unknown" && state.expiry.status === "dated"))
        state.expiry = incoming;
      renderProfileExpiry();
      if (state.page === "home") render();
    }
  } else if (type === "favoriteItems") {
    state.favoriteItems[d.kind] = d.items || [];
    render();
  } else if (type === "favoriteChannels") {
    state.favoriteChannels = d.items || [];
    render();
  } else if (type === "requestPreviewBounds") {
    requestAnimationFrame(reportPreviewBounds);
  } else if (type === "previewState") {
    if (!d.key || (state.connected && d.key === state.connected.key)) {
      state.previewUid = d.uid || "";
      state.previewName = d.name || "";
      if (state.page === "live") {
        render();
        if (!d.fullscreen) restorePlaybackFocus();
      }
    }
  } else if (type === "previewClosed") {
    state.previewUid = "";
    state.previewName = "";
    if (state.page === "live") render();
  } else if (type === "history") {
    state.history = d.items || [];
    state.progress = d.progress || state.history;
    render();
  } else if (type === "libraryReset") {
    state.favoriteChannels = [];
    state.history = [];
    state.category = "*";
    state.libraries = {};
    state.libraryComplete = {};
    state.pending = {};
    state.requests = {};
    state.errors = {};
    state.favoriteItems = {};
    state.progress = [];
    if (["live", "vod", "series"].includes(state.page))
      requestLibrary(state.page);
    render();
  } else if (type === "categorySelectMode") {
    if (d.kind === state.page && d.category && d.category !== "*") {
      state.categorySelect = { kind: d.kind, selected: [d.category] };
      render();
      const target = [...document.querySelectorAll("[data-category]")].find(
        (b) => b.dataset.category === d.category,
      );
      target?.focus({ preventScroll: true });
    }
  } else if (type === "categoryFocus") {
    // After hide/move/lock from the category options sheet, land back on the
    // moved category (or the next visible one after a hide).
    if (d.kind === state.page) {
      state.pendingCategoryFocus = {
        kind: d.kind,
        category: d.category || null,
        initial: false,
      };
      applyPendingCategoryFocus();
    }
  } else if (type === "sectionUnlocked") {
    state.parentalUnlocked = true;
    openPage(d.kind);
    if (d.category && d.category !== "*") {
      state.category = d.category;
      state.pendingCategoryFocus = {
        kind: d.kind,
        category: d.category,
        initial: false,
      };
      requestLibrary(d.kind, d.category);
      render();
    }
  } else if (type === "details") {
    const item = findItem(d.kind, d.uid);
    if (item) Object.assign(item, d);
    if (
      d.folder &&
      state.page === "episodes" &&
      state.episodeSeries &&
      state.episodeSeries.uid === d.uid
    ) {
      // Series overview on the episodes screen, enriched by get_series_info
      // (Xtream) or the catalogue row (MAC). Re-render keeps focus/scroll.
      state.episodeSeries = Object.assign({}, state.episodeSeries, d);
      if (!state.modal) render();
    }
    if (
      state.modal === "details" &&
      state.detailItem &&
      state.detailItem.uid === d.uid &&
      state.detailItem.kind === d.kind
    ) {
      state.detailLoading = false;
      showDetails(d, d.kind, false);
    }
  } else if (type === "downloads") {
    state.downloads = d.items || [];
    renderDownloads();
  } else if (type === "downloadStarted") {
    toast("بدأ التحميل…");
  } else if (type === "detailsError") {
    if (
      state.modal === "details" &&
      state.detailItem &&
      (!d.uid || state.detailItem.uid === d.uid)
    ) {
      state.detailLoading = false;
      state.detailError = d.message || "";
      const item = findItem(state.detailItem.kind, state.detailItem.uid);
      if (item) showDetails(item, state.detailItem.kind, false);
    } else toast(d.message);
  } else if (type === "favorite") {
    (state.favoriteItems[d.kind] || []).forEach((i) => {
      if (i.uid === d.uid) i.favorite = d.favorite;
    });
    state.history.forEach((i) => {
      if (i.uid === d.uid && i.kind === d.kind) i.favorite = d.favorite;
    });
    state.favoriteChannels.forEach((i) => {
      if (i.uid === d.uid && d.kind === "live") i.favorite = d.favorite;
    });
    Object.values(state.libraries).forEach((items) =>
      items.forEach((i) => {
        if (i.uid === d.uid && i.kind === d.kind) i.favorite = d.favorite;
      }),
    );
    if (state.episodes)
      state.episodes.forEach((i) => {
        if (i.uid === d.uid && d.kind === "series") i.favorite = d.favorite;
      });
    toast(d.favorite ? "أُضيف إلى المفضلة" : "أُزيل من المفضلة");
    render();
  } else if (type === "error") {
    idle();
    state.connecting = false;
    $("#saveAccount") && ($("#saveAccount").disabled = false);
    if (d.request === "connect" || !d.request) {
      if (state.startupPending) {
        showConnectionFailure(d);
        return;
      }
      for (const input of document.querySelectorAll("#accountForm input")) {
        input.removeAttribute("aria-invalid");
        input.classList.remove("invalid");
      }
      const fields =
        d.field === "credentials"
          ? ["user", "pass"]
          : d.field === "portal"
            ? ["url", "mac"]
            : [d.field];
      for (const name of fields) {
        const input = $("#f_" + name);
        if (input) {
          input.setAttribute("aria-invalid", "true");
          input.classList.add("invalid");
        }
      }
      const f = $("#formMessage");
      if (f) {
        f.textContent = d.message;
        if (d.suggestHttp && $("#f_url")) {
          const b = document.createElement("button");
          b.type = "button";
          b.className = "secondary protocol-fix";
          b.textContent = "استخدام HTTP (بدون تشفير) لهذا المنفذ";
          b.onclick = () => {
            const url = $("#f_url");
            url.value = url.value.replace(/^https:/i, "http:");
            f.textContent =
              "تم تعديل الرابط فقط؛ اضغط اتصال وحفظ لإعادة المحاولة.";
            url.focus();
          };
          f.appendChild(document.createElement("br"));
          f.appendChild(b);
        }
      } else toast(d.message);
    } else {
      const r = state.requests[d.request];
      if (r && !r.episodes) {
        const k = r.kind + ":" + r.category;
        if (state.pending[k] === d.request) {
          state.errors[k] = d.message;
          if (r.refresh) {
            state.refreshing[r.kind] = false;
            state.refreshError[r.kind] = d.message;
          }
          delete state.pending[k];
        }
        delete state.requests[d.request];
        render();
      } else toast(d.message);
    }
  } else if (type === "m3uFilePicked") {
    state.pickedM3uFile = d.file || "";
    const label = $("#m3uFileSelected");
    if (label)
      label.textContent =
        (state.language === "ar" ? "الملف المختار: " : "Chosen file: ") +
        (d.displayName || "playlist.m3u") +
        (d.count
          ? " · " + d.count + (state.language === "ar" ? " قناة/عنصر" : " entries")
          : "");
    const nameInput = $("#f_name");
    if (nameInput && !nameInput.value.trim() && d.displayName)
      nameInput.value = d.displayName.replace(/\.m3u8?$/i, "");
    const msg = $("#formMessage");
    if (msg) msg.textContent = "";
    const save = $("#saveAccount");
    if (save) save.focus();
  } else if (type === "m3uFileError") {
    const msg = $("#formMessage");
    if (msg) msg.textContent = d.message || "";
    else toast(d.message || "");
  } else if (type === "edit") showForm(d.mode, d);
  else if (type === "loading") loading(d.message);
  else if (type === "playbackClosed") {
    idle();
    restorePlaybackFocus();
  } else if (type === "toast") toast(d.message);
};
// One shared scroll timestamp for every long-press target. (1.19.2 added
// a document scroll listener per button; with a large catalogue that
// meant thousands of listeners firing on every scroll frame, which
// froze list scrolling on the phone.)
let lastListScrollSeq = 0,
  lastTouchEndedAt = 0;
document.addEventListener(
  "scroll",
  () => {
    lastListScrollSeq++;
  },
  { capture: true, passive: true },
);
function attachLongPress(button, action) {
  let timer,
    held = false,
    origin = null,
    keyHeld = false,
    activePointer = null,
    gestureCancelled = false,
    downScrollSeq = 0;
  const cancel = () => {
    clearTimeout(timer);
    timer = null;
  };
  const start = () => {
    held = false;
    cancel();
    // Fire while the key/touch is still held (not on release): the sheet
    // appears after ~600 ms of holding. The trailing release/click is
    // suppressed via `held` below, and the native sheet swallows the
    // still-held key's repeats/release so it cannot activate a row.
    timer = setTimeout(() => {
      timer = null;
      // A scroll that began after this touch went down means the user
      // is browsing, however still the finger looks now.
      if (gestureCancelled || lastListScrollSeq !== downScrollSeq) return;
      held = true;
      action();
    }, 600);
  };
  button.addEventListener("pointerdown", (e) => {
    if (e.button !== 0) return;
    if (activePointer !== null) {
      // Second finger: this is a scroll/pinch gesture, never a long-press.
      gestureCancelled = true;
      cancel();
      return;
    }
    activePointer = e.pointerId ?? "mouse";
    gestureCancelled = false;
    downScrollSeq = lastListScrollSeq;
    origin = { x: e.clientX, y: e.clientY };
    start();
  });
  button.addEventListener("pointermove", (e) => {
    if (activePointer === null || (e.pointerId ?? "mouse") !== activePointer)
      return;
    if (
      origin &&
      Math.hypot(e.clientX - origin.x, e.clientY - origin.y) > 10
    ) {
      gestureCancelled = true;
      cancel();
    }
  });
  // No pointerleave handler: leaving the element mid-scroll must not
  // clear the gesture (1.19.2 did, which re-armed the contextmenu path
  // below and popped the sheet while scrolling). Touch pointers have
  // implicit capture, so pointerup/pointercancel always end the gesture;
  // pointercancel is what the browser sends when a scroll takes over.
  ["pointerup", "pointercancel"].forEach((name) =>
    button.addEventListener(name, (e) => {
      if (
        activePointer !== null &&
        (e.pointerId ?? "mouse") !== activePointer
      )
        return;
      if (name === "pointercancel") gestureCancelled = true;
      activePointer = null;
      origin = null;
      lastTouchEndedAt = Date.now();
      cancel();
    }),
  );
  button.addEventListener("blur", () => {
    cancel();
    keyHeld = false;
  });
  button.addEventListener("contextmenu", (e) => {
    e.preventDefault();
    // Android WebView fires contextmenu for a long touch on its own
    // (~500 ms), even mid-scroll after the finger pauses, and it can
    // report button 2 — so button alone cannot tell it from a mouse
    // right-click. Any touch involvement (active, cancelled, scrolled,
    // or ended moments ago) suppresses it; the 600 ms stationary-hold
    // timer is the only touch path to the sheet. A genuine mouse
    // right-click has no touch around it and opens immediately.
    if (
      e.pointerType === "touch" ||
      e.pointerType === "pen" ||
      activePointer !== null ||
      gestureCancelled ||
      Date.now() - lastTouchEndedAt < 800
    )
      return;
    cancel();
    if (!held) {
      held = true;
      action();
    }
  });
  button.addEventListener("keydown", (e) => {
    if (e.key === "ContextMenu" || (e.shiftKey && e.key === "F10")) {
      e.preventDefault();
      cancel();
      held = true;
      action();
      return;
    }
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      if (!keyHeld) {
        keyHeld = true;
        gestureCancelled = false;
        downScrollSeq = lastListScrollSeq;
        start();
      }
    }
  });
  button.addEventListener("keyup", (e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      keyHeld = false;
      cancel();
      // Long-press already fired while held; its release must not click.
      // `held` stays set so the synthetic click below is swallowed too.
      if (!held) button.click();
    }
  });
  button.addEventListener(
    "click",
    (e) => {
      if (held) {
        e.stopImmediatePropagation();
        e.preventDefault();
        held = false;
      }
    },
    true,
  );
}
window.onNativeBack = function () {
  if (state.startupPending || !state.nativeReady) return false;
  if (state.searchOpen && !state.modal) {
    state.searchOpen = false;
    render();
    $("#toggleSectionSearch")?.focus();
    return true;
  }
  if (!state.deviceMode) return false;
  if (!$("#loader").classList.contains("hidden")) call("cancelPlay");
  idle();
  if (!state.connected) {
    if (state.modal && state.modal !== "accounts") {
      showAccounts();
      return true;
    }
    return false;
  }
  if (state.modal) {
    closeModal();
    return true;
  }
  if (categorySelectMode()) {
    exitCategorySelect(state.categorySelect.selected[0]);
    return true;
  }
  if (state.page !== "home") {
    if (state.page === "episodes") backFromEpisodes();
    else openPage("home", false, false);
    return true;
  }
  return false;
};
function focusables() {
  const scope = state.modal ? $("#modal") : document;
  return [...scope.querySelectorAll("button,input,select")].filter(
    (e) =>
      !e.disabled &&
      e.tabIndex >= 0 &&
      // Inside a modal, controls below the fold are still reachable by
      // scrolling; requiring layout rects dropped them from navigation.
      (state.modal || e.getClientRects().length) &&
      getComputedStyle(e).visibility !== "hidden" &&
      getComputedStyle(e).display !== "none",
  );
}
document.addEventListener("pointerdown", () => {
  if (state.pendingCategoryFocus?.initial) state.pendingCategoryFocus = null;
  state.pendingItemFocus = null;
});
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape") {
    e.preventDefault();
    window.onNativeBack();
    return;
  }
  if (!["ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight"].includes(e.key))
    return;
  // The user grabbed the remote while the section was still loading; do not
  // steal focus to the first category when the catalogue arrives.
  if (state.pendingCategoryFocus?.initial) state.pendingCategoryFocus = null;
  state.pendingItemFocus = null;
  const active = document.activeElement,
    vertical = e.key === "ArrowUp" || e.key === "ArrowDown";
  // A focused <select> used to swallow every arrow (native value change),
  // trapping remote focus so controls below it (language/theme/font in
  // Settings) could never be reached. Left/Right now cycle the value and
  // Up/Down move focus on, like every other control.
  if (active && active.tagName === "SELECT" && !vertical) {
    e.preventDefault();
    const step =
      (e.key === "ArrowRight") ===
      (document.documentElement.dir !== "rtl")
        ? 1
        : -1;
    const next = Math.min(
      active.options.length - 1,
      Math.max(0, active.selectedIndex + step),
    );
    if (next !== active.selectedIndex) {
      active.selectedIndex = next;
      active.dispatchEvent(new Event("change", { bubbles: true }));
      active.dispatchEvent(new Event("input", { bubbles: true }));
    }
    return;
  }
  // Text inputs keep Left/Right for the caret; checkboxes navigate normally.
  if (
    active &&
    active.tagName === "INPUT" &&
    !["checkbox", "radio"].includes(active.type) &&
    !vertical
  )
    return;
  const candidates = focusables();
  const focusTargetEl = (el) => {
    el.focus({ preventScroll: true });
    el.scrollIntoView({
      block: vertical ? "center" : "nearest",
      inline: "nearest",
      behavior: "auto",
    });
  };
  // Multi-select mode: explicit remote path list -> action bar -> list.
  // Geometric navigation stranded focus in the poster pane and the
  // fixed bottom bar was effectively unreachable on TV.
  const selectMode = categorySelectMode();
  if (selectMode && !state.modal) {
    const barButtons = [
      ...document.querySelectorAll("[data-bulk-action]"),
    ].filter((b) => !b.disabled);
    const chips = [...document.querySelectorAll("[data-category]")];
    if (active && active.dataset && active.dataset.bulkAction) {
      e.preventDefault();
      if (vertical) {
        if (e.key === "ArrowUp") {
          const back =
            chips.find((c) => c.dataset.category === selectMode.returnCategory) ||
            chips.find((c) => c.dataset.category === selectMode.selected[0]) ||
            chips[0];
          if (back) focusTargetEl(back);
        }
        return;
      }
      const at = barButtons.indexOf(active);
      const rtl = document.documentElement.dir === "rtl";
      const step = (e.key === "ArrowRight") === !rtl ? 1 : -1;
      const next = barButtons[at + step];
      if (next) focusTargetEl(next);
      return;
    }
    if (active && active.dataset && active.dataset.category && vertical) {
      const at = chips.indexOf(active);
      const next = chips[at + (e.key === "ArrowDown" ? 1 : -1)];
      if (next) {
        e.preventDefault();
        focusTargetEl(next);
        return;
      }
      if (e.key === "ArrowDown" && barButtons.length) {
        e.preventDefault();
        selectMode.returnCategory = active.dataset.category;
        focusTargetEl(barButtons[0]);
        return;
      }
      // ArrowUp on the first chip falls through to the header.
    } else if (e.key === "ArrowDown" && barButtons.length) {
      // From the channel/poster pane: Down with nothing below enters
      // the action bar instead of stranding focus.
      const a = active.getBoundingClientRect();
      const below = candidates.some(
        (c) =>
          c !== active &&
          !(c.dataset && c.dataset.bulkAction) &&
          c.getBoundingClientRect().top > a.bottom + 4,
      );
      if (!below) {
        e.preventDefault();
        if (!selectMode.returnCategory)
          selectMode.returnCategory = selectMode.selected[0];
        focusTargetEl(barButtons[0]);
        return;
      }
    }
  }
  if (!candidates.length) return;
  e.preventDefault();
  if (!candidates.includes(active)) {
    const remembered = focusTarget(lastFocusIdentity);
    (remembered && candidates.includes(remembered)
      ? remembered
      : candidates[0]
    ).focus({ preventScroll: true });
    return;
  }
  // Inside a modal, Up/Down follow DOM order: every control (selects and
  // checkboxes included) is reachable in a predictable sequence and the
  // modal scrolls with focus.
  if (state.modal && vertical) {
    const at = candidates.indexOf(active),
      next = candidates[at + (e.key === "ArrowDown" ? 1 : -1)];
    if (next) focusTargetEl(next);
    return;
  }
  // Home rows navigate deterministically row by row. Pure geometry
  // (distance + 3.5x horizontal offset) let a wide pill below win over
  // the narrower Recently watched cards in between, so Down from
  // "Refresh content" jumped straight to "Programme guide".
  if (state.page === "home" && vertical && active.closest("#content")) {
    const rows = [
      '[data-section="live"],[data-section="vod"],[data-section="series"],[data-dashboard-action="settings"]',
      '[data-dashboard-action="guide"],[data-dashboard-action="accounts"],[data-dashboard-action="refresh"]',
      ".home-pill",
      ".home-recents-row .open-card",
    ].map((sel) =>
      [...document.querySelectorAll(sel)].filter((el) =>
        candidates.includes(el),
      ),
    );
    const isLive = active.dataset && active.dataset.section === "live";
    const rowAt = rows.findIndex((row) => row.includes(active));
    if (rowAt >= 0) {
      const step = e.key === "ArrowDown" ? 1 : -1;
      let target = null;
      const from = isLive && step > 0 ? 1 : rowAt;
      for (let r = from + step; r >= 0 && r < rows.length; r += step) {
        if (!rows[r].length) continue; // e.g. no recents: skip cleanly
        // Entering Recently watched always lands on its first card
        // (leftmost in English, first in RTL order), not the nearest
        // by centre, which dropped focus on the second card.
        if (r === 3) {
          target = rows[r][0];
          break;
        }
        const a = active.getBoundingClientRect(),
          ax = a.x + a.width / 2;
        target = rows[r].reduce((bestEl, el) => {
          const b = el.getBoundingClientRect(),
            bx = b.x + b.width / 2,
            best = bestEl.getBoundingClientRect();
          return Math.abs(bx - ax) <
            Math.abs(best.x + best.width / 2 - ax)
            ? el
            : bestEl;
        }, rows[r][0]);
        break;
      }
      if (target) {
        focusTargetEl(target);
        return;
      }
      // Down past the last row stays put; Up from the tiles falls
      // through to geometric navigation toward the header.
      if (step > 0) return;
    }
  }
  const a = active.getBoundingClientRect(),
    ax = a.x + a.width / 2,
    ay = a.y + a.height / 2;
  let best = null,
    score = Infinity;
  for (const target of candidates) {
    if (target === active) continue;
    const b = target.getBoundingClientRect(),
      dx = b.x + b.width / 2 - ax,
      dy = b.y + b.height / 2 - ay,
      horizontal = !vertical;
    const main = horizontal ? dx : dy,
      cross = horizontal ? dy : dx;
    if (e.key === "ArrowLeft" || e.key === "ArrowUp" ? main >= -4 : main <= 4)
      continue;
    const value =
      Math.abs(main) +
      Math.abs(cross) * 3.5 +
      (Math.abs(cross) > Math.abs(main) ? 400 : 0);
    if (value < score) {
      best = target;
      score = value;
    }
  }
  if (!best && vertical) {
    const at = candidates.indexOf(active);
    best = candidates[at + (e.key === "ArrowDown" ? 1 : -1)] || null;
  }
  if (best) focusTargetEl(best);
});
document
  .querySelectorAll(".nav[data-page]")
  .forEach((b) => (b.onclick = () => openPage(b.dataset.page)));
$("#libraryBack").onclick = () =>
  state.page === "episodes" ? backFromEpisodes() : openPage("home", false, false);
$("#homeSearch").onclick = () => {
  openPage("live");
  state.pendingCategoryFocus = null;
  state.searchOpen = true;
  render();
  $("#sectionSearch")?.focus();
};
$("#refreshButton").onclick = refreshAllContent;
$("#welcomeButton").onclick = showAccounts;
$("#settingsButton").onclick = showSettings;
$("#themeButton").onclick = () => {
  state.theme = state.theme === "dark" ? "light" : "dark";
  applyAppearance();
  call("theme", { theme: state.theme });
};
$("#closeModal").onclick = closeModal;
$("#modal").addEventListener("click", (e) => {
  if (e.target.id === "modal") closeModal();
});
function clock() {
  const now = new Date(),
    locale = state.language === "ar" ? "ar" : "en-GB";
  const time = formatClockTime(now, state.language === "ar"),
    date = now.toLocaleDateString(locale, {
      weekday: "long",
      year: "numeric",
      month: "long",
      day: "numeric",
      calendar: "gregory",
    });
  for (const [id, value] of [
    ["clock", time],
    ["homeTime", time],
    ["homeDate", date],
    ["headerDate", date],
  ]) {
    const node = $("#" + id);
    if (node && node.textContent !== value) node.textContent = value;
  }
}
document.addEventListener(
  "error",
  (e) => {
    if (
      e.target &&
      e.target.matches("img.channel-logo,img.poster-image,img.recent-image")
    ) {
      const fallbackSrc = e.target.dataset && e.target.dataset.fallbackSrc;
      if (fallbackSrc && e.target.src !== fallbackSrc) {
        e.target.dataset.fallbackSrc = "";
        e.target.src = fallbackSrc;
        return;
      }
      const slot = e.target.parentElement;
      e.target.closest(".text-card")?.classList.remove("has-artwork");
      e.target.remove();
      if (slot) {
        const text = document.createElement("span");
        text.className = slot.classList.contains("logo-slot")
          ? "logo-fallback"
          : "poster-fallback";
        text.textContent = slot.classList.contains("logo-slot")
          ? "TV"
          : (e.target.dataset.fallbackTitle || "—").slice(0, 1);
        slot.appendChild(text);
      }
    }
  },
  true,
);
window.formatClockTime = formatClockTime;
clock();
setInterval(clock, 1000);
I18n.setLanguage("en");
render();
call("ready");

let previewLayoutPending = false;
function schedulePreviewLayout() {
  if (previewLayoutPending) return;
  previewLayoutPending = true;
  requestAnimationFrame(() => {
    previewLayoutPending = false;
    reportPreviewBounds();
  });
}
window.addEventListener("resize", schedulePreviewLayout);
document.addEventListener("scroll", schedulePreviewLayout, true);
