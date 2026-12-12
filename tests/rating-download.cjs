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
  for (const n of ["i18n.js", "app.js"])
    w.eval(fs.readFileSync("app/src/main/assets/" + n, "utf8"));
  return {
    w,
    d,
    calls,
    errors,
    event: (type, data) => w.NativeEvents({ type, data }),
  };
}
const tick = () => new Promise((r) => setTimeout(r, 140));

function catalog(b, kind, items) {
  b.d.querySelector("[data-section=" + kind + "]").click();
  const req = b.calls.filter((c) => c[0] === "catalog").at(-1)[1].request;
  b.event("catalogStart", {
    request: req,
    kind,
    categories: [{ id: "*", name: "All" }],
  });
  b.event("catalogChunk", { request: req, kind, items });
  b.event("catalogEnd", { request: req, kind });
}

const movie = (id, extra) =>
  Object.assign(
    {
      id: String(id),
      uid: "item:" + id,
      kind: "vod",
      name: "Movie " + id,
      folder: false,
      category: "*",
      cover: "https://img.test/p.jpg",
    },
    extra,
  );

(async () => {
  // Mobile: IMDb badge only with a real IMDb rating, generic star otherwise,
  // no badge without a rating; download button on movie cards.
  const b = boot();
  b.event("state", { deviceMode: "mobile", language: "ar", accounts: [] });
  b.event("connected", { key: "t", name: "Test", mode: "XTREAM" });
  catalog(b, "vod", [
    movie(1, { imdbRating: "8.5", rating: "7.4" }),
    movie(2, { rating: "7.4" }),
    movie(3, {}),
  ]);
  await tick();
  const badges = [...b.d.querySelectorAll(".rating-badge")].map((e) =>
    e.textContent.trim(),
  );
  assert.deepStrictEqual(badges, ["IMDb ★ 8.5", "★ 7.4"], "rating badges");
  const dlButtons = b.d.querySelectorAll("[data-download]");
  assert.strictEqual(dlButtons.length, 3, "mobile download buttons");
  dlButtons[0].click();
  await tick();
  assert.ok(b.d.querySelector("#confirmDownload"), "confirm dialog");
  b.d.querySelector("#confirmDownload").click();
  await tick();
  const dl = b.calls.filter((c) => c[0] === "download");
  assert.deepStrictEqual(
    dl.map((c) => c[1]),
    [{ kind: "vod", uid: "item:1" }],
    "download call",
  );
  assert.deepStrictEqual(b.errors, []);

  // TV: rating badge still shows, but no download button anywhere.
  const tv = boot();
  tv.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
  tv.event("connected", { key: "t", name: "Test", mode: "XTREAM" });
  catalog(tv, "vod", [movie(1, { imdbRating: "8.5" })]);
  await tick();
  assert.strictEqual(
    tv.d.querySelector(".rating-badge").textContent.trim(),
    "IMDb ★ 8.5",
  );
  assert.strictEqual(tv.d.querySelectorAll("[data-download]").length, 0);
  assert.deepStrictEqual(tv.errors, []);


  // 1.19.2: visible download button in the (native) player header,
  // mobile only, wired to the same startDownload flow with state.
  const main = fs.readFileSync(
    "app/src/main/java/com/sakan/iptv/MainActivity.java",
    "utf8",
  );
  assert.ok(main.includes("playerDownloadButton"), "player download button exists");
  assert.ok(
    /deviceMode\(\)\.equals\("mobile"\)[\s\S]{0,200}playerDownloadButton/.test(main),
    "player download button is mobile-only",
  );
  assert.ok(main.includes("startDownload(kind, uid)"), "player uses same download flow");
  assert.ok(main.includes("playerDownloadState()"), "player shows download state");
  assert.ok(
    main.includes("Live channels cannot be downloaded"),
    "live channels get a clear message",
  );
  console.log("rating-download ok");
  process.exit(0);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
