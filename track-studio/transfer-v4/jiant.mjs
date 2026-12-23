/* Official author WASM only. NOR snapshots are virtual, not physical flash programming. */
import fs from 'node:fs';import path from 'node:path';import {pathToFileURL} from 'node:url';import {createHash} from 'node:crypto';import assert from 'node:assert/strict';
const [mode,sourceDir,input,outDir,gridPath]=process.argv.slice(2);
const root=path.resolve(sourceDir),out=path.resolve(outDir);fs.mkdirSync(out,{recursive:true});
const H=b=>createHash('sha256').update(b).digest('hex');
for(const [file,sha] of Object.entries({'worklet.js':'dd6e2b57bc2feffddcdb3717fbb7ef26588946810cc2ac11557ce3b248c1d815','transfer.js':'a7bb5fe36ba6de2495daf774d8daf879a9a72d581954460a51f489803f940a22','fm1backup.js':'b303d4cb4b6bd4c9741a3e5a39f96a6d3823267318373c36fa1173c146d4b90a'}))assert.equal(H(fs.readFileSync(path.join(root,file))),sha,'SOURCE_SHA '+file);
const {edServe,pmServe,edVersion,WASM_IMPORTS}=await import(pathToFileURL(path.join(root,'worklet.js')).href);
const X=await import(pathToFileURL(path.join(root,'transfer.js')).href);
const bin=fs.readFileSync(path.join(root,'felucca.wasm')),wasmSha=H(bin);
assert.equal(wasmSha,'dbb9ab9d99fddad6e7a0401b475c500bfdf676688111bed0f3133055a21d0f9a');
const trace=[];
async function boot(label,seed){
 const {instance}=await WebAssembly.instantiate(bin,WASM_IMPORTS),ex=instance.exports;
 ex._initialize();ex.web_nor_erase();
 if(seed){const p=new Uint8Array(ex.memory.buffer,ex.web_nor(),ex.web_nor_size());assert.equal(seed.length,p.length);p.set(seed);}
 ex.web_master(700);if(ex.web_seed)ex.web_seed(1);ex.web_boot();
 const side=X.emuSideFromExports(ex,edServe,edVersion(ex),pmServe),req=side.request;
 side.request=async(r,o)=>{const a=await req(r,o);trace.push({label,r,a});return a;};
 assert.match(side.version,/10\.9\.61/);const inf=await side.request([1,[]]);assert.ok(inf.length>10);
 return {side,ex};
}
const nor=x=>Buffer.from(new Uint8Array(x.ex.memory.buffer,x.ex.web_nor(),x.ex.web_nor_size()).slice());
const one=(tr,i,s)=>[tr,i,s.notes.length,...s.notes,...Array(4-s.notes.length).fill(0),s.time,s.flags,s.vel,0,0,0,100,1];
async function write(src,steps){
 const t=1,n=steps.length;assert.ok([16,32,64].includes(n));
 for(const [a,id,label] of [[1,0,'BPM'],[0,29,'LEN'],[0,30,'DIV']]){const r=await src.side.request([5,[a,id]]);assert.equal(String.fromCharCode(...r.slice(9)).split('\0')[0],label);}
 assert.deepEqual(await src.side.request([3,[1,0,126,64]]),[1,0,126,64]);
 for(const [id,v] of [[29,n],[30,2]])assert.deepEqual(await src.side.request([31,[t,id,v,64]]),[t,id,v,64]);
 for(const [i,s] of steps.entries()){
  const a=one(t,i,s),b=await src.side.request([30,a]);assert.deepEqual(b.slice(0,9),a.slice(0,9));if(s.notes.length)assert.equal(b[9],s.vel);
 }
}
async function readGrid(x,steps,slot){
 assert.equal((await x.side.pm('load',slot))[0],0);
 assert.deepEqual(await x.side.request([2,[1,0]]),[1,0,126,64]);assert.deepEqual(await x.side.request([31,[1,29]]),[1,29,steps.length,64]);assert.deepEqual(await x.side.request([31,[1,30]]),[1,30,2,64]);
 const got=[];
 for(let i=0;i<steps.length;i++){const r=await x.side.request([30,[1,i]]);assert.deepEqual(r.slice(0,2),[1,i]);got.push({notes:r.slice(3,3+r[2]),time:r[7],flags:r[8],vel:r[2]?r[9]:0});}
 assert.deepEqual(got,steps);return got;
}
let receipt;
if(mode==='init'){
 const a=await boot('init');const sentinel=Array.from({length:16},(_,i)=>({notes:i===0?[71]:[],time:i===0?0:2,flags:0,vel:i===0?90:0}));
 await write(a,sentinel);assert.equal((await a.side.pm('save',2,'SENTINEL QA'))[0],0);
 const b=nor(a);fs.writeFileSync(path.join(out,'seed.bin'),b,{flag:'wx'});
 receipt={status:'PASS',profile:'jiant',version:'V10.9.61',snapshotSha256:H(b),physicalTxAllowed:false,wasmSha256:wasmSha};
}else if(mode==='probe'){
 const seed=fs.readFileSync(input);const a=await boot('probe',seed);receipt={status:'PASS',profile:'jiant',version:'V10.9.61',snapshotSha256:H(seed),physicalTxAllowed:false,wasmSha256:wasmSha,identity:a.side.version};
}else if(mode==='stage'){
 const seed=fs.readFileSync(input),g=JSON.parse(fs.readFileSync(gridPath,'utf8'));assert.equal(g.firmware,'jiant');assert.equal(g.bpm,126);assert.equal(g.physicalTxAllowed,false);assert.equal(g.grid.length,1);assert.equal(g.grid[0].length,1);
 const steps=g.grid[0][0],a=await boot('source'),b=await boot('destination',seed);
 const before=await X.backupFile(b.side);await write(a,steps);assert.equal((await a.side.pm('save',0,'TS V04 QA'))[0],0);
 const src=await X.backupFile(a.side),r=await X.transfer(a.side,b.side,{what:'project',from:0,to:1});assert.deepEqual(r.verified,[44,45,46,47,10]);assert.deepEqual(r.refused,[]);
 const after=await X.backupFile(b.side),get=(archive,id)=>archive.objects.find(x=>x.id===id);
 for(let i=0;i<4;i++)assert.equal(get(src,40+i).data,get(after,44+i).data);
 assert.equal(before.objects.filter(o=>!([10,44,45,46,47].includes(o.id))&&o.data!==get(after,o.id).data).length,0);
 const snapshot=nor(b);fs.writeFileSync(path.join(out,'staged.bin'),snapshot,{flag:'wx'});
 // Read independent fresh memory from the saved virtual NOR, not from the source/runtime.
 const c=await boot('reopen',snapshot);const got=await readGrid(c,steps,1);
 const sentinel=Array.from({length:16},(_,i)=>({notes:i===0?[71]:[],time:i===0?0:2,flags:0,vel:i===0?90:0}));
 // Control the pre-existing unrelated project: note/tempo preserved through selective transfer.
 await readGrid(c,sentinel,2);
 fs.writeFileSync(path.join(out,'backup-before.json'),JSON.stringify(before));fs.writeFileSync(path.join(out,'backup-after.json'),JSON.stringify(after));
 receipt={status:'PASS',profile:'jiant',version:'V10.9.61',snapshotSha256:H(snapshot),planSha256:g.planSha256,notes:g.noteCount,cells:steps.length,verifiedReopen:true,physicalTxAllowed:false,wasmSha256:wasmSha,objectsVerified:5,unrelatedObjectsChanged:0,sentinelVerified:true,got};
}else throw Error('mode');
receipt.traceCount=trace.length;fs.writeFileSync(path.join(out,'trace.json'),JSON.stringify(trace));fs.writeFileSync(path.join(out,'receipt.json'),JSON.stringify(receipt,null,2));console.log('JIANT',mode,'PASS');
