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

(async () => {
  // ---- Movie: info button -> loading -> lazy details with plot/backdrop.
  const b = boot();
  b.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
  b.event("connected", { key: "t", name: "Test", mode: "XTREAM" });
  catalog(b, "vod", [
    {
      id: "9",
      uid: "item:9",
      kind: "vod",
      name: "Movie Nine",
      folder: false,
      category: "*",
      cover: "https://img.test/p.jpg",
    },
    {
      id: "10",
      uid: "item:10",
      kind: "vod",
      name: "No Plot Movie",
      folder: false,
      category: "*",
      cover: "",
    },
  ]);
  const info = b.d.querySelector('[data-details="item:9"]');
  assert(info, "movie card has a visible info button");
  info.focus();
  info.click();
  await tick();
  assert(
    b.d.querySelector("#modalBody").textContent.includes("جارٍ تحميل التعريف"),
    "loading state while details fetch",
  );
  assert(
    b.calls.some((c) => c[0] === "details" && c[1].uid === "item:9"),
    "lazy details call issued",
  );
  b.event("details", {
    id: "9",
    uid: "item:9",
    kind: "vod",
    name: "Movie Nine",
    folder: false,
    cover: "https://img.test/p.jpg",
    backdrop: "https://img.test/b.jpg",
    plot: "A hero crosses the desert to save his city.",
    year: "2024",
    rating: "8.1",
    genre: "Drama",
    duration: "01:45:00",
    director: "Dir One",
    cast: "Actor A, Actor B",
  });
  await tick();
  const modal = b.d.querySelector("#modalBody");
  assert(modal.textContent.includes("نبذة"), "synopsis heading");
  assert(
    modal.textContent.includes("A hero crosses the desert"),
    "movie plot shown",
  );
  assert(modal.textContent.includes("★ 8.1"), "rating shown");
  assert(modal.textContent.includes("Actor A"), "cast shown");
  assert(modal.querySelector(".detail-backdrop"), "backdrop shown");
  assert(modal.querySelector("#playDetail"), "play button in details");
  b.d.querySelector("#closeModal").click();
  await tick();
  assert.equal(
    b.d.activeElement.dataset.open,
    "item:9",
    "focus returns to originating movie card",
  );

  // ---- Movie with no server plot: honest fallback, no fake text.
  b.d.querySelector('[data-details="item:10"]').click();
  await tick();
  b.event("details", {
    id: "10",
    uid: "item:10",
    kind: "vod",
    name: "No Plot Movie",
    folder: false,
    cover: "",
    plot: "",
  });
  await tick();
  assert(
    b.d
      .querySelector("#modalBody")
      .textContent.includes("لا يوجد تعريف متاح من السيرفر."),
    "missing-plot fallback",
  );
  b.d.querySelector("#closeModal").click();
  await tick();

  // ---- Series: overview on episodes screen + per-episode synopsis.
  const s = boot();
  s.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
  s.event("connected", { key: "t", name: "Test", mode: "MAC" });
  const longPlot = "Series story. ".repeat(30).trim();
  catalog(s, "series", [
    {
      id: "5",
      uid: "folder:5",
      kind: "series",
      name: "Long Show",
      folder: true,
      category: "*",
      cover: "https://img.test/s.jpg",
      plot: longPlot,
      year: "2023",
      rating: "7.9",
      genre: "Thriller",
      cast: "Lead Actor",
    },
  ]);
  assert(
    s.d.querySelector('[data-details="folder:5"]'),
    "series card has info button",
  );
  s.d.querySelector('[data-open="folder:5"]').click();
  const epReq = s.calls.filter((c) => c[0] === "episodes").at(-1)[1].request;
  s.event("episodesStart", { request: epReq, kind: "series" });
  s.event("episodesChunk", {
    request: epReq,
    kind: "series",
    items: [
      {
        id: "51",
        uid: "item:51",
        kind: "series",
        name: "S1 · Pilot",
        season: 1,
        parent: "Long Show",
        parentId: "5",
        cover: "https://img.test/e1.jpg",
        plot: "The pilot introduces the town and its secret.",
      },
      {
        id: "52",
        uid: "item:52",
        kind: "series",
        name: "S1 · Second",
        season: 1,
        parent: "Long Show",
        parentId: "5",
        cover: "",
        plot: "",
      },
    ],
  });
  s.event("episodesEnd", { request: epReq, kind: "series" });
  await tick();
  const overview = s.d.querySelector(".series-overview");
  assert(overview, "series overview block on episodes screen");
  assert(overview.textContent.includes("Series story."), "series plot shown");
  assert(overview.textContent.includes("★ 7.9"), "series rating in overview");
  assert(
    overview.querySelector(".series-overview-plot.clamped"),
    "long overview clamped",
  );
  const toggle = s.d.querySelector("#overviewToggle");
  assert(toggle, "expand toggle for long overview");
  toggle.click();
  await tick();
  assert(
    !s.d.querySelector(".series-overview-plot.clamped"),
    "overview expands",
  );
  const synopsis = s.d.querySelector(".episode-synopsis");
  assert(
    synopsis && synopsis.textContent.includes("introduces the town"),
    "episode card shows short synopsis",
  );
  // Full episode plot via its info button, without playing.
  s.d.querySelector('[data-details="item:51"]').click();
  await tick();
  s.event("details", {
    id: "51",
    uid: "item:51",
    kind: "series",
    name: "S1 · Pilot",
    folder: false,
    parent: "Long Show",
    cover: "https://img.test/e1.jpg",
    plot: "The pilot introduces the town and its secret.",
  });
  await tick();
  assert(
    s.d
      .querySelector("#modalBody")
      .textContent.includes("introduces the town and its secret"),
    "full episode plot in details",
  );
  assert(
    !s.calls.some((c) => c[0] === "play"),
    "reading synopsis never starts playback",
  );
  s.d.querySelector("#closeModal").click();
  await tick();
  assert.equal(
    s.d.activeElement.dataset.open,
    "item:51",
    "focus returns to episode card",
  );
  assert.deepEqual(b.errors, []);
  assert.deepEqual(s.errors, []);
  console.log("details-overview ok");
  process.exit(0);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
