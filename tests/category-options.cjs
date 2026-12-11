const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

function boot(deviceMode) {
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
  event("state", { deviceMode, language: "en", accounts: [] });
  event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  const catalog = (kind, categories, items) => {
    const req = calls.filter((c) => c[0] === "catalog").at(-1)[1].request;
    event("catalogStart", { request: req, kind, categories });
    event("catalogChunk", { request: req, kind, items });
    event("catalogEnd", { request: req, kind });
  };
  return { dom, w, d, calls, errors, event, catalog };
}

// TV: entering Live focuses the first real category, below All/Favorites/Recent.
const b = boot("tv");
b.d.querySelector("[data-section=live]").click();
b.catalog(
  "live",
  [
    { id: "*", name: "All" },
    { id: "7", name: "Drama", locked: true },
    { id: "8", name: "Sports" },
  ],
  [{ id: "1", uid: "item:1", kind: "live", name: "Ch", category: "8" }],
);
assert.equal(
  b.d.activeElement.dataset.category,
  "7",
  "focus lands on first real category, skipping pseudo-rows",
);
assert(
  b.d.querySelector('[data-category="7"]').textContent.includes("🔒"),
  "locked category shows a lock indicator",
);
assert(
  !b.d.querySelector('[data-category="8"]').textContent.includes("🔒"),
  "unlocked category has no lock indicator",
);

// Long-press (context menu) on a real category opens its options; the
// trailing click must not select/open the category.
const drama = b.d.querySelector('[data-category="7"]');
const catalogBefore = b.calls.filter((c) => c[0] === "catalog").length;
drama.dispatchEvent(
  new b.w.MouseEvent("contextmenu", { bubbles: true, cancelable: true }),
);
const options = b.calls.filter((c) => c[0] === "categoryOptions");
assert.equal(options.length, 1, "long-press opens category options");
assert.deepEqual(options[0][1], {
  kind: "live",
  category: "7",
  name: "Drama",
  visible: ["7", "8"],
});
drama.click();
assert.equal(
  b.calls.filter((c) => c[0] === "catalog").length,
  catalogBefore,
  "release after long-press does not open the category",
);

// Pseudo-rows (Favorites) get no category options sheet.
b.d
  .querySelector('[data-live-filter="favorites"]')
  .dispatchEvent(
    new b.w.MouseEvent("contextmenu", { bubbles: true, cancelable: true }),
  );
assert.equal(
  b.calls.filter((c) => c[0] === "categoryOptions").length,
  1,
  "no options sheet for Favorites pseudo-row",
);

// Short remote OK press still selects the category.
const sports = b.d.querySelector('[data-category="8"]');
sports.focus();
sports.dispatchEvent(
  new b.w.KeyboardEvent("keydown", { key: "Enter", bubbles: true, cancelable: true }),
);
sports.dispatchEvent(
  new b.w.KeyboardEvent("keyup", { key: "Enter", bubbles: true, cancelable: true }),
);
assert(
  b.calls.some((c) => c[0] === "catalog" && c[1].category === "8"),
  "short press opens the category",
);

// Native categoryFocus (after hide/move/lock) returns focus to that row.
b.event("categoryFocus", { kind: "live", category: "8" });
assert.equal(b.d.activeElement.dataset.category, "8");

// Movies: first real category focused on entry too.
b.d.querySelector('[data-page="home"]').click();
b.d.querySelector("[data-section=vod]").click();
b.catalog(
  "vod",
  [
    { id: "*", name: "All" },
    { id: "3", name: "Action" },
    { id: "4", name: "Comedy" },
  ],
  [{ id: "9", uid: "item:9", kind: "vod", name: "Film", category: "3" }],
);
assert.equal(b.d.activeElement.dataset.category, "3");
// Header theme toggle sits beside Settings, flips immediately and persists
// via the native "theme" action; icon/aria follow the active theme.
const themeButton = b.d.querySelector("#themeButton");
assert(themeButton, "theme toggle exists in header");
assert.equal(
  themeButton.nextElementSibling.id,
  "settingsButton",
  "theme toggle is beside the settings button",
);
assert.equal(b.d.documentElement.dataset.theme, "light");
assert.equal(themeButton.getAttribute("aria-label"), "Dark mode");
themeButton.click();
assert.equal(b.d.documentElement.dataset.theme, "dark", "toggle applies dark immediately");
assert.deepEqual(b.calls.filter((c) => c[0] === "theme").at(-1)[1], { theme: "dark" });
assert.equal(themeButton.getAttribute("aria-label"), "Light mode");
assert.equal(themeButton.getAttribute("aria-pressed"), "true");
themeButton.click();
assert.equal(b.d.documentElement.dataset.theme, "light");
assert.deepEqual(b.calls.filter((c) => c[0] === "theme").at(-1)[1], { theme: "light" });

