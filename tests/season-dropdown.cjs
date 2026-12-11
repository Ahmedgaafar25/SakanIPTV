const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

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
    key: (k) =>
      d.activeElement.dispatchEvent(
        new w.KeyboardEvent("keydown", { key: k, bubbles: true }),
      ),
  };
}

(async () => {
  const b = boot("ar");
  b.event("state", { deviceMode: "tv", language: "ar", accounts: [] });
  b.event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  b.d.querySelector("[data-section=series]").click();
  const req = b.calls.filter((c) => c[0] === "catalog").at(-1)[1].request;
  b.event("catalogStart", {
    request: req,
    kind: "series",
    categories: [{ id: "*", name: "All" }],
  });
  b.event("catalogChunk", {
    request: req,
    kind: "series",
    items: [
      {
        id: "9",
        uid: "folder:9",
        kind: "series",
        name: "Long Show",
        folder: true,
        category: "*",
        cover: "",
      },
    ],
  });
  b.event("catalogEnd", { request: req, kind: "series" });

  // Last watched in season 17 of 20: dropdown defaults there, one row only.
  b.event("history", {
    items: [
      {
        kind: "series",
        uid: "item:1701",
        name: "S17E1",
        parent: "Long Show",
        parentId: "9",
        season: 17,
        watchedAt: 100,
      },
    ],
    progress: [],
  });
  b.d.querySelector('[data-open="folder:9"]').click();
  const epReq = b.calls.at(-1)[1].request;
  const episodes = [];
  for (let season = 1; season <= 20; season++)
    for (let ep = 1; ep <= 2; ep++)
      episodes.push({
        id: String(season * 100 + ep),
        uid: "item:" + (season * 100 + ep),
        kind: "series",
        name: "S" + season + "E" + ep,
        season,
        parent: "Long Show",
        parentId: "9",
        cover: "",
      });
  b.event("episodesStart", { request: epReq, kind: "series" });
  b.event("episodesChunk", { request: epReq, kind: "series", items: episodes });
  b.event("episodesEnd", { request: epReq, kind: "series" });

  const dropdown = b.d.querySelector("#seasonDropdown");
  assert(dropdown, "dropdown rendered for 20-season series");
  assert(dropdown.textContent.includes("الموسم 17"), "Arabic current season");
  assert(dropdown.textContent.includes("من 20 مواسم"), "Arabic total seasons");
  assert.equal(
    b.d.querySelectorAll("#content [data-season]").length,
    0,
    "no stacked season pills",
  );
  assert.equal(
    b.d.querySelectorAll(".episode-card .open-card").length,
    2,
    "only season 17 episodes",
  );

  dropdown.focus();
  dropdown.click();
  await new Promise((r) => setTimeout(r, 140));
  const options = [...b.d.querySelectorAll("#modalBody [data-season]")];
  assert.equal(options.length, 20, "all 20 seasons listed");
  assert.equal(b.d.activeElement.dataset.season, "17", "focus starts on current");
  // DPAD down walks to season 20, up walks back.
  b.key("ArrowDown");
  b.key("ArrowDown");
  b.key("ArrowDown");
  assert.equal(b.d.activeElement.dataset.season, "20", "DPAD reaches season 20");
  b.key("ArrowUp");
  assert.equal(b.d.activeElement.dataset.season, "19");
  // Native back closes without changing, focus returns to dropdown.
  assert.equal(b.w.onNativeBack(), true);
  assert.equal(b.d.querySelectorAll("#modalBody [data-season]").length, 0);
  assert.equal(b.d.activeElement.id, "seasonDropdown");
  assert(
    b.d.querySelector("#seasonDropdown").textContent.includes("الموسم 17"),
    "season unchanged after back",
  );

  // Selecting season 20 loads its episodes.
  b.d.querySelector("#seasonDropdown").click();
  await new Promise((r) => setTimeout(r, 140));
  b.d.querySelector('#modalBody [data-season="20"]').click();
  const cards = [...b.d.querySelectorAll(".episode-card .open-card")];
  assert.equal(cards.length, 2, "season 20 episodes");
  assert(
    b.d.querySelector("#seasonDropdown").textContent.includes("الموسم 20"),
  );

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
  console.log(
    "Season dropdown checks passed: 20 seasons, Arabic labels, DPAD walk, back unchanged, select loads episodes",
  );
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
