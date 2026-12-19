const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

// 1.20.0 home: tall Live tile + 3x2 neon grid, Favorites/Recent pills,
// small recently-watched posters. DPAD rows are deterministic:
// [live,movies,series,settings] -> [guide,accounts,refresh] -> pills
// -> recents (first card on entry). Down from the tall Live tile skips
// the second grid row and lands on the pills.
function boot(language) {
  const errors = [];
  const vc = new VirtualConsole();
  vc.on("jsdomError", (e) => errors.push(e.message));
  const dom = new JSDOM(
    fs.readFileSync("app/src/main/assets/index.html", "utf8"),
    {
      url: "https://sakan.local/",
      runScripts: "outside-only",
      pretendToBeVisual: true,
      virtualConsole: vc,
    },
  );
  const w = dom.window;
  const d = w.document;
  const calls = [];
  w.Sakan = { call: (a, p) => calls.push([a, JSON.parse(p)]) };
  w.HTMLElement.prototype.scrollIntoView = function () {};
  for (const n of ["i18n.js", "app.js"])
    w.eval(fs.readFileSync("app/src/main/assets/" + n, "utf8"));
  const event = (type, data) => w.NativeEvents({ type, data });
  event("state", { deviceMode: "tv", language, accounts: [] });
  event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  return { dom, w, d, calls, errors, event };
}

function layout(d) {
  const place = (el, x, y, width, height) => {
    el.getBoundingClientRect = () => ({
      x, y, left: x, top: y, width, height, right: x + width, bottom: y + height,
    });
    el.getClientRects = () => [el.getBoundingClientRect()];
  };
  place(d.querySelector('[data-section="live"]'), 40, 0, 340, 420);
  const grid = [
    '[data-section="vod"]', '[data-section="series"]',
    '[data-dashboard-action="settings"]', '[data-dashboard-action="guide"]',
    '[data-dashboard-action="accounts"]', '[data-dashboard-action="refresh"]',
  ];
  grid.forEach((sel, i) =>
    place(d.querySelector(sel), 420 + (i % 3) * 300, Math.floor(i / 3) * 220, 280, 200));
  [...d.querySelectorAll(".home-pill")].forEach((el, i) =>
    place(el, 900 + i * 220, 450, 200, 44));
  [...d.querySelectorAll(".home-recents-row .open-card")].forEach((el, i) =>
    place(el, 40 + i * 190, 520, 175, 150));
  for (const el of d.querySelectorAll("button,input,select")) {
    if (!el.getClientRects || !el.getClientRects().length) place(el, 0, -200, 80, 40);
  }
}

function key(b, k) {
  b.d.activeElement.dispatchEvent(
    new b.w.KeyboardEvent("keydown", { key: k, bubbles: true, cancelable: true }),
  );
}