// Keyboard long-press on a category fires while OK is still held.
const realSet = b.w.setTimeout.bind(b.w), realClear = b.w.clearTimeout.bind(b.w);
const timers = new Map(); let timerId = 500000;
b.w.setTimeout = (f, ms) => { if (ms === 600) { timers.set(++timerId, f); return timerId; } return realSet(f, ms); };
b.w.clearTimeout = (k) => { if (timers.has(k)) timers.delete(k); else realClear(k); };
const sportsRow = b.d.querySelector('[data-category="4"]');
sportsRow.focus();
const optionsBefore = b.calls.filter((c) => c[0] === "categoryOptions").length;
const catalogCountBefore = b.calls.filter((c) => c[0] === "catalog").length;
sportsRow.dispatchEvent(new b.w.KeyboardEvent("keydown", { key: "Enter", bubbles: true, cancelable: true }));
for (const [k, f] of [...timers]) { timers.delete(k); f(); }
assert.equal(
  b.calls.filter((c) => c[0] === "categoryOptions").length,
  optionsBefore + 1,
  "category options open while OK still held, before keyup",
);
sportsRow.dispatchEvent(new b.w.KeyboardEvent("keyup", { key: "Enter", bubbles: true, cancelable: true }));
sportsRow.click();
assert.equal(
  b.calls.filter((c) => c[0] === "catalog").length,
  catalogCountBefore,
  "release after category long-press does not open the category",
);

assert.deepEqual(b.errors, []);
b.dom.window.close();

// Mobile: no forced category focus / scroll jump on entry.
const m = boot("mobile");
m.d.querySelector("[data-section=live]").click();
m.catalog(
  "live",
  [
    { id: "*", name: "All" },
    { id: "7", name: "Drama" },
  ],
  [{ id: "1", uid: "item:1", kind: "live", name: "Ch", category: "7" }],
);
assert.notEqual(
  m.d.activeElement.dataset && m.d.activeElement.dataset.category,
  "7",
  "mobile entry does not force category focus",
);
assert.deepEqual(m.errors, []);
m.dom.window.close();

// Single focus frame: card outline only, inner button outline suppressed.
const css = fs.readFileSync("app/src/main/assets/app.css", "utf8");
const tail = css.slice(css.lastIndexOf("1.16.6: exactly one focus frame"));
assert(tail.includes(".recent-card:focus-within"), "recent card frame rule");
assert(tail.includes(".poster:focus-within"), "poster frame rule");
assert(
  /\.recent-card \.open-card:focus,[\s\S]*?outline: none/.test(tail),
  "inner recent button outline suppressed",
);
assert(
  /\.poster \.open-card:focus,[\s\S]*?outline: none/.test(tail),
  "inner poster button outline suppressed",
);
assert(tail.includes("var(--focus)"), "dark theme keeps the electric-blue frame");
assert(!tail.includes("#f5c542"), "no yellow focus left in web UI");
// Regression: dark inner-button rules must outrank the earlier
// html[data-theme="dark"] .open-card:focus / .poster .open-card:focus
// rules that drew the second nested frame in 1.16.5.
for (const sel of [
  'html[data-theme="dark"] .recent-card .open-card:focus',
  'html[data-theme="dark"] .poster .open-card:focus',
  'html[data-theme="dark"] .channel .open-card:focus',
  'html[data-theme="dark"] .recent-card:focus-within',
])
  assert(tail.includes(sel), "dark single-frame rule present: " + sel);
assert(
  /html\[data-theme="dark"\] \.poster \.open-card:focus,[\s\S]*?outline: none;[\s\S]*?box-shadow: none;[\s\S]*?border-color: transparent/.test(
    tail,
  ),
  "inner button outline, shadow and border all suppressed in dark theme",
);

console.log(
  "Category checks passed: first-real-category focus (live+movies), lock indicator, long-press options payload, pseudo-row exclusion, short-press select, categoryFocus return, mobile no-force, single focus frame CSS (dark specificity), theme toggle, hold-to-open timing",
);
