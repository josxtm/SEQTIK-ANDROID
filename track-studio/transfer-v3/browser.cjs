const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const {chromium}=require('playwright'),{pathToFileURL}=require('node:url'),{createHash}=require('node:crypto');
const out=path.resolve(process.env.QA_OUT),html=path.resolve('dist/track-studio-fm1-transfer-v3.html');
const sha=x=>createHash('sha256').update(x).digest('hex');
async function run(b,w,h){
 const c=await b.newContext({viewport:{width:w,height:h},offline:true,serviceWorkers:'block',acceptDownloads:true});
 const p=await c.newPage(),errors=[],requests=[];p.on('pageerror',e=>errors.push(String(e)));p.on('console',m=>{if(m.type()==='error')errors.push(m.text())});p.on('request',r=>requests.push(r.url()));
 await p.addInitScript(()=>{window.denied=[];for(const [o,k] of [[navigator,'requestMIDIAccess'],[navigator.usb,'requestDevice'],[navigator.bluetooth,'requestDevice'],[window,'fetch'],[window,'WebSocket'],[window,'XMLHttpRequest']])if(o?.[k])o[k]=()=>{window.denied.push(k);throw Error('forbidden')};});
 await p.goto(pathToFileURL(html).href);const original=await p.locator('#snapshot').textContent();
 const click=id=>p.locator('#'+id).click(),select=(id,v)=>p.locator('#'+id).selectOption(String(v));
 const waitText=re=>p.waitForFunction(re=>new RegExp(re).test(document.querySelector('#transfer-result')?.textContent),re.source);
 async function download(k){const a=p.waitForEvent('download');await click('transfer-download');const d=await a;const f=path.join(out,w+'-'+k+'-GUI.json');await d.saveAs(f);const x=JSON.parse(fs.readFileSync(f,'utf8'));assert.equal(x.sha256,sha(JSON.stringify(x.plan)));return x;}
 await click('FM1');await click('transfer-open');await select('transfer-length',64);await click('transfer-demo');
 for(const k of ['dxsloop','melodee']){
  await select('transfer-profile',k);await click('transfer-preview');await waitText(/PREVIEW_ONLY/);
  const x=await download(k);assert.equal(x.plan.preview.noteCount,56);assert.equal(x.plan.preview.steps,64);
  assert.ok(await p.locator('#transfer-send').isDisabled());
  await select('transfer-sections','0,1');await click('transfer-preview');await waitText(/CAPACIDAD/);assert.ok(await p.locator('#transfer-download').isDisabled());await select('transfer-sections','0');
 }
 await select('transfer-profile','x0x');await select('transfer-tracks','0');await click('transfer-preview');await waitText(/ACEPTAR_LIMITACIONES/);
 assert.ok(await p.locator('#transfer-download').isDisabled());await p.locator('#transfer-accept-loss').check();await click('transfer-preview');await waitText(/PREVIEW_ONLY/);
 const x=await download('x0x');assert.equal(x.plan.preview.loss.velocityUnsupported,32);assert.equal(x.plan.preview.noteCount,32);
 assert.ok(await p.locator('#transfer-send').isDisabled());await p.screenshot({path:path.join(out,w+'-editor.png'),fullPage:true});
 await click('transfer-back');await click('Arrange');assert.equal(await p.locator('#snapshot').textContent(),original);
 assert.deepEqual(errors,[]);assert.deepEqual(await p.evaluate(()=>window.denied),[]);assert.ok(requests.every(x=>x.startsWith('file:')||x.startsWith('blob:')));
 console.log(w,h,'PASS profiles, capability/velocity warnings, exact plan SHA, no physical TX, offline, TS02 unchanged');await c.close();
}
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROMIUM,args:['--no-sandbox']});try{console.log(b.version(),sha(fs.readFileSync(html)));for(const [w,h] of [[1024,768],[1440,900]])await run(b,w,h)}finally{await b.close()}})().catch(e=>{console.error(e);process.exitCode=1});
