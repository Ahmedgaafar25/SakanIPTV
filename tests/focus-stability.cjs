const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const assert = require("assert");

// Focus must not jump when a background render rebuilds #content while the
// cursor sits on a dashboard tile/pill (they previously had no focus
// identity, so focus fell back to the first card), and a lost focus must
// be restored to the last element on the next arrow key.
function boot() {
  const errors = [];
  const vc = new VirtualConsole();
  vc.on("jsdomError", (e) => errors.push(e.message));
  const dom = new JSDOM(fs.readFileSync("app/src/main/assets/index.html", "utf8"), {
    url: "https://sakan.local/", runScripts: "outside-only",
    pretendToBeVisual: true, virtualConsole: vc,
  });
  const w = dom.window, d = w.document, calls = [];
  w.Sakan = { call: (a, p) => calls.push([a, JSON.parse(p)]) };
  w.HTMLElement.prototype.scrollIntoView = function () {};
  for (const n of ["i18n.js", "app.js"])
    w.eval(fs.readFileSync("app/src/main/assets/" + n, "utf8"));
  const event = (type, data) => w.NativeEvents({ type, data });
  event("state", { deviceMode: "tv", language: "en", accounts: [] });
  event("connected", { key: "test", name: "Test", mode: "XTREAM" });
  return { dom, w, d, calls, errors, event };
}
const b = boot();
for (const el of b.d.querySelectorAll("button,input,select")) {
  el.getBoundingClientRect = () => ({ x: 0, y: 0, left: 0, top: 0, width: 100, height: 50, right: 100, bottom: 50 });
  el.getClientRects = () => [el.getBoundingClientRect()];
}
for (const sel of ['[data-dashboard-action="settings"]', '[data-dashboard-action="accounts"]',
                   '[data-dashboard-action="refresh"]', '[data-dashboard-action="guide"]',
                   '[data-dashboard-action="favorites"]', '[data-dashboard-action="recent"]']) {
  const el = b.d.querySelector(sel);
  assert(el, "missing " + sel);
  el.focus();
  assert.equal(b.d.activeElement, el);
  // Background update (history/counts/refresh) re-renders the home screen.
  b.event("history", { items: [], progress: [] });
  const after = b.d.querySelector(sel);
  assert.equal(b.d.activeElement, after, "focus jumped away from " + sel + " after re-render");
}
// Lost focus (element removed / returning from player): next arrow restores
// the last focused tile instead of jumping to the first header button.
for (const el of b.d.querySelectorAll("button,input,select")) {
  el.getBoundingClientRect = () => ({ x: 0, y: 0, left: 0, top: 0, width: 100, height: 50, right: 100, bottom: 50 });
  el.getClientRects = () => [el.getBoundingClientRect()];
}
const settings = b.d.querySelector('[data-dashboard-action="settings"]');
settings.focus();
settings.blur();
assert.equal(b.d.activeElement, b.d.body);
b.d.dispatchEvent(new b.w.KeyboardEvent("keydown", { key: "ArrowDown", bubbles: true, cancelable: true }));
assert.equal(b.d.activeElement, b.d.querySelector('[data-dashboard-action="settings"]'),
  "arrow after lost focus should restore the last tile");
assert.deepEqual(b.errors, []);
b.dom.window.close();
console.log("Focus stability checks passed: dashboard tiles/pills keep focus across re-renders, lost focus restores last tile");
