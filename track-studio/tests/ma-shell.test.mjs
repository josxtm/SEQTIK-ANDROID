// MA shell integration in an emulated DOM. Not browser/layout testing.
// QA-only synthetic scenario, never an original producer receipt or replacement.
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { strict as assert } from 'node:assert';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const encode=s=>new TextEncoder().encode(s);
const hash=b=>createHash('sha256').update(b).digest('hex');
const base64=b=>Buffer.from(b).toString('base64');
const decode=s=>Buffer.from(s,'base64').toString('latin1');
const oracleSource=read('../docs/track-studio/ts02/reference.mjs');
const oracle=new Function(oracleSource.slice(0,oracleSource.indexOf('function runTests('))+'\nreturn {fixture,validate,tickToSample,sampleToTick};')();
const fixture=new Function('TextEncoder',read('tests/ingress-fixture.mjs').replace(/^export /gm,'')+'\nreturn {context,receipt,bytes};')(TextEncoder);
const projectSource=read('pilot-build.mjs');
const pilotProject=new Function(projectSource.slice(projectSource.indexOf('export function pilotProject'),projectSource.indexOf('export async function loadPilot')).replace('export ','')+'\nreturn pilotProject;')();
const mainProject=oracle.fixture(), qaProject=pilotProject();
oracle.validate(qaProject);
const shell= ['dom','viewport','admission','compare','studio'].map(n=>read('src/'+n+'.js')).join('\n');
const ingress=read('ingress.mjs').replace(/^export /gm,'');
const context={synthetic:true,principal:'qa-only',producer:{module:'synthetic-test',runId:'qa-shell-r1',fixtureId:'qa-shell-not-producer',fixtureRevision:'r1'},
  assets:[{id:'qa-a',byteSha256:'c'.repeat(64),sampleRate:44100,channels:1,frameCount:176400}],
  alignment:[{assetId:'qa-a',anchorSourceFrame:0,anchorProjectSample:0}],
  project:{id:qaProject.id,revision:'r1',tempoRevision:'qa-t1',sampleRate:48000,durationSamples:192000,ppqn:960,durationTicks:7680,tempoMap:[{tick:0,bpm:'120'}],trackIds:['midi-3']}};
