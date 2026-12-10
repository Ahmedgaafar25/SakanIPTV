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
const tail = css.slice(css.lastIndexOf("1.16.5: one clean focus frame"));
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
assert(tail.includes("#f5c542"), "dark theme keeps the yellow frame");

console.log(
  "Category checks passed: first-real-category focus (live+movies), lock indicator, long-press options payload, pseudo-row exclusion, short-press select, categoryFocus return, mobile no-force, single focus frame CSS",
);
