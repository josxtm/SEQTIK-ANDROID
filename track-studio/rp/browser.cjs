const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {resolve} = require('node:path');
const {pathToFileURL} = require('node:url');
const {chromium} = require('playwright');
const file = resolve('dist/observations.html');
const html = readFileSync(file,'utf8');
const direct = process.argv.includes('--file');
const url = direct ? pathToFileURL(file).href : 'http://127.0.0.1/';

async function suite(browser,width,height) {
  const size = width+'x'+height;
  const report = id => console.log(size,id,'PASS');
  const context = await browser.newContext({viewport:{width,height},offline:true,serviceWorkers:'block'});
  const p = await context.newPage();
  p.setDefaultTimeout(10000);
  const errors = [], requests = [];
  const allowed = r => r.url() === url && r.isNavigationRequest() && r.frame() === p.mainFrame();
  if (!direct) await context.route('**/*', route => allowed(route.request()) ?
    route.fulfill({body:html,contentType:'text/html; charset=utf-8'}) : route.abort());
  p.on('request',r=>{if(!allowed(r)) requests.push(r.resourceType())});
  p.on('pageerror',e=>errors.push(e.message));
  p.on('console',m=>errors.push(m.text()));
  p.on('websocket',()=>errors.push('socket'));
  p.on('dialog',async d=>{errors.push('dialog');await d.dismiss()});
  await p.addInitScript(()=>{
    window.calls=[];
    for(const [obj,key] of [[window,'fetch'],[window,'WebSocket'],[window,'XMLHttpRequest'],
      [window,'Audio'],[window,'AudioContext'],[window,'OfflineAudioContext'],[navigator,'requestMIDIAccess'],
      [navigator.mediaDevices,'getUserMedia'],[HTMLMediaElement.prototype,'play']])
      if(obj?.[key]) obj[key]=()=>{window.calls.push(key);throw Error(key)};
    const digest = crypto.subtle.digest.bind(crypto.subtle);
    window.waiters=[];
    crypto.subtle.digest=(...args)=>{
      if(window.tamper) return Promise.resolve(new Uint8Array(32).buffer);
      if(window.hold) return new Promise(done=>window.waiters.push(async()=>done(await digest(...args))));
      return digest(...args);
    };
  });
  const click = id => p.click('#'+id);
  const txt = id => p.innerText('#'+id);
  const status = s => p.waitForFunction(value=>document.getElementById('result').textContent===value,s);
  const scenario = async name=>{await p.selectOption('#scenario',name);await status('ADMITTED')};
  const filter = name=>p.click('[data-group="'+name+'"]');
  const clean = async()=>{
    assert.deepEqual(errors,[]);
    assert.deepEqual(requests,[]);
    assert.deepEqual(await p.evaluate(()=>[window.calls,localStorage.length,sessionStorage.length]),[[],0,0]);
  };
  try {
    try { await p.goto(url); } catch(e) {
      if(!direct || !e.message.includes('ERR_BLOCKED_BY_ADMINISTRATOR')) throw e;
      console.log(size,'V07 file:// BLOCKED_BY_ADMINISTRATOR before app');
      process.exitCode=2;
      return;
    }
    await status('ADMITTED');
    assert.match(await txt('identity'),/TS-RP.*r2.*demo-mixed.*t1/);
    assert.equal(await p.locator('audio,video,iframe,input[type=file],a,canvas').count(),0);
    assert.match(await p.innerText('body'),/SINTÉTICO · SOLO LECTURA/);
    assert.match(await p.innerText('footer'),/provisional/);
    assert.equal(await p.locator('.row').count(),9);
    report('V01');
    if(process.env.RP_SCREEN) await p.screenshot({path:resolve(process.env.RP_SCREEN,size+'.png')});
    await filter('quarantine');
    assert.match(await txt('detail'),/Invalid onset/);
    assert.equal(await p.locator('#ruler b').count(),0);
    assert.ok(await p.isDisabled('#locate'));
    await filter('blocked');
    assert.equal(await p.locator('.blocked').count(),3);
    for(const row of await p.locator('.row').all()){
      await row.click();
      assert.equal(await p.locator('#ruler b').count(),0);
      assert.ok(await p.isDisabled('#locate'));
    }
    await filter('preview');
    assert.equal(await p.locator('.preview').count(),5);
    assert.match(await txt('detail'),/Aceptada por exportador/);
    assert.match(await txt('detail'),/Desconocido/);
    report('V02');
    const before = await txt('detail');
    for(const s of ['0.125','Fin detectado','0.375','5513 → 16538','6001 → 18001','0.731'])
      assert.ok(before.includes(s),s);
    assert.match(await txt('projection'),/240 → 720[^]*1 → 1/);
    await click('locate');
    assert.equal(await p.inputValue('#cursor'),'240');
    report('V03');
    const ticks = await p.innerHTML('#ruler');
    await p.selectOption('#tempo','1');
    assert.match(await txt('projection'),/200 → 600/);
    assert.equal(await txt('detail'),before);
    assert.equal(await p.innerHTML('#ruler'),ticks);
    assert.equal(await p.inputValue('#cursor'),'240');
    report('V04');
    await scenario('empty');
    assert.equal(await p.locator('.row').count(),0);
    assert.equal(await txt('detail'),'');
    await scenario('single');
    assert.equal(await p.locator('.row').count(),1);
    await scenario('long');
    const ids=await p.evaluate(()=>{
      const all=[];
      for(let i=0;i<164;i++) {
        all.push(...Array.from(document.querySelectorAll('.row span:first-child'),e=>e.textContent));
        document.getElementById('next').click();
      }
      return all;
    });
    const expected=Array.from({length:8192},(_,i)=>String(i)).sort((a,b)=>a%200-b%200 || (a<b?-1:1));
    assert.deepEqual(ids,expected);
    assert.ok(await p.isDisabled('#next'));
    await click('prev');
    assert.match(await txt('page'),/8101–8150/);
    await scenario('edge');
    await p.locator('.row').last().click();
    assert.match(await txt('projection'),/32640/);
    report('V05');
    assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    await click('plus');
    await click('right');
    assert.ok(await p.isDisabled('#right'));
    await click('left');
    assert.ok(await p.isDisabled('#left'));
    await click('minus');
    await click('fin');
    assert.match(await txt('range'),/FIN/);
    await p.focus('#cursor');
    await p.keyboard.press('Home');
    assert.equal(await p.inputValue('#cursor'),'0');
    await p.keyboard.press('End');
    assert.equal(await p.inputValue('#cursor'),'32640');
    assert.ok(await p.evaluate(()=>document.activeElement.id==='cursor'));
    await click('home');
    assert.doesNotMatch(await p.innerText('main'),/waveform|reproducir|canal|stem|exportar|MIDI|mezclador/i);
    report('V06');
    assert.match(await p.locator('meta[http-equiv]').getAttribute('content'),/default-src 'none'.*script-src 'sha256-/);
    await p.evaluate(()=>{window.saved=model.state;window.tamper=true});
    await click('verify');await status('REJECTED');
    assert.ok(await p.evaluate(()=>window.saved===model.state));
    await p.evaluate(()=>{window.tamper=false});
    await click('verify');await status('DUPLICATE');
    assert.ok(await p.evaluate(()=>window.saved===model.state));
    await p.evaluate(()=>{window.hold=true});
    await p.selectOption('#scenario','mixed');
    await p.waitForFunction(()=>window.waiters.length===2);
    assert.equal(await txt('detail'),'');
    await p.evaluate(()=>{window.hold=false});
    await scenario('single');
    await p.evaluate(()=>{window.saved=model.state;return Promise.all(window.waiters.map(release=>release()))});
    await p.waitForFunction(()=>document.getElementById('identity').textContent.includes('demo-single'));
    assert.ok(await p.evaluate(()=>window.saved===model.state));
    await p.reload();await status('ADMITTED');
    assert.match(await txt('identity'),/demo-mixed/);
    await clean();
    report('V07 '+(direct?'file':'memory')+' · 0 extra requests / 0 monitored errors');
  } finally { await context.close(); }
}

(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM || '/usr/bin/chromium'});
  try {
    for(const [w,h] of [[1024,768],[1440,900]]) await suite(browser,w,h);
  } finally {await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
