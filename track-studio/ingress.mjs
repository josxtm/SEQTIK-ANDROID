// TS-DJ-003. Synthetic bytes only; no I/O, DOM, PCM, scheduling, or producer authentication.
const schema = "seqtik.synthetic-ingress/v1";
const byteLimit = 16 * 1024 * 1024;
const rowLimit = 262144;
const maxFrame = 2 ** 40;
const exactInteger = new Set([
  "schemaVersion","ppqn","durationTicks","durationSamples","sampleRate","tick","numerator","denominator",
  "channels","sampleCount","channel","startTick","pitch","velocity","startProjectSample",
  "sourceStartSample","sourceSampleCount","frameCount","startFrame","endFrame",
  "anchorSourceFrame","anchorProjectSample"
]);
const noState = Object.freeze({ clock: null, batches: Object.freeze([]) });
const states = new WeakSet([noState]);

class IngressError extends Error {}
function must(ok, code) { if (!ok) throw new IngressError(code); }
const integer = (n, low, high) => Number.isSafeInteger(n) && n >= low && n <= high;
const id = s => typeof s === "string" && /^[A-Za-z0-9][A-Za-z0-9_.-]{0,127}$/.test(s);
const hash = s => typeof s === "string" && /^[0-9a-f]{64}$/.test(s);
const equal = (a,b) => JSON.stringify(a) === JSON.stringify(b);
const own = (o,k) => Object.hasOwn(o,k);
function closed(o, required, code, optional=[]) {
  must(o && typeof o === "object" && !Array.isArray(o) &&
    required.every(k => own(o,k)) && Object.keys(o).every(k => required.includes(k)||optional.includes(k)), code);
}
function list(a, lo, hi, code) { must(Array.isArray(a) && a.length >= lo && a.length <= hi, code); return a; }
function frozen(o) {
  if (o && typeof o === "object" && !Object.isFrozen(o)) {
    for (const v of Object.values(o)) frozen(v);
    Object.freeze(o);
  }
  return o;
}
function result(status, state, code) {
  return Object.freeze({ok:["ADMITTED","DUPLICATE","REPROJECTED"].includes(status),
    status,state,diagnostic:Object.freeze({code})});
}
function byteType(bytes) {
  must(bytes instanceof Uint8Array && bytes.buffer instanceof ArrayBuffer,"BYTES_REQUIRED");
  must(bytes.byteLength <= byteLimit,"BYTE_LIMIT");
}

