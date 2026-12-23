const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const {pathToFileURL}=require('node:url');
const {createHash}=require('node:crypto');
const {chromium}=require('playwright');
const studio=path.resolve(__dirname,'..');
const output=process.env.QA_OUT||path.join(studio,'transfer-qa-local');
fs.mkdirSync(output,{recursive:true});
const htmlPath=path.join(studio,'dist/track-studio-fm1-transfer.html');
const digest=x=>createHash('sha256').update(x).digest('hex');
async function run(browser,w,h){
 const context=await browser.newContext({viewport:{width:w,height:h},offline:true,serviceWorkers:'block',acceptDownloads:true});
 const page=await context.newPage();const errors=[],requests=[];
 page.on('pageerror',e=>errors.push(String(e)));page.on('console',m=>{if(m.type()==='error')errors.push(m.text());});
 page.on('request',req=>requests.push(req.url()));
 await page.addInitScript(()=>{
  window.denied=[];
  for(const [obj,key] of [[navigator,'requestMIDIAccess'],[navigator.usb,'requestDevice'],[navigator.usb,'getDevices'],[navigator.bluetooth,'requestDevice'],[navigator.permissions,'query'],[window,'fetch'],[window,'WebSocket'],[window,'XMLHttpRequest'],[window,'AudioContext']]){
   if(obj?.[key])obj[key]=function(){window.denied.push(key);throw Error('forbidden '+key);};
  }
 });
 await page.goto(pathToFileURL(htmlPath).href);
 const orig=await page.locator('#snapshot').textContent();
 const click=id=>page.locator('#'+id).click();
 const value=(id,v)=>page.locator('#'+id).selectOption(v);
 const expectText=async(id,re)=>assert.match(await page.locator('#'+id).innerText(),re);
 const download=async()=>{
  const ready=page.waitForEvent('download');await click('transfer-download');const d=await ready;const file=path.join(output,w+'-'+d.suggestedFilename());await d.saveAs(file);
  const a=JSON.parse(fs.readFileSync(file,'utf8'));assert.equal(a.sha256,digest(JSON.stringify(a.plan)));return a;
 };
 // Existing comparison/admission, then ensure the authored draft begins empty.
 await click('Comparar');await click('admit');
 await page.waitForFunction(()=>document.querySelector('#context').textContent.includes('Sin exportación'));
 await click('FM1');await click('transfer-open');
 await click('transfer-preview');await expectText('transfer-result',/BLOCKED.*0 notas/s);
 assert.ok(await page.locator('#transfer-download').isDisabled());
 await click('transfer-demo');await click('transfer-preview');
 await page.waitForFunction(()=>!document.querySelector('#transfer-download').disabled);
 const a=await download();assert.equal(a.plan.firmware.id,'felucca');
 assert.equal(a.plan.source.fromObservations,false);assert.equal(a.plan.physicalTxAllowed,false);
 assert.equal(a.plan.sections.length,2);
 assert.equal(a.plan.sections.flatMap(s=>s.tracks.flatMap(t=>t.steps.flatMap(n=>n.pitches))).length,28);
 assert.ok(await page.locator('#transfer-send').isDisabled());
 // New edit invalidates preview at input time; no stale export.
 await click('transfer-step-0');await page.locator('#transfer-pitches').fill('64');
 assert.ok(await page.locator('#transfer-download').isDisabled());
 await click('transfer-apply');await click('transfer-preview');
 await page.waitForFunction(()=>!document.querySelector('#transfer-download').disabled);
 const edited=await download();assert.equal(edited.plan.sections[0].tracks[0].steps[0].pitches[0],64);
 assert.notEqual(edited.sha256,a.sha256);
 // JIANT scope is deliberately limited; do not silently flatten.
 await value('transfer-profile','jiant');await click('transfer-preview');
 await expectText('transfer-result',/BLOCKED/);assert.ok(await page.locator('#transfer-download').isDisabled());
 await value('transfer-sections','0');await value('transfer-tracks','0');await click('transfer-preview');
 await page.waitForFunction(()=>!document.querySelector('#transfer-download').disabled);
 await expectText('transfer-result',/20 notas.*fuera/);
 // Explicit selection and profile change are not routing; baseline still disconnected.
 await value('transfer-profile','sloop');await value('transfer-sections','0,1');await value('transfer-tracks','0,1');await click('transfer-preview');
 await page.waitForFunction(()=>!document.querySelector('#transfer-download').disabled);
 assert.ok(await page.locator('#transfer-send').isDisabled());
 await page.locator('#transfer-back').scrollIntoViewIfNeeded();
 await page.locator('#transfer-step-0').scrollIntoViewIfNeeded();
 await page.screenshot({path:path.join(output,w+'-transfer.png')});
 // Existing project untouched; legacy tabs still work and authored draft retained.
 assert.equal(await page.locator('#snapshot').textContent(),orig);
 await click('transfer-back');await click('Arrange');await click('FM1');await click('transfer-open');
 assert.match(await page.locator('#transfer-step-0').innerText(),/E4/);
 await page.reload();await click('FM1');await click('transfer-open');await click('transfer-preview');
 await expectText('transfer-result',/BLOCKED.*0 notas/s);
 assert.deepEqual(await page.evaluate(()=>window.denied),[]);
 assert.deepEqual(errors,[]);
 assert.ok(requests.every(x=>x.startsWith('file:')||x.startsWith('blob:')),JSON.stringify(requests));
 console.log(w+'x'+h+' PASS: offline file://, admission isolation, authored draft, preview, hash+download, stale guard, profile limits, unchanged snapshot, navigation, reload, 0 physical API/network.');
 await context.close();
}
(async()=>{const browser=await chromium.launch({executablePath:process.env.CHROMIUM||'/usr/bin/chromium',args:['--no-sandbox']});
 try{console.log(browser.version(),digest(fs.readFileSync(htmlPath)));for(const size of [[1024,768],[1440,900]])await run(browser,...size);}
 finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
