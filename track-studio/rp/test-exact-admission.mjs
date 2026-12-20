import assert from 'node:assert/strict';
import {review,digest,producer,exactProducer,proposal,schema,disclaimer} from './adapter.mjs';
const enc = x=>new TextEncoder().encode(JSON.stringify(x));
const h='a'.repeat(64), w='b'.repeat(64);
const dest={id:'p',revision:'r',tempoRevision:'t'};
async function fixture({pin=exactProducer,profile='exact-time',duration=1,end=2,token,patch={},contextPatch={}}={}){
 const row={candidate_id:h+':accepted:0',archive_row:0,wav_sha256:w,archive_sha256:h,engine:'test',model_sha256:null,model_family:null,model_id:null,model_revision:null,pitch:60,onset:1,end,duration,raw_score:null,track_id:null,role:null,stage:'unknown_stock_output',quarantine:false,reason:null,relations:null,reference_scope:null,confidence:null};
 const q={...row,candidate_id:h+':quarantine:1',archive_row:1,quarantine:true,reason:'synthetic invalid',duration:null};
 let raw=JSON.stringify({schema:proposal,status:disclaimer,source:{wav_sha256:w,archive_sha256:h,quarantine_count:1},candidates:[row,q]});
 if(token) raw=raw.replace('"end":2','"end":'+token);
 const bytes=new TextEncoder().encode(raw),rawHash=await digest(bytes);
 const c={schema,kind:'synthetic',principal:'qa',runId:'run',batchId:'batch',producerCommit:pin,exportSchema:proposal,candidateExportSha256:rawHash,archiveSha256:h,wavSha256:w,engine:'test',modelSha256:null,configSha256:null,unit:'seconds',endSemantics:'detected_end',accepted:1,quarantine:1,assets:[{id:'a',wavSha256:w,pcmSha256:null,format:null,sampleRate:48000,channels:1,frameCount:480000,clipOrigin:0,anchor:null}],bindings:[row,q].map(x=>({candidateId:x.candidate_id,assetId:'a'})),project:{id:'p',revision:'r',sampleRate:48000,durationSamples:480000,durationTicks:19200,ppqn:960,tempo:{revision:'t',map:[{tick:0,bpm:'120'}]},alternate:{revision:'u',map:[{tick:0,bpm:'100'}]}},...contextPatch};
 const ctx=enc(c);
 const receipt={scope:'synthetic-review',authorized:true,principal:'qa',runId:'run',batchId:'batch',projectId:'p',revision:'r',tempoRevision:'t',rawHash,contextHash:await digest(ctx),validFrom:Date.now()-10000,expiresAt:Date.now()+60000,...(pin===producer?{}:{producerCommit:pin,emissionProfile:profile,exportSchema:proposal}),...patch};
 return [bytes,ctx,receipt];
}
const run=async(opts,expected,code)=>{const a=review(dest),r=await a.admit(...await fixture(opts));assert.equal(r.status,expected);if(code)assert.equal(r.code,code);if(expected==='REJECTED')assert.equal(a.state,null);return r;};
await run({pin:producer,duration:null},'ADMITTED'); console.log('P01 PASS');
const good=await run({},'ADMITTED');assert.equal(good.state.rows[0].status,'BLOCKED_ALIGNMENT');console.log('P02 PASS');
for(const opts of [{pin:'unknown'},{profile:'stock'},{profile:null},{patch:{emissionProfile:undefined}},{patch:{exportSchema:'wrong'}},{patch:{producerCommit:producer}},{pin:producer,patch:{emissionProfile:'exact-time'}}])await run(opts,'REJECTED');console.log('P03 PASS');
for(const duration of [null,0,-1])await run({duration},'REJECTED','DURATION');console.log('P04 PASS');
for(const token of ['9.999999999999999999','10']){const r=await run({token},'ADMITTED');assert.equal(r.state.rows[0].exactEnd,token==='10');assert.equal(r.state.rows[0].source.end.raw,token);assert.equal(r.state.rows[0].frames[1],480000);assert.equal(r.state.rows[0].frameErrors[1],token==='10'?'0':'-3/62500000000000');}
await run({token:'10.000000000000000001'},'REJECTED','INTERVAL');console.log('P05 PASS');
for(const patch of [{rawHash:h},{contextHash:h},{expiresAt:0},{principal:'other'},{runId:'other'},{batchId:'other'},{projectId:'other'},{revision:'other'},{tempoRevision:'other'},{validFrom:Date.now()+60000},{authorized:false},{scope:'real-review'}])await run({patch},'REJECTED');console.log('P06 PASS');
const a=review(dest),f=await fixture();assert.equal((await a.admit(...f)).status,'ADMITTED');const old=a.state;assert.equal((await a.admit(...f)).status,'DUPLICATE');assert.equal((await a.admit(...await fixture({end:3}))).status,'CONFLICT');assert.equal((await a.admit(...await fixture({duration:0}))).status,'REJECTED');assert.equal(a.state,old);console.log('P07 PASS');
const b=review(dest),pending=b.admit(...f);b.reset({...dest,revision:'next'});assert.equal((await pending).status,'STALE');assert.equal(b.state,null);assert.equal(good.state.rows[1].status,'QUARANTINE');assert.ok(good.state.rows.every(r=>r.exportable===false&&r.velocity===null));console.log('P08 PASS');