// Decoded keys are compared within each object, before coercion or object materialization.
export function parseStrictSyntheticJson(bytes) {
  byteType(bytes);
  let s;
  try { s = new TextDecoder("utf-8",{fatal:true,ignoreBOM:true}).decode(bytes); }
  catch { throw new IngressError("INVALID_UTF8"); }
  must(s.charCodeAt(0) !== 0xfeff,"UTF8_BOM");
  let i=0, nodes=0;
  const number=/-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?/y;
  const whitespace=/[ \r\n\t]*/y;
  function ws() { whitespace.lastIndex=i; whitespace.exec(s); i=whitespace.lastIndex; }
  function string() {
    must(s[i]==='"',"JSON_SYNTAX");
    const start=i++;
    for (;i<s.length;) {
      const c=s[i++];
      if(c==="\\") { ++i; continue; }
      if(c!=='"') continue;
      let value;
      try { value=JSON.parse(s.slice(start,i)); } catch { throw new IngressError("JSON_SYNTAX"); }
      for(let j=0;j<value.length;j++) {
        const a=value.charCodeAt(j);
        if(a>=0xd800 && a<=0xdbff) {
          const b=value.charCodeAt(++j);
          must(b>=0xdc00 && b<=0xdfff,"UNPAIRED_SURROGATE");
        } else must(a<0xdc00 || a>0xdfff,"UNPAIRED_SURROGATE");
      }
      return value;
    }
    throw new IngressError("JSON_SYNTAX");
  }
  function value(depth,key) {
    ws();
    must(++nodes<=4000000,"NODE_LIMIT");
    const c=s[i];
    if(c==="{"||c==="[") {
      must(depth<=16,"DEPTH_LIMIT");
      const object=c==="{", end=object?"}":"]", out=object?Object.create(null):[];
      i++;ws();
      if(s[i]===end) { i++; return out; }
      for (;;) {
        let k;
        if(object) {
          ws();k=string();
          must(!own(out,k),"DUPLICATE_KEY");
          ws();must(s[i++]===":","JSON_SYNTAX");
        }
        const v=value(depth+1,k);
        if(object) out[k]=v; else out.push(v);
        ws();const sep=s[i++];
        if(sep===end) return out;
        must(sep===",","JSON_SYNTAX");
      }
    }
    if(c==='"') return string();
    if(s.startsWith("true",i)) { i+=4;return true; }
    if(s.startsWith("false",i)) { i+=5;return false; }
    if(s.startsWith("null",i)) { i+=4;return null; }
    number.lastIndex=i;
    const token=number.exec(s)?.[0];
    must(token,"JSON_SYNTAX");
    i=number.lastIndex;
    const plain=!/[.eE]/.test(token);
    must(plain || !exactInteger.has(key),"NON_INTEGER_TOKEN");
    const n=Number(token);
    must(!plain || Number.isSafeInteger(n),"UNSAFE_INTEGER");
    must(Number.isFinite(n),"NONFINITE");
    return n;
  }
  const out=value(1);
  ws();must(i===s.length,"JSON_SYNTAX");
  return out;
}

