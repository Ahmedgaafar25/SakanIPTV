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
    bulk: () => calls.filter((c) => c[0] === "categoryBulk"),
  };
}

function openSeries(b) {
  b.d.querySelector("[data-section=series]").click();
  const req = b.calls.filter((c) => c[0] === "catalog").at(-1)[1].request;
  const categories = [{ id: "*", name: "All" }];
  for (let i = 1; i <= 5; i++)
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
  b.event("catalogEnd", { request: req, kind: "series" });
}
const cat = (b, id) =>
  [...b.d.querySelectorAll("[data-category]")].find(
    (x) => x.dataset.category === id,
  );
const bar = (b) => b.d.querySelector(".category-select-bar");
const action = (b, a) => b.d.querySelector('[data-bulk-action="' + a + '"]');

(async () => {
  const b = boot();
  b.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
  b.event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  openSeries(b);

  // Enter from the category sheet: starting category pre-selected.
  b.event("categorySelectMode", { kind: "series", category: "2" });
  assert(bar(b), "bulk bar shown");
  assert(bar(b).textContent.includes("تم تحديد 1"), "count shows 1");
  assert(cat(b, "2").classList.contains("cat-selected"), "start pre-selected");
  assert(cat(b, "2").querySelector(".cat-check.on"), "checkmark on start");
  assert(cat(b, "3").querySelector(".cat-check:not(.on)"), "empty box others");
  assert.equal(b.d.activeElement.dataset.category, "2", "focus on start");

  // Toggle more; pseudo-row (All) is not selectable.
  cat(b, "4").click();
  assert(bar(b).textContent.includes("تم تحديد 2"));
  cat(b, "2").click();
  assert(bar(b).textContent.includes("تم تحديد 1"), "toggle off works");
  cat(b, "2").click();
  assert(bar(b).textContent.includes("تم تحديد 2"));

  // Select all, then Cancel leaves everything unchanged.
  action(b, "all").click();
  assert(bar(b).textContent.includes("تم تحديد 5"), "select all = 5 real");
  action(b, "cancel").click();
  assert(!bar(b), "bar gone after cancel");
  assert.equal(b.bulk().length, 0, "cancel dispatches nothing");

  // Back exits mode without leaving the page.
  b.event("categorySelectMode", { kind: "series", category: "1" });
  cat(b, "3").click();
  assert.equal(b.w.onNativeBack(), true, "back handled by select mode");
  assert(!bar(b), "back exits select mode");
  assert.equal(b.bulk().length, 0, "back dispatches nothing");
  assert(cat(b, "1"), "still on series page");

  // Bulk hide asks first; cancelling the confirm keeps mode + selection.
  b.event("categorySelectMode", { kind: "series", category: "2" });
  cat(b, "4").click();
  action(b, "hide").click();
  assert(b.d.querySelector("#confirmBulkHide"), "hide confirmation shown");
  b.d.querySelector("#cancelBulkHide").click();
  assert.equal(b.bulk().length, 0, "hide not dispatched yet");
  assert(bar(b), "still in select mode after confirm cancel");
  action(b, "hide").click();
  b.d.querySelector("#confirmBulkHide").click();
  assert.equal(b.bulk().length, 1);
  assert.deepEqual(b.bulk()[0][1], {
    kind: "series",
    action: "hide",
    categories: ["2", "4"],
    visible: ["1", "2", "3", "4", "5"],
  });
  assert(!bar(b), "mode exits after bulk hide");

  // Bulk lock.
  b.event("categorySelectMode", { kind: "series", category: "1" });
  cat(b, "5").click();
  action(b, "lock").click();
  assert.deepEqual(b.bulk().at(-1)[1].action, "lock");
  assert.deepEqual(b.bulk().at(-1)[1].categories, ["1", "5"]);
  assert(!bar(b));

  // Bulk unlock + move to top.
  b.event("categorySelectMode", { kind: "series", category: "3" });
  action(b, "unlock").click();
  assert.deepEqual(b.bulk().at(-1)[1].categories, ["3"]);
  b.event("categorySelectMode", { kind: "series", category: "5" });
  cat(b, "3").click();
  action(b, "top").click();
  assert.deepEqual(b.bulk().at(-1)[1].action, "top");
  assert.deepEqual(b.bulk().at(-1)[1].categories, ["5", "3"]);

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
  console.log(
    "Category select checks passed: enter/pre-select/toggle/select-all/cancel/back, bulk hide confirm+payload, lock/unlock/top payloads",
  );
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
