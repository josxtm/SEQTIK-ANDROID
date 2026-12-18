// Reproducible shell-logic checks, not browser or MA producer acceptance.
import { strict as assert } from 'node:assert';
import { readFileSync } from 'node:fs';
import { checkPilotBytes, loadPilot, pilotProject } from '../pilot-build.mjs';
const read = p => readFileSync(new URL(p,import.meta.url),'utf8');
const source = read('../src/studio.js');
const oracleText = read('../../docs/track-studio/ts02/reference.mjs');
const oracle = new Function(oracleText.slice(0,oracleText.indexOf('function runTests('))+'\nreturn {fixture,validate,tickToSample};')();
let count=0;
const ck=(ok,label)=>{assert.ok(ok,label);count++};
const mp=pilotProject();
ck(await loadPilot('',oracle,JSON.stringify)===null,'no originals no pilot');
ck(oracle.validate(mp),'pilot snapshot schema');
ck(oracle.tickToSample(mp,mp.durationTicks)===192000,'pilot duration');
ck(mp.tracks.length===1&&mp.tracks[0].notes.length===0&&mp.assets.length===0,'no invented music');
const marks=new Function('pad','pct',source.slice(source.indexOf('function projectMarks('),source.indexOf('const icons ='))+'\nreturn projectMarks;')((n,w=3)=>String(n).padStart(w,'0'),n=>100*n+'%');
ck(JSON.stringify(marks(mp).map(x=>x.label))===JSON.stringify(['001','002','FIN']),'pilot labels');
ck(JSON.stringify(marks(oracle.fixture()).map(x=>x.label))===JSON.stringify(['001','033','065 · 138,5 BPM','097','FIN']),'legacy labels');
for(const bars of [1,2,3,5,7,128,1024]){
 const p={...mp,durationTicks:3840*bars},m=marks(p);
 ck(m[0].tick===0&&m.at(-1).tick===p.durationTicks&&m.every((x,i)=>!i||x.tick>m[i-1].tick),'distinct marks '+bars);
}
const el=(tag,attrs,...children)=>({tag,attrs,children,append(){}}),div=(cls,...children)=>el('div',{class:cls},...children),button=(label,attrs)=>el('button',attrs,label);
const cmp=new Function('tracks','bounds','selected','isPilot','el','div','button','color','row','notes','lab','labControls','timeGrid','state','end','bar','pct','interval',read('../src/compare.js')+'\nreturn compareView;');
const render=cmp(mp.tracks,{},()=>mp.tracks[0],true,el,div,button,()=> '#fff',()=>div('lane'),()=>[],{accepted:undefined},()=>[],(c,l,r)=>div(c,...r),{span:7680,start:0},7680,3840,x=>100*x+'%',()=>null);
const tree=JSON.stringify(render());
ck(tree.includes('Sin stem ni clip')&&tree.includes('PCM no disponible'),'no-stem fallback');
ck(!tree.includes('aria-label":"Picos sintéticos sin PCM'),'no artificial PCM');
const trial=new Function('isPilot',read('../src/admission.js')+'\nreturn trialBpm;');
ck(trial(true)==='100'&&trial(false)==='120','separate comparison tempo');
for(const file of ['batch.json','context.json','receipt.json','other.json']){
 let rejected=false;try{checkPilotBytes(Uint8Array.from([97,98,99]),file)}catch{rejected=true}
 ck(rejected,'reject '+file);
}
console.log('MA scenario: '+count+'/'+count+' checks PASS (logic only)');
