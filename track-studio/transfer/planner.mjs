/* TS-FM1-TRANSFER-001. Independent authored step editor; no MIDI/device or analysis ingest. */
const freeze = x => {
  if (x && typeof x === 'object' && !Object.isFrozen(x)) {
    for (const v of Object.values(x)) freeze(v);
    Object.freeze(x);
  }
  return x;
};
const integer = (value,min,max,label) => {
  if (!Number.isSafeInteger(value) || value < min || value > max) throw new RangeError(label);
  return value;
};
const fail = label => { throw new Error(label); };
export const profiles = freeze({
  jiant: {name:'JIANT FM', version:'V10.9.61', sourceCommit:'c76e3188d85973bfa10c52067b3e13c02b8d566c',
    evidence:'JIANT-SEQUENCER-AUDIT-001', maxTracks:1,maxSections:1,maxNotes:1,
    route:'JIANT-SELECTIVE-PROJECT', timing:'126 BPM comprobados en WASM; otros tempos y USB físico pendientes.'},
  felucca: {name:'Felucca',version:'1.8.4',sourceCommit:'a099e112dafc1654127ad5c9e560257dd0d31159',
    evidence:'MULTIFIRMWARE-PILOT-001',maxTracks:2,maxSections:2,maxNotes:3,
    route:'FL-OBJECT-SONG33', timing:'126 BPM acreditados; otros tempos pendientes de prueba.'},
  skiff:{name:'SKIFF',version:'2.8',sourceCommit:'8df2d05dd7ded400a22a272ad514db3619814a8b',
    evidence:'MULTIFIRMWARE-PILOT-001',maxTracks:2,maxSections:2,maxNotes:3,
    route:'SKF-SEMANTIC-POOL-LIST82',timing:'126 BPM acreditados; el pool necesita reserva de patrones.'},
  sloop:{name:'SLOOP',version:'2.8.5',sourceCommit:'bac9c05ea7627449405aa10e48da21d75b6c8c56',
    evidence:'MULTIFIRMWARE-PILOT-001',maxTracks:2,maxSections:2,maxNotes:3,
    route:'SLOOP-OBJECTS34-36-PER3',timing:'126 BPM acreditados; el arreglo se guarda en configuración separada.'}
});
const empty = () => Array.from({length:2},()=>Array.from({length:2},()=>Array.from({length:16},()=>({pitches:[],velocity:0}))));
const validIndex = (x,label) => integer(x,0,1,label);
function axis(v,label) {
  if (!Array.isArray(v)||v.length<1||v.length>2||v.some(x=>x!==0&&x!==1)||new Set(v).size!==v.length) fail(label);
  // Preserve natural time/track order, disallow implicit reorder.
  if (v.length===2 && v[0]!==0) fail(label+' order');
  return [...v];
}
export function parsePitches(text) {
  if (typeof text!=='string'||text.length>64) fail('ALTURAS');
  const s=text.trim();
  if (!s) return [];
  if (!/^(?:0|[1-9][0-9]{0,2})(?:\s*[, ]\s*(?:0|[1-9][0-9]{0,2}))*$/.test(s)) fail('ALTURAS');
  const n=s.split(/[ ,]+/).filter(Boolean).map(Number);
  if(n.length>4||new Set(n).size!==n.length)fail('ALTURAS_DUPLICADAS_O_EXCESO');
  return n.map(x=>integer(x,0,127,'ALTURA'));
}
export function noteName(p) {
  integer(p,0,127,'ALTURA');
  return ['C','C♯','D','D♯','E','F','F♯','G','G♯','A','A♯','B'][p%12]+(Math.floor(p/12)-1);
}
// No API for importing/relabelling an observation or accepting a caller-supplied song.
// The editor owns and validates every step. A snapshot is a detached, frozen copy.
export function createAuthoredDraft(projectKey) {
  if(typeof projectKey!=='string'||!/^[A-Za-z0-9_.-]{1,128}$/.test(projectKey))fail('PROYECTO');
  let cells=empty(),bpm=126,revision=0,origin='manual-practice';
  const snapshot=()=>freeze({projectKey,revision,bpm,origin,cells:cells.map(s=>s.map(t=>t.map(x=>({pitches:[...x.pitches],velocity:x.velocity}))))});
  function setStep(section,track,step,pitches,velocity) {
    validIndex(section,'SECCION');validIndex(track,'PISTA');integer(step,0,15,'PASO');
    if(!Array.isArray(pitches)||pitches.length>4||new Set(pitches).size!==pitches.length)fail('POLIFONIA');
    const p=pitches.map(x=>integer(x,0,127,'ALTURA'));
    integer(velocity,p.length?1:0,p.length?127:0,'VELOCIDAD');
    cells[section][track][step]={pitches:p,velocity};
    revision++;
  }
  function setTempo(value) {integer(value,40,240,'TEMPO_ENTERO_40_240');if(bpm!==value){bpm=value;revision++;}}
  function clear(){cells=empty();bpm=126;origin='manual-practice';revision++;}
  // Distinct deterministic QA phrase, not sourced from MUSIC ANALYZER nor a commercial work.
  function demo(){
    cells=empty();bpm=126;origin='synthetic-practice';
    for(let s=0;s<2;s++){
      const bass=s===0?[48,51,55,48,46,48,53,55]:[48,55,58,55,51,48,46,43];
      bass.forEach((p,i)=>{cells[s][0][i*2]={pitches:[p],velocity:90+i};});
      const chord=s===0?[60,63,67]:[58,62,65];
      for(const i of [0,8])cells[s][1][i]={pitches:chord.slice(),velocity:82};
    }
    revision++;
  }
  function preview(profileId,sectionIds,trackIds) {
    if(typeof profileId!=='string'||!Object.hasOwn(profiles,profileId))fail('FIRMWARE_NO_ADMITIDO');
    const p=profiles[profileId],sids=axis(sectionIds,'SECCION'),tids=axis(trackIds,'PISTA');
    const state=snapshot(),errors=[],warnings=[];
    if(sids.length>p.maxSections)errors.push('Secciones superiores al piloto acreditado.');
    if(tids.length>p.maxTracks)errors.push('Pistas superiores al piloto acreditado.');
    let noteCount=0,activeCells=0,excluded=0;
    for(let s=0;s<2;s++)for(let t=0;t<2;t++)if(!sids.includes(s)||!tids.includes(t))excluded+=state.cells[s][t].reduce((n,c)=>n+c.pitches.length,0);
    const sections=sids.map((s,si)=>({sourceSection:s,destinationSection:si,bars:1,tracks:tids.map((t,ti)=>{
      const steps=state.cells[s][t].map((c,i)=>{
        if(c.pitches.length>p.maxNotes)errors.push('Exceso de polifonía: sección '+(s+1)+', pista '+(t+1)+', paso '+(i+1)+'.');
        noteCount+=c.pitches.length;activeCells+=Number(c.pitches.length>0);
        return {step:i,tick:si*3840+i*240,pitches:[...c.pitches],velocity:c.velocity,kind:c.pitches.length?'NOTE':'REST',durationTicks:null};
      });
      return {sourceTrack:t,destinationTrack:ti,steps};
    })}));
    if(!noteCount)errors.push('No hay notas en el ámbito seleccionado.');
    if(excluded)warnings.push(excluded+' notas quedan fuera de la selección explícita.');
    if(sids.some((s,i)=>s!==i)||tids.some((t,i)=>t!==i))warnings.push('Las secciones o pistas seleccionadas se renumeran en el destino virtual.');
    warnings.push('No se certifican duración acústica, gate, preset, timbre ni efectos.',p.timing,
      'Sin destino físico: copia de seguridad, identificación, autorización y lectura posterior siguen pendientes.');
    return freeze({status:errors.length?'BLOCKED':'PREVIEW_ONLY',errors,warnings,sourceRevision:state.revision,excludedNotes:excluded,noteCount,activeCells,
      plan:errors.length?null:{schema:'seqtik.fm1-transfer-preview/v0',scope:'LAB_ONLY_NO_TX',
        hardwareExportable:false,physicalTxAllowed:false,backup:'REQUIRED_NOT_PERFORMED',confidence:null,
        source:{kind:state.origin,workspace:projectKey,revision:state.revision,fromObservations:false},
        firmware:{id:profileId,name:p.name,version:p.version,sourceCommit:p.sourceCommit,evidence:p.evidence,route:p.route},
        clock:{ppqn:960,meter:[4,4],bpm,stepTicks:240,bars:sids.length},sections,
        arrangement:sections.map(s=>({section:s.destinationSection,bars:1})),
        warnings:[...warnings],checks:{readback:'NOT_EXECUTED',hardware:'BLOCKED',selection:'BLOCKED_FOR_SELECTION'}}});
  }
  async function seal(profileId,sections,tracks){
    const candidate=preview(profileId,sections,tracks);
    if(!candidate.plan)fail('PLAN_BLOQUEADO');
    const serial=JSON.stringify(candidate.plan);
    const bytes=new TextEncoder().encode(serial);
    const hash=await crypto.subtle.digest('SHA-256',bytes);
    if(revision!==candidate.sourceRevision)fail('STALE');
    return freeze({schema:'seqtik.fm1-transfer-preview-envelope/v0',sha256:[...new Uint8Array(hash)].map(x=>x.toString(16).padStart(2,'0')).join(''),plan:candidate.plan});
  }
  return freeze({snapshot,setStep,setTempo,clear,demo,preview,seal});
}
