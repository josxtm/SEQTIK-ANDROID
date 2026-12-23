import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createAuthoredDraft,parsePitches,noteName,profiles} from './planner.mjs';
test('four pinned profiles, JIANT narrower than family',()=>{
 assert.deepEqual(Object.keys(profiles),['jiant','felucca','skiff','sloop']);
 for(const p of Object.values(profiles))assert.match(p.sourceCommit,/^[a-f0-9]{40}$/);
 assert.equal(profiles.jiant.maxTracks,1);
});
test('empty draft blocked and no plan',()=>{
 const d=createAuthoredDraft('test');const p=d.preview('felucca',[0],[0]);
 assert.equal(p.status,'BLOCKED');assert.equal(p.plan,null);
});
test('source boundary: no generic import, no observation label, rejected object unchanged',()=>{
 const d=createAuthoredDraft('test');assert.equal(d.import,undefined);
 const before=d.snapshot();assert.throws(()=>d.setStep(0,0,0,[{pitch:60,confidence:null,exportable:false}],100));
 assert.deepEqual(d.snapshot(),before);assert.throws(()=>createAuthoredDraft({id:'fake'}));
});
test('valid manual steps and exact grid, unknown duration remains null',()=>{
 const d=createAuthoredDraft('test');d.setStep(1,1,15,[48,51,55],111);
 const q=d.preview('felucca',[1],[1]);assert.equal(q.status,'PREVIEW_ONLY');
 assert.equal(q.plan.sections[0].tracks[0].steps[15].tick,3600);
 assert.equal(q.plan.sections[0].tracks[0].destinationTrack,0);
 assert.equal(q.plan.sections[0].tracks[0].steps[15].durationTicks,null);
 assert.equal(q.plan.sections[0].tracks[0].steps[15].velocity,111);
 assert.equal(q.plan.source.fromObservations,false);
});
test('two sections preserve 28 fixture identities on three profiles; exact time and common velocity',()=>{
 const d=createAuthoredDraft('test');d.demo();
 for(const k of ['felucca','skiff','sloop']){
  const q=d.preview(k,[0,1],[0,1]);assert.equal(q.status,'PREVIEW_ONLY');assert.equal(q.noteCount,28);
  assert.equal(q.plan.sections[1].tracks[0].steps[0].tick,3840);
  assert.equal(q.plan.sections[1].tracks[1].steps[8].tick,5760);
  assert.equal(q.plan.sections[0].tracks[1].steps[0].pitches.length,3);
  assert.equal(q.plan.sections[0].tracks[0].steps[1].kind,'REST');
 }
});
test('JIANT restricted, no silent truncation; selectable one track/section with loss warning',()=>{
 const d=createAuthoredDraft('test');d.demo();
 assert.equal(d.preview('jiant',[0,1],[0,1]).status,'BLOCKED');
 assert.equal(d.preview('jiant',[0],[1]).status,'BLOCKED');
 const q=d.preview('jiant',[0],[0]);assert.equal(q.noteCount,8);assert.equal(q.excludedNotes,20);
 assert.ok(q.warnings.some(w=>w.includes('20 notas')));
});
test('more than proved polyphony blocks without changing source',()=>{
 const d=createAuthoredDraft('test');d.setStep(0,0,0,[48,51,55,60],96);
 const old=d.snapshot();assert.equal(d.preview('skiff',[0],[0]).status,'BLOCKED');assert.deepEqual(old,d.snapshot());
});
test('range, duplicates, malformed inputs; source remains unmodified',()=>{
 const d=createAuthoredDraft('test');const old=d.snapshot();
 for(const v of [[-1],[128],[1.5],[1,1],[1,2,3,4,5],['48'],[NaN]])assert.throws(()=>d.setStep(0,0,0,v,96));
 for(const v of [0,128,NaN,1.3,'96'])assert.throws(()=>d.setStep(0,0,0,[60],v));
 for(const v of [39,241,126.1,'126'])assert.throws(()=>d.setTempo(v));
 assert.deepEqual(old,d.snapshot());
});
test('parsing and notation',()=>{
 assert.deepEqual(parsePitches('48, 51, 55'),[48,51,55]);assert.deepEqual(parsePitches('48 51'),[48,51]);
 assert.deepEqual(parsePitches(''),[]);assert.equal(noteName(60),'C4');
 for(const s of ['48,','48,48','0x30','12.5','1e2','-1','128','045','48,<script>'])assert.throws(()=>parsePitches(s));
});
test('unknown profile, duplicated axes, omitted axes and reversed time rejected',()=>{
 const d=createAuthoredDraft('test');d.demo();
 for(const k of ['__proto__','constructor','stock','Felucca'])assert.throws(()=>d.preview(k,[0],[0]));
 for(const a of [[],[0,0],[1,0],[2],['0']])assert.throws(()=>d.preview('felucca',a,[0]));
 assert.throws(()=>d.preview('felucca',[0],[0,0]));
});
test('explicit selection maps source track and sections and reports excluded notes',()=>{
 const d=createAuthoredDraft('test');d.demo();const q=d.preview('sloop',[1],[1]);
 assert.equal(q.noteCount,6);assert.equal(q.excludedNotes,22);
 assert.equal(q.plan.sections[0].sourceSection,1);assert.equal(q.plan.sections[0].tracks[0].sourceTrack,1);
});
test('immutable snapshot, isolated two workspaces',()=>{
 const a=createAuthoredDraft('p1'), b=createAuthoredDraft('p2');a.demo();
 const snap=a.snapshot();assert.throws(()=>{snap.cells[0][0][0].pitches[0]=0;});
 assert.equal(b.preview('felucca',[0],[0]).status,'BLOCKED');
 assert.equal(a.snapshot().cells[0][0][0].pitches[0],48);
});
test('preview envelope deterministic and hash covers exact plan; never hardware or selection',async()=>{
 const d=createAuthoredDraft('test');d.demo();
 const a=await d.seal('sloop',[0,1],[0,1]);const b=await d.seal('sloop',[0,1],[0,1]);assert.deepEqual(a,b);
 assert.equal(a.sha256,createHash('sha256').update(JSON.stringify(a.plan)).digest('hex'));
 assert.equal(a.plan.physicalTxAllowed,false);assert.equal(a.plan.hardwareExportable,false);
 assert.equal(a.plan.backup,'REQUIRED_NOT_PERFORMED');assert.equal(a.plan.checks.selection,'BLOCKED_FOR_SELECTION');
 assert.equal(a.plan.confidence,null);assert.throws(()=>{a.plan.physicalTxAllowed=true;});
});
test('pending seal invalidated by editing or clearing, no stale plan',async()=>{
 const d=createAuthoredDraft('test');d.demo();const p=d.seal('felucca',[0,1],[0,1]);d.clear();await assert.rejects(p,/STALE/);
 await assert.rejects(d.seal('felucca',[0],[0]),/PLAN_BLOQUEADO/);
});
