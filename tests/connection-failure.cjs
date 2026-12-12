const {JSDOM,VirtualConsole}=require('jsdom'),fs=require('fs'),assert=require('assert');
function boot(){const errors=[],vc=new VirtualConsole();vc.on('jsdomError',e=>errors.push(e.message));const dom=new JSDOM(fs.readFileSync('app/src/main/assets/index.html','utf8'),{url:'https://sakan.local/',runScripts:'outside-only',pretendToBeVisual:true,virtualConsole:vc}),w=dom.window,d=w.document,calls=[];w.Sakan={call:(a,p)=>calls.push([a,JSON.parse(p)])};w.HTMLElement.prototype.scrollIntoView=function(){};for(const n of ['i18n.js','app.js'])w.eval(fs.readFileSync('app/src/main/assets/'+n,'utf8'));return {dom,w,d,calls,errors,event:(type,data)=>w.NativeEvents({type,data}),click:s=>{const e=d.querySelector(s);assert(e,'Missing '+s);e.click();}};}
const accounts=[{key:'first',name:'First',mode:'XTREAM'},{key:'last',name:'Last used',mode:'MAC'}];
// Multiple accounts: prominent choose-another-server button, switch flow.
const a=boot();a.event('state',{deviceMode:'mobile',accounts,selected:'last'});
a.event('error',{request:'connect',message:'The server connection timed out. Try again.'});
const choose=a.d.querySelector('#chooseAccount');assert(choose,'choose another server button missing');
assert.equal(choose.className,'secondary','button must be prominent, not quiet text');
assert(choose.textContent.includes('Choose another server')||choose.textContent.includes('اختيار سيرفر آخر'));
assert(a.d.querySelector('#addAccount'),'add new account option missing');
a.click('#chooseAccount');
assert(a.d.querySelector('[data-connect="first"]'),'account list not shown');
a.click('[data-connect="first"]');
assert.deepEqual(a.calls.at(-1),['connect',{key:'first'}],'switch must sign in to chosen server');
assert.deepEqual(a.errors,[]);a.dom.window.close();
// Back from failure screen goes to account chooser.
const b=boot();b.event('state',{deviceMode:'tv',accounts,selected:'last'});
b.event('error',{request:'connect',message:'Unreachable'});
assert.equal(b.w.onNativeBack(),true);
assert(b.d.querySelector('[data-connect="first"]'),'Back must open account chooser');
assert.deepEqual(b.errors,[]);b.dom.window.close();
// Single account: no choose button, add-account still offered.
const c=boot();c.event('state',{deviceMode:'mobile',accounts:[accounts[0]],selected:'first'});
c.event('error',{request:'connect',message:'Auth failed'});
assert.equal(c.d.querySelector('#chooseAccount'),null,'choose button must hide with one account');
assert(c.d.querySelector('#addAccount'));
c.click('#addAccount');
assert(c.d.querySelector('#addXtream'),'add flow must open accounts screen');
assert.deepEqual(c.errors,[]);c.dom.window.close();
console.log('Connection-failure checks passed: choose another server (multi), switch sign-in, Back to chooser, hidden when single, add new account');
