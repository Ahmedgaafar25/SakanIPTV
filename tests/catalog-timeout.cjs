const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

// Regression (2026-12-28 TV photos): opening a large movie category timed
// out and replaced everything with "تعذر تحميل المكتبة". A refresh must keep
// the last good library on screen when the server fails; the error screen
// (with a remote-reachable retry) is only for when nothing is cached.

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

const movie = (id, category) => ({
  id: String(id),
  uid: "item:" + id,
  kind: "vod",
  name: "Movie " + id,
  folder: false,
  category,
  cover: "",
});

(async () => {
  const b = boot();
  b.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
  b.event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  b.d.querySelector("[data-section=vod]").click();
  const categories = [
    { id: "*", name: "كل التصنيفات" },
    { id: "5", name: "AR | DISNEY+ KIDS DUBB" },
  ];
  const allReq = b.lastCatalog().request;
  b.event("catalogStart", { request: allReq, kind: "vod", categories });
  b.event("catalogChunk", {
    request: allReq,
    kind: "vod",
    items: [movie(1, "5"), movie(2, "5")],
  });
  b.event("catalogEnd", { request: allReq, kind: "vod", complete: true });
  assert.equal(b.d.querySelectorAll("[data-open]").length, 2, "library loaded");

  // Refresh the section, then the server times out: the grid must survive.
  b.d.querySelector("#refreshLibrary").click();
  const refreshReq = b.lastCatalog();
  assert.equal(refreshReq.refresh, true, "refresh request issued");
  assert.equal(
    b.d.querySelectorAll("[data-open]").length,
    2,
    "stale library stays visible while refreshing",
  );
  b.event("error", {
    request: refreshReq.request,
    message: "انتهت مهلة الاتصال بالسيرفر. جرّب مرة أخرى.",
  });
  assert.equal(
    b.d.querySelectorAll("[data-open]").length,
    2,
    "timeout on refresh keeps stale content, no error screen",
  );
  assert(
    !b.d.body.textContent.includes("تعذر تحميل المكتبة"),
    "no library error screen over cached content",
  );

  // A category with nothing cached that fails shows the error + retry, and
  // the retry button re-issues the load for that category.
  [...b.d.querySelectorAll("[data-category]")]
    .find((x) => x.dataset.category === "5")
    .click();
  const catReq = b.lastCatalog();
  assert.equal(catReq.category, "5");
  b.event("catalogStart", { request: catReq.request, kind: "vod", categories });
  b.event("error", {
    request: catReq.request,
    message: "انتهت مهلة الاتصال بالسيرفر. جرّب مرة أخرى.",
  });
  assert(
    b.d.body.textContent.includes("تعذر تحميل المكتبة"),
    "error screen when nothing cached for the category",
  );
  const retry = b.d.querySelector("#refreshLibrary");
  assert(retry, "retry button present");
  retry.focus();
  assert.equal(b.d.activeElement, retry, "retry reachable by remote focus");
  retry.click();
  const retryReq = b.lastCatalog();
  assert.equal(retryReq.category, "5", "retry reloads the same category");
  assert.equal(retryReq.refresh, true, "retry is a refresh load");

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
  console.log(
    "Catalog timeout checks passed: stale library survives refresh timeout, retry offered when uncached",
  );
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
