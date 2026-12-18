// MA browser delta. Requires the existing provisioned Playwright/Chromium QA host.
// Run after npm run build. --require-ma makes missing producer bytes a nonzero exit.
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const {createHash}=require('node:crypto');
const {resolve}=require('node:path');
const {pathToFileURL}=require('node:url');
const {chromium}=require('playwright');
const digest=b=>createHash('sha256').update(b).digest('hex');
const file=resolve('dist/track-studio.html'),url=pathToFileURL(file).href,html=readFileSync(file,'utf8');
const snapshot=html.match(/<script id="snapshot" type="application\/json">([\s\S]*?)<\/script>/)[1];
assert.equal(digest(snapshot),'fea4dbe61ca41c73c4631f49c62c71a64c8510a33d4e7814437347a4a3c51521');
const pilot=JSON.parse(html.match(/const pilot = freezeTree\((.*?)\);\nconst isPilot /s)[1]);
const pins=['be7589469837b87f15b81f3ab447107c0e7f7d42ce79c84e571f18eb1e074b2b','922f368d86b297e971c9d12751b02f0f3bbd2140e122835d0036661cf46c2bb5','5304fb057f79f7acbd91b8330038a63bf29a142fc423c1209fa389d888fdb369'];
async function originalChecks(){
 if(!pilot)return;
 const [raw,ctx,pin]=[pilot.sealed.raw,pilot.originals.context,pilot.originals.receipt].map(s=>Buffer.from(s,'base64'));
 assert.deepEqual([raw,ctx,pin].map(digest),pins);
 assert.deepEqual(JSON.parse(ctx),pilot.sealed.context);assert.deepEqual(JSON.parse(pin),pilot.sealed.receipt);
 const {ingestSyntheticBatch}=await import('../ingress.mjs');
 const context=JSON.parse(ctx),receipt=JSON.parse(pin),bytes=Uint8Array.from(raw);
 const admitted=await ingestSyntheticBatch(bytes,receipt,context);assert.equal(admitted.status,'ADMITTED');
 const state=admitted.state;
 const missing=structuredClone(context);missing.alignment=[];
 const cross=structuredClone(context);cross.project.id='ts02-synthetic';
 for(const [r,c] of [[receipt,missing],[receipt,cross],[{...receipt,rawSha256:'bec41fc720ca9f6106488e75c3adc2b55c22bce8a178bf61fa5f163df0d3e452'},context]]){
   const result=await ingestSyntheticBatch(bytes,r,c,state);
   // A destination revision mismatch is a conflict, not a generic rejection.
   assert.equal(result.status,c===cross?'CONFLICT':'REJECTED');
   if(c===cross)assert.equal(result.diagnostic.code,'DESTINATION_REVISION');
   assert.equal(result.state,state);
 }
 console.log('MA ORIGINALS / 3 hashes + admitted + 3 rejection/rollback cases PASS');
}
async function run(browser,width,height){
 const context=await browser.newContext({viewport:{width,height},offline:true,serviceWorkers:'block',hasTouch:true});
 const page=await context.newPage();page.setDefaultTimeout(6000);
 const errors=[],requests=[];
 page.on('pageerror',e=>errors.push(e.message));page.on('websocket',s=>errors.push(s.url()));
 page.on('console',m=>{if(m.type()==='error')errors.push(m.text())});
 page.on('request',r=>{if(!r.isNavigationRequest()||r.frame()!==page.mainFrame()||r.url().split('#')[0]!==url)requests.push(r.url())});
 page.on('dialog',async d=>{errors.push(d.type());await d.dismiss()});
 await page.addInitScript(()=>{
   window.apiCalls=[];window.holdDigest=false;window.digestWaiting=false;
   for(const [obj,key] of [[navigator,'requestMIDIAccess'],[navigator.usb,'requestDevice'],[navigator.bluetooth,'requestDevice'],[navigator.mediaDevices,'getUserMedia'],[HTMLMediaElement.prototype,'play'],[window,'Audio'],[window,'AudioContext'],[window,'fetch'],[window,'WebSocket'],[window,'XMLHttpRequest']]){
     if(obj?.[key])obj[key]=function(){window.apiCalls.push(key);throw Error(key)};
   }
   if(crypto.subtle){const original=crypto.subtle.digest.bind(crypto.subtle);
     crypto.subtle.digest=(...args)=>{if(window.holdDigest){window.digestWaiting=true;return new Promise(resolve=>{window.releaseDigest=()=>resolve(original(...args))})}return original(...args)};
   }
 });
 const tap=id=>page.locator('#'+id).tap(),txt=id=>page.locator('#'+id).innerText(),val=id=>page.locator('#'+id).inputValue();
 const status=async s=>page.waitForSelector('#result[data-status="'+s+'"]');
 const scenario=async(name)=>page.waitForFunction(n=>document.getElementById('scenario-label')?.textContent.includes(n),name);
 const switchTo=async name=>{await Promise.all([page.waitForEvent('load'),tap('scenario-switch')]);await scenario(name)};
 const clean=async()=>{assert.deepEqual(errors,[]);assert.deepEqual(requests,[]);assert.deepEqual(await page.evaluate(()=>[window.apiCalls,localStorage.length,sessionStorage.length,document.querySelectorAll('audio,video,iframe').length]),[[],0,0,0])};
 try {
   await page.goto(url);await scenario('TS02');
   assert.match(await txt('stats'),/8 pistas.*3200 notas/);assert.equal(await val('tick'),'5760');
   assert.equal(await page.locator('#scenario-switch').isVisible(),Boolean(pilot));
   if(!pilot){
     await page.goto(url+'#ma');await scenario('TS02');assert.equal(await page.locator('#scenario-switch').isVisible(),false);
     await tap('Comparar');await tap('admit');await status('ADMITTED');await tap('admit');await status('DUPLICATE');await clean();
     console.log(width+'x'+height+' TS02 fallback PASS / MA-G01–G05 NOT_RUN (originals absent)');return;
   }
   await switchTo('MA · 2 compases');
   assert.equal(await txt('tempo'),'120 BPM');assert.equal(await val('tick'),'0');assert.equal(await val('track'),'midi-3');
   assert.match(await txt('stats'),/1 pistas.*0 notas/);assert.equal(await page.locator('#out').isDisabled(),true);
   assert.equal(await page.locator('#window').evaluate(n=>n.style.width),'100%');assert.deepEqual(await page.locator('#scale span').allTextContents(),['001','002','FIN']);
   console.log(width+'x'+height+' MA-G01 identity PASS');
   await tap('last');assert.equal(await txt('position'),'FIN');await tap('in');assert.equal(await page.locator('#window').evaluate(n=>n.style.left),'50%');
   await tap('first');assert.equal(await page.locator('#window').evaluate(n=>n.style.left),'0%');await tap('out');assert.equal(await page.locator('#out').isDisabled(),true);
   assert.equal(await page.locator('#window').evaluate(n=>n.style.width),'100%');
   console.log(width+'x'+height+' MA-G02 navigation PASS');
   for(const v of ['Arrange','Piano','Steps','Mixer','FM1','Comparar']){await tap(v);assert.equal(await page.locator('.note').count(),0)}
   assert.equal(await page.locator('.peaks').count(),0);assert.match(await page.locator('#panel').innerText(),/Sin stem ni clip/);
   assert.equal(await page.locator('#stem').isDisabled(),true);
   assert.equal(await page.locator('#scenario-label').isVisible(),true);
   console.log(width+'x'+height+' MA-G03 views PASS');
   await tap('admit');await status('ADMITTED');
   assert.deepEqual(await page.locator('#observation option').allTextContents(),['ma-a-0','ma-a-1','ma-a-2']);
   const expected=[['240–720','200–600','6001–18001'],['960–1440','800–1200','24000–36000'],['Sin intervalo','Sin intervalo','0–1']];
   await tap('trial');
   for(let i=0;i<3;i++){await page.selectOption('#observation',String(i));assert.equal(await txt('ticks'),expected[i][0]);assert.equal(await txt('trialTicks'),expected[i][1]);assert.equal(await txt('samples'),expected[i][2]);assert.equal(await txt('values'),'null / null')}
   assert.equal(await page.locator('#locate').isDisabled(),true);assert.equal(await txt('tempo'),'120 BPM');
   console.log(width+'x'+height+' MA-G04 observations PASS');
   const inspector=await page.locator('.inspector').innerText();await tap('admit');await status('DUPLICATE');assert.equal(await page.locator('.inspector').innerText(),inspector);
   await page.evaluate(()=>{const decode=window.atob;window.atob=s=>{window.atob=decode;return '!'+decode(s).slice(1)}});
   await tap('admit');await status('REJECTED');assert.equal(await page.locator('#result').getAttribute('data-code'),'BYTE_DIGEST_MISMATCH');assert.equal(await page.locator('.inspector').innerText(),inspector);
   await switchTo('TS02');await tap('Comparar');await status('READY');assert.equal(await page.locator('.inspector').count(),0);
   await tap('admit');await status('ADMITTED');await tap('last');await tap('Mixer');await tap('mute-midi-3');
   await switchTo('MA · 2 compases');assert.equal(await val('tick'),'0');assert.equal(await page.locator('#mute-midi-3').getAttribute('aria-pressed'),'false');await tap('Comparar');await status('READY');
   await page.evaluate(()=>{window.holdDigest=true});await tap('admit');await page.waitForFunction(()=>window.digestWaiting);
   await switchTo('TS02');await tap('Comparar');await status('READY');assert.equal(await page.locator('.inspector').count(),0);
   await switchTo('MA · 2 compases');await tap('Comparar');await status('READY');assert.equal(await page.locator('.inspector').count(),0);
   await clean();console.log(width+'x'+height+' MA-G05 duplicate/tamper/switch pending PASS');
 }finally{await context.close()}
}
(async()=>{await originalChecks();const browser=await chromium.launch({executablePath:process.env.CHROMIUM||undefined,headless:true});
 try{for(const [w,h] of [[1024,768],[1440,900]])await run(browser,w,h)}
 finally{await browser.close()}
 console.log('HTML SHA256 '+digest(html));if(!pilot&&process.argv.includes('--require-ma'))process.exitCode=2;
})().catch(e=>{console.error(e);process.exitCode=1});
