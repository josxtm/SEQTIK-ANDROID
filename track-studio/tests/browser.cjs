const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { createHash } = require('node:crypto');
const { chromium } = require('playwright'); // external, pre-provisioned QA harness
const digest = value => createHash('sha256').update(value).digest('hex');
const html = readFileSync('dist/track-studio.html', 'utf8');
const fixture = html.match(/<script id="snapshot" type="application\/json">(.*?)<\/script>/s)[1];
const sourceHash = 'fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521';
assert.equal(digest(fixture), sourceHash);
const clone = JSON.parse(fixture);
const notes = clone.tracks.find(t => t.id === 'midi-3').notes;
const index = notes.findIndex(n => n.startTick === 5760);
notes.splice(index+1, 0, {...notes[index], id:'offset-1', startTick:5761});
const modified = JSON.stringify(clone);

const url = 'http://127.0.0.1/';
const views = ['Arrange','Piano','Steps','Mixer','FM1'];
async function suite(browser, width, height) {
  const context = await browser.newContext({viewport:{width,height}, hasTouch:true,
    serviceWorkers:'block', offline:true});
  const page = await context.newPage();
  page.setDefaultTimeout(4000);
  const errors = [], requests = [];
  let body = html;
  // Fulfill only the top-level document in memory. Never open a socket.
  await context.route('**/*', route => {
    const req = route.request();
    if (req.url() === url && req.isNavigationRequest() && req.frame() === page.mainFrame())
      return route.fulfill({body, contentType:'text/html; charset=utf-8'});
    errors.push(req.url());
    return route.abort();
  });
  page.on('request', req => requests.push(req.url()));
  page.on('websocket', ws => errors.push(ws.url()));
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', m => errors.push(m.text()));
  page.on('dialog', async d => { errors.push(d.type()); await d.dismiss(); });
  await page.addInitScript(() => {
    // Capture the actual in-memory project without exposing a production test API.
    const parse = JSON.parse;
    JSON.parse = (...args) => {
      const value = parse(...args);
      if (value?.schema === 'seqtik.track-studio') window.observed = value;
      return value;
    };
    window.calls = [];
    for (const [obj, method] of [[navigator,'requestMIDIAccess'], [navigator.mediaDevices,'getUserMedia'],
      [navigator.mediaDevices,'getDisplayMedia'], [navigator.usb,'requestDevice'], [navigator.usb,'getDevices'],
      [navigator.bluetooth,'requestDevice'], [navigator.bluetooth,'getDevices'], [navigator.permissions,'query'],
      [HTMLMediaElement.prototype,'play'], [window,'Audio'], [window,'AudioContext'], [window,'OfflineAudioContext'],
      [window,'fetch'], [window,'WebSocket'], [window,'XMLHttpRequest'], [navigator,'sendBeacon']]) {
      if (obj?.[method]) obj[method] = function() { window.calls.push(method); throw Error(method); };
    }
  });
  const click = selector => page.locator(selector).click();
  const tap = selector => page.locator(selector).tap();
  const press = key => page.keyboard.press(key);
  const text = selector => page.locator(selector).innerText();
  const input = selector => page.locator(selector).inputValue();
  const checked = selector => page.getAttribute(selector,'aria-pressed');
  const log = line => console.log(width+'×'+height, line);
  async function checkProject(hash) {
    const result = await page.evaluate(() => {
      function frozen(v) {
        return !v || typeof v !== 'object' || (Object.isFrozen(v) && Object.values(v).every(frozen));
      }
      return [JSON.stringify(window.observed), frozen(window.observed), window.calls,
        localStorage.length, sessionStorage.length, document.querySelectorAll('audio,video,iframe').length];
    });
    assert.equal(digest(result[0]), hash);
    assert.deepEqual(result.slice(1),[true,[],0,0,0]);
    assert.deepEqual(errors,[]);
  }
  async function setTick(value) {
    await page.fill('#tick',String(value));
    await press('Enter');
    assert.equal(await input('#tick'), String(value));
  }
  async function layout() {
    const issues = await page.evaluate(() => {
      const result = [];
      const rect = el => el.getBoundingClientRect();
      for (const el of document.querySelectorAll('body,main,.timeline,.matrix,.stepScroll,.mixer,.transport,nav,footer,.strip,.track')) {
        if (el.scrollWidth>el.clientWidth+1 || el.scrollHeight>el.clientHeight+1) result.push(el.className || el.tagName);
      }
      for (const el of document.querySelectorAll('button,input,select,#ruler')) {
        const {x,y,width:w,height:h} = rect(el);
        if (!w || !h) continue;
        const hit = document.elementFromPoint(x+w/2,y+h/2);
        if (!el.contains(hit) || x<0 || y<0 || x+w>innerWidth+1 || y+h>innerHeight+1)
          result.push('covered '+el.id);
        if (el.matches('.cell,[role=tab],[data-toggle]') && (w<44 || h<44)) result.push('small '+el.id);
      }
      return result;
    });
    assert.deepEqual(issues,[]);
  }
  async function verifyView(view) {
    assert.equal(await page.getAttribute('#'+view,'aria-selected'),'true');
    assert.equal(await input('#tick'),'5760');
    assert.equal(await text('#position'),'002 . 03 . 000');
    assert.equal(await input('#track'),'midi-3');
    assert.match(await text('.status'),/DISCONNECTED/);
    if (view === 'Arrange' || view === 'Piano') {
      assert.equal(await page.locator('.note[data-track="midi-3"]').count(),32);
      assert.match(await page.getAttribute('#n3-5760','title'),/altura 36 · 240 ticks · vel. 90/);
      const delta = await page.evaluate(() => document.querySelector('.cursor').getBoundingClientRect().x
        + 1 - document.getElementById('n3-5760').getBoundingClientRect().x);
      assert.ok(Math.abs(delta)<1);
    }
    if (view === 'Steps') {
      assert.equal(await page.locator('.on[data-track="midi-3"]').count(),8);
      assert.match(await text('.detail'),/Paso 09.*n3-5760/);
    }
    await layout();
  }
  await page.goto(url);
  assert.match(await text('#stats'),/8 pistas.*3200 notas/);
  assert.equal(await page.locator('.clip').count(),2);
  assert.equal(await page.evaluate(() => observed.durationTicks/3840),128);
  await checkProject(sourceHash);
  log('CJ01 PASS · cold start, pinned frozen snapshot, 128/8/3200');
  await click('#pick-midi-0');
  await click('#first');
  await tap('#pick-midi-3');
  await tap('#first');
  // Touch navigation to beat 3 of bar 2, using the exact step controls.
  for (let i=0; i<24; i++) await tap('#forward');
  for (const view of [...views,'Arrange']) {
    await tap('#'+view);
    await verifyView(view);
    await page.screenshot({path:'evidence/'+width+'-'+view+'.png'});
  }
  log('CJ02 PASS · touch cycle, 5760, ID, ruler, 32 notes, 8 onsets');
  await tap('#in');
  await tap('#next');
  await tap('#next');
  assert.equal(await page.locator('.cursor').count(),0);
  assert.match(await text('#center'),/←/);
  await tap('#center');
  await tap('#out');
  assert.equal(await input('#tick'),'5760');
  assert.equal(await input('#track'),'midi-3');
  assert.equal(await page.locator('.cursor').count(),1);
  await setTick(245759);
  assert.equal(await text('#tempo'),'141 BPM');
  await press('ArrowUp');
  await press('Enter');
  assert.equal(await input('#tick'),'245760');
  assert.equal(await text('#tempo'),'138,5 BPM');
  await page.focus('#ruler');
  await press('End');
  assert.equal(await text('#position'),'FIN');
  assert.equal(await input('#tick'),'491520');
  assert.doesNotMatch(await text('#ruler'),/129/);
  await press('ArrowRight');
  assert.equal(await text('#position'),'FIN');
  await press('Home');
  await press('ArrowLeft');
  assert.equal(await input('#tick'),'0');
  await click('#last');
  await click('#Steps');
  assert.equal(await page.locator('.cell[aria-pressed=true]').count(),0);
  log('CJ03 PASS · zoom, pan, recenter, tempo boundary and exclusive FIN');

  body = html.replace(fixture,modified);
  await page.reload();
  await click('#Steps');
  await click('#cell-midi-3-8');
  assert.match(await text('.detail'),/\+0 · n3-5760.*\+1 · offset-1/);
  await click('#cell-midi-3-9');
  assert.match(await text('.detail'),/Sin inicios/);
  assert.equal(await input('#tick'),'6000');
  await click('#Piano');
  await checkProject(digest(modified));
  body = html;
  await page.reload();
  await checkProject(sourceHash);
  log('CJ04 PASS · test-only clone +0/+1, empty cell, both hashes unchanged');

  await click('#pick-audio-0');
  for (const view of ['Piano','Steps','FM1']) {
    await click('#'+view);
    assert.equal(await input('#track'),'audio-0');
    assert.equal(await page.locator('.note,.cell').count(),0);
    if (view==='FM1') assert.match(await text('.route.chosen'),/Sin canal.*SIN PCM[\s\S]*Sin asignar[\s\S]*Desactivada/);
    else assert.match(await text('.empty'),/SIN PCM/);
  }
  log('CJ05 PASS · stem selection retained, no fictitious notes/channel/route');

  await click('#Mixer');
  await tap('#solo-midi-0');
  await tap('#mute-midi-0');
  await tap('#solo-midi-2');
  await page.focus('#gain-midi-2');
  await press('ArrowDown');
  assert.equal(await input('#gain-midi-2'),'-0.5');
  assert.equal(await input('#gain-midi-0'),'0');
  assert.equal(await checked('#solo-midi-1'),'false');
  assert.equal(await page.locator('.strip.quiet').count(),7);
  assert.equal(await text('.strip:not(.quiet) .name'),'CLAP');
  await click('#Arrange');
  assert.equal(await checked('#mute-midi-0'),'true');
  assert.equal(await checked('#solo-midi-2'),'true');
  await click('#mute-midi-2');
  await click('#Mixer');
  assert.equal(await checked('#mute-midi-2'),'true');
  assert.equal(await input('#gain-midi-2'),'-0.5');
  await checkProject(sourceHash);
  await page.reload();
  await click('#Mixer');
  assert.equal(await page.locator('[data-toggle][aria-pressed=true]').count(),0);
  assert.equal(await input('#gain-midi-2'),'0');
  log('CJ06 PASS · channel 10 independent IDs, mute precedence, cross-view gain and reset');

  await press('Home');
  await page.focus('#track');
  await press('Home');
  for (let i=0;i<3;i++) await press('ArrowDown');
  await press('Tab');
  assert.equal(await page.evaluate(() => document.activeElement.id),'Arrange');
  for (let i=0; i<5; i++) await press('Tab');
  assert.equal(await page.evaluate(() => document.activeElement.id),'ruler');
  await press('Home');
  await press('PageUp');
  for (let i=0; i<8; i++) await press('ArrowRight');
  for (let i=0; i<5; i++) await press('Shift+Tab');
  assert.equal(await page.evaluate(() => document.activeElement.id),'Arrange');
  for (const view of [...views,'Arrange']) {
    await verifyView(view);
    assert.equal(await page.evaluate(() => {
      const active = document.activeElement;
      return active.matches(':focus-visible') && parseFloat(getComputedStyle(active).outlineWidth)>0 ? active.id : null;
    }), view);
    await press('ArrowRight');
  }
  await press('ArrowRight');
  for (let i=0; i<5; i++) await press('Tab'); // four track names, then the active cell
  assert.equal(await page.evaluate(() => document.activeElement.id),'cell-midi-3-8');
  await press('ArrowRight');
  await press('Enter');
  assert.equal(await input('#tick'),'6000');
  await checkProject(sourceHash);
  assert.deepEqual(requests,[url,url,url,url]);
  assert.deepEqual(errors,[]);
  log('CJ07 PASS · keyboard and emulated touch, focus, layout, 44px cells');
  log('Network PASS · 4 in-memory documents, 0 other requests, 0 console/dialog/API events');
  await context.close();
}
(async () => {
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM || '/usr/bin/chromium'});
  try {
    console.log('Node',process.version,'Playwright',require('playwright/package.json').version,'Chromium',browser.version());
    console.log('HTML SHA256',digest(html));
    for (const size of [[1440,900],[1024,768]]) await suite(browser,...size);
  } finally { await browser.close(); }
})().catch(error => {console.error(error); process.exitCode = 1;});
