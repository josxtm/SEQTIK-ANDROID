import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createAuthoredDraft} from './planner.mjs';
import {compileLabGrid} from './lab-adapter.mjs';
const raw=x=>Buffer.from(JSON.stringify(x));
const seal=x=>{x.sha256=createHash('sha256').update(JSON.stringify(x.plan)).digest('hex');return raw(x);};
async function fixture(){const d=createAuthoredDraft('test');d.demo();return structuredClone(await d.seal('felucca',[0,1],[0,1]));}
test('verified envelope converts to a semantic laboratory grid, no authorization',async()=>{
 const x=await fixture();const y=compileLabGrid(raw(x));assert.equal(y.noteCount,28);
 assert.equal(y.grid[0][0][0].notes[0],48);assert.equal(y.grid[1][1][8].notes.length,3);
 assert.equal(y.grid[0][0][1].time,2);assert.equal(y.physicalTxAllowed,false);
 assert.equal(y.authority,'NONE_UNAUTHENTICATED_LAB_BYTES');
});
test('hash tamper without recalculation rejected',async()=>{const x=await fixture();x.plan.clock.bpm=120;assert.throws(()=>compileLabGrid(raw(x)),/INTEGRITY/);});
test('even rehashed: analysis source, physical TX, forged firmware and revision rejected',async()=>{
 for(const patch of [x=>x.plan.source.kind='music-analyzer',x=>x.plan.source.fromObservations=true,x=>x.plan.hardwareExportable=true,x=>x.plan.physicalTxAllowed=true,x=>x.plan.firmware.version='other',x=>x.plan.checks.hardware='PASS',x=>x.plan.source.revision=0]){
  const x=await fixture();patch(x);assert.throws(()=>compileLabGrid(seal(x)));
 }
});
test('even rehashed: microtiming, duration, invalid pitch, excess chord, duplicate track and bad arrangement rejected',async()=>{
 for(const patch of [x=>x.plan.sections[0].tracks[0].steps[0].tick=1,x=>x.plan.sections[0].tracks[0].steps[0].durationTicks=240,x=>x.plan.sections[0].tracks[0].steps[0].pitches=[128],x=>x.plan.sections[0].tracks[0].steps[0].pitches=[1,2,3,4],x=>x.plan.sections[0].tracks[1].sourceTrack=0,x=>x.plan.arrangement[1].section=0,x=>x.plan.clock.bpm=126.5]){
  const x=await fixture();patch(x);assert.throws(()=>compileLabGrid(seal(x)));
 }
});
test('strict encoding/closed schema and invalid size',async()=>{
 const x=await fixture();assert.throws(()=>compileLabGrid(Buffer.from(JSON.stringify(x).replace('"schema":','"schema":"other","schema":'))));
 x.plan.injected=true;assert.throws(()=>compileLabGrid(seal(x)),/FIELDS/);assert.throws(()=>compileLabGrid(new Uint8Array(128*1024+1)),/SIZE/);
});
