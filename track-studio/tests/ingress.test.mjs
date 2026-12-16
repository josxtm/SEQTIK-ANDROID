import {test} from "node:test";
import assert from "node:assert/strict";
import {createHash} from "node:crypto";
import {ingestSyntheticBatch as admit,reprojectSyntheticState as reproject,parseStrictSyntheticJson as parse,
  orderedSyntheticPreview as ordered} from "../ingress.mjs";
import {bytes,receipt,batch,context,expected} from "./ingress-fixture.mjs";

const encode=s=>new TextEncoder().encode(s);
const hash=b=>createHash("sha256").update(b).digest("hex");
const make=(value,ctx=context,prev)=> {
  const b=typeof value==="string"?encode(value):value instanceof Uint8Array?value:encode(JSON.stringify(value));
  return admit(b,{...receipt,principal:ctx.principal,rawSha256:hash(b)},ctx,prev);
};
const clone=()=>structuredClone(batch);
const run=(fn,ctx,prev)=>{
  const b=clone();fn(b);return make(b,ctx,prev);
};

test("public entry: exact fixture bytes, independent SHA and #57 geometry",async()=>{
  assert.equal(receipt.rawSha256,hash(bytes));
  const result=await admit(bytes,receipt,context);
  assert.equal(result.status,"ADMITTED");
  const [rec]=result.state.batches;
  const [a,b,c]=rec.rows;
  assert.equal(rec.authenticity,"NOT_ESTABLISHED");
  assert.deepEqual(a.projection,{status:"PROJECTED_REFERENCE",startProjectSample:expected.startProjectSample,endProjectSample:expected.endProjectSample});
  assert.equal(a.source.confidence,null);assert.equal(a.source.velocity,null);
  assert.equal(a.source.selectionState,"BLOCKED_FOR_SELECTION");
  assert.equal(a.selection,"NOT_SELECTED");assert.equal(a.exportable,false);
  assert.equal(b.tickView.status,"PREVIEW_ONLY");
  assert.equal(b.tickView.note.startTick,245640);
  assert.equal(b.tickView.note.durationTicks,240);
  assert.equal(c.tickView.status,expected.tiny);assert.ok(!("note" in c.tickView));
  assert.equal(ordered(rec.rows).length,2);
  assert.equal(JSON.stringify(batch),new TextDecoder().decode(bytes));
});
test("G03: deeply immutable provenance and a separate tempo-only refresh",async()=>{
  const {state}=await admit(bytes,receipt,context);
  const old=state.batches[0], row=old.rows[1];
  assert.ok(Object.isFrozen(state.clock.trackIds)&&Object.isFrozen(old.assets[0])&&Object.isFrozen(old.alignment[1])&&Object.isFrozen(row.source));
  assert.throws(()=>{old.assets[0].channels=1},TypeError);
  const changed=structuredClone(context);
  changed.project.tempoRevision="t2";changed.project.tempoMap[1].bpm="130";
  const fresh=reproject(state,changed);
  assert.equal(fresh.status,"REPROJECTED");
  const current=fresh.state.batches[0];
  assert.equal(current.rows[1].source,row.source);
  assert.equal(current.rows[1].projection,row.projection);
  assert.equal(current.assets,old.assets);assert.equal(current.alignment,old.alignment);
  assert.notEqual(current.rows[1].tickView.note.durationTicks,row.tickView.note.durationTicks);
  assert.equal(current.rows[1].tickView.tempoRevision,"t2");assert.equal(row.tickView.tempoRevision,"t1");
  assert.equal((await run(b=>b.batchId="new",changed,state)).diagnostic.code,"STALE_TEMPO");
  assert.equal((await run(b=>b.batchId="new",changed,fresh.state)).status,"ADMITTED");
  changed.project.tempoRevision="t1";
  assert.equal(reproject(state,changed).diagnostic.code,"TEMPO_REVISION_CONFLICT");
  changed.project.durationSamples--;
  assert.equal(reproject(state,changed).diagnostic.code,"DESTINATION_REVISION");
});
test("G04 / V01: hash exact bytes before dedup; duplicate, conflict and receipt scope",async()=>{
  const {state}=await admit(bytes,receipt,context);
  const same=await admit(bytes,receipt,context,state);
  assert.equal(same.status,"DUPLICATE");assert.equal(same.state,state);
  const altered=encode(new TextDecoder().decode(bytes)+" ");
  const spoof=await admit(altered,receipt,context,state);
  assert.equal(spoof.diagnostic.code,"BYTE_DIGEST_MISMATCH");assert.equal(spoof.state,state);
  const conflict=await make(altered,context,state);
  assert.equal(conflict.status,"CONFLICT");assert.equal(conflict.state,state);
  const badPins=[
    {...receipt,principal:"untrusted"},
    {...receipt,synthetic:false},
    {...receipt,rawSha256:receipt.rawSha256.toUpperCase()},
    {...receipt,authentic:true}
  ];
  for (const r of badPins) assert.equal((await admit(bytes,r,context,state)).status,"REJECTED");
  assert.equal((await admit(bytes,receipt,{...context,sha256:async()=>null},state)).diagnostic.code,"HASH_UNAVAILABLE");
  assert.equal((await admit(bytes,receipt,{...context,sha256:async b=>hash(b)},state)).status,"DUPLICATE");
});
test("snapshot exact bytes and context before await, without freezing caller objects",async()=>{
  const mutable=Uint8Array.from(bytes),ctx=structuredClone(context),pin={...receipt};
  let unpause;
  const pause=new Promise(r=>{unpause=r});
  ctx.sha256=async copy=>{await pause;return hash(copy)};
  const work=admit(mutable,pin,ctx);
  mutable.fill(32);pin.rawSha256="0".repeat(64);ctx.project.tempoRevision="later";ctx.assets[0].channels=1;
  unpause();
  const a=await work;
  assert.equal(a.status,"ADMITTED");
  assert.equal(a.state.tempo.revision,"t1");assert.equal(a.state.batches[0].assets[0].channels,2);
  assert.ok(!Object.isFrozen(ctx.assets));
});
for(const f of ["startFrame","endFrame","anchorSourceFrame","anchorProjectSample"]) {
  test("G01 " + f + ": plain and escaped keys require lexical integers",async()=>{
    const s=new TextDecoder().decode(bytes),re=new RegExp('"'+f+'":(\\d+)');
    for(const format of [v=>v+".0",v=>v+"e0"]) {
      const bad=s.replace(re,(_,v)=>'"'+f+'":'+format(v));
      const escaped=s.replace(re,(_,v)=>'"\\u'+f.charCodeAt(0).toString(16).padStart(4,"0")+f.slice(1)+'":'+format(v));
      for(const b of [bad,escaped]) assert.equal((await make(b)).diagnostic.code,"NON_INTEGER_TOKEN");
    }
    const exact=s.replace(re,(_,v)=>'"\\u'+f.charCodeAt(0).toString(16).padStart(4,"0")+f.slice(1)+'":'+v);
    assert.equal((await make(exact)).status,"ADMITTED");
  });
}
const parserCases=[
  ["P01",'{"tracks":[],"tracks":[]}',"DUPLICATE_KEY"],
  ["P02",'{"observation":{"id":"a","\\u0069d":"b"}}',"DUPLICATE_KEY"],
  ["P04",'{"frameCount":9007199254740993}',"UNSAFE_INTEGER"],
  ["P05",'{"frameCount":1e0}',"NON_INTEGER_TOKEN"],
  ["P06",'{"confidence":1e999}',"NONFINITE"],
  ["P07",'{"id":"\\uD800"}',"UNPAIRED_SURROGATE"],
  ["P08",'{"confidence":NaN}',"JSON_SYNTAX"]
];
for(const [n,s,code] of parserCases) test(n,()=>assert.throws(()=>parse(encode(s)),{message:code}));
test("P03, P09–P12: scopes, URLs, UTF-8, BOM, depth and byte bounds",async()=>{
  assert.equal(parse(encode('{"observation":{"id":"a"},"asset":{"id":"b"}}')).asset.id,"b");
  assert.equal((await run(b=>b.assetUrl="https://example.invalid/stem.wav")).diagnostic.code,"BATCH_SCHEMA");
  for(const sample of [[0x7b,0x22,0xc3,0x28],[0xed,0xa0,0x80],[0xc0,0xaf],[0xf4,0x90,0x80,0x80],[0x80]]) {
    assert.throws(()=>parse(Uint8Array.from(sample)),{message:"INVALID_UTF8"});
  }
  assert.throws(()=>parse(encode("\uFEFF{}")),{message:"UTF8_BOM"});
  assert.ok(Array.isArray(parse(encode("[".repeat(16)+"]".repeat(16)))));
  assert.throws(()=>parse(encode("[".repeat(17)+"]".repeat(17))),{message:"DEPTH_LIMIT"});
  const bound=new Uint8Array(16*1024*1024).fill(32);bound.set([123,125]);
  assert.deepEqual(Object.keys(parse(bound)),[]);
  assert.throws(()=>parse(new Uint8Array(bound.length+1)),{message:"BYTE_LIMIT"});
  assert.equal((await admit(new Uint8Array(new SharedArrayBuffer(8)),receipt,context)).diagnostic.code,"BYTES_REQUIRED");
});
const negative=[
  ["extra producer",b=>b.producer.url="https://example.invalid","PRODUCER_SCHEMA"],
  ["producer real",b=>b.producer.module="music-analyzer","PRODUCER_SCHEMA"],
  ["producer mismatch",b=>b.producer.runId="other","PRODUCER_PIN"],
  ["declared hash not pinned",b=>b.assets[0].byteSha256="e".repeat(64),"BLOCKED_ASSET"],
  ["asset descriptor differs",b=>b.assets[0].channels=1,"BLOCKED_ASSET"],
  ["asset mismatch type",b=>b.assets[0].channels="2","ASSET_SCHEMA"],
  ["extra asset",b=>b.assets[0].access="PRIVATE_RESOLVER_ONLY","ASSET_SCHEMA"],
  ["duplicate asset",b=>b.assets.push(b.assets[0]),"DUPLICATE_ASSET"],
  ["untrusted anchor",b=>b.alignment[0].anchorProjectSample++,"BLOCKED_ALIGNMENT"],
  ["missing anchor",b=>b.alignment.pop(),"BLOCKED_ALIGNMENT"],
  ["duplicate anchor",b=>b.alignment.push(b.alignment[0]),"BLOCKED_ALIGNMENT"],
  ["unknown field",b=>b.observations[0].extra=true,"OBSERVATION_SCHEMA"],
  ["inert script-like ID rejected",b=>b.observations[0].id="<img src=x>","OBSERVATION_SCHEMA"],
  ["non-ASCII ID",b=>b.observations[0].id="á","OBSERVATION_SCHEMA"],
  ["duplicate observation",b=>b.observations.push(b.observations[0]),"DUPLICATE_OBSERVATION"],
  ["wrong track",b=>b.observations[0].trackId="unknown","OBSERVATION_SCHEMA"],
  ["confidence wrong type",b=>b.observations[0].confidence="0","OBSERVATION_SCHEMA"],
  ["null cannot imply review candidate",b=>b.observations[0].selectionState="CANDIDATE","OBSERVATION_SCHEMA"],
  ["end outside source",b=>b.observations[2].endFrame=10552258,"OBSERVATION_SCHEMA"],
  ["unsafe fake promotion",b=>b.observations[0].exportable=true,"OBSERVATION_SCHEMA"],
  ["stale base",b=>b.baseRevision="r0","DESTINATION_REVISION"]
];
for(const [label,mut,code] of negative) test("G02 / rollback: "+label,async()=>{
  const {state}=await admit(bytes,receipt,context);
  const snapshot=JSON.stringify(state);
  const r=await run(b=>{b.batchId="new";mut(b)},context,state);
  assert.equal(r.diagnostic.code,code);assert.equal(r.state,state);assert.equal(JSON.stringify(state),snapshot);
});
test("no projected sample clipping, no synthetic duration at collapse",async()=>{
  const c=structuredClone(context),b=clone();
  b.alignment[0].anchorProjectSample=0;c.alignment[0].anchorProjectSample=0;
  b.observations[0].startFrame=0;b.observations[0].endFrame=441;
  b.observations[2].startFrame=10552256;b.observations[2].endFrame=10552257;
  const r=await make(b,c);
  assert.equal(r.status,"ADMITTED");
  assert.equal(r.state.batches[0].rows[0].projection.startProjectSample,-480);
  assert.equal(r.state.batches[0].rows[0].tickView.status,"NO_PROJECTION");
  assert.equal(r.state.batches[0].rows[2].projection.endProjectSample,c.project.durationSamples);
});
test("O01/O02: canonical ASCII view with no mutation and raw-byte-sensitive identity",async()=>{
  const b=clone();
  b.observations=[["b",882,36],["C",441,72],["a",882,36],["e",882,35],["A",882,36]]
    .map(([id,startFrame,pitch])=>({...batch.observations[0],id,startFrame,endFrame:startFrame+882,pitch}));
  const r=await make(b), rows=r.state.batches[0].rows;
  assert.equal(r.status,"ADMITTED");
  assert.deepEqual(ordered(rows).map(n=>n.id),["C","e","A","a","b"]);
  assert.deepEqual(rows.map(n=>n.source.id),["b","C","a","e","A"]);
  b.observations.reverse();
  assert.equal((await make(b,context,r.state)).status,"CONFLICT");
  assert.deepEqual(ordered((await make(b)).state.batches[0].rows).map(n=>n.id),["C","e","A","a","b"]);
});
test("tempo mapping agrees with independent rational calculation near both segment edges",async()=>{
  const b=clone(), clock=context.project;
  function sample(t) {
    const split=245760n, tick=BigInt(t);
    const pre=tick>split?split:tick,post=tick-pre;
    const den=960n*141000n*138500n;
    const n=60000n*48000n*(pre*138500n+post*141000n);
    return Number((2n*n+den)/(2n*den));
  }
  assert.equal(sample(clock.durationTicks),clock.durationSamples);
  const starts=[0,1,245758,245759,245760,245761,245762,491519];
  b.observations=starts.map((tick,i)=>({...b.observations[1],id:"t"+i,startFrame:sample(tick),endFrame:sample(tick+1)}));
  const r=await make(b);
  assert.equal(r.status,"ADMITTED");
  assert.deepEqual(r.state.batches[0].rows.map(x=>[x.tickView.note.startTick,x.tickView.note.durationTicks]),
    starts.map(x=>[x,1]));
});
test("context errors, unknown fields of batches and known clock outside tempo view",async()=>{
  for (const change of [
    c=>c.project.tempoMap[1].tick=0,
    c=>c.project.tempoMap[0].bpm="30.0001",
    c=>c.project.tempoMap[0].bpm="141\n",
    c=>c.project.trackIds.push("midi-3")
  ]) {
    const c=structuredClone(context);change(c);
    assert.equal((await make(batch,c)).status,"REJECTED");
  }
  for(const key of ["__proto__","constructor","prototype","tempoMap","evidenceSha256"]) {
    const raw=new TextDecoder().decode(bytes).replace(/^{/,'{'+JSON.stringify(key)+':null,');
    assert.equal((await make(raw)).diagnostic.code,"BATCH_SCHEMA");
  }
  const c=structuredClone(context),b=clone();
  c.project.tempoMap[1].bpm="240";
  b.observations[2].startFrame=10552256;b.observations[2].endFrame=10552257;
  const r=await make(b,c);
  assert.equal(r.status,"ADMITTED");
  assert.equal(r.state.batches[0].rows[2].projection.status,"PROJECTED_REFERENCE");
  assert.equal(r.state.batches[0].rows[2].tickView.status,"OUTSIDE_TEMPO_VIEW");
});
test("duplicate scope includes the trusted synthetic principal and immutable state instance",async()=>{
  const {state}=await admit(bytes,receipt,context);
  assert.equal((await make(batch,context,JSON.parse(JSON.stringify(state)))).diagnostic.code,"STATE_REQUIRED");
  const alternate={...context,principal:"synthetic-other"};
  const r=await make(batch,alternate,state);
  assert.equal(r.status,"ADMITTED");
  assert.deepEqual(r.state.batches.map(x=>x.principal),["lab-synthetic","synthetic-other"]);
  assert.equal(r.state.batches[0],state.batches[0]);
});
