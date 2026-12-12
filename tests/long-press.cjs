const { JSDOM, VirtualConsole } = require("jsdom"),
  fs = require("fs"),
  assert = require("assert");
const errors = [],
  vc = new VirtualConsole();
vc.on("jsdomError", (e) => errors.push(e.message));
const dom = new JSDOM(
    fs.readFileSync("app/src/main/assets/index.html", "utf8"),
    {
      url: "https://sakan.local/index.html",
      runScripts: "outside-only", pretendToBeVisual: true,
      virtualConsole: vc,
    },
  ),
  w = dom.window,
  d = w.document,
  calls = [];
w.Sakan = { call: (a, p) => calls.push([a, JSON.parse(p)]) };
w.HTMLElement.prototype.scrollIntoView = function () {};
w.eval(fs.readFileSync("app/src/main/assets/i18n.js", "utf8"));
w.eval(fs.readFileSync("app/src/main/assets/app.js", "utf8"));
w.NativeEvents({ type: "state", data: { deviceMode: "mobile", accounts: [] } });
w.NativeEvents({
  type: "connected",
  data: { key: "test", name: "Account", mode: "XTREAM" },
});
d.querySelector("[data-section=live]").click();
const r = calls.at(-1)[1];
for (const [type, data] of [
  ["catalogStart", { categories: [{ id: "*", name: "All" }] }],
  [
    "catalogChunk",
    { items: [{ id: "7", uid: "item:7", kind: "live", name: "Channel", category: "1" }] },
  ],
  ["catalogEnd", {}],
])
  w.NativeEvents({ type, data: { request: r.request, kind: "live", ...data } });
const button = d.querySelector(".channel .open-card");
assert(button, "channel card rendered");
const count = (a) => calls.filter((c) => c[0] === a).length;

// Capture the 600 ms long-press timer so holds are deterministic.
const realSet = w.setTimeout.bind(w),
  realClear = w.clearTimeout.bind(w),
  timers = new Map();
let timerId = 700000;
w.setTimeout = (f, ms) => {
  if (ms === 600) {
    timers.set(++timerId, f);
    return timerId;
  }
  return realSet(f, ms);
};
w.clearTimeout = (k) => {
  if (timers.has(k)) timers.delete(k);
  else realClear(k);
};
const hold = () => {
  for (const [k, f] of [...timers]) {
    timers.delete(k);
    f();
  }
};
const pointer = (type, x = 10, y = 10, pointerId = 1) => {
  const e = new w.MouseEvent(type, {
    button: 0,
    clientX: x,
    clientY: y,
    bubbles: true,
    cancelable: true,
  });
  Object.defineProperty(e, "pointerId", { value: pointerId });
  button.dispatchEvent(e);
};
const contextmenu = () =>
  button.dispatchEvent(
    new w.MouseEvent("contextmenu", { bubbles: true, cancelable: true }),
  );

// 1) Scrolling gesture: move beyond slop, then WebView's late contextmenu
//    and the hold timer must both stay silent.
pointer("pointerdown");
pointer("pointermove", 10, 45);
contextmenu();
hold();
pointer("pointerup");
assert.equal(count("itemOptions"), 0, "scroll move + contextmenu opens no sheet");

// 2) List scroll event mid-touch cancels, even with a stationary finger.
pointer("pointerdown");
d.dispatchEvent(new w.Event("scroll", { bubbles: true }));
contextmenu();
hold();
pointer("pointerup");
assert.equal(count("itemOptions"), 0, "scroll event cancels long-press");

// 3) Multi-touch cancels.
pointer("pointerdown", 10, 10, 1);
pointer("pointerdown", 60, 60, 2);
contextmenu();
hold();
pointer("pointerup", 10, 10, 1);
pointer("pointerup", 60, 60, 2);
assert.equal(count("itemOptions"), 0, "second finger cancels long-press");

// 4) Deliberate stationary hold: touch contextmenu alone does not open
//    early; the 600 ms timer opens exactly once, release does not play.
pointer("pointerdown");
contextmenu();
assert.equal(count("itemOptions"), 0, "touch contextmenu does not open early");
hold();
assert.equal(count("itemOptions"), 1, "stationary hold opens sheet once");
pointer("pointerup");
button.click();
assert.equal(count("itemOptions"), 1, "release does not reopen");
assert.equal(count("play"), 0, "release after long-press does not play");

// 5) Normal tap still opens the item only.
pointer("pointerdown");
pointer("pointerup");
button.click();
assert.equal(count("play"), 1, "tap plays exactly once");
assert.equal(count("itemOptions"), 1, "tap opens no sheet");

// 6) WebView contextmenu reporting button 2 mid-scroll must not open
//    (1.19.2 loophole: button 2 bypassed the suppression).
pointer("pointerdown");
pointer("pointermove", 10, 45);
button.dispatchEvent(
  new w.MouseEvent("contextmenu", { button: 2, bubbles: true, cancelable: true }),
);
hold();
pointer("pointerup");
assert.equal(count("itemOptions"), 1, "button-2 contextmenu mid-scroll opens no sheet");

// 7) pointerleave during scroll must not re-arm the sheet.
pointer("pointerdown");
pointer("pointermove", 10, 45);
pointer("pointerleave", 10, 45);
contextmenu();
hold();
pointer("pointerup");
assert.equal(count("itemOptions"), 1, "pointerleave + contextmenu opens no sheet");

// 8) Scroll-stop with finger still down briefly: scroll event after
//    pointerdown, then a stationary pause, still no sheet.
pointer("pointerdown");
d.dispatchEvent(new w.Event("scroll", { bubbles: true }));
hold();
pointer("pointerup");
assert.equal(count("itemOptions"), 1, "scroll-stop pause opens no sheet");

assert.deepEqual(errors, []);
dom.window.close();
console.log(
  "Long-press checks passed: scroll/contextmenu/multi-touch never open sheet, stationary hold opens once, tap plays only",
);
