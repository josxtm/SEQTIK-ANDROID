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

// Independent of the CJ04 offsets-only copy. Keep both track-local IDs.
const vectors = [
  {offset:'audit-plus-one', duplicateTick:0, hash:'1535baca4a4d4bc33e5a20c568a90eb616d72ce9a3293ec320e32bec8b15d15e'},
  {offset:'audit-5761', duplicateTick:5760, hash:'7a539d4c8036d4313284498cc608eaa821170e8530b95ac5dd63ae16d2d46457'}
];
function identityFixture({offset, duplicateTick, hash}) {
  const copy = JSON.parse(fixture);
  const track = id => copy.tracks.find(t => t.id === id);
  const bass = track('midi-3').notes;
  const i = bass.findIndex(n => n.id === 'n3-5760');
  bass.splice(i+1, 0, {...bass[i], id:'audit-same-tick', pitch:43},
    {...bass[i], id:offset, startTick:5761, pitch:38});
  track('midi-4').notes.find(n => n.startTick === duplicateTick).id = 'n3-5760';
  const json = JSON.stringify(copy);
  assert.equal(digest(json),hash);
  return json;
}
const note = (track,id) => `.note[data-track="${track}"][data-note-id="${id}"]`;

const url = 'http://127.0.0.1/';
const views = ['Arrange','Piano','Steps','Mixer','FM1','Comparar'];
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
  async function checkIdentity({offset, duplicateTick}) {
    const current = page.locator('.note[aria-current=true]');
    const same = 'audit-same-tick', shared = 'n3-5760';
    const info = (id,tick,pitch) => `${id} · tick ${tick} · altura ${pitch} · 240 ticks · vel. 90`;
    async function unique() {
      const ids = await page.locator('[id]').evaluateAll(all => all.map(e => e.id));
      assert.equal(new Set(ids).size,ids.length);
    }
    async function chosen(track,id,tick,pitch) {
      assert.equal(await input('#track'),track);
      assert.equal(await input('#tick'),String(tick));
      assert.equal(await current.count(),1);
      assert.equal(await current.getAttribute('data-track'),track);
      assert.equal(await current.getAttribute('data-note-id'),id);
      assert.equal(await current.getAttribute('tabindex'),'0');
      assert.equal(await text('#context'),info(id,tick,pitch));
    }
    async function clear(label) {
      assert.equal(await current.count(),0);
      assert.equal(await text('#context'),label);
    }
    await unique();
    assert.equal(await page.locator('.note[data-note-id="n3-5760"]').count(),2);
    await tap('#Piano');
    await unique();
    await clear('2 notas bajo el cursor');
    for (const [id,tick,pitch] of [[same,5760,43],[offset,5761,38]]) {
      const key = (duplicateTick === 0) === (id === same);
      const target = note('midi-3',id);
      if (key) await page.locator(target).press('Enter');
      else await tap(target);
      await chosen('midi-3',id,tick,pitch);
      if (key) {
        assert.ok(await current.evaluate(el => el.matches(':focus-visible')
          && parseFloat(getComputedStyle(el).outlineWidth)>0));
        await page.screenshot({path:'evidence/'+width+'-'+id+'.png'});
      }
      log(`CJ04 ${key?'Enter':'touch'} PASS · ${await text('#context')}`);
      await tap('#Mixer');
      await tap('#Piano');
      await chosen('midi-3',id,tick,pitch);
      await tap('#in');
      await tap('#next');
      await tap('#next');
      assert.equal(await page.locator('.cursor').count(),0);
      assert.equal(await text('#context'),info(id,tick,pitch));
      await tap('#center');
      await tap('#out');
      await chosen('midi-3',id,tick,pitch);
    }
    // A free seek clears even at the selected tick. Intervals end exclusively.
    await setTick(5761);
    await clear('3 notas bajo el cursor');
    await setTick(6000);
    await clear(info(offset,5761,38));
    await setTick(6001);
    await clear('Sin nota en el cursor');
    await tap(note('midi-3',same));
    await tap('#Steps');
    await tap('#cell-midi-3-8');
    await tap('#Piano');
    await clear('2 notas bajo el cursor');
    await tap(note('midi-3',same));
    await page.selectOption('#track','audio-0');
    await clear('Stem sin PCM');
    await tap('#pick-midi-3');
    await clear('2 notas bajo el cursor');
    // Same ID on two tracks. Check the actual buttons, including focus after render.
    await tap('#Arrange');
    await tap(note('midi-4',shared));
    await tap('#Piano');
    await chosen('midi-4',shared,duplicateTick,duplicateTick === 0 ? 60 : 63);
    await tap('#Arrange');
    await page.locator(note('midi-3',shared)).press('Space');
    assert.ok(await current.evaluate(el => el === document.activeElement));
    await tap('#Piano');
    await chosen('midi-3',shared,5760,36);
    await tap('#Mixer');
    await tap('#pick-midi-4');
    await tap('#pick-midi-3');
    await tap('#Piano');
    await clear('2 notas bajo el cursor');
    await tap(note('midi-3',offset));
    await click('#last');
    await clear('Sin nota en el cursor');
    assert.equal(await text('#position'),'FIN');
    log(`CJ04 PASS · unique DOM, shared ID midi-3/4 at 5760/${duplicateTick}, focus, tabs, zoom, seek, cells, tracks, FIN`);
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
      const bass = page.locator(note('midi-3','n3-5760'));
      assert.match(await bass.getAttribute('title'),/altura 36 · 240 ticks · vel. 90/);
      const delta = await bass.evaluate(button => document.querySelector('.cursor').getBoundingClientRect().x
        + 1 - button.getBoundingClientRect().x);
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
  for (const vector of vectors) {
    body = html.replace(fixture, () => identityFixture(vector));
    await page.reload();
    await checkProject(vector.hash);
    await checkIdentity(vector);
    await checkProject(vector.hash);
    log('CJ04 identity PASS · copy SHA256 '+vector.hash);
  }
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
  assert.deepEqual(requests,Array(4+vectors.length).fill(url));
  assert.deepEqual(errors,[]);
  log('CJ07 PASS · keyboard and emulated touch, focus, layout, 44px cells');
  let loads = requests.length;
  async function load(copy) {
    body = html.replace(fixture,()=>JSON.stringify(copy).replaceAll('<','\\u003c'));
    await page.reload();
    loads++;
  }
  await require('./v03.cjs')({page,fixture,load,checkProject,digest,width,log,layout,setTick});
  assert.deepEqual(requests,Array(loads).fill(url));
  assert.deepEqual(errors,[]);
  log(`Network PASS · ${requests.length} in-memory documents, 0 other requests, 0 console/dialog/API events`);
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
