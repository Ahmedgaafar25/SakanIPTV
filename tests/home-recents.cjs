const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

function boot() {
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
  for (const n of ["i18n.js", "app.js"]) {
    w.eval(fs.readFileSync("app/src/main/assets/" + n, "utf8"));
  }
  return {
    dom,
    w,
    d,
    calls,
    errors,
    event: (type, data) => w.NativeEvents({ type, data }),
  };
}

const b = boot();
b.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
b.event("connected", { key: "test", name: "Test", mode: "XTREAM" });

// Empty history: no recents row on Home, and no catalogue fetch is triggered.
assert.equal(b.d.querySelectorAll(".home-recents .recent-card").length, 0);
assert(b.d.querySelector(".home-recents-empty"));
assert.equal(b.calls.filter((c) => c[0] === "catalog").length, 0);

// Mixed history, deliberately out of order with a duplicate and a series folder.
const items = [
  {
    kind: "vod",
    uid: "item:9",
    name: "Old movie",
    cover: "https://example.test/m.jpg",
    watchedAt: 100,
    positionMs: 60000,
    durationMs: 120000,
    resumable: true,
  },
  {
    kind: "live",
    uid: "item:1",
    name: "News channel",
    cover: "https://example.test/logo.png",
    watchedAt: 300,
  },
  {
    kind: "series",
    uid: "item:7",
    name: "Episode 2",
    parent: "My Show",
    watchedAt: 200,
    positionMs: 30000,
    durationMs: 60000,
    resumable: true,
  },
  {
    kind: "live",
    uid: "item:1",
    name: "News channel duplicate",
    watchedAt: 50,
  },
  {
    kind: "series",
    uid: "folder:5",
    name: "Folder",
    folder: true,
    watchedAt: 400,
  },
];
for (let i = 0; i < 20; i++) {
  items.push({
    kind: "vod",
    uid: "item:bulk" + i,
    name: "Bulk " + i,
    watchedAt: 10 + i,
  });
}
b.event("history", { items, progress: items });

const cards = [...b.d.querySelectorAll(".home-recents .recent-card")];
assert.equal(cards.length, 15, "recents capped at 15");
// Newest first: live channel (300), episode (200), old movie (100); duplicate/folder excluded.
assert(cards[0].textContent.includes("News channel"));
assert(!cards[0].textContent.includes("duplicate"));
assert(cards[1].textContent.includes("Episode 2"));
assert(cards[1].textContent.includes("My Show"));
assert(cards[2].textContent.includes("Old movie"));
assert.equal(
  b.d.querySelectorAll(".home-recents .recent-card .content-name").length,
  15,
);
assert(![...cards].some((c) => c.textContent.includes("Folder")));
// Kind badges + progress/remaining for resumable titles.
assert.equal(cards[0].querySelector(".recent-badge").textContent, "قناة");
assert.equal(cards[1].querySelector(".recent-badge").textContent, "حلقة");
assert.equal(cards[2].querySelector(".recent-badge").textContent, "فيلم");
assert(cards[2].querySelector("progress.watch-progress"));
assert(
  cards[2].querySelector(".recent-remaining").textContent.includes("1:00"),
);
// Artwork rendered for entries that have it.
assert(cards[0].querySelector("img.recent-image"));
assert(cards[2].querySelector("img.recent-image"));
// Still no catalogue fetch from Home.
assert.equal(b.calls.filter((c) => c[0] === "catalog").length, 0);

// One tap plays through historyPlay with kind+uid (resume handled natively).
cards[2].querySelector("[data-open]").click();
assert.deepEqual(b.calls.at(-1), [
  "historyPlay",
  { kind: "vod", uid: "item:9" },
]);
cards[0].querySelector("[data-open]").click();
assert.deepEqual(b.calls.at(-1), [
  "historyPlay",
  { kind: "live", uid: "item:1" },
]);

// Episode artwork: series poster fallback chain.
b.event("history", {
  items: [
    {
      kind: "series", uid: "item:71", name: "S1 \u00b7 Episode 3",
      parent: "My Show", parentId: "5", cover: "",
      parentCover: "https://example.test/show.jpg", watchedAt: 300,
    },
    {
      kind: "series", uid: "item:72", name: "S1 \u00b7 Episode 4",
      parent: "My Show", parentId: "5",
      cover: "https://example.test/broken-episode.jpg",
      parentCover: "https://example.test/show.jpg", watchedAt: 200,
    },
    {
      kind: "series", uid: "item:73", name: "S1 \u00b7 Episode 5",
      parent: "No Art Show", parentId: "6",
      cover: "https://example.test/broken-only.jpg", watchedAt: 100,
    },
  ],
  progress: [],
});
const epCards = [...b.d.querySelectorAll(".home-recents .recent-card")];
assert.equal(epCards.length, 3);
// No episode cover: series poster is used directly.
assert.equal(
  epCards[0].querySelector("img.recent-image").getAttribute("src"),
  "https://example.test/show.jpg",
);
// Broken episode cover: error swaps in the series poster.
const brokenImg = epCards[1].querySelector("img.recent-image");
assert.equal(brokenImg.dataset.fallbackSrc, "https://example.test/show.jpg");
brokenImg.dispatchEvent(new b.w.Event("error"));
assert.equal(brokenImg.getAttribute("src"), "https://example.test/show.jpg");
// No fallback available: error leaves a clean initial placeholder, no broken img.
const orphanImg = epCards[2].querySelector("img.recent-image");
orphanImg.dispatchEvent(new b.w.Event("error"));
assert.equal(epCards[2].querySelector("img.recent-image"), null);
assert.equal(epCards[2].querySelector(".poster-fallback").textContent, "N");

// Clearing history (e.g. account switch emits empty) removes the row.
b.event("history", { items: [], progress: [] });
assert.equal(b.d.querySelectorAll(".home-recents .recent-card").length, 0);
assert(b.d.querySelector(".home-recents-empty"));

assert.deepEqual(b.errors, []);
b.dom.window.close();
console.log(
  "Home recents checks passed: mixed ordering, dedup, cap, badges, progress, history-play, empty state",
);