for (const language of ["en", "ar"]) {
  const b = boot(language);
  const d = b.d;
  b.event("history", {
    items: [10, 9, 8, 7, 6, 5, 4].map((n) => ({
      id: String(n),
      uid: "item:" + n,
      kind: "series",
      name: "S1 Episode " + n,
      parent: "Show",
      watchedAt: n,
      positionMs: 300000,
      durationMs: 600000,
    })),
  });
  assert.equal(d.querySelectorAll(".home-tile").length, 7, language + " seven tiles");
  assert.equal(d.querySelectorAll(".home-recents .recent-card").length, 7);
  assert.equal(d.querySelector(".recent-card .watch-percent").textContent, "50%");
  layout(d);
  const cards = [...d.querySelectorAll(".home-recents-row .open-card")];

  // Movies -> Programme guide -> pills -> first recent card.
  d.querySelector('[data-section="vod"]').focus();
  key(b, "ArrowDown");
  assert.equal(d.activeElement.dataset.dashboardAction, "guide", language + " movies->guide");
  key(b, "ArrowDown");
  assert(d.activeElement.classList.contains("home-pill"), language + " guide->pill");
  key(b, "ArrowDown");
  assert.equal(d.activeElement, cards[0], language + " pill->first recent card");
  // Down past the last row stays put.
  key(b, "ArrowDown");
  assert.equal(d.activeElement, cards[0], language + " last row stays");
  // Up is symmetric back to the grid.
  key(b, "ArrowUp");
  assert(d.activeElement.classList.contains("home-pill"), language + " recents->pill");
  key(b, "ArrowUp");
  assert(d.activeElement.dataset.dashboardAction, language + " pill->grid row2");
  key(b, "ArrowUp");
  assert(d.activeElement.classList.contains("home-tile"), language + " grid row2->row1");

  // Tall Live tile: Down goes straight to the pills, not row 2.
  d.querySelector('[data-section="live"]').focus();
  key(b, "ArrowDown");
  assert(d.activeElement.classList.contains("home-pill"), language + " live->pill");

  // Settings (row 1) -> Refresh (row 2) -> pills -> first card.
  layout(d);
  d.querySelector('[data-dashboard-action="settings"]').focus();
  key(b, "ArrowDown");
  assert.equal(d.activeElement.dataset.dashboardAction, "refresh", language + " settings->refresh");
  key(b, "ArrowDown");
  assert(d.activeElement.classList.contains("home-pill"), language + " refresh->pill");
  key(b, "ArrowDown");
  assert.equal(d.activeElement, cards[0], language + " refresh path->first card");

  // Favorites pill opens the live favorites filter; Recent pill focuses
  // the first poster.
  layout(d);
  d.querySelector('[data-dashboard-action="recent"]').click();
  assert.equal(d.activeElement, cards[0], language + " recent pill focuses first card");
  d.querySelector('[data-dashboard-action="favorites"]').click();
  assert(d.querySelector('[data-live-filter="favorites"]'), language + " favorites pill opens live");
  assert.equal(
    d.querySelector('[data-live-filter="favorites"]').getAttribute("aria-pressed"),
    "true",
    language + " favorites filter active",
  );
  d.querySelector('[data-page="home"]').click();

  // Empty recents: section stays with an empty note, row skipped cleanly.
  b.event("history", { items: [] });
  assert.equal(d.querySelectorAll(".home-recents .recent-card").length, 0);
  assert(d.querySelector(".home-recents-empty"));
  layout(d);
  d.querySelector('[data-dashboard-action="guide"]').focus();
  key(b, "ArrowDown");
  assert(d.activeElement.classList.contains("home-pill"), language + " no recents guide->pill");
  key(b, "ArrowDown");
  assert(d.activeElement.classList.contains("home-pill"), language + " no recents pill stays");
  key(b, "ArrowUp");
  assert(d.activeElement.dataset.dashboardAction, language + " no recents pill->grid");

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
}
// Focus border must not be clipped by the recents scroll container.
const css = fs.readFileSync("app/src/main/assets/app.css", "utf8");
const rowRule = css.match(/\.home-recents-row \{([^}]*)\}/)[1];
assert.ok(rowRule.includes("padding: 0.5rem 0.55rem 0.8rem"), "recents row padding clears focus outline");
assert.ok(rowRule.includes("scroll-padding-inline: 0.55rem"), "recents scroll padding keeps border visible");
assert.ok(css.includes("calc((100% - 4.8rem) / 7)"), "seven small posters across");
// 1.20.2 spacing: refresh label pinned inside its card (old top:100%
// pushed it into the gap), clear gaps, equal rows, tidy portrait header.
assert.ok(css.includes(".home-section .refresh-state { top: auto;"), "refresh label inside card, not between cards");
assert.ok(css.includes(".home-menu { gap: 1.4rem;"), "TV home gap");
assert.ok(css.includes(".home-grid { gap: 1.4rem; grid-auto-rows: 1fr; }"), "equal grid rows with gap");
assert.ok(css.includes(".home-menu { gap: 1rem; margin-top: 0.7rem; }"), "portrait home gap");
assert.ok(css.includes(".home-page .master-search > span:last-child { display: none; }"), "search icon kept, label hidden on narrow screens");
console.log("Home navigation checks passed: 7 neon tiles, live->pills->first recent, favorites/recent pills, empty recents, EN+AR");
