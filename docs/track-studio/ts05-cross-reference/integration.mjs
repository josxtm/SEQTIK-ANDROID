// Cross-reference synthetic harness. No application or real producer integration.
// Mock admission receipts are not authentication or verified assets.
function encodeAscii(s){
  if([...s].some(c=>c.charCodeAt(0)>127))throw Error("test fixture must be ASCII");
  return Uint8Array.from(s,c=>c.charCodeAt(0));
}
function previewRow(row,project,tempoRevision,core){
  const q=row.projection;
  if(row.tempoRevision!==tempoRevision)return {status:"STALE_TEMPO"};
  if(q.status!=="PROJECTED_REFERENCE")return {status:q.status};
  const start=core.sampleToTick(project,q.startProjectSample);
  const end=core.sampleToTick(project,q.endProjectSample);
  if(end<=start)return {status:"TICK_COLLAPSE",start,end};
  // This is a read-only geometry event, NOT a Project Core note or exportable MIDI.
  return {status:"PREVIEW_ONLY",note:{id:row.source.id,pitch:row.source.pitch,startTick:start,durationTicks:end-start},
    startResidual:q.startProjectSample-core.tickToSample(project,start),
    endResidual:q.endProjectSample-core.tickToSample(project,end),
    confidence:row.source.confidence,velocity:row.source.velocity,exportable:false};
}
function runIntegration({core,align,viewport,parser,provenance}){
  let passed=0;const checks=[],gaps=[];
  const check=(name,ok)=>{if(!ok)throw Error(name);passed++;checks.push(name)};
  const clone=x=>JSON.parse(JSON.stringify(x));
  const parsed=parser.syntheticIngress(encodeAscii(JSON.stringify(core.fixture())),core.validate);
  const original=JSON.stringify(parsed);
  check("core validated",core.validate(parsed));
  const project={id:parsed.id,revision:"r1",tempoRevision:"t1",trackIds:parsed.tracks.filter(t=>t.kind==="midi").map(t=>t.id),
    sampleRate:parsed.sampleRate,durationSamples:core.tickToSample(parsed,parsed.durationTicks)};
  const h="a".repeat(64),j="b".repeat(64);
  const assets=[{id:"s44",byteSha256:h,sampleRate:44100,channels:2,frameCount:441000},
    {id:"s48",byteSha256:j,sampleRate:48000,channels:2,frameCount:project.durationSamples}];
  const alignment=[{assetId:"s44",anchorSourceFrame:441,anchorProjectSample:1000},
    {assetId:"s48",anchorSourceFrame:0,anchorProjectSample:0}];
  const start=64*3840;
  const observations=[
    {id:"unknown",assetId:"s44",trackId:"midi-3",startFrame:882,endFrame:1764,pitch:24,velocity:null,confidence:null,selectionState:"BLOCKED_FOR_SELECTION"},
    {id:"cross-tempo",assetId:"s48",trackId:"midi-3",startFrame:core.tickToSample(parsed,start-120),endFrame:core.tickToSample(parsed,start+120),pitch:60,velocity:90,confidence:.7,selectionState:"CANDIDATE"},
    {id:"tiny",assetId:"s48",trackId:"midi-3",startFrame:0,endFrame:1,pitch:127,velocity:80,confidence:.8,selectionState:"CANDIDATE"}];
  const batch={batchId:"b1",projectId:project.id,baseRevision:project.revision,assets,alignment,observations};
  const raw=JSON.stringify(batch),input=parser.parseStrict(encodeAscii(raw));
  // Deliberately fake digests; not computed here; do not treat as real receipts.
  const receipt={synthetic:true,principal:"lab-producer",rawSha256:h,assets:clone(assets)};
  const empty={batches:[]};
  const ingest=(state,b=input,r=receipt,p=project)=>provenance.ingest(state,b,r,p,align.projectObservation);
  const a=ingest(empty);
  check("reference batch admitted",a.status==="IMPORTED_REFERENCE"&&a.state.batches.length===1);
  const rows=a.state.batches[0].rows;
  check("all source rows retained",rows.length===3&&rows.every((r,i)=>JSON.stringify(r.source)===JSON.stringify(observations[i])));
  check("44.1k anchor maps 1480–2440",rows[0].projection.startProjectSample===1480&&rows[0].projection.endProjectSample===2440);
  check("no note auto-selected",rows.every(r=>!r.exportable&&r.selection==="NOT_SELECTED"));
  const previews=rows.map(r=>previewRow(r,parsed,project.tempoRevision,core));
  check("unknown remains unknown",previews[0].confidence===null&&previews[0].velocity===null&&!previews[0].exportable);
  check("tempo boundary projection",previews[1].status==="PREVIEW_ONLY"&&previews[1].note.startTick===start-120&&previews[1].note.durationTicks===240);
  check("tempo boundary exact sample residuals",previews[1].startResidual===0&&previews[1].endResidual===0);
  check("tiny interval not invented",previews[2].status==="TICK_COLLAPSE");
  const track={id:"midi-3",kind:"midi",notes:previews.filter(p=>p.status==="PREVIEW_ONLY").map(p=>p.note)};
  const first=viewport.projectWindow(track,0,3840,viewport.revealPitch(viewport.initialViewport(track),24));
  check("unknown note geometry only",first.rows.some(r=>r.notes.some(n=>n.noteId==="unknown"&&n.trackId==="midi-3")));
  const cross=viewport.projectWindow(track,start,start+3840,viewport.revealPitch(viewport.initialViewport(track),60));
  check("crossing note clipped but original kept",cross.rows.some(r=>r.notes.some(n=>n.noteId==="cross-tempo"&&n.clippedLeft&&n.startTick===start-120)));
  check("preview not inserted into core",JSON.stringify(parsed)===original);
  check("source batch not mutated",JSON.stringify(input)===raw);
  const duplicate=ingest(a.state);
  check("duplicate not inserted",duplicate.status==="DUPLICATE"&&duplicate.state===a.state);
  const conflict=ingest(a.state,input,{...receipt,rawSha256:j});
  check("different digest blocked",conflict.status==="CONFLICT"&&conflict.state===a.state);
  const bad=clone(input);bad.observations[2].endFrame=project.durationSamples+1;
  const rejected=ingest(empty,bad);
  check("invalid final observation atomic rejection",rejected.status==="REJECTED_SCHEMA"&&rejected.state===empty);
  const noAnchor=clone(input);noAnchor.alignment.pop();
  check("missing anchor blocked",ingest(empty,noAnchor).status==="BLOCKED_ALIGNMENT");
  const next=provenance.invalidateTempo(a.state,project.id,"t2");
  const changed=clone(parsed);changed.tempoMap[1].bpm="130";
  check("changed tempo validates",core.validate(changed));
  check("old tempo preview blocked",previewRow(rows[1],changed,"t2",core).status==="STALE_TEMPO");
  check("source and projected samples preserved on tempo change",JSON.stringify(next.batches[0].rows[1].source)===JSON.stringify(rows[1].source)&&JSON.stringify(next.batches[0].rows[1].projection)===JSON.stringify(rows[1].projection));
  const refreshed=previewRow(next.batches[0].rows[1],changed,"t2",core);
  check("tick view changes without changing sample clock",refreshed.status==="PREVIEW_ONLY"&&refreshed.note.durationTicks!==previews[1].note.durationTicks);
  check("all previews remain non-exportable",previews.filter(p=>p.status==="PREVIEW_ONLY").every(p=>p.exportable===false));
  // Negative coverage probes: known missing producer-schema layer, not a bypass of a real importer.
  const fields=["startFrame","endFrame","anchorSourceFrame","anchorProjectSample"];
  const accepted=fields.filter(k=>{try{return parser.parseStrict(encodeAscii('{"'+k+'":1e0}'))[k]===1}catch{return false}});
  gaps.push({id:"G01",status:accepted.length?"GAP":"FIXED",fields:accepted,description:"draft producer frame/anchor fields not covered by lexical integer policy"});
  const extra=clone(input);extra.observations[0].unrecognized=true;
  gaps.push({id:"G02",status:ingest(empty,extra).status==="IMPORTED_REFERENCE"?"GAP":"FIXED",description:"provenance assumes closed schema checked upstream"});
  gaps.push({id:"G03",status:("assets" in a.state.batches[0]&&"alignment" in a.state.batches[0])?"FIXED":"GAP",description:"record lacks independent asset/anchor metadata for durable recomputation"});
  const malformed=clone(input);malformed.observations[0].startFrame=883;
  gaps.push({id:"G04",status:ingest(a.state,malformed).status==="DUPLICATE"?"GAP":"FIXED",description:"mock receipt digest not bound to raw input bytes; real admission must authenticate and bind"});
  return {passed,checks,gaps,preview:previews,scope:"synthetic pure JS, not GUI, parser of real producer schema, or actual import"};
}
export {previewRow,runIntegration};
