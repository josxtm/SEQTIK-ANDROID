// Synthetic provenance reference only. Admission receipts are mocked, not authenticated here.
const id=x=>typeof x==="string"&&/^[A-Za-z0-9][A-Za-z0-9_.-]{0,127}$/.test(x);
const hash=x=>typeof x==="string"&&/^[0-9a-f]{64}$/.test(x);
const integer=(x,min,max)=>Number.isSafeInteger(x)&&x>=min&&x<=max;
const clone=x=>JSON.parse(JSON.stringify(x));
const reject=(state,status)=>({state,status});
const key=(producer,batch)=>JSON.stringify([producer,batch]);
function ingest(state,batch,receipt,project,projectObservation){
  // receipt is a synthetic stand-in for an independently verified admission result.
  if(!receipt||receipt.synthetic!==true||!id(receipt.principal)||!hash(receipt.rawSha256))return reject(state,"REJECTED_ADMISSION");
  if(!batch||!id(batch.batchId)||batch.projectId!==project.id||batch.baseRevision!==project.revision)return reject(state,"CONFLICT");
  const k=key(receipt.principal,batch.batchId),old=state.batches.find(x=>x.key===k);
  if(old)return reject(state,old.rawSha256===receipt.rawSha256?"DUPLICATE":"CONFLICT");
  if(!Array.isArray(batch.assets)||batch.assets.length>128||!Array.isArray(batch.alignment)||!Array.isArray(batch.observations)||batch.observations.length>262144)return reject(state,"REJECTED_SCHEMA");
  if(!Array.isArray(receipt.assets))return reject(state,"BLOCKED_ASSET");
  const assets=new Map(),anchors=new Map(),verified=new Map(),seen=new Set(),counts=new Map();
  for(const a of receipt.assets){if(!a||!id(a.id)||verified.has(a.id))return reject(state,"BLOCKED_ASSET");verified.set(a.id,a)}
  for(const a of batch.assets){
    if(!a||!id(a.id)||assets.has(a.id)||!hash(a.byteSha256)||!integer(a.sampleRate,8000,192000)||!integer(a.channels,1,2)||!integer(a.frameCount,1,Number.MAX_SAFE_INTEGER))return reject(state,"REJECTED_SCHEMA");
    const v=verified.get(a.id);
    if(!v||v.byteSha256!==a.byteSha256||v.sampleRate!==a.sampleRate||v.channels!==a.channels||v.frameCount!==a.frameCount)return reject(state,"BLOCKED_ASSET");
    assets.set(a.id,a);
  }
  if(verified.size!==assets.size)return reject(state,"BLOCKED_ASSET");
  for(const a of batch.alignment){
    if(!a||!assets.has(a.assetId)||anchors.has(a.assetId)||!integer(a.anchorSourceFrame,0,assets.get(a.assetId).frameCount)||!integer(a.anchorProjectSample,0,project.durationSamples))return reject(state,"BLOCKED_ALIGNMENT");
    anchors.set(a.assetId,{sourceFrame:a.anchorSourceFrame,projectSample:a.anchorProjectSample});
  }
  if(anchors.size!==assets.size)return reject(state,"BLOCKED_ALIGNMENT");
  const rows=[];
  for(const o of batch.observations){
    if(!o||!id(o.id)||seen.has(o.id)||!assets.has(o.assetId)||!project.trackIds.includes(o.trackId))return reject(state,"REJECTED_SCHEMA");
    seen.add(o.id);const count=(counts.get(o.trackId)??0)+1;counts.set(o.trackId,count);
    if(count>65536)return reject(state,"REJECTED_SCHEMA");
    let projection;
    try{projection=projectObservation(o,assets.get(o.assetId),anchors.get(o.assetId),project.sampleRate,project.durationSamples)}
    catch{return reject(state,"REJECTED_SCHEMA")}
    rows.push({source:clone(o),projection,tempoRevision:project.tempoRevision,tickView:null,selection:"NOT_SELECTED",exportable:false});
  }
  const record={key:k,principal:receipt.principal,batchId:batch.batchId,rawSha256:receipt.rawSha256,projectId:project.id,baseRevision:project.revision,rows};
  return {state:{batches:[...state.batches,record]},status:"IMPORTED_REFERENCE"};
}
function invalidateTempo(state,projectId,newRevision){
  return {batches:state.batches.map(b=>b.projectId!==projectId?b:{...b,rows:b.rows.map(r=>({...r,tempoRevision:newRevision,tickView:null}))})};
}
function runTests(projectObservation){
 let n=0;const check=(x,msg)=>{if(!x)throw Error(msg);n++};
 const h="a".repeat(64),j="b".repeat(64),project={id:"synthetic",revision:"r1",tempoRevision:"t1",trackIds:["midi-3"],sampleRate:48000,durationSamples:480000};
 const asset={id:"stem",byteSha256:h,sampleRate:44100,channels:2,frameCount:441000};
 const obs={id:"o1",assetId:"stem",trackId:"midi-3",startFrame:882,endFrame:1764,pitch:36,velocity:null,confidence:null,selectionState:"BLOCKED_FOR_SELECTION"};
 const batch={batchId:"b1",projectId:project.id,baseRevision:project.revision,assets:[asset],alignment:[{assetId:"stem",anchorSourceFrame:441,anchorProjectSample:1000}],observations:[obs]};
 const receipt={synthetic:true,principal:"lab-producer",rawSha256:h,assets:[clone(asset)]};
 const empty={batches:[]},before=JSON.stringify(batch),run=(s=empty,b=batch,r=receipt,p=project)=>ingest(s,b,r,p,projectObservation);
 const a=run(),row=a.state.batches[0].rows[0];check(a.status==="IMPORTED_REFERENCE","admit");
 check(row.projection.startProjectSample===1480&&row.projection.endProjectSample===2440,"alignment");
 check(row.source.confidence===null&&row.source.velocity===null&&row.source.selectionState==="BLOCKED_FOR_SELECTION","null");
 check(!row.exportable&&row.selection==="NOT_SELECTED"&&row.tickView===null,"no automatic promotion");
 check(JSON.stringify(batch)===before&&empty.batches.length===0,"immutable");
 for(const [b,r,p,status] of [
 [batch,receipt,project,"DUPLICATE"],[batch,{...receipt,rawSha256:j},project,"CONFLICT"],
 [batch,receipt,{...project,revision:"r2"},"CONFLICT"]]){
 const q=run(a.state,b,r,p);check(q.status===status&&q.state===a.state,"idempotence "+status)}
 const q=run(a.state,batch,{...receipt,principal:"other"});check(q.status==="IMPORTED_REFERENCE"&&q.state.batches.length===2,"principal namespace");
 const mutations=[
 [b=>b.alignment=[],"BLOCKED_ALIGNMENT"],[b=>b.alignment.push(clone(b.alignment[0])),"BLOCKED_ALIGNMENT"],
 [b=>b.alignment[0].anchorSourceFrame=441001,"BLOCKED_ALIGNMENT"],
 [b=>b.assets[0].byteSha256=j,"BLOCKED_ASSET"],[b=>b.assets[0].channels=1,"BLOCKED_ASSET"],
 [b=>b.observations.push(clone(obs)),"REJECTED_SCHEMA"],[b=>b.observations[0].trackId="unknown","REJECTED_SCHEMA"],
 [b=>b.observations[0].endFrame=441001,"REJECTED_SCHEMA"],[b=>b.observations[0].confidence=2,"REJECTED_SCHEMA"],
 [b=>b.observations.push({...obs,id:"bad",pitch:128}),"REJECTED_SCHEMA"]];
 for(const [mut,status] of mutations){let b=clone(batch);mut(b);const q=run(empty,b);check(q.status===status&&q.state===empty,"atomic "+status)}
 check(run(empty,batch,{...receipt,synthetic:false}).status==="REJECTED_ADMISSION","synthetic only");
 check(run(empty,batch,{...receipt,assets:[]}).status==="BLOCKED_ASSET","missing verification");
 const c=invalidateTempo(a.state,project.id,"t2"),r=c.batches[0].rows[0];
 check(r.tempoRevision==="t2"&&r.tickView===null,"tempo invalidation");
 check(JSON.stringify(r.source)===JSON.stringify(row.source)&&JSON.stringify(r.projection)===JSON.stringify(row.projection),"frames and samples retained");
 check(row.tempoRevision==="t1","previous state intact");
 return n;
}
export {ingest,invalidateTempo,runTests};
