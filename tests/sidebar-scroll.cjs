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

function openSeries(b) {
  b.d.querySelector("[data-section=series]").click();
  const req = b.calls.filter((c) => c[0] === "catalog").at(-1)[1].request;
  const categories = [{ id: "*", name: "All" }];
  for (let i = 1; i <= 30; i++)
    categories.push({ id: String(i), name: "Category " + i });
  const items = categories.slice(1).map((c) => ({
    id: "s" + c.id,
    uid: "folder:s" + c.id,
    kind: "series",
    name: "Show " + c.id,
    folder: true,
    category: c.id,
    cover: "",
  }));
  b.event("catalogStart", { request: req, kind: "series", categories });
  b.event("catalogChunk", { request: req, kind: "series", items });
  return { req, categories, items };
}

(async () => {
  // Mobile portrait (the reported video): sidebar scroll must survive
  // background re-renders (catalogue appends, count updates, history).
  const b = boot("mobile");
  b.event("state", { deviceMode: "mobile", language: "ar", accounts: [] });
  b.event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  const { req, items } = openSeries(b);

  let sidebar = b.d.querySelector("#content .categories");
  assert(sidebar, "category sidebar rendered");
  sidebar.scrollTop = 640;
  b.d.querySelector(".catalog-results").scrollTop = 320;

  // Progressive append: more items land, counts change, page re-renders.
  const more = items.map((i) => ({
    ...i,
    id: i.id + "b",
    uid: i.uid + "b",
    name: i.name + " B",
  }));
  b.event("catalogChunk", { request: req, kind: "series", items: more });
  b.event("catalogEnd", { request: req, kind: "series" });
  sidebar = b.d.querySelector("#content .categories");
  assert.equal(sidebar.scrollTop, 640, "sidebar scroll preserved across append");
  assert.equal(
    b.d.querySelector(".catalog-results").scrollTop,
    320,
    "results grid scroll preserved across append",
  );

  // History/poster-backfill style re-render.
  b.event("history", { items: [], progress: [] });
  assert.equal(
    b.d.querySelector("#content .categories").scrollTop,
    640,
    "sidebar scroll preserved across history re-render",
  );

  // Selecting a deep category keeps it selected and scroll intact.
  const deep = b.d.querySelector('[data-category="25"]');
  deep.focus();
  deep.click();
  const catReq = b.calls.filter((c) => c[0] === "catalog").at(-1)[1].request;
  b.event("catalogStart", {
    request: catReq,
    kind: "series",
    categories: b.d.querySelectorAll("[data-category]").length
      ? undefined
      : undefined,
  });
  b.event("history", { items: [], progress: [] });
  assert(
    b.d.querySelector('[data-category="25"]').classList.contains("active"),
    "selected category preserved",
  );
  assert.equal(
    b.d.querySelector("#content .categories").scrollTop,
    640,
    "sidebar scroll preserved after category select re-render",
  );
  assert.deepEqual(b.errors, []);
  b.dom.window.close();

  // TV: focused category survives a background re-render too.
  const t = boot("tv");
  t.event("state", { deviceMode: "tv", language: "en", accounts: [] });
  t.event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  openSeries(t);
  const btn = t.d.querySelector('[data-category="12"]');
  btn.focus();
  t.d.querySelector("#content .categories").scrollTop = 480;
  t.event("history", { items: [], progress: [] });
  assert.equal(
    t.d.activeElement.dataset.category,
    "12",
    "focused category preserved on TV",
  );
  assert.equal(
    t.d.querySelector("#content .categories").scrollTop,
    480,
    "sidebar scroll preserved on TV",
  );
  assert.deepEqual(t.errors, []);
  t.dom.window.close();
  console.log(
    "Sidebar scroll checks passed: mobile+TV sidebar/results scroll and category focus/selection survive background re-renders",
  );
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