function readProducer(p) {
  const code="PRODUCER_SCHEMA";
  closed(p,["module","runId","fixtureId","fixtureRevision"],code);
  must(p.module==="synthetic-test" && [p.runId,p.fixtureId,p.fixtureRevision].every(id),code);
  return {module:p.module,runId:p.runId,fixtureId:p.fixtureId,fixtureRevision:p.fixtureRevision};
}
function readAssets(items) {
  return uniqueMap(list(items,1,128,"ASSET_SCHEMA").map(a => {
    const code="ASSET_SCHEMA";
    closed(a,["id","byteSha256","sampleRate","channels","frameCount"],code);
    must(id(a.id)&&hash(a.byteSha256)&&integer(a.sampleRate,8000,192000)&&
      integer(a.channels,1,2)&&integer(a.frameCount,1,maxFrame),code);
    return {id:a.id,byteSha256:a.byteSha256,sampleRate:a.sampleRate,channels:a.channels,frameCount:a.frameCount};
  }),"id","DUPLICATE_ASSET");
}
function readAnchors(items,assets,clock) {
  const code="BLOCKED_ALIGNMENT";
  const anchors=uniqueMap(list(items,1,128,code).map(a => {
    closed(a,["assetId","anchorSourceFrame","anchorProjectSample"],code);
    must(id(a.assetId) && assets.has(a.assetId) &&
      integer(a.anchorSourceFrame,0,assets.get(a.assetId).frameCount) &&
      integer(a.anchorProjectSample,0,clock.durationSamples),code);
    return {assetId:a.assetId,anchorSourceFrame:a.anchorSourceFrame,anchorProjectSample:a.anchorProjectSample};
  }),"assetId",code);
  must(anchors.size===assets.size,code);
  return anchors;
}
function uniqueMap(items,key,code) {
  const m=new Map();
  for(const a of items) { must(!m.has(a[key]),code);m.set(a[key],a); }
  return m;
}
function bpmMilli(s) {
  must(typeof s==="string" && /^(?:[1-9]\d{0,2})(?:\.\d{1,3})?$/.test(s),"TEMPO_MAP");
  const [whole,frac=""]=s.split(".");
  const n=Number(whole)*1000+Number(frac.padEnd(3,"0"));
  must(integer(n,30000,300000),"TEMPO_MAP");
  return n;
}
function readContext(c) {
  const code="CONTEXT_SCHEMA";
  closed(c,["synthetic","principal","producer","project","assets","alignment"],code,["sha256"]);
  must(c.synthetic===true && id(c.principal) && (c.sha256===undefined||typeof c.sha256==="function"),code);
  const p=c.project;
  closed(p,["id","revision","tempoRevision","sampleRate","durationSamples","ppqn","durationTicks","tempoMap","trackIds"],code);
  must([p.id,p.revision,p.tempoRevision].every(id)&&integer(p.sampleRate,8000,192000)&&
    integer(p.durationSamples,1,maxFrame)&&p.ppqn===960&&integer(p.durationTicks,3840,3840*1024)&&
    p.durationTicks%3840===0,code);
  const trackIds=list(p.trackIds,1,64,code).slice();
  must(trackIds.every(id)&&new Set(trackIds).size===trackIds.length,code);
  const clock={id:p.id,revision:p.revision,sampleRate:p.sampleRate,durationSamples:p.durationSamples,
    ppqn:p.ppqn,durationTicks:p.durationTicks,trackIds:trackIds.sort()};
  const tempoMap=list(p.tempoMap,1,128,"TEMPO_MAP").map((v,index,items)=>{
    closed(v,["tick","bpm"],"TEMPO_MAP");
    must(integer(v.tick,0,clock.durationTicks-1)&&(index?v.tick>items[index-1].tick:v.tick===0),"TEMPO_MAP");
    bpmMilli(v.bpm);
    return {tick:v.tick,bpm:v.bpm};
  });
  const assets=readAssets(c.assets);
  return {clock,tempo:{revision:p.tempoRevision,map:tempoMap},assets,
    alignment:readAnchors(c.alignment,assets,clock),principal:c.principal,
    producer:readProducer(c.producer),sha256:c.sha256};
}
function readReceipt(r,c) {
  closed(r,["synthetic","principal","rawSha256"],"RECEIPT_SCHEMA");
  must(r.synthetic===true && r.principal===c.principal && hash(r.rawSha256),"RECEIPT_SCOPE");
  return r.rawSha256;
}
async function digest(bytes, sha256) {
  let actual;
  try {
    if(sha256) actual=await sha256(bytes.slice());
    else if(globalThis.crypto?.subtle) {
      actual=Array.from(new Uint8Array(await globalThis.crypto.subtle.digest("SHA-256",bytes)),
        b=>b.toString(16).padStart(2,"0")).join("");
    }
  } catch { throw new IngressError("HASH_UNAVAILABLE"); }
  must(hash(actual),"HASH_UNAVAILABLE");
  return actual;
}
function sameRegistered(items, allowed, code) {
  for(const [k,v] of items) must(equal(v,allowed.get(k)),code);
}

