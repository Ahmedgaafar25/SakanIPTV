const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

// Home DPAD rows: Down from "Refresh content" must land on Recently
// watched, not jump to "Programme guide" (geometry scoring let the
// wide pill below beat the narrower recents cards).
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

// Photo-like geometry: wide refresh/guide pills share a centre column,
// recents cards are narrower and offset, so old scoring skipped them.
function layout(d) {
  const place = (sel, x, y, width, height, gap) =>
    [...d.querySelectorAll(sel)].forEach((el, i) => {
      const left = x + i * (width + gap);
      el.getBoundingClientRect = () => ({
        x: left,
        y,
        left,
        top: y,
        width,
        height,
        right: left + width,
        bottom: y + height,
      });
      el.getClientRects = () => [el.getBoundingClientRect()];
    });
  place(".home-tile", 100, 0, 360, 200, 40);
  place(".section-refresh", 100, 220, 360, 50, 40);
  place(".home-recents-row .open-card", 520, 320, 200, 180, 20);
  place("[data-dashboard-action]", 60, 560, 460, 60, 40);
  // Everything else (header/sidebar) sits far above.
  for (const el of d.querySelectorAll("button,input,select")) {
    if (!el.getClientRects || !el.getClientRects().length) {
      el.getBoundingClientRect = () => ({
        x: 0, y: -200, left: 0, top: -200, width: 80, height: 40,
        right: 80, bottom: -160,
      });
      el.getClientRects = () => [el.getBoundingClientRect()];
    }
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
    items: [10, 9, 8, 7].map((n) => ({
      id: String(n),
      uid: "item:" + n,
      kind: "series",
      name: "S1 Episode " + n,
      parent: "Show",
      watchedAt: n,
    })),
  });
  assert.equal(d.querySelectorAll(".home-recents .recent-card").length, 4);
  layout(d);

  // Tile -> refresh pill -> recents card -> Programme guide, first try.
  d.querySelector('[data-section="live"]').focus();
  key(b, "ArrowDown");
  assert.equal(d.activeElement.dataset.refreshKind, "live", language + " tile->refresh");
  key(b, "ArrowDown");
  assert(
    d.activeElement.closest(".home-recents-row"),
    language + " refresh->recents, got " + d.activeElement.outerHTML.slice(0, 120),
  );
  const recent = d.activeElement;
  // Entering recents lands on the FIRST card, not the nearest/second.
  assert.equal(
    recent,
    d.querySelector(".home-recents-row .open-card"),
    language + " refresh->first recent card",
  );
  key(b, "ArrowDown");
  assert(d.activeElement.dataset.dashboardAction, language + " recents->shortcuts row");
  d.querySelector('[data-dashboard-action="guide"]').focus();
  // Down past the last row stays put.
  key(b, "ArrowDown");
  assert.equal(d.activeElement.dataset.dashboardAction, "guide", language + " last row stays");
  // Up is symmetric.
  key(b, "ArrowUp");
  assert(d.activeElement.closest(".home-recents-row"), language + " guide->recents");
  key(b, "ArrowUp");
  assert(d.activeElement.classList.contains("section-refresh"), language + " recents->refresh");
  key(b, "ArrowUp");
  assert(d.activeElement.classList.contains("home-tile"), language + " refresh->tile");
  assert(recent !== d.activeElement);

  // Even from the third refresh pill, recents entry is the first card.
  layout(d);
  d.querySelector('[data-refresh-kind="series"]').focus();
  key(b, "ArrowDown");
  assert(d.activeElement.closest(".home-recents-row"), language + " series refresh->recents");
  const cards = [...d.querySelectorAll(".home-recents-row .open-card")];
  assert.equal(d.activeElement, cards[0], language + " first recent card from series refresh");
  // Up into recents from the shortcuts row also lands on the first card.
  d.querySelector('[data-dashboard-action="guide"]').focus();
  key(b, "ArrowUp");
  assert.equal(d.activeElement, cards[0], language + " guide->first recent card");

  // Background re-render keeps the same deterministic path.
  b.event("history", {
    items: [{ id: "11", uid: "item:11", kind: "series", name: "S1 Episode 11", parent: "Show", watchedAt: 11 }],
  });
  layout(d);
  d.querySelector('[data-refresh-kind="live"]').focus();
  key(b, "ArrowDown");
  assert(d.activeElement.closest(".home-recents-row"), language + " after re-render refresh->recents");

  // Empty recents: row skipped cleanly both ways.
  b.event("history", { items: [] });
  assert.equal(d.querySelectorAll(".home-recents").length, 0);
  layout(d);
  d.querySelector('[data-refresh-kind="live"]').focus();
  key(b, "ArrowDown");
  assert.equal(d.activeElement.dataset.dashboardAction, "guide", language + " no recents refresh->guide");
  key(b, "ArrowUp");
  assert(d.activeElement.classList.contains("section-refresh"), language + " no recents guide->refresh");

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
}
// Focus border must not be clipped by the recents scroll container:
// inline padding exceeds the 3px outline + 2px offset on the first card.
const css = fs.readFileSync("app/src/main/assets/app.css", "utf8");
const rowRule = css.match(/\.home-recents-row \{([^}]*)\}/)[1];
assert.ok(rowRule.includes("padding: 0.5rem 0.55rem 0.8rem"), "recents row padding clears focus outline");
assert.ok(rowRule.includes("scroll-padding-inline: 0.55rem"), "recents scroll padding keeps border visible");
console.log("Home navigation checks passed: refresh->first recent->guide and back, border padding, re-render, empty recents, EN+AR");
