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
    key: (k) =>
      d.activeElement.dispatchEvent(
        new w.KeyboardEvent("keydown", { key: k, bubbles: true }),
      ),
  };
}

(async () => {
  const b = boot();
  b.event("state", { deviceMode: "tv", language: "en", accounts: [] });
  b.event("connected", { key: "test", name: "Test", mode: "XTREAM" });

  // Series opens on the FIRST activation, renders progressively from the
  // first chunk, and focus lands on the content when loading completes.
  b.d.querySelector("[data-section=series]").click();
  const catalogCalls = b.calls.filter((c) => c[0] === "catalog");
  assert.equal(catalogCalls.length, 1, "one catalog request on first tap");
  assert.equal(catalogCalls[0][1].kind, "series");
  const req = catalogCalls[0][1].request;
  const shows = [
    {
      id: "5",
      uid: "folder:5",
      kind: "series",
      name: "My Show",
      folder: true,
      category: "7",
      cover: "",
    },
    {
      id: "6",
      uid: "folder:6",
      kind: "series",
      name: "One Season Show",
      folder: true,
      category: "7",
      cover: "",
    },
  ];
  b.event("catalogStart", {
    request: req,
    kind: "series",
    categories: [
      { id: "*", name: "All" },
      { id: "7", name: "Drama" },
    ],
  });
  b.event("catalogChunk", { request: req, kind: "series", items: shows });
  assert.equal(
    b.d.querySelectorAll(".poster .open-card").length,
    2,
    "posters render from first chunk, before catalogEnd",
  );
  b.event("catalogEnd", { request: req, kind: "series" });
  assert.equal(
    b.d.activeElement.dataset.category,
    "7",
    "focus on first real category below Favorites/Recently watched",
  );

  // Last-watched episode is in season 2, so the picker defaults to season 2.
  b.event("history", {
    items: [
      {
        kind: "series",
        uid: "item:21",
        name: "S2 · Second",
        parent: "My Show",
        parentId: "5",
        season: 2,
        watchedAt: 100,
      },
    ],
    progress: [],
  });
  b.d.querySelector('[data-open="folder:5"]').click();
  assert.equal(b.calls.at(-1)[0], "episodes");
  const epReq = b.calls.at(-1)[1].request;
  const episodes = [
    { id: "11", uid: "item:11", kind: "series", name: "S1 · Pilot", season: 1, parent: "My Show", parentId: "5", cover: "" },
    { id: "12", uid: "item:12", kind: "series", name: "S1 · Next", season: 1, parent: "My Show", parentId: "5", cover: "" },
    { id: "21", uid: "item:21", kind: "series", name: "S2 · Second", season: 2, parent: "My Show", parentId: "5", cover: "" },
    { id: "22", uid: "item:22", kind: "series", name: "S2 · Third", season: 2, parent: "My Show", parentId: "5", cover: "" },
    { id: "31", uid: "item:31", kind: "series", name: "S3 · Finale", season: 3, parent: "My Show", parentId: "5", cover: "" },
  ];
  b.event("episodesStart", { request: epReq, kind: "series" });
  b.event("episodesChunk", { request: epReq, kind: "series", items: episodes });
  b.event("episodesEnd", { request: epReq, kind: "series" });

  // Seasons are ONE dropdown (current + total), not stacked pills.
  const dropdown = b.d.querySelector("#seasonDropdown");
  assert(dropdown, "season dropdown rendered");
  assert.equal(b.d.querySelectorAll("#content [data-season]").length, 0, "no season pills in page");
  assert(dropdown.textContent.includes("Season 2"), "dropdown shows last-watched season by default");
  assert(dropdown.textContent.includes("of 3 seasons"), "dropdown shows total seasons");
  let cards = [...b.d.querySelectorAll(".episode-card .open-card")];
  assert.equal(cards.length, 2, "only season 2 episodes shown");
  assert(cards[0].textContent.includes("Second"));
  assert(!cards[0].textContent.includes("S2 ·"), "redundant S-prefix stripped");

  // Opening lists every season with counts; current checked + focused.
  dropdown.focus();
  dropdown.click();
  await new Promise((r) => setTimeout(r, 140));
  const options = [...b.d.querySelectorAll("#modalBody [data-season]")];
  assert.deepEqual(options.map((c) => c.dataset.season), ["1", "2", "3"]);
  assert(options[1].classList.contains("active"), "current season highlighted");
  assert(options[1].textContent.includes("✓"), "current season checkmarked");
  assert(options[1].textContent.includes("2 episodes"), "episode count per season");
  assert.equal(b.d.activeElement.dataset.season, "2", "initial focus on current season");
  b.key("ArrowDown");
  assert.equal(b.d.activeElement.dataset.season, "3", "DPAD walks season options");
  // Back/Escape closes unchanged and returns focus to the dropdown.
  b.key("Escape");
  assert.equal(b.d.querySelectorAll("#modalBody [data-season]").length, 0, "picker closed");
  assert.equal(b.d.activeElement.id, "seasonDropdown", "focus back on dropdown");
  assert(b.d.querySelector("#seasonDropdown").textContent.includes("Season 2"), "season unchanged after back");

  // Selecting a season loads its episodes and focuses the first one.
  b.d.querySelector("#seasonDropdown").click();
  await new Promise((r) => setTimeout(r, 140));
  b.d.querySelector('#modalBody [data-season="1"]').click();
  cards = [...b.d.querySelectorAll(".episode-card .open-card")];
  assert.equal(cards.length, 2, "season 1 filter");
  assert(cards[0].textContent.includes("Pilot"));
  assert.equal(b.d.activeElement, cards[0], "focus on first episode after select");
  assert(b.d.querySelector("#seasonDropdown").textContent.includes("Season 1"));
  b.d.querySelector("#seasonDropdown").click();
  await new Promise((r) => setTimeout(r, 140));
  b.d.querySelector('#modalBody [data-season="3"]').click();
  cards = [...b.d.querySelectorAll(".episode-card .open-card")];
  assert.equal(cards.length, 1, "season 3 filter");
  assert(cards[0].textContent.includes("Finale"));

  // Back returns to the series list with focus on the show that was opened.
  b.d.querySelector("#backSeries").click();
  assert.equal(b.d.activeElement.dataset.open, "folder:5");

  // Single-season series: no picker clutter.
  b.d.querySelector('[data-open="folder:6"]').click();
  const epReq2 = b.calls.at(-1)[1].request;
  b.event("episodesStart", { request: epReq2, kind: "series" });
  b.event("episodesChunk", {
    request: epReq2,
    kind: "series",
    items: [
      { id: "61", uid: "item:61", kind: "series", name: "S1 · Only", season: 1, parent: "One Season Show", parentId: "6", cover: "" },
    ],
  });
  b.event("episodesEnd", { request: epReq2, kind: "series" });
  assert.equal(b.d.querySelectorAll("[data-season]").length, 0);
  assert.equal(b.d.querySelector("#seasonDropdown"), null, "single-season: no dropdown clutter");
  assert.equal(b.d.querySelectorAll(".episode-card .open-card").length, 1);

  // Back from a series opened inside a category returns to THAT category
  // (Egypt-series report), not the all-series list, focused on the show.
  b.d.querySelector("#backSeries").click();
  b.d.querySelector('[data-category="7"]').click();
  assert(
    b.d.querySelector('[data-category="7"]').classList.contains("active"),
    "Drama category selected",
  );
  const catReq = b.calls.at(-1)[1].request;
  b.event("catalogStart", {
    request: catReq,
    kind: "series",
    categories: [
      { id: "*", name: "All" },
      { id: "7", name: "Drama" },
    ],
  });
  b.event("catalogChunk", { request: catReq, kind: "series", items: shows });
  b.event("catalogEnd", { request: catReq, kind: "series" });
  b.d.querySelector('[data-open="folder:5"]').click();
  const epReq3 = b.calls.at(-1)[1].request;
  b.event("episodesStart", { request: epReq3, kind: "series" });
  b.event("episodesChunk", { request: epReq3, kind: "series", items: episodes });
  b.event("episodesEnd", { request: epReq3, kind: "series" });
  assert.equal(b.w.onNativeBack(), true, "native back handled from episodes");
  assert(
    b.d.querySelector('[data-category="7"]').classList.contains("active"),
    "back restores the source category, not All",
  );
  assert.equal(
    b.d.querySelector("#content .catalog-head h1").textContent,
    "Drama",
    "heading shows the restored category",
  );
  assert.equal(
    b.d.activeElement.dataset.open,
    "folder:5",
    "focus back on the opened series",
  );

  // Same restore from the Favorites filter: back keeps the filter, not All.
  shows[0].favorite = true;
  b.event("favoriteItems", { kind: "series", items: [shows[0]] });
  b.d.querySelector('[data-section-filter="favorites"]').click();
  b.d.querySelector('[data-open="folder:5"]').click();
  const epReq4 = b.calls.at(-1)[1].request;
  b.event("episodesStart", { request: epReq4, kind: "series" });
  b.event("episodesChunk", { request: epReq4, kind: "series", items: episodes });
  b.event("episodesEnd", { request: epReq4, kind: "series" });
  b.d.querySelector("#backSeries").click();
  assert(
    b.d
      .querySelector('[data-section-filter="favorites"]')
      .classList.contains("active"),
    "back restores the Favorites filter",
  );
  assert.equal(b.d.activeElement.dataset.open, "folder:5");

  // Settings: remote arrows walk every control in order, selects included.
  b.d.querySelector("#settingsButton").click();
  await new Promise((r) => setTimeout(r, 120));
  assert.equal(b.d.activeElement.id, "deviceMode", "first control focused");
  const seen = [b.d.activeElement.id];
  for (let i = 0; i < 25 && b.d.activeElement.id !== "manageAccounts"; i++) {
    b.key("ArrowDown");
    seen.push(b.d.activeElement.id);
  }
  const expected = [
    "deviceMode",
    "openLastChannel",
    "smartReconnect",
    "autoNextEpisode",
    "pip",
    "parentalButton",
    "connectionButton",
    "expiryDiagButton",
    "lockNow",
    "bufferProfile",
    "organizeLibrary",
    "language",
    "theme",
    "fontSize",
    "format",
    "agent",
    "syncShowQr",
    "exportBackup",
    "importBackup",
    "checkUpdates",
    "saveSettings",
    "manageAccounts",
  ];
  assert(b.d.querySelector("#updateRepository").readOnly);assert.equal(b.d.querySelector("#updateRepository").tabIndex,-1);assert(seen.includes("checkUpdates"));assert.deepEqual(seen, expected, "arrow-down visits all settings controls: "+JSON.stringify(seen));

  // Left/Right cycle a focused select's value; Up/Down move focus off it.
  b.d.querySelector("#theme").focus();
  assert.equal(b.d.querySelector("#theme").value, "light");
  b.key("ArrowRight");
  assert.equal(b.d.querySelector("#theme").value, "dark", "right cycles value");
  b.key("ArrowLeft");
  assert.equal(b.d.querySelector("#theme").value, "light", "left cycles back");
  b.key("ArrowDown");
  assert.equal(b.d.activeElement.id, "fontSize", "down leaves the select");
  b.key("ArrowUp");
  assert.equal(b.d.activeElement.id, "theme", "up returns to the select");
  b.key("ArrowUp");
  assert.equal(b.d.activeElement.id, "language");

  assert.deepEqual(b.errors, []);
  b.dom.window.close();
  console.log(
    "TV fixes checks passed: series first-open + progressive render, season dropdown/default/filter/back, settings arrow navigation through selects",
  );
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
