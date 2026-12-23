import fs from 'node:fs';
import {execFileSync} from 'node:child_process';
import {dirname,resolve,basename} from 'node:path';
import {fileURLToPath} from 'node:url';
import {randomUUID} from 'node:crypto';
import {createHash} from 'node:crypto';
import assert from 'node:assert/strict';
import {edServe,pmServe,edVersion,WASM_IMPORTS} from '../../../jiant/web/emu/worklet.js';
import * as X from '../../../jiant/web/emu/transfer.js';
const H=b=>createHash('sha256').update(b).digest('hex');
const bin=fs.readFileSync(new URL('../../../jiant/web/emu/felucca.wasm',import.meta.url));
assert.equal(H(bin),'dbb9ab9d99fddad6e7a0401b475c500bfdf676688111bed0f3133055a21d0f9a');
const out=resolve(process.argv[2]), plan=resolve(process.argv[3]);const gridfile=out+'/'+basename(plan)+'-'+randomUUID()+'.grid.json';
execFileSync(process.execPath,[resolve(dirname(fileURLToPath(import.meta.url)),'compile.mjs'),plan,gridfile],{stdio:'inherit'});
const x=JSON.parse(fs.readFileSync(gridfile));const n=x.steps;
assert.equal(x.firmware,'jiant');assert.equal(x.physicalTxAllowed,false);assert.equal(x.bpm,126);assert.ok([16,32,64].includes(n)&&x.grid.length===1&&x.grid[0].length===1);
const steps=x.grid[0][0];assert.equal(steps.length,n);
const trace=[];
async function boot(label){
 const {instance}=await WebAssembly.instantiate(bin,WASM_IMPORTS),ex=instance.exports;
 ex._initialize();ex.web_nor_erase();ex.web_master(700);if(ex.web_seed)ex.web_seed(1);ex.web_boot();
 const side=X.emuSideFromExports(ex,edServe,edVersion(ex),pmServe);const req=side.request;
 side.request=async(r,o)=>{const a=await req(r,o);trace.push({label,r,a});return a;};return {side,ex};
}
const a=await boot('source'),b=await boot('destination');
assert.notEqual(a.ex.memory,b.ex.memory);
const before=await X.backupFile(b.side);
const desc=async(scope,id,label)=>{
 const q=await a.side.request([5,[scope,id]]);
 const str=String.fromCharCode(...q.slice(9)).split('\0')[0];
 console.log('DESC',scope,id,str,q.slice(0,15));assert.equal(str,label);
};
await desc(1,0,'BPM');await desc(0,29,'LEN');await desc(0,30,'DIV');
const t=1; // prior audited JIANT melodic track T2.
assert.deepEqual(await a.side.request([3,[1,0,126,64]]),[1,0,126,64]);
for(const [id,v] of [[29,n],[30,2]])assert.deepEqual(await a.side.request([31,[t,id,v,64]]),[t,id,v,64]);
for(const [i,s] of steps.entries()){
 const one=[t,i,s.notes.length,...s.notes,...Array(4-s.notes.length).fill(0),s.time,s.flags,s.vel,0,0,0,100,1];
 const q=await a.side.request([30,one]);assert.deepEqual(q.slice(0,9),one.slice(0,9));if(s.notes.length)assert.equal(q[9],s.vel);
}
const saved=await a.side.pm('save',0,'TS QA');
assert.equal(saved[0],0);
const src=await X.backupFile(a.side);
const result=await X.transfer(a.side,b.side,{what:'project',from:0,to:1});
console.log('transfer',result);
const after=await X.backupFile(b.side),get=(archive,id)=>archive.objects.find(x=>x.id===id);
for(let i=0;i<4;i++)assert.equal(get(src,40+i).data,get(after,44+i).data);
const outside=before.objects.filter(o=>!([10,44,45,46,47].includes(o.id))&&o.data!==get(after,o.id).data);
assert.equal(outside.length,0);
assert.equal((await b.side.pm('load',1))[0],0);
assert.deepEqual(await b.side.request([2,[1,0]]),[1,0,126,64]);
for(const [id,v] of [[29,n],[30,2]])assert.deepEqual(await b.side.request([31,[t,id]]),[t,id,v,64]);
let got=[];
for(let i=0;i<n;i++){
 const r=await b.side.request([30,[t,i]]);assert.deepEqual(r.slice(0,2),[t,i]);
 got.push({notes:r.slice(3,3+r[2]),time:r[7],flags:r[8],vel:r[2]?r[9]:0});
}
assert.deepEqual(got,steps);
fs.writeFileSync(out+'/'+basename(plan)+'.receipt.json',JSON.stringify({status:'PASS',scope:'official WASM, virtual selective project transfer, not original native USB',planSha256:x.planSha256,identities:x.noteCount,cells:n,bpm:126,objects:5,otherObjectsChanged:outside.length,wasmSha256:H(bin),result,got,trace},null,2));
console.log('JIANT length '+n+' notes + BPM and grid + five objects + other objects intact PASS');