const observations=[[5513,16538,48],[22050,33075,55],[0,1,127]].map(([startFrame,endFrame,pitch],i)=>({id:'qa-'+i,assetId:'qa-a',trackId:'midi-3',startFrame,endFrame,pitch,velocity:null,confidence:null,selectionState:'BLOCKED_FOR_SELECTION'}));
const batch={schema:'seqtik.synthetic-ingress/v1',batchId:'qa-only-batch',projectId:qaProject.id,baseRevision:'r1',producer:context.producer,assets:context.assets,alignment:context.alignment,observations};
const qaBytes=encode(JSON.stringify(batch));
const qaSealed={context,receipt:{synthetic:true,principal:'qa-only',rawSha256:hash(qaBytes)},raw:base64(qaBytes)};
const tsSealed={context:fixture.context,receipt:fixture.receipt,raw:base64(fixture.bytes)};
assert.equal(hash(fixture.bytes),fixture.receipt.rawSha256);
function mockDocument() {
  let document;
  class N {
    constructor(tag){this.tagName=tag;this.attrs={};this.children=[];this.style={setProperty(k,v){this[k]=String(v)}};this.hidden=false;this.disabled=false;this.classList={toggle:(k,v)=>{const a=new Set((this.attrs.class||'').split(' ').filter(Boolean));if(v)a.add(k);else a.delete(k);this.attrs.class=[...a].join(' ')}};}
    get id(){return this.attrs.id||''}
    get dataset(){return Object.fromEntries(Object.entries(this.attrs).filter(([k])=>k.startsWith('data-')).map(([k,v])=>[k.slice(5).replace(/-([a-z])/g,(_,x)=>x.toUpperCase()),v]))}
    setAttribute(k,v){this.attrs[k]=String(v);if(k==='disabled')this.disabled=true;if(k==='value')this.value=String(v)}
    getAttribute(k){return this.attrs[k]??null}
    append(...items){this.children.push(...items)}
    replaceChildren(...items){this.children=[...items]}
    get textContent(){return this.children.map(x=>typeof x==='string'?x:x.textContent??String(x)).join('')}
    set textContent(s){this.children=[String(s)]}
    matches(s){return s.split(',').some(selector=>{let q=selector.trim();const cs=[...q.matchAll(/\.([a-zA-Z0-9_-]+)/g)].map(x=>x[1]);const as=[...q.matchAll(/\[([\w-]+)(?:="?([^"\]]+)"?)?\]/g)];return cs.every(c=>(this.attrs.class||'').split(' ').includes(c))&&as.every(([,k,v])=>k in this.attrs&&(v===undefined||this.attrs[k]===v))})}
    all(){return this.children.flatMap(x=>x instanceof N?[x,...x.all()]:[])}
    querySelectorAll(s){return this.all().filter(n=>n.matches(s))}
    querySelector(s){return this.querySelectorAll(s)[0]??null}
    contains(n){return n===this||this.all().includes(n)}
    focus(){document.activeElement=this}
    addEventListener(){}
  }
  const root=new N('body');
  for(const [,id] of read('src/index.html').matchAll(/id="([^"]+)"/g)){const n=new N('div');n.setAttribute('id',id);root.append(n)}
  document={root,activeElement:null,createElement:t=>new N(t),createElementNS:(_,t)=>new N(t),getElementById:id=>root.all().find(n=>n.id===id)??null};
  return document;
}
function mount(isPilot,available=true){
  const document=mockDocument(), listeners={};let reloads=0,corrupt=false;
  const location={hash:isPilot?'#ma':'',reload(){reloads++}};
  const window={addEventListener:(k,fn)=>listeners[k]=fn};
  const get=id=>document.getElementById(id);
  get('snapshot').textContent=JSON.stringify(mainProject);
  const bounds={};for(const track of mainProject.tracks)for(const clip of track.clips??[]){const a=mainProject.assets.find(x=>x.id===clip.assetId),seconds=clip.sourceSampleCount/a.sampleRate;bounds[clip.id]={start:oracle.sampleToTick(mainProject,clip.startProjectSample),end:oracle.sampleToTick(mainProject,clip.startProjectSample+Math.round(seconds*mainProject.sampleRate)),seconds}}
  get('bounds').textContent=JSON.stringify(bounds);
  const pilot=available?{snapshot:JSON.stringify(qaProject),bounds:{},sealed:qaSealed}:null;
  const sealed=isPilot?qaSealed:tsSealed;
  const atob=s=>{const v=decode(s);if(corrupt){corrupt=false;return '!'+v.slice(1)}return v};
  const globals={crypto:{subtle:{digest:async(_,bytes)=>Uint8Array.from(hash(bytes).match(/../g),h=>parseInt(h,16)).buffer}}};
  const api=new Function('document','window','location','atob','TextDecoder','globalThis','pilot','isPilot','sealed',
    ingress+'\n{\n'+shell+'\nreturn {project,state,lab,changeView,seek,zoom,selectTrack,admit,compareTempo,render,mix};\n}')(document,window,location,atob,TextDecoder,globals,pilot,isPilot,sealed);
  return {...api,get,document,location,reloads:()=>reloads,corrupt:()=>corrupt=true,hashchange:()=>listeners.hashchange()};
}
let checks=0;const eq=(a,b,m)=>{assert.deepEqual(a,b,m);checks++};const ok=(a,m)=>{assert.ok(a,m);checks++};
const ts=mount(false,false);
eq(ts.project.tracks.length,8,'TS02 tracks');eq(ts.state.tick,5760,'default cursor');eq(ts.get('scenario-switch').hidden,true,'no originals switch hidden');
for(const v of ['Arrange','Piano','Steps','Mixer','FM1','Comparar']){ts.changeView(v);eq(ts.get(v).getAttribute('aria-selected'),'true','TS02 '+v)}
await ts.admit();eq(ts.lab.status,'ADMITTED','original TS02 sealed fixture');const old=ts.lab.accepted;
await ts.admit();eq(ts.lab.status,'DUPLICATE');ok(ts.lab.accepted===old,'TS02 duplicate retains identity');
ts.corrupt();await ts.admit();eq(ts.lab.code,'BYTE_DIGEST_MISMATCH');ok(ts.lab.accepted===old,'TS02 rejection atomic');
const ma=mount(true);eq(ma.project.durationTicks,7680);eq(ma.state.tick,0);eq(ma.state.span,7680);
eq(ma.get('out').disabled,true);eq(ma.get('window').style.width,'100%');eq(ma.get('tempo').textContent,'120 BPM');
for(const v of ['Arrange','Piano','Steps','Mixer','FM1','Comparar']){ma.changeView(v);eq(ma.get(v).getAttribute('aria-selected'),'true','QA '+v);eq(ma.get('panel').querySelectorAll('.note').length,0,'no canonical notes '+v)}
ok(ma.get('panel').textContent.includes('Sin stem ni clip'),'absent stem');
eq(ma.get('panel').querySelectorAll('.peaks').length,0,'no invented trace');
ma.seek(7680);eq(ma.get('position').textContent,'FIN');ma.zoom(.5);eq(ma.state.start,3840);ma.seek(0);
await ma.admit();eq(ma.lab.status,'ADMITTED','QA-only data admitted');const accepted=ma.lab.accepted;
eq(accepted.batches[0].rows.map(r=>r.tickView.note?[r.tickView.note.startTick,r.tickView.note.startTick+r.tickView.note.durationTicks]:null),[[240,720],[960,1440],null],'QA projections');
ma.compareTempo();eq(ma.lab.alternate.batches[0].rows.map(r=>r.tickView.note?[r.tickView.note.startTick,r.tickView.note.startTick+r.tickView.note.durationTicks]:null),[[200,600],[800,1200],null],'QA alternate tempo');
eq(ma.project.tempoMap[0].bpm,'120');ok(ma.lab.accepted===accepted,'clock comparison does not mutate');
ma.lab.index=2;ma.render();eq(ma.get('locate').disabled,true,'collapsed interval cannot locate');
ma.corrupt();await ma.admit();eq(ma.lab.code,'BYTE_DIGEST_MISMATCH');ok(ma.lab.accepted===accepted,'QA state reference retained');
await ma.admit();eq(ma.lab.status,'DUPLICATE');ok(ma.lab.accepted===accepted,'QA state reference retained');
ma.get('scenario-switch').onclick();eq(ma.location.hash,'ts02');ma.hashchange();eq(ma.reloads(),1,'reload requested');
const reset=mount(false);eq(reset.lab.accepted,undefined);eq(reset.state.tick,5760);eq(reset.mix.get('midi-3').mute,false);
eq(reset.project.tracks.length,8);eq(qaProject.tracks[0].notes.length,0);ok(Object.isFrozen(ma.project),'project frozen');
console.log('MA shell emulated DOM: '+checks+'/'+checks+' PASS; QA-only pilot, not original producer or browser');
