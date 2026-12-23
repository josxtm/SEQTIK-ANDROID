/* Independent authoring model. A project is not an observation nor authorization. */
const need=(ok,code)=>{if(!ok)throw Error(code)};
const int=(n,a,b)=>Number.isSafeInteger(n)&&n>=a&&n<=b;
const keys=(o,k)=>need(o&&Object.getPrototypeOf(o)===Object.prototype&&Object.keys(o).sort().join(' ')===k.split(' ').sort().join(' '),'FIELDS');
const duplicate=(x)=>new Set(x).size!==x.length;
const copy=x=>JSON.parse(JSON.stringify(x));
export const LENGTHS=Object.freeze([16,32,64]);
export const PROFILE2=Object.freeze({
 felucca:Object.freeze({version:'1.8.4',tracks:2,sections:2,poly:3,steps:[16,32,64]}),
 skiff:Object.freeze({version:'2.8',tracks:2,sections:2,poly:3,steps:[16,32,64]}),
 sloop:Object.freeze({version:'2.8.5',tracks:2,sections:2,poly:3,steps:[16,32,64]}),
 jiant:Object.freeze({version:'V10.9.61',tracks:1,sections:1,poly:1,steps:[16,32,64]})
});
const grid=n=>Array.from({length:2},()=>Array.from({length:2},()=>Array.from({length:n},()=>[])));
export function newProject(name='Nueva composición',steps=16){
 return validateProject({schema:'seqtik.authored-project/v1',name,steps,bpm:126,origin:'manual-practice',midi:null,cells:grid(steps)});
}
export function validateProject(p){
 keys(p,'schema name steps bpm origin midi cells');
 need(p.schema==='seqtik.authored-project/v1'&&typeof p.name==='string'&&p.name.trim().length>0&&p.name.length<=80&&!/[\x00-\x1f]/.test(p.name),'NAME');
 need(LENGTHS.includes(p.steps)&&int(p.bpm,40,240),'CLOCK');
 need(['manual-practice','synthetic-practice','owner-midi'].includes(p.origin),'SOURCE');
 if(p.origin==='owner-midi'){
  keys(p.midi,'sha256 format ppqn tempoMicroseconds sourceTracks ignoredControlEvents');
  need(/^[a-f0-9]{64}$/.test(p.midi.sha256)&&int(p.midi.format,0,1)&&int(p.midi.ppqn,1,32767)&&int(p.midi.tempoMicroseconds,1,0xffffff)&&int(p.midi.ignoredControlEvents,0,100000),'MIDI_PROVENANCE');
  need(Array.isArray(p.midi.sourceTracks)&&p.midi.sourceTracks.length>=1&&p.midi.sourceTracks.length<=2&&!duplicate(p.midi.sourceTracks)&&p.midi.sourceTracks.every(x=>typeof x==='string'&&/^\d{1,2}:\d{1,2}$/.test(x)),'MIDI_TRACKS');
 }else need(p.midi===null,'SOURCE');
 need(Array.isArray(p.cells)&&p.cells.length===2,'SECTIONS');
 for(const s of p.cells){need(Array.isArray(s)&&s.length===2,'TRACKS');
  for(const t of s){need(Array.isArray(t)&&t.length===p.steps,'STEPS');
   for(const c of t){need(Array.isArray(c)&&c.length<=4,'POLY');
    const ns=[];for(const n of c){keys(n,'pitch velocity durationTicks');need(int(n.pitch,0,127)&&int(n.velocity,1,127)&&(n.durationTicks===null||int(n.durationTicks,1,30720)),'NOTE');ns.push(n.pitch);}
    need(!duplicate(ns),'DUPLICATE');
   }
  }
 }
 return copy(p);
}
export function resize(p,steps){p=validateProject(p);need(LENGTHS.includes(steps),'LENGTH');
 for(const s of p.cells)for(const t of s){
  need(t.slice(steps).every(x=>x.length===0),'SHRINK_WOULD_LOSE_NOTES');
  t.length=Math.min(t.length,steps);while(t.length<steps)t.push([]);
 }p.steps=steps;return validateProject(p);
}
export function edit(p,s,t,i,pitches,velocity){
 p=validateProject(p);need(int(s,0,1)&&int(t,0,1)&&int(i,0,p.steps-1),'INDEX');
 p.cells[s][t][i]=pitches.map(pitch=>({pitch,velocity,durationTicks:null}));return validateProject(p);
}
export function demo(steps=64){let p=newProject('Práctica ácido QA',steps);p.origin='synthetic-practice';for(let i=0;i<steps;i+=2){p=edit(p,0,0,i,[48+[0,3,7,0,10,0,5,7][(i/2)%8]],90+i%20);if(i%8===0)p=edit(p,0,1,i,[60,63,67],82);}return p;}
const axes=(v,max)=>Array.isArray(v)&&v.length>=1&&v.length<=max&&v.every(x=>int(x,0,1))&&!duplicate(v)&&v.every((x,i)=>i===0||x>v[i-1]);
export function preview2(project,id,sections,tracks,acceptLoss=false){
 const p=validateProject(project);need(Object.hasOwn(PROFILE2,id),'PROFILE');const f=PROFILE2[id];
 need(axes(sections,2)&&axes(tracks,2)&&typeof acceptLoss==='boolean','SELECTION');
 const errors=[],warnings=[],loss={outside:0,durations:0,velocity:0,controls:p.midi?.ignoredControlEvents||0,tempo:0};
 if((sections.length>1&&(p.steps!==16||tracks.length!==2))||sections.length>f.sections||tracks.length>f.tracks||!f.steps.includes(p.steps))errors.push('CAPACIDAD');
 if(p.midi&&Math.abs(60e6/p.midi.tempoMicroseconds-p.bpm)>1e-8)loss.tempo=1;
 let noteCount=0;
 const result=sections.map(s=>tracks.map(t=>p.cells[s][t].map(c=>{
  if(c.length>f.poly)errors.push('POLIFONÍA');noteCount+=c.length;
  loss.durations+=c.filter(n=>n.durationTicks!==null).length;
  const vel=c.length?c[0].velocity:0;
  loss.velocity+=c.filter(n=>n.velocity!==vel).length;
  return {notes:c.map(n=>n.pitch),time:c.length?0:2,flags:0,vel};
 })));
 for(let s=0;s<2;s++)for(let t=0;t<2;t++)if(!sections.includes(s)||!tracks.includes(t))loss.outside+=p.cells[s][t].flat().length;
 if(!noteCount)errors.push('SIN_NOTAS');
 if(loss.durations)warnings.push(loss.durations+' duraciones MIDI conservadas en el proyecto, no reproducidas en el patrón.');
 if(loss.velocity)warnings.push(loss.velocity+' velocidades individuales no representables: velocidad común de primera nota.');
 if(loss.outside)warnings.push(loss.outside+' notas fuera de la selección.');
 if(loss.controls)warnings.push(loss.controls+' controles/programas MIDI no transferidos.');
 if(loss.tempo)warnings.push('Tempo MIDI no entero: destino redondeado explícitamente.');
 if(Object.values(loss).some(Boolean)&&!acceptLoss)errors.push('ACEPTAR_LIMITACIONES');
 warnings.push('Solo ataques, alturas y velocidad común; gate, timbre y hardware no verificados.', 'Ejecutor nativo de laboratorio: 126 BPM; otros tempos se previsualizan, no se ejecutan.');
 return {errors:[...new Set(errors)],warnings,loss,noteCount,grid:result,firmware:id,version:f.version,bpm:p.bpm,steps:p.steps};
}
export async function hashText(x){const b=await crypto.subtle.digest('SHA-256',typeof x==='string'?new TextEncoder().encode(x):x);return [...new Uint8Array(b)].map(x=>x.toString(16).padStart(2,'0')).join('');}
export async function packProject(p){const project=validateProject(p);return {schema:'seqtik.authored-project-envelope/v1',sha256:await hashText(JSON.stringify(project)),project};}
export async function unpackProject(e){keys(e,'schema sha256 project');need(e.schema==='seqtik.authored-project-envelope/v1'&&e.sha256===await hashText(JSON.stringify(e.project)),'HASH');return validateProject(e.project);}
export async function makePlan(p,id,s,t,acceptLoss){
 const project=validateProject(p),preview=preview2(project,id,s,t,acceptLoss);need(!preview.errors.length,'BLOCKED '+preview.errors.join(' '));
 const plan={schema:'seqtik.fm1-transfer-preview/v1',scope:'LAB_ONLY_NO_TX',hardwareExportable:false,physicalTxAllowed:false,confidence:null,selection:'BLOCKED_FOR_SELECTION',project,selectionMap:{firmware:id,sections:s,tracks:t,acceptLoss},preview};
 return {schema:'seqtik.fm1-transfer-envelope/v1',sha256:await hashText(JSON.stringify(plan)),plan};
}
export async function validatePlan(e){
 keys(e,'schema sha256 plan');need(e.schema==='seqtik.fm1-transfer-envelope/v1'&&e.sha256===await hashText(JSON.stringify(e.plan)),'HASH');
 const p=e.plan;keys(p,'schema scope hardwareExportable physicalTxAllowed confidence selection project selectionMap preview');
 need(p.schema==='seqtik.fm1-transfer-preview/v1'&&p.scope==='LAB_ONLY_NO_TX'&&p.hardwareExportable===false&&p.physicalTxAllowed===false&&p.confidence===null&&p.selection==='BLOCKED_FOR_SELECTION','SCOPE');
 keys(p.selectionMap,'firmware sections tracks acceptLoss');const m=p.selectionMap;
 const expected=preview2(p.project,m.firmware,m.sections,m.tracks,m.acceptLoss);need(!expected.errors.length&&JSON.stringify(expected)===JSON.stringify(p.preview),'PREVIEW_MISMATCH');
 return {schema:'seqtik.fm1-lab-grid/v1',planSha256:e.sha256,firmware:expected.firmware,firmwareVersion:expected.version,bpm:expected.bpm,steps:expected.steps,noteCount:expected.noteCount,grid:expected.grid,physicalTxAllowed:false,hardwareExportable:false};
}
