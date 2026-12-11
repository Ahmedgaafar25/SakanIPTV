const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

// Regression: sidebar count said 0 for a category whose grid was full
// (e.g. |FR| GUERRE). Counts were computed only from the all-items ("*")
// library, which may still be streaming (MAC pages), may have ended
// partial (deadline/429), or may carry ids in another type/shape than
// the category list. Unknown must render "…", never a false 0.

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
    lastCatalog: () => calls.filter((c) => c[0] === "catalog").at(-1)[1],
  };
}

const movie = (id, category, extra = {}) => ({
  id: String(id),
  uid: "item:" + id,
  kind: "vod",
  name: "Movie " + id,
  folder: false,
  category,
  cover: "",
  ...extra,
});

const countOf = (b, id) => {
  const btn = [...b.d.querySelectorAll("[data-category]")].find(
    (x) => x.dataset.category === id,
  );
  assert(btn, "category button " + id + " rendered");
  const small = btn.querySelector("small");
  return small ? small.textContent.trim() : null;
};

(async () => {
  const b = boot();
  b.event("state", { deviceMode: "mobile", language: "en", accounts: [] });
  b.event("connected", { key: "test", name: "Test", mode: "MAC" });
  b.d.querySelector("[data-section=vod]").click();
  const allReq = b.lastCatalog().request;
  const categories = [
    { id: "*", name: "All" },
    { id: "7", name: "|FR| THRILLER" },
    { id: "9", name: "|FR| GUERRE" },
    { id: "11", name: "|FR| WESTERN" },
  ];
  b.event("catalogStart", { request: allReq, kind: "vod", categories });
  // First streamed page of the all-items library: only THRILLER so far,
  // and its items carry a numeric category id (type mismatch).
  b.event("catalogChunk", {
    request: allReq,
    kind: "vod",
    items: [movie(1, 7), movie(2, 7), movie(3, " 7 ")],
  });

  // While the catalogue is still loading: known counts show, unknown
  // categories show a placeholder, never a false 0.
  assert.equal(countOf(b, "7"), "3", "numeric/whitespace ids counted");
  assert.equal(countOf(b, "9"), "…", "not-yet-arrived category is unknown");
  assert.equal(countOf(b, "11"), "…", "unknown is not 0 while loading");

  // Progressive append updates counts in place.
  b.event("catalogChunk", {
    request: allReq,
    kind: "vod",
    items: [movie(4, "9", { categories: ["9", "7"] })],
  });
  // Render is throttled during streaming; a history re-render flushes it.
  b.event("history", { items: [], progress: [] });
  assert.equal(countOf(b, "9"), "1", "progressive count update");
  assert.equal(countOf(b, "7"), "4", "multi-category item counted in both");

  // The reported screenshot: opening GUERRE loads its own library (full
  // grid) while the all-items library is still incomplete. Its count
  // must reflect the opened category, not the partial all-items tally.
  [...b.d.querySelectorAll("[data-category]")]
    .find((x) => x.dataset.category === "9")
    .click();
  const catReq = b.lastCatalog();
  assert.equal(catReq.category, "9");
  b.event("catalogStart", { request: catReq.request, kind: "vod", categories });
  const guerre = Array.from({ length: 12 }, (_, i) => movie(100 + i, "9"));
  b.event("catalogChunk", { request: catReq.request, kind: "vod", items: guerre });
  b.event("catalogEnd", { request: catReq.request, kind: "vod", complete: true });
  assert.equal(countOf(b, "9"), "12", "opened category count from its library");
  assert.equal(countOf(b, "11"), "…", "still unknown while all-items partial");

  // All-items load ends partial (portal deadline/429): unknown stays "…".
  b.event("catalogEnd", { request: allReq, kind: "vod", complete: false });
  assert.equal(countOf(b, "11"), "…", "partial catalogue never claims 0");
  assert.equal(countOf(b, "9"), "12", "known count survives partial end");

  // A later complete refresh settles it: truly empty shows a real 0.
  b.event("catalogStart", {
    request: "refresh-1",
    kind: "vod",
    category: "*",
    update: true,
    categories,
  });
  b.event("catalogChunk", {
    request: "refresh-1",
    kind: "vod",
    items: [movie(1, "7"), ...guerre],
  });
  b.event("catalogEnd", { request: "refresh-1", kind: "vod", complete: true });
  assert.equal(countOf(b, "11"), "0", "known-empty category shows 0");
  assert.equal(countOf(b, "7"), "1", "complete refresh replaces tallies");
  assert.equal(countOf(b, "9"), "12");

  // 1.17.5: counts resolve in the background without opening each
  // category. Native is asked once with the visible category ids, and
  // progressive categoryCounts events replace "…" in place.
  const b2 = boot();
  b2.event("state", { deviceMode: "mobile", language: "en", accounts: [] });
  b2.event("connected", { key: "test", name: "Test", mode: "MAC" });
  b2.d.querySelector("[data-section=vod]").click();
  const req2 = b2.lastCatalog().request;
  b2.event("catalogStart", { request: req2, kind: "vod", categories });
  const countCalls = b2.calls.filter((c) => c[0] === "categoryCounts");
  assert.equal(countCalls.length, 1, "background counts requested once");
  assert.deepEqual(countCalls[0][1].categories, ["7", "9", "11"]);
  assert.equal(countOf(b2, "9"), "…");
  b2.event("categoryCounts", { kind: "vod", counts: { 9: 42 } });
  assert.equal(countOf(b2, "9"), "42", "resolved count without opening category");
  assert.equal(countOf(b2, "11"), "…", "unresolved stays placeholder");
  b2.event("categoryCounts", { kind: "vod", counts: { 11: 0, 7: 275 } });
  assert.equal(countOf(b2, "11"), "0", "resolved empty is a real 0");
  assert.equal(countOf(b2, "7"), "275");
  assert.deepEqual(b2.errors, []);
  b2.dom.window.close();

  // 1.17.5: no teal/green line along the bottom edge.
  const css = fs.readFileSync("app/src/main/assets/app.css", "utf8");
  assert(!css.includes("#06d0d5") && !css.includes("#0fc5da"), "no teal line colours");
  assert(css.includes("overflow-x: hidden"), "no horizontal page scroll");
  assert(css.includes("::-webkit-scrollbar"), "in-page scrollbars hidden");

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
  console.log("category-counts: ok");
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
