import test from 'node:test';
import assert from 'node:assert/strict';
import {review,digest} from './adapter.mjs';
import {nearest,grid,preview} from './clock.mjs';
import {parse,maxBytes} from './json.mjs';
import {fixture,seal,encode,destination} from './fixtures.mjs';

const fresh = () => review(destination);
const mixed = await seal(fixture());
const one = await seal(fixture('single'));
const text = b => new TextDecoder().decode(b);
async function run(change,name='single') {
  const f = fixture(name);
  change(f.context,f.raw.candidates[0],f.raw);
  return fresh().admit(...await seal(f));
}
async function anchored(change) {
  const r = await run((c,row)=>change(c.assets[0],row));
  assert.equal(r.status,'ADMITTED');
  return r.state.rows[0];
}
function rollback(r,state,expected='REJECTED') {
  assert.equal(r.status,expected);
  assert.equal(r.state,state);
}
test('A01 separate pins, provenance and read-only state', async()=>{
  const {status,state} = await fresh().admit(...mixed);
  assert.equal(status,'ADMITTED');
  assert.equal(state.rows.length,9);
  assert.equal(state.rawHash,await digest(mixed[0]));
  assert.equal(state.contextHash,await digest(mixed[1]));
  assert.deepEqual(state.rows[0].source,parse(mixed[0]).candidates[0]);
  assert.throws(()=>{state.rows[0].source.pitch.raw='60'});
  assert.ok(state.rows.every(r=>!r.exportable && !('note' in r)));
});
test('A02 bounded strict JSON and atomic failures with valid test digests',async()=>{
  const api=fresh(), {state}=await api.admit(...one);
  for(const s of ['{','{"x":1,"x":2}',String.raw`{"x":1,"\u0078":2}`,
    '{"__proto__":{}}','{"constructor":1}','{"prototype":1}','NaN','Infinity','1e-','1e400',
    '['.repeat(33)+'0'+']'.repeat(33),JSON.stringify(Array(8193).fill(0))]) {
    assert.throws(()=>parse(new TextEncoder().encode(s)));
    rollback(await api.admit(...await seal(fixture('single'),s)),state);
  }
  for(const bytes of [new Uint8Array([0xc3,0x28]),new Uint8Array(maxBytes+1)]) {
    assert.throws(()=>parse(bytes));
    rollback(await api.admit(bytes,one[1],{...one[2],rawHash:await digest(bytes)}),state);
  }
  for(const change of [f=>f.raw.extra=1,f=>f.context.schema='bad',f=>f.raw.candidates[0].midi=1,
    f=>f.context.assets=Array(9).fill(f.context.assets[0]),f=>f.raw.candidates[0].pitch='12']) {
    const f=fixture('single'); change(f);
    rollback(await api.admit(...await seal(f)),state);
  }
});
test('A03 reject crossed receipt, source, geometry, origin, counts, references',async()=>{
  const api=fresh(), {state}=await api.admit(...mixed);
  for(const change of [c=>c.producerCommit='unknown',c=>c.assets[0].sampleRate=0,
    c=>c.kind='real',c=>delete c.assets[0].clipOrigin,c=>c.assets[0].frameCount=4410,
    c=>c.wavSha256='d'.repeat(64),c=>c.bindings[0].assetId='missing',c=>c.accepted++,
    c=>c.project.durationSamples--,c=>c.assets[0].anchor.frame=-1,
    (_,r)=>r.candidate_id+='!',(_,r)=>r.engine='other',(_,r)=>r.archive_row=7,
    (c,r)=>r.wav_sha256='different',(c,r)=>r.confidence=1]) {
    const f=fixture('single');change(f.context,f.raw.candidates[0]);
    rollback(await api.admit(...await seal(f)),state);
  }
  const crossed=fixture();
  crossed.context.assets[1].channels=1;
  rollback(await api.admit(...await seal(crossed)),state);
  const duplicate=fixture();
  duplicate.raw.candidates[1]=duplicate.raw.candidates[0];
  rollback(await api.admit(...await seal(duplicate)),state);
  for(const auth of [one[2],{...mixed[2],expiresAt:1},{...mixed[2],validFrom:4102444800000},
    {...mixed[2],batchId:'other'},{...mixed[2],revision:'r3'},{...mixed[2],projectId:'crossed'},{...mixed[2],authorized:false},{...mixed[2],principal:'other'},
    {...mixed[2],rawHash:'0'.repeat(64)},{...mixed[2],contextHash:one[2].contextHash}])
    rollback(await api.admit(mixed[0],mixed[1],auth),state);
});
test('A04 duplicate, valid conflicts and digest precedence',async()=>{
  const api=fresh(), {state}=await api.admit(...one);
  rollback(await api.admit(...one),state,'DUPLICATE');
  const f=fixture('single');
  f.context.assets[0].anchor.sample = 1;
  rollback(await api.admit(...await seal(f)),state,'CONFLICT');
  rollback(await api.admit(one[0],one[1],{...one[2],expiresAt:4000000000000}),state,'DUPLICATE');
  f.raw.candidates[0].pitch++;
  const changed=await seal(f);
  rollback(await api.admit(...changed),state,'CONFLICT');
  rollback(await api.admit(changed[0],one[1],one[2]),state);
  for(const change of [p=>p.revision='r3',p=>p.tempo.revision='t2',p=>p.id='other'])
    assert.equal((await run(c=>change(c.project))).status,'CONFLICT');
});
test('A05 lexical endpoints and physical bounds precede rounding',async()=>{
  // Insert the original number tokens before sealing. JSON.stringify(-0) loses the sign.
  const timed = (onset,end,duration='null') => {
    const f=fixture('single');
    const raw=JSON.stringify(f.raw).replace('"onset":0,"end":0.05,"duration":null',
      `"onset":${onset},"end":${end},"duration":${duration}`);
    return seal(f,raw);
  };
  const withTime = async (...args) => fresh().admit(...await timed(...args));
  const api=fresh(), prior=await api.admit(...one);
  assert.equal(prior.status,'ADMITTED');
  async function reject(packet,code) {
    const result=await api.admit(...await packet);
    rollback(result,prior.state);
    assert.equal(api.state,prior.state);
    assert.equal(result.code,code);
  }
  const signedZeros=['-0','-0.0','-0e-07','-0.000000000000000000e+18'];
  for(const onset of signedZeros) {
    const result=await withTime(onset,'1');
    assert.equal(result.status,'ADMITTED');
    const row=result.state.rows[0];
    assert.equal(row.source.onset.raw,onset);
    assert.equal(row.source.duration,null);
    assert.deepEqual(row.frames,[0,44100]);
    await reject(timed('0',onset),'INTERVAL');
  }
  for(const duration of ['0.111','1e-18','1.2300e+01']) {
    const result=await withTime('0','1',duration);
    assert.equal(result.status,'ADMITTED');
    const row=result.state.rows[0];
    assert.equal(row.source.duration.raw,duration);
    assert.equal(row.source.end.raw,'1');
    assert.deepEqual(row.samples,[0,48000]);
  }
  for(const duration of ['0','0.0','0e+18',...signedZeros,'-0.0001','"0.111"','1e-19',
    '1e-018','0.0000000000000000001','1000000000e-9'])
    await reject(timed('0','1',duration),'DURATION');
  await reject(timed('0','1','1e-'),'JSON');
  const missing=fixture('single');
  delete missing.raw.candidates[0].duration;
  await reject(seal(missing),'FIELDS');
  for(const onset of ['-0.0001','-1e-18','-0e-19','-0e-007'])
    await reject(timed(onset,'1'),'SECONDS');
  for(const end of ['-1','1e-19','0.0000000000000000001','1000000000e-9'])
    await reject(timed('0',end),'SECONDS');
  for(const [a,b] of [['1','1'],['2','1'],['0','20.000000000000000001']])
    await reject(timed(a,b),'INTERVAL');
  const periodic=fixture('single');
  periodic.context.assets[0].frameCount=441001;
  const event=periodic.raw.candidates[0];
  event.duration=10.0001;
  event.end=10.000022675737;
  await reject(seal(periodic),'INTERVAL');
  event.end=10.000022675736;
  const inside=await fresh().admit(...await seal(periodic));
  assert.equal(inside.status,'ADMITTED');
  assert.equal(inside.state.rows[0].frames[1],441001);
  assert.equal(inside.state.rows[0].exactEnd,false);
  assert.equal((await withTime('1e-07','1')).status,'ADMITTED');
  const r=(await withTime('1.2500e-1','20')).state.rows[0];
  assert.equal(r.source.onset.raw,'1.2500e-1');
  assert.equal(r.exactEnd,true);
  assert.deepEqual(r.frames,[5513,882000]);
  assert.deepEqual(r.samples,[6001,960000]);
  assert.equal(r.views[0].ticks[1],32640);
  assert.equal((await withTime('0','1e-18')).state.rows[0].status,'FRAME_COLLAPSE');
});
test('A06 signed anchor rounding, drift, range and collapse',async()=>{
  for(let n=-256;n<=256;n++)for(let d=1;d<=64;d++)
    assert.equal(Number(nearest(BigInt(n),BigInt(d))),Math.floor(n/d+0.5));
  const phases=[];
  for(const offset of [0,1]) {
    const row=await anchored((a,r)=>{r.onset=0.000136;a.anchor.frame=a.anchor.sample=offset});
    phases.push(row.samples[0]);
  }
  assert.deepEqual(phases,[7,6]);
  const double=await run((c,r)=>{
    Object.assign(c.assets[0],{sampleRate:8000,frameCount:160000});
    Object.assign(c.project,{sampleRate:192000,durationSamples:3840000});
    r.onset=0.0000625;
  });
  assert.equal(double.state.rows[0].samples[0],24);
  assert.equal(double.state.rows[0].frameErrors[0],'-1/2');
  const signed=await anchored(a=>{a.sampleRate=96000;a.frameCount=1920000;a.anchor.frame=3;a.anchor.sample=2});
  assert.equal(signed.samples[0],1);
  for(const fn of [a=>a.anchor=null,a=>a.anchor.drift=true,a=>a.anchor.evidence=null]) {
    const row=await anchored(fn);
    assert.equal(row.status,'BLOCKED_ALIGNMENT');
    assert.ok(row.frames && !row.samples && !row.views);
  }
  for(const fn of [a=>a.anchor.frame=100,a=>a.anchor.sample=960000,
    (a,r)=>{a.sampleRate=192000;a.frameCount=3840000;r.end=0.000005}])
    assert.equal((await anchored(fn)).status,'NO_PROJECTION');
});
test('A07 tempo map boundaries, tie later, residuals and alternate isolation',async()=>{
  const {rows}= (await fresh().admit(...mixed)).state;
  assert.deepEqual(rows[0].views.map(v=>v.ticks),[[240,720],[200,600]]);
  assert.deepEqual(rows[0].views[0].residuals,[1,1]);
  assert.equal(rows[2].status,'TICK_COLLAPSE');
  assert.ok(rows[3].views[0].ticks[0]<3840 && rows[3].views[0].ticks[1]>3840);
  const clock=grid({ticks:11520,rate:48000},parse(encode({revision:'test',
    map:['141','138.5','173.125'].map((bpm,i)=>({tick:i*3840,bpm}))})));
  assert.deepEqual([3840,7680,11520].map(clock.sample),[81702,164879,231421]);
  assert.equal(clock.tick(117),6);
  assert.equal(117-clock.sample(6),-11);
  for(let i=0;i<11520;i++){
    const a=clock.sample(i),b=clock.sample(i+1);
    assert.equal(clock.tick(a),i);
    assert.equal(clock.tick(Math.ceil((a+b)/2)),i+1);
    assert.equal(clock.tick(Math.floor((a+b)/2)),(b-a)%2?i:i+1);
  }
  assert.equal(preview([clock.end,clock.end+1],clock).status,'OUTSIDE_TEMPO_VIEW');
  assert.equal((await run(c=>c.project.tempo.map[1].tick=3)).status,'REJECTED');
});
test('A08 quarantine segregation, no pitch deduplication, no inferred score',async()=>{
  const {state}=await run((c,r,b)=>Object.assign(b.candidates[1],{pitch:r.pitch,onset:r.onset,end:r.end}),'mixed');
  assert.equal(state.rows.length,9);
  const [a,b]=state.rows,q=state.rows.at(-1);
  assert.notEqual(a.key,b.key);
  assert.equal(a.source.raw_score.raw,'0.731');
  assert.deepEqual([a.velocity,a.source.confidence,a.source.reference_scope],[null,null,null]);
  assert.equal(q.source.reason,'Invalid onset');
  assert.ok(q.key.endsWith(':quarantine:0') && !q.views && !q.frames);
  assert.equal((await run((c,r)=>r.onset='invalid')).status,'REJECTED');
});
test('A09 snapshot before await and discard stale completions',async()=>{
  const api=fresh(), input=structuredClone(one), pending=api.admit(...input);
  input[0].fill(0); input[1].fill(0); input[2].authorized=false;
  assert.equal((await pending).status,'ADMITTED');
  const late=api.admit(...mixed);
  api.reset({...destination,revision:'r3'});
  api.reset(destination);
  rollback(await late,null,'STALE');
  assert.equal(api.state,null);
  api.reset(destination);
  const original=crypto.subtle.digest.bind(crypto.subtle);
  const releases=[];
  crypto.subtle.digest=(...args)=>new Promise(resolve=>releases.push(()=>resolve(original(...args))));
  let slow;
  try { slow=api.admit(...mixed); } finally { delete crypto.subtle.digest; }
  const current=await api.admit(...one);
  assert.equal(current.status,'ADMITTED');
  releases.forEach(fn=>fn());
  rollback(await slow,null,'STALE');
  assert.equal(current.state,api.state);
});
test('A10 repeatable synthetic snapshot and independent pin set',async()=>{
  const first=await fresh().admit(...await seal(fixture()));
  const second=await fresh().admit(...await seal(fixture()));
  assert.deepEqual(first,second);
  const api=fresh(), admitted=await api.admit(...mixed);
  for(let i=0;i<2;i++) rollback(await api.admit(...mixed),admitted.state,'DUPLICATE');
  console.log('snapshot SHA256',await digest(encode(first.state)));
});
