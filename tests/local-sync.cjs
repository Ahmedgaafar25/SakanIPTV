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

// TV: show-QR is the first/default sync action, scan is also available.
{
  const { d, calls } = boot('tv');
  const show = d.querySelector('#syncShowQr');
  const scan = d.querySelector('#syncScanQr');
  assert(show, 'show QR button present on TV');
  assert(scan, 'scan QR button present on TV');
  assert(
    show.compareDocumentPosition(scan) & 4,
    'TV lists show-QR before scan-QR',
  );
  show.click();
  assert(calls.some((c) => c[0] === 'syncShowQr'), 'syncShowQr dispatched');
  scan.click();
  assert(calls.some((c) => c[0] === 'syncScanQr'), 'syncScanQr dispatched');
}

// Phone: scan-QR is first/default, show-QR still available.
{
  const { d, calls } = boot('mobile');
  const show = d.querySelector('#syncShowQr');
  const scan = d.querySelector('#syncScanQr');
  assert(show && scan, 'both sync buttons present on phone');
  assert(
    scan.compareDocumentPosition(show) & 4,
    'phone lists scan-QR before show-QR',
  );
  scan.click();
  assert(calls.some((c) => c[0] === 'syncScanQr'), 'syncScanQr dispatched on phone');
  show.click();
  assert(calls.some((c) => c[0] === 'syncShowQr'), 'syncShowQr dispatched on phone');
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

console.log('Local sync checks passed: settings QR actions, TV/phone default order, 12-hour clock');

process.exit(0);
