/* Offline compiler: portable semantic grid only. SHA-256 integrity is not authorization. */
import {createHash} from 'node:crypto';
import {readFileSync,writeFileSync} from 'node:fs';
import {pathToFileURL} from 'node:url';
import {parse} from '../rp/json.mjs';
import {profiles} from './planner.mjs';
const require=(v,code)=>{if(!v)throw Error(code)};
const keys=(o,k)=>require(o&&Object.getPrototypeOf(o)===Object.prototype&&Object.keys(o).sort().join(' ')===k.split(' ').sort().join(' '),'FIELDS');
const int=(x,a,b)=>require(Number.isSafeInteger(x)&&x>=a&&x<=b,'RANGE');
const digest=s=>createHash('sha256').update(s).digest('hex');
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
export function compileLabGrid(bytes){
 require(bytes instanceof Uint8Array&&bytes.byteLength<=128*1024,'SIZE');
 parse(bytes); // Existing strict parser rejects duplicate and reserved keys before JSON.parse.
 const e=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes));
 keys(e,'schema sha256 plan');
 require(e.schema==='seqtik.fm1-transfer-preview-envelope/v0'&&typeof e.sha256==='string'&&/^[a-f0-9]{64}$/.test(e.sha256)&&digest(JSON.stringify(e.plan))===e.sha256,'INTEGRITY');
 const p=e.plan;
 keys(p,'schema scope hardwareExportable physicalTxAllowed backup confidence source firmware clock sections arrangement warnings checks');
 require(p.schema==='seqtik.fm1-transfer-preview/v0'&&p.scope==='LAB_ONLY_NO_TX'&&p.hardwareExportable===false&&p.physicalTxAllowed===false&&p.backup==='REQUIRED_NOT_PERFORMED'&&p.confidence===null,'SCOPE');
 keys(p.source,'kind workspace revision fromObservations');
 require(['manual-practice','synthetic-practice'].includes(p.source.kind)&&p.source.fromObservations===false&&typeof p.source.workspace==='string'&&/^[A-Za-z0-9_.-]{1,128}$/.test(p.source.workspace),'SOURCE');
 int(p.source.revision,1,1e9);
 keys(p.checks,'readback hardware selection');
 require(p.checks.readback==='NOT_EXECUTED'&&p.checks.hardware==='BLOCKED'&&p.checks.selection==='BLOCKED_FOR_SELECTION','STATUS');
 keys(p.firmware,'id name version sourceCommit evidence route');
 const f=Object.hasOwn(profiles,p.firmware.id)&&profiles[p.firmware.id];require(f&&['name','version','sourceCommit','evidence','route'].every(k=>f[k]===p.firmware[k]),'PROFILE');
 keys(p.clock,'ppqn meter bpm stepTicks bars');require(p.clock.ppqn===960&&eq(p.clock.meter,[4,4])&&p.clock.stepTicks===240,'CLOCK');int(p.clock.bpm,40,240);int(p.clock.bars,1,f.maxSections);
 require(Array.isArray(p.sections)&&Array.isArray(p.arrangement)&&p.sections.length===p.clock.bars&&p.arrangement.length===p.sections.length,'SECTIONS');
 require(Array.isArray(p.warnings)&&p.warnings.length<=8&&p.warnings.every(x=>typeof x==='string'&&x.length<=512),'WARNINGS');
 let total=0,previous=-1,tracks0=null;
 const grid=p.sections.map((s,si)=>{
  keys(s,'sourceSection destinationSection bars tracks');int(s.sourceSection,0,1);
  require(s.sourceSection>previous&&s.destinationSection===si&&s.bars===1,'SECTION_ORDER');previous=s.sourceSection;
  keys(p.arrangement[si],'section bars');require(p.arrangement[si].section===si&&p.arrangement[si].bars===1,'ARRANGEMENT');
  require(Array.isArray(s.tracks)&&s.tracks.length>=1&&s.tracks.length<=f.maxTracks,'TRACKS');
  const indices=s.tracks.map(t=>t.sourceTrack);if(tracks0)require(eq(indices,tracks0),'TRACK_MAP');else tracks0=indices;
  let previousTrack=-1;
  return s.tracks.map((t,ti)=>{
   keys(t,'sourceTrack destinationTrack steps');int(t.sourceTrack,0,1);require(t.sourceTrack>previousTrack&&t.destinationTrack===ti,'TRACK_ORDER');previousTrack=t.sourceTrack;
   require(Array.isArray(t.steps)&&t.steps.length===16,'STEPS');
   return t.steps.map((c,i)=>{
    keys(c,'step tick pitches velocity kind durationTicks');require(c.step===i&&c.tick===si*3840+i*240&&c.durationTicks===null,'STEP_CLOCK');
    require(Array.isArray(c.pitches)&&c.pitches.length<=f.maxNotes&&new Set(c.pitches).size===c.pitches.length,'POLYPHONY');
    for(const n of c.pitches)int(n,0,127);
    require(c.kind===(c.pitches.length?'NOTE':'REST'),'STEP_TYPE');
    int(c.velocity,c.pitches.length?1:0,c.pitches.length?127:0);
    total+=c.pitches.length;
    return {notes:[...c.pitches],time:c.pitches.length?0:2,flags:0,vel:c.velocity};
   });
  });
 });
 require(total>0,'EMPTY');
 return {schema:'seqtik.fm1-lab-grid/v0',sourceEnvelopeSha256:digest(bytes),planSha256:e.sha256,
  firmware:p.firmware.id,firmwareVersion:f.version,bpm:p.clock.bpm,noteCount:total,grid,
  originClaim:p.source.kind,authority:'NONE_UNAUTHENTICATED_LAB_BYTES',physicalTxAllowed:false,hardwareExportable:false};
}
if(process.argv[1]&&pathToFileURL(process.argv[1]).href===import.meta.url){
 if(process.argv.length!==4)throw Error('usage: node lab-adapter.mjs <plan.json> <grid.json>');
 const output=compileLabGrid(readFileSync(process.argv[2]));writeFileSync(process.argv[3],JSON.stringify(output,null,2)+'\n',{flag:'wx'});
 console.log(output.firmware,output.bpm,output.noteCount,'LAB_ONLY_NO_TX');
}
