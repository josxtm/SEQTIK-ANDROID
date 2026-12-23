/* Actual V0.4 HTML browser workflow: no plan constructed outside the editor. */
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const {chromium}=require('playwright'),{pathToFileURL}=require('node:url'),{createHash}=require('node:crypto');
const [mode,htmlArg,outArg,exe]=process.argv.slice(2);
const html=path.resolve(htmlArg),out=path.resolve(outArg),sha=x=>createHash('sha256').update(x).digest('hex');
assert.equal(sha(fs.readFileSync(html)),'691d0b4d4a21ee6de1ff217de883ef3acec82ecc5afce9fb005d1b871a4ae449');
const bass=[45,45,57,45,43,45,40,43,45,48,52,45,41,43,40,43];
const chords=[[57,60,64],[53,57,60],[55,59,62],[52,55,59]];
async function run(){
 const b=await chromium.launch({executablePath:path.resolve(exe),args:['--no-sandbox','--disable-gpu']});
 try{
  const c=await b.newContext({viewport:{width:1440,height:900},offline:true,serviceWorkers:'block',acceptDownloads:true});
  const p=await c.newPage(),errs=[],req=[];p.setDefaultTimeout(10000);p.on('pageerror',e=>errs.push(String(e)));p.on('console',m=>{if(m.type()==='error')errs.push(m.text())});p.on('request',r=>req.push(r.url()));
  await p.addInitScript(()=>{window.denied=[];for(const [o,k] of [[navigator,'requestMIDIAccess'],[navigator.usb,'requestDevice'],[navigator.bluetooth,'requestDevice'],[window,'fetch'],[window,'WebSocket'],[window,'XMLHttpRequest']])if(o?.[k])o[k]=()=>{window.denied.push(k);throw Error('forbidden')};});
  const click=id=>p.locator('#'+id).click(),sel=(id,v)=>p.locator('#'+id).selectOption(String(v));
  const waitText=(id,x)=>p.waitForFunction(([s,t])=>document.querySelector(s)?.textContent.includes(t),['#'+id,x]);
  const download=async(id,name)=>{const a=p.waitForEvent('download');await click(id);const d=await a;const f=path.join(out,name);await d.saveAs(f);return JSON.parse(fs.readFileSync(f,'utf8'));};
  await p.goto(pathToFileURL(html).href);const legacy=await p.locator('#snapshot').textContent();
  await click('FM1');await click('transfer-open');
  if(mode==='compose'){
   await p.locator('#transfer-name').fill('MINIMAL 126 · DOTJOS');await p.locator('#transfer-name').press('Tab');
   await sel('transfer-length',32);await sel('transfer-edit-section',0);await sel('transfer-edit-track',0);
   async function step(i,notes,v){
    await click('transfer-step-'+i);await p.locator('#transfer-pitches').fill(notes.join(', '));await p.locator('#transfer-velocity').fill(String(v));await click('transfer-apply');
   }
   for(let i=0;i<bass.length;i++)await step(i*2,[bass[i]],86+(i%4)*4);
   await sel('transfer-edit-track',1);
   for(let i=0;i<chords.length;i++)await step(i*8,chords[i],76+i*2);
   await p.locator('#transfer-step-0').scrollIntoViewIfNeeded();await p.screenshot({path:path.join(out,'01-editor-chords.png')});
   await sel('transfer-edit-track',0);await p.locator('#transfer-step-0').scrollIntoViewIfNeeded();await p.screenshot({path:path.join(out,'02-editor-bass.png')});
   const project=await download('transfer-export-project','GUI-PROJECT.json');assert.equal(project.sha256,sha(JSON.stringify(project.project)));assert.equal(project.project.steps,32);assert.equal(project.project.name,'MINIMAL 126 · DOTJOS');
  }else if(mode==='verify'){
   await p.locator('#transfer-import-project').setInputFiles(path.join(out,'GUI-PROJECT.json'));await waitText('transfer-result','verificado y abierto');
  }else throw Error('mode');
  await sel('transfer-profile','felucca');await sel('transfer-sections','0');await sel('transfer-tracks','0,1');
  await click('transfer-preview');await waitText('transfer-result','PREVIEW_ONLY');
  const plan=await download('transfer-download',mode==='compose'?'GUI-PLAN.json':'GUI-PLAN-REOPENED.json');
  assert.equal(plan.sha256,sha(JSON.stringify(plan.plan)));assert.equal(plan.plan.preview.noteCount,28);assert.equal(plan.plan.preview.steps,32);assert.equal(plan.plan.preview.bpm,126);
  assert.equal(plan.plan.project.origin,'manual-practice');assert.equal(plan.plan.physicalTxAllowed,false);
  const grid=plan.plan.preview.grid[0];
  assert.deepEqual(grid[0].filter(c=>c.notes.length).map(c=>c.notes[0]),bass);
  assert.deepEqual(grid[1].filter(c=>c.notes.length).map(c=>c.notes),chords);
  assert.ok(await p.locator('#transfer-send').isDisabled());
  if(mode==='compose'){await p.locator('#transfer-result').scrollIntoViewIfNeeded();await p.screenshot({path:path.join(out,'03-preview.png')});}
  else{
   assert.deepEqual(plan,JSON.parse(fs.readFileSync(path.join(out,'GUI-PLAN.json'))));
   const target=path.join(out,'target-felucca'),tx=fs.readdirSync(path.join(target,'transactions')).filter(x=>/^[0-9a-f]{32}$/.test(x));assert.equal(tx.length,1);
   const d=path.join(target,'transactions',tx[0]);
   await p.locator('#transfer-receipt-files').setInputFiles([path.join(d,'journal.json'),path.join(d,'stage-receipt.json')]);
   await waitText('transfer-receipt-result','CONSISTENT_UNAUTHENTICATED_VIRTUAL');await waitText('transfer-receipt-result','COMMITTED');
   await p.locator('#transfer-receipt-result').scrollIntoViewIfNeeded();await p.screenshot({path:path.join(out,'04-receipt.png')});
  }
  assert.equal(await p.locator('#snapshot').textContent(),legacy);assert.deepEqual(errs,[]);assert.deepEqual(await p.evaluate(()=>window.denied),[]);assert.ok(req.every(x=>x.startsWith('file:')||x.startsWith('blob:')));
  console.log(mode,'PASS',b.version(),'HTML exact',sha(fs.readFileSync(html)),'plan',plan.sha256,'28 notes / 64 cells; 0 network or physical API');await c.close();
 }finally{await b.close()}
}
run().catch(e=>{console.error(e);process.exitCode=1});
