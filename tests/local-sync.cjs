const { JSDOM, VirtualConsole } = require('jsdom');
const fs = require('fs');
const assert = require('assert');

function boot(deviceMode) {
  const errors = [];
  const vc = new VirtualConsole();
  vc.on('jsdomError', (e) => errors.push(e.message));
  const dom = new JSDOM(fs.readFileSync('app/src/main/assets/index.html', 'utf8'), {
    url: 'https://sakan.local/',
    runScripts: 'outside-only',
    pretendToBeVisual: true,
    virtualConsole: vc,
  });
  const w = dom.window;
  const d = w.document;
  const calls = [];
  w.Sakan = { call: (a, p) => calls.push([a, JSON.parse(p)]) };
  w.HTMLElement.prototype.scrollIntoView = function () {};
  for (const n of ['i18n.js', 'app.js']) {
    w.eval(fs.readFileSync('app/src/main/assets/' + n, 'utf8'));
  }
  const event = (type, data) => w.NativeEvents({ type, data });
  event('state', { deviceMode, accounts: [] });
  event('connected', { key: 'k1', name: 'Saved', mode: 'M3U' });
  d.querySelector('#settingsButton').click();
  return { w, d, calls, errors };
}

// TV has no camera: ONLY show-QR. Phone: ONLY scan-QR.
{
  const { d, calls } = boot('tv');
  assert(d.querySelector('#syncShowQr'), 'show QR button present on TV');
  assert(!d.querySelector('#syncScanQr'), 'no scan QR button on TV');
  d.querySelector('#syncShowQr').click();
  assert(calls.some((c) => c[0] === 'syncShowQr'), 'syncShowQr dispatched');
}
{
  const { d, calls } = boot('mobile');
  assert(d.querySelector('#syncScanQr'), 'scan QR button present on phone');
  assert(!d.querySelector('#syncShowQr'), 'no show QR button on phone');
  d.querySelector('#syncScanQr').click();
  assert(calls.some((c) => c[0] === 'syncScanQr'), 'syncScanQr dispatched on phone');
}

// 12-hour home clock formatting: midnight, noon, afternoon, ar + en.
{
  const { w } = boot('tv');
  const fmt = (h, m, ar) =>
    w.eval(`formatClockTime(new Date(2026, 11, 11, ${h}, ${m}), ${ar})`);
  assert.equal(fmt(0, 5, true), '12:05 ص');
  assert.equal(fmt(12, 5, true), '12:05 م');
  assert.equal(fmt(14, 23, true), '2:23 م');
  assert.equal(fmt(0, 5, false), '12:05 AM');
  assert.equal(fmt(12, 5, false), '12:05 PM');
  assert.equal(fmt(14, 23, false), '2:23 PM');
  assert.equal(fmt(9, 7, false), '9:07 AM');
}

console.log('Local sync checks passed: TV show-QR only, phone scan-QR only, 12-hour clock');

process.exit(0);