function halfUp(n,d) {
  let q=n/d,r=n%d;
  if(r<0n) { --q;r+=d; }
  return q+(r*2n>=d?1n:0n);
}
function align(frame,a,asset,clock) {
  return Number(BigInt(a.anchorProjectSample)+halfUp(
    BigInt(frame-a.anchorSourceFrame)*BigInt(clock.sampleRate),BigInt(asset.sampleRate)));
}
function samples(o,a,asset,clock) {
  const startProjectSample=align(o.startFrame,a,asset,clock),endProjectSample=align(o.endFrame,a,asset,clock);
  return {status:startProjectSample<0||endProjectSample>clock.durationSamples||
    endProjectSample<=startProjectSample?"NO_PROJECTION":"PROJECTED_REFERENCE",startProjectSample,endProjectSample};
}
function gcd(a,b) { while(b) [a,b]=[b,a%b];return a; }
function tickClock(clock,tempo) {
  const segments=[];
  let n=0n,d=1n;
  const stepNumerator=60000n*BigInt(clock.sampleRate);
  for(const [i,t] of tempo.map.entries()) {
    const stepDenominator=960n*BigInt(bpmMilli(t.bpm));
    const num=n*stepDenominator,den=d*stepDenominator,step=stepNumerator*d;
    segments.push({tick:t.tick,num,den,step});
    const v=num+BigInt((tempo.map[i+1]?.tick??clock.durationTicks)-t.tick)*step;
    const g=gcd(v,den);n=v/g;d=den/g;
  }
  function fromTick(tick) {
    let l=0,h=segments.length;
    while(l+1<h) {
      const mid=(l+h)>>1;
      if(segments[mid].tick<=tick) l=mid; else h=mid;
    }
    const s=segments[l];
    return Number(halfUp(s.num+BigInt(tick-s.tick)*s.step,s.den));
  }
  const end=fromTick(clock.durationTicks);
  function fromSample(sample) {
    let l=0,h=clock.durationTicks;
    while(l<h) {
      const m=(l+h)>>1;
      if(fromTick(m)<sample) l=m+1; else h=m;
    }
    return l===0 || fromTick(l)-sample<=sample-fromTick(l-1) ? l : l-1;
  }
  return {fromTick,fromSample,end};
}
function tickView(o,p,ticks,revision) {
  const base={tempoRevision:revision,exportable:false};
  if(p.status!=="PROJECTED_REFERENCE") return {...base,status:p.status};
  const {startProjectSample:s,endProjectSample:e}=p;
  if(e>ticks.end) return {...base,status:"OUTSIDE_TEMPO_VIEW"};
  const start=ticks.fromSample(s),end=ticks.fromSample(e);
  if(end<=start) return {...base,status:"TICK_COLLAPSE",start,end};
  return {...base,status:"PREVIEW_ONLY",note:{id:o.id,trackId:o.trackId,pitch:o.pitch,startTick:start,durationTicks:end-start},
    startResidual:s-ticks.fromTick(start),endResidual:e-ticks.fromTick(end)};
}

function readBatch(b,c) {
  closed(b,["schema","batchId","projectId","baseRevision","producer","assets","alignment","observations"],"BATCH_SCHEMA");
  must(b.schema===schema && id(b.batchId)&&id(b.projectId)&&id(b.baseRevision),"BATCH_SCHEMA");
  must(b.projectId===c.clock.id&&b.baseRevision===c.clock.revision,"DESTINATION_REVISION");
  const producer=readProducer(b.producer);
  must(equal(producer,c.producer),"PRODUCER_PIN");
  const assets=readAssets(b.assets);
  const alignment=readAnchors(b.alignment,assets,c.clock);
  sameRegistered(assets,c.assets,"BLOCKED_ASSET");
  sameRegistered(alignment,c.alignment,"BLOCKED_ALIGNMENT");
  list(b.observations,0,rowLimit,"OBSERVATION_LIMIT");
  return {producer,assets,alignment};
}
function readObservations(items,assets,alignment,c) {
  const codes={schema:"OBSERVATION_SCHEMA",limit:"TRACK_OBSERVATION_LIMIT"};
  const seen=new Set(),counts=new Map(),trackIds=new Set(c.clock.trackIds);
  const ticks=tickClock(c.clock,c.tempo);
  return items.map(o=>{
    closed(o,["id","assetId","trackId","startFrame","endFrame","pitch","velocity","confidence","selectionState"],codes.schema);
    must([o.id,o.assetId,o.trackId].every(id)&&trackIds.has(o.trackId)&&assets.has(o.assetId),codes.schema);
    must(!seen.has(o.id),"DUPLICATE_OBSERVATION");seen.add(o.id);
    const count=(counts.get(o.trackId)??0)+1;
    must(count<=65536,codes.limit);counts.set(o.trackId,count);
    const asset=assets.get(o.assetId);
    must(integer(o.startFrame,0,asset.frameCount-1)&&integer(o.endFrame,o.startFrame+1,asset.frameCount)&&
      integer(o.pitch,0,127)&&(o.velocity===null||integer(o.velocity,1,127))&&
      (o.confidence===null||(typeof o.confidence==="number"&&o.confidence>=0&&o.confidence<=1))&&
      ["CANDIDATE","BLOCKED_FOR_SELECTION"].includes(o.selectionState)&&
      (o.confidence!==null||o.selectionState==="BLOCKED_FOR_SELECTION"),codes.schema);
    const projection=samples(o,alignment.get(o.assetId),asset,c.clock);
    return {source:o,projection,tickView:tickView(o,projection,ticks,c.tempo.revision),selection:"NOT_SELECTED",exportable:false};
  });
}
function keep(c, batches) {
  const s=frozen({clock:c.clock,tempo:c.tempo,batches});
  states.add(s);return s;
}
function checkState(s,c) {
  must(states.has(s),"STATE_REQUIRED");
  must(s===noState||equal(s.clock,c.clock),"DESTINATION_REVISION");
}
const conflicts=new Set(["DESTINATION_REVISION","BATCH_BYTES_CONFLICT","TEMPO_REVISION_CONFLICT","STALE_TEMPO"]);
const rejected=(state,e)=> {
  const code=e instanceof IngressError?e.message:"INVALID_INPUT";
  return result(conflicts.has(code)?"CONFLICT":"REJECTED",state,code);
};

