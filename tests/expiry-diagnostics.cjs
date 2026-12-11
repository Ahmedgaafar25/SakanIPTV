const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

// 1.17.6 regressions:
// 1. Stray line along the bottom edge of Home: the recent-card watch
//    progress bar (.watch-status, position:absolute) escaped to .app
//    because .recent-card was not a containing block.
// 2. Header profile pill and refresh icon both opened accounts.
// 3. Settings expiry diagnostics (field names only).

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
b.event("state", { deviceMode: "mobile", language: "en", accounts: [] });
b.event("connected", { key: "test", name: "Mac", mode: "MAC" });
b.event("history", {
  items: [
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
  ],
  progress: [],
});

// Progress bar lives inside the recent card, not loose on the page.
const card = b.d.querySelector(".recent-card");
assert(card, "recent card rendered");
assert(card.querySelector(".watch-status"), "progress bar inside recent card");
assert.equal(
  b.d.querySelectorAll("#content > .watch-status, .app > .watch-status").length,
  0,
  "no escaped progress bar at page level",
);

// CSS: recent card is the containing block; scrollbars fully hidden
// (scrollbar-width:thin would override the ::-webkit-scrollbar hiding).
const css = fs.readFileSync("app/src/main/assets/app.css", "utf8");
const recentRule = css.match(/\.recent-card \{([^}]*)\}/)[1];
assert(/position:\s*relative/.test(recentRule), "recent card positioned");
assert(/overflow:\s*hidden/.test(recentRule), "recent card clips progress bar");
assert(!css.includes("scrollbar-width: thin"), "no thin scrollbars anywhere");
// Section title clears the logo/app name in the catalog header.
assert(
  css.includes("inset-inline-start: 16.5rem"),
  "catalog title offset clears brand on TV",
);
const headRule = css.match(/\.catalog-head h1 \{([^}]*)\}/)[1];
assert(/text-overflow:\s*ellipsis/.test(headRule), "long titles truncate");
assert(/white-space:\s*nowrap/.test(headRule), "title stays one line");

// Header: profile pill opens accounts; refresh icon refreshes content.
b.d.querySelector("#welcomeButton").click();
assert(
  b.d.querySelector("#modalBody").textContent.includes("My accounts"),
  "profile pill opens account switcher",
);
b.d.querySelector("#closeModal").click();
const before = b.calls.length;
b.d.querySelector("#refreshButton").click();
const refreshCalls = b.calls
  .slice(before)
  .filter((c) => c[0] === "catalog" && c[1].refresh === true)
  .map((c) => c[1].kind)
  .sort();
assert.deepEqual(
  refreshCalls,
  ["live", "series", "vod"],
  "refresh icon refreshes all sections",
);
assert(
  b.d.querySelector("#modal").classList.contains("hidden"),
  "refresh icon does not open accounts",
);
assert(
  b.d.querySelector("#refreshButton").classList.contains("spinning"),
  "refresh icon spins while refreshing",
);
assert.equal(
  b.d.querySelector("#refreshButton").getAttribute("aria-label"),
  "Refresh content",
);

// Settings: expiry diagnostics button, keys-only report, copy.
b.d.querySelector("#settingsButton").click();
const diagButton = b.d.querySelector("#expiryDiagButton");
assert(diagButton, "expiry diagnostics button in settings");
diagButton.click();
assert(
  b.calls.some((c) => c[0] === "expiryDiagnostics"),
  "diagnostics requested from native",
);
b.event("expiryDiagnostics", {
  accountType: "MAC",
  status: "unknown",
  at: 0,
  endpoints: [
    {
      endpoint: "account_info/get_main_info",
      ok: true,
      fields: ["fname", "phone", "tariff_expired_date", "expire_billing_date"],
      expiryFields: [
        "expire_billing_date: string len=0 shape= parsed=empty",
        "tariff_expired_date: string len=10 shape=####-##-## parsed=2027-01-27",
      ],
      expiryFieldFound: true,
    },
    {
      endpoint: "tariff/get_tariff_plan",
      ok: false,
      error: "HTTP 404",
      fields: [],
      expiryFieldFound: false,
    },
  ],
});
const modalText = b.d.querySelector("#modalBody").textContent;
assert(modalText.includes("account_info/get_main_info"), "endpoint listed");
assert(modalText.includes("tariff_expired_date"), "field names listed");
assert(
  modalText.includes("tariff_expired_date: string len=10 shape=####-##-## parsed=2027-01-27"),
  "expiry field shape and parse result listed",
);
assert(modalText.includes("HTTP 404"), "endpoint error listed");
b.d.querySelector("#copyExpiryDiag").click();
const copy = b.calls.filter((c) => c[0] === "copyText").at(-1);
assert(copy, "copy diagnostics calls native clipboard");
assert(copy[1].text.includes("parsed=2027-01-27"), "copied text has expiry shape");

assert.deepEqual(b.errors, []);
b.dom.window.close();

// 1.18.1: Home expiry refresh + known date never overwritten by unknown.
{
  const c = boot();
  c.event("state", { deviceMode: "tv", accounts: [] });
  c.event("connected", { key: "mac1", name: "Mac", mode: "MAC" });
  const at = Date.UTC(2027, 0, 27);
  c.event("subscription", { key: "mac1", expiry: { status: "dated", at } });
  assert(
    c.d.querySelector(".subscription-line").textContent.includes("2027"),
    "dated expiry shows on Home",
  );
  c.event("subscription", { key: "mac1", expiry: { status: "unknown", at: 0 } });
  assert(
    c.d.querySelector(".subscription-line").textContent.includes("2027"),
    "later unknown does not overwrite known date",
  );
  const before = c.calls.filter((x) => x[0] === "subscription").length;
  c.d.querySelector('[data-page="home"]').click();
  assert(
    c.calls.filter((x) => x[0] === "subscription").length > before,
    "opening Home requests an expiry refresh",
  );
  assert.deepEqual(c.errors, []);
  c.dom.window.close();
}
console.log("expiry-diagnostics: ok");
