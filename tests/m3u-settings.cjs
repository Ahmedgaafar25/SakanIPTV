const { JSDOM, VirtualConsole } = require('jsdom');
const fs = require('fs');
const assert = require('assert');

function boot() {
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
  return {
    dom,
    w,
    d,
    calls,
    errors,
    event: (type, data) => w.NativeEvents({ type, data }),
    click: (s) => {
      const e = d.querySelector(s);
      assert(e, 'Missing ' + s);
      e.click();
    },
  };
}

const b = boot();
b.event('state', { deviceMode: 'tv', accounts: [] });

// M3U account form: playlist + optional XMLTV fields, no username/password.
assert(b.d.querySelector('#addM3u'), 'M3U button present');
b.click('#addM3u');
assert(b.d.querySelector('#f_url'));
assert(b.d.querySelector('#f_epg'));
assert.equal(b.d.querySelector('#f_user'), null);
b.d.querySelector('#f_name').value = 'My list';
b.d.querySelector('#f_url').value =
  'http://example.test/get.php?username=u&password=p&type=m3u_plus';
b.d.querySelector('#f_epg').value = 'http://example.test/epg.xml';
b.d
  .querySelector('#accountForm')
  .dispatchEvent(new b.w.Event('submit', { cancelable: true }));
const save = b.calls.filter((c) => c[0] === 'save').at(-1);
assert(save, 'save call sent');
assert.equal(save[1].mode, 'M3U');
assert.equal(save[1].epg, 'http://example.test/epg.xml');
assert(save[1].url.includes('type=m3u_plus'));

// Edit round-trip pre-fills M3U fields.
b.event('state', { deviceMode: 'tv', accounts: [] });
b.event('edit', {
  mode: 'M3U',
  key: 'k1',
  name: 'Saved',
  url: 'http://example.test/list.m3u8',
  epg: 'http://example.test/guide.xml',
});
assert.equal(b.d.querySelector('#f_url').value, 'http://example.test/list.m3u8');
assert.equal(b.d.querySelector('#f_epg').value, 'http://example.test/guide.xml');

// Local M3U file: picker button fires native action, picked file fills the
// account name and saves without a URL; errors show in the form.
b.event('connected', { key: 'k0', name: 'List', mode: 'M3U' });
b.event('edit', { mode: 'M3U', key: '', name: '', url: '', epg: '' });
assert(b.d.querySelector('#pickM3uFile'), 'choose-file button present');
b.click('#pickM3uFile');
assert.equal(b.calls.at(-1)[0], 'pickM3uFile');
b.event('m3uFileError', { message: 'الملف المختار فاضي.' });
assert(b.d.querySelector('#formMessage').textContent.includes('فاضي'));
b.event('m3uFilePicked', { file: 'pending-x.m3u', displayName: 'My Channels.m3u', count: 42 });
assert(b.d.querySelector('#m3uFileSelected').textContent.includes('My Channels.m3u'));
assert.equal(b.d.querySelector('#f_name').value, 'My Channels');
b.d.querySelector('#f_url').value = '';
b.d.querySelector('#accountForm').dispatchEvent(new b.w.Event('submit', { cancelable: true }));
const fileSave = b.calls.filter((c) => c[0] === 'save').at(-1);
assert.equal(fileSave[1].mode, 'M3U');
assert.equal(fileSave[1].playlistFile, 'pending-x.m3u');
assert.equal(fileSave[1].url, '');

// Settings: dark theme + font size apply immediately and are sent to native.
b.event('connected', { key: 'k1', name: 'Saved', mode: 'M3U' });
b.click('#settingsButton');
assert(b.d.querySelector('#theme'));
assert(b.d.querySelector('#fontSize'));
b.d.querySelector('#theme').value = 'dark';
b.d.querySelector('#fontSize').value = 'large';
b.click('#saveSettings');
const settings = b.calls.filter((c) => c[0] === 'settings').at(-1);
assert.equal(settings[1].theme, 'dark');
assert.equal(settings[1].fontSize, 'large');
assert.equal(b.d.documentElement.dataset.theme, 'dark');
assert.equal(b.d.documentElement.style.getPropertyValue('--font-scale'), '1.15');

// Backup buttons fire native actions.
b.click('#settingsButton');
b.click('#exportBackup');
assert.equal(b.calls.at(-1)[0], 'exportBackup');
b.click('#importBackup');
assert.equal(b.calls.at(-1)[0], 'importBackup');

// State event restores appearance on startup.
b.event('state', { deviceMode: 'tv', accounts: [], theme: 'light', fontSize: 'small' });
assert.equal(b.d.documentElement.dataset.theme, 'light');
assert.equal(b.d.documentElement.style.getPropertyValue('--font-scale'), '0.9');

assert.deepEqual(b.errors, []);
b.dom.window.close();
console.log(
  'M3U/settings checks passed: M3U form + edit pre-fill, dark theme/font size, backup actions'
);