export async function ingestSyntheticBatch(bytes,receipt,context,state=noState) {
  try {
    byteType(bytes);
    // Snapshot caller-owned inputs before await; never hash one view and parse another.
    const raw=Uint8Array.from(bytes),c=readContext(context),pin=readReceipt(receipt,c);
    checkState(state,c);
    const rawSha256=await digest(raw,c.sha256);
    must(rawSha256===pin,"BYTE_DIGEST_MISMATCH");
    const b=parseStrictSyntheticJson(raw);
    const {producer,assets,alignment}=readBatch(b,c);
    const old=state.batches.find(x=>x.principal===c.principal&&x.batchId===b.batchId);
    if(old) {
      must(old.rawSha256===rawSha256,"BATCH_BYTES_CONFLICT");
      return result("DUPLICATE",state,"EXACT_BYTES_ALREADY_ADMITTED");
    }
    must(state===noState||equal(state.tempo,c.tempo),"STALE_TEMPO");
    must(state.batches.length<64&&state.batches.reduce((n,x)=>n+x.rows.length,0)+b.observations.length<=rowLimit,
      "STATE_LIMIT");
    const rows=readObservations(b.observations,assets,alignment,c);
    const batch={principal:c.principal,batchId:b.batchId,rawSha256,projectId:b.projectId,baseRevision:b.baseRevision,
      producer,assets:[...assets.values()],alignment:[...alignment.values()],rows,integrity:"SHA256_EXACT_BYTES",
      authenticity:"NOT_ESTABLISHED"};
    return result("ADMITTED",keep(c,[...state.batches,batch]),"SYNTHETIC_ONLY");
  } catch(e) { return rejected(state,e); }
}

export function reprojectSyntheticState(state,context) {
  try {
    const c=readContext(context);
    checkState(state,c);
    if(state===noState||equal(state.tempo,c.tempo)) return result("REPROJECTED",state,"UNCHANGED");
    must(state.tempo.revision!==c.tempo.revision,"TEMPO_REVISION_CONFLICT");
    const ticks=tickClock(c.clock,c.tempo);
    const batches=state.batches.map(b=>({...b,rows:b.rows.map(r=>({...r,
      tickView:tickView(r.source,r.projection,ticks,c.tempo.revision)}))}));
    return result("REPROJECTED",keep(c,batches),"TICK_VIEW_REFRESHED");
  } catch(e) { return rejected(state,e); }
}

// A display copy only: never reorder trusted source evidence or create MIDI events.
export function orderedSyntheticPreview(rows) {
  return rows.filter(r=>r.tickView.status==="PREVIEW_ONLY").map(r=>r.tickView.note).sort((a,b)=>
    a.startTick-b.startTick||a.pitch-b.pitch||(a.id<b.id?-1:a.id>b.id?1:0));
}
