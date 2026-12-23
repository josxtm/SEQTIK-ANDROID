const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const {chromium}=require('playwright'),{pathToFileURL}=require('node:url');
const q=path.resolve(process.env.QA_OUT),html=path.resolve('../dist/track-studio-fm1-transfer-v4.html'),res=JSON.parse(fs.readFileSync(path.join(q,'felucca-result.json')));
const tx=path.join(q,'targets/felucca/transactions',res.rollback.id);
const j=path.join(tx,'journal.json'),r=path.join(tx,'stage-receipt.json');
async function run(b,w,h){
 const c=await b.newContext({viewport:{width:w,height:h},offline:true,serviceWorkers:'block',acceptDownloads:true});
 const p=await c.newPage(),errors=[],req=[];p.on('pageerror',e=>errors.push(String(e)));p.on('console',m=>{if(m.type()==='error')errors.push(m.text())});p.on('request',x=>req.push(x.url()));
 await p.addInitScript(()=>{window.denied=[];for(const [o,k] of [[navigator,'requestMIDIAccess'],[navigator.usb,'requestDevice'],[navigator.bluetooth,'requestDevice'],[window,'fetch'],[window,'WebSocket'],[window,'XMLHttpRequest']])if(o?.[k])o[k]=()=>{window.denied.push(k);throw Error('forbidden')};});
 await p.goto(pathToFileURL(html).href);const original=await p.locator('#snapshot').textContent();
 const click=id=>p.locator('#'+id).click(),waitText=(id,x)=>p.waitForFunction(([s,t])=>document.querySelector(s)?.textContent.includes(t),['#'+id,x]);
 await click('FM1');await click('transfer-open');assert.ok(await p.locator('#transfer-receipt-files').isDisabled());
 await click('transfer-demo');await click('transfer-step-0');await p.locator('#transfer-pitches').fill('57');await p.locator('#transfer-velocity').fill('95');await click('transfer-apply');
 await p.locator('#transfer-profile').selectOption('felucca');await p.locator('#transfer-sections').selectOption('0');await p.locator('#transfer-tracks').selectOption('0,1');await p.locator('#transfer-accept-loss').check();await click('transfer-preview');await waitText('transfer-result','PREVIEW_ONLY');
 const ready=p.waitForEvent('download');await click('transfer-download');const dl=await ready;const local=path.join(q,w+'-GUI-plan.json');await dl.saveAs(local);
 const a=JSON.parse(fs.readFileSync(local));const expected=JSON.parse(fs.readFileSync(path.join(q,'felucca-plan.json')));assert.deepEqual(a,expected);
 await p.locator('#transfer-receipt-files').setInputFiles([j,r]);await waitText('transfer-receipt-result','CONSISTENT_UNAUTHENTICATED_VIRTUAL');await waitText('transfer-receipt-result','ROLLED_BACK');
 assert.ok(await p.locator('#transfer-send').isDisabled());await p.screenshot({path:path.join(q,w+'-receipt.png')});
 // Tampered received proof rejected. Then uncommitted edit invalidates both controls.
 const bad=path.join(q,w+'-tampered.json');fs.writeFileSync(bad,Buffer.concat([fs.readFileSync(r),Buffer.from(' ')]));
 await p.locator('#transfer-receipt-files').setInputFiles([j,bad]);await waitText('transfer-receipt-result','STAGE_HASH');
 await p.locator('#transfer-pitches').fill('60');assert.ok(await p.locator('#transfer-receipt-files').isDisabled());assert.ok(await p.locator('#transfer-download').isDisabled());
 await click('transfer-back');await click('Arrange');assert.equal(await p.locator('#snapshot').textContent(),original);
 assert.deepEqual(errors,[]);assert.deepEqual(await p.evaluate(()=>window.denied),[]);assert.ok(req.every(x=>x.startsWith('file:')||x.startsWith('blob:')));
 console.log(w,h,'PASS exact plan, actual journal and proof, tamper rejection, invalidation, no TX/network, unchanged project');await c.close();
}
(async()=>{const b=await chromium.launch({executablePath:process.env.CHROMIUM,args:['--no-sandbox']});try{console.log(b.version());for(const [w,h] of [[1024,768],[1440,900]])await run(b,w,h)}finally{await b.close()}})().catch(e=>{console.error(e);process.exitCode=1;});
