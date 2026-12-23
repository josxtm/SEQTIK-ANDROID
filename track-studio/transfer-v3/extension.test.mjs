import './overlay.mjs';
import test from 'node:test';import assert from 'node:assert/strict';
const {demo,edit,preview2,makePlan,validatePlan,hashText}=await import('./generated/project.mjs');
for(const k of ['dxsloop','melodee'])for(const n of [16,32,64])test(k+' '+n,async()=>{
 const p=demo(n),plan=await makePlan(p,k,[0],[0,1],true);const x=await validatePlan(plan);
 assert.equal(x.steps,n);assert.equal(x.grid[0].length,2);assert.equal(x.noteCount,n/2+3*n/8);assert.equal(x.physicalTxAllowed,false);
});
for(const n of [16,32,64])test('X0X monophonic '+n,async()=>{
 const p=demo(n);const q=preview2(p,'x0x',[0],[0],false);assert.equal(q.loss.velocityUnsupported,n/2);assert.ok(q.errors.includes('ACEPTAR_LIMITACIONES'));
 const e=await makePlan(p,'x0x',[0],[0],true);assert.equal((await validatePlan(e)).noteCount,n/2);
});
test('X0X rejects chords, 2 tracks, out of range',()=>{
 let p=edit(demo(16),0,0,0,[48,51],90);assert.ok(preview2(p,'x0x',[0],[0],true).errors.includes('POLIFONÍA'));
 assert.ok(preview2(demo(16),'x0x',[0],[0,1],true).errors.includes('CAPACIDAD'));
 p=edit(demo(16),0,0,0,[127],90);assert.ok(preview2(p,'x0x',[0],[0],true).errors.includes('X0X_ALTURA_12_108'));
});
test('new FL profiles do not claim multi-section',()=>{for(const k of ['dxsloop','melodee'])assert.ok(preview2(demo(16),k,[0,1],[0,1],true).errors.includes('CAPACIDAD'))});
test('reject rehashed alteration',async()=>{const p=await makePlan(demo(16),'x0x',[0],[0],true);p.plan.preview.loss.velocityUnsupported=0;p.sha256=await hashText(JSON.stringify(p.plan));await assert.rejects(validatePlan(p),/PREVIEW_MISMATCH/)});
test('previous V2 firmware plans byte-equivalent',async()=>{
 const v2=await import('../transfer-v2/project.mjs');
 for(const k of ['felucca','skiff','sloop','jiant']){
  const p=v2.demo(16),t=k==='jiant'?[0]:[0,1];
  assert.deepEqual(await makePlan(p,k,[0],t,true),await v2.makePlan(p,k,[0],t,true));
 }
});
