// TS-DJ-002 independent replay. Only synthetic refs; no shell/importer.
import {fixture, tickToSample} from '../ts02/reference.mjs';

export function checkFixture(core) {
  const p=core.fixture(), out={};
  const expect=(x,y,n)=>{if(x!==y) throw Error(n+': '+x+' != '+y);};
  const count=p.tracks.reduce((acc,t)=>acc+(t.notes?.length??0),0);
  expect(p.tracks.length,8,'tracks'); expect(count,3200,'notes');
  expect(p.durationTicks/3840,128,'bars');
  expect(p.tracks.filter(t=>t.kind==='midi').length,6,'MIDI');
  expect(p.tracks.filter(t=>t.kind==='audio').length,2,'stems');
  out.CJ01='FIXTURE_5_CHECKS_PASS__RUNTIME_PENDING';
  const bass=p.tracks.find(t=>t.id==='midi-3');
  const at=bass.notes.find(n=>n.startTick===5760);
  expect(at?.id,'n3-5760','selected note');expect(at.pitch,36,'pitch');
  expect(at.durationTicks,240,'length');expect(at.velocity,90,'velocity');
  expect(bass.notes.filter(n=>n.startTick<15360).length,32,'4 bars');
  expect(bass.notes.filter(n=>n.startTick>=3840&&n.startTick<7680).length,8,'1 bar');
  out.CJ02='FIXTURE_6_CHECKS_PASS__RUNTIME_PENDING';
  expect(p.tempoMap[1].tick,245760,'boundary');expect(p.tempoMap[0].bpm,'141','before');
  expect(p.tempoMap[1].bpm,'138.5','at');expect(p.durationTicks,491520,'FIN');
  expect(core.tickToSample(p,245760),5228936,'sample at boundary');
  out.CJ03='FIXTURE_5_CHECKS_PASS__RUNTIME_PENDING';
  const original=JSON.stringify(p), copy=JSON.parse(original);
  const tc=copy.tracks.find(t=>t.id==='midi-3');
  tc.notes.push({...at,id:'audit-5761',startTick:5761});
  const offsets=tc.notes.filter(n=>n.startTick>=5760&&n.startTick<6000)
    .map(n=>n.startTick-5760).sort((a,b)=>a-b);
  expect(JSON.stringify(offsets),'[0,1]','step offsets');
  expect(JSON.stringify(p),original,'source immutable');
  out.CJ04='FIXTURE_2_CHECKS_PASS__RUNTIME_PENDING';
  const stem=p.tracks.find(t=>t.id==='audio-0');
  expect(stem.kind,'audio','stem');expect(stem.notes,undefined,'no notes');
  expect(stem.channel,undefined,'no channel');
  out.CJ05='FIXTURE_3_CHECKS_PASS__RUNTIME_PENDING';
  const tracks10=p.tracks.filter(t=>t.channel===10);
  expect(tracks10.length,3,'shared channel');expect(new Set(tracks10.map(t=>t.id)).size,3,'unique IDs');
  out.CJ06='FIXTURE_2_CHECKS_PASS__RUNTIME_PENDING';
  out.CJ07='RUNTIME_PENDING';
  return out;
}

// Floor of a signed ratio, expressed independently of the suspect remainder adjustment.
function floorRatio(n,d){return n>=0n?n/d:-((-n+d-1n)/d)}
export function checkPreflight(ref){
  const eq=(x,y,n)=>{if(x!==y)throw Error(n+': '+String(x)+' != '+String(y));};
  let checks=0;
  let seed=501503;
  function next(n){seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed%n}
  for(const a of [8000,16000,44100,48000,192000]) for(const b of [8000,16000,44100,48000,192000]){
    for(let i=0;i<32;i++){
      const anchor={sourceFrame:1+next(100000),projectSample:next(200000)};
      const sample=next(100000);
      const n=(BigInt(sample)-BigInt(anchor.sourceFrame))*BigInt(b), d=BigInt(a);
      const expected=Number(BigInt(anchor.projectSample)+floorRatio(2n*n+d,2n*d));
      eq(ref.align(sample,anchor,a,b),expected,'signed endpoint');checks++;
    }
  }
  const asset={id:'a',sampleRate:44100,frameCount:88200};
  const obs={id:'n',assetId:'a',startFrame:0,endFrame:88200,pitch:36,confidence:null,velocity:null,selectionState:'BLOCKED_FOR_SELECTION'};
  const a={sourceFrame:0,projectSample:0};
  const p=ref.projectObservation(obs,asset,a,48000,96000);
  eq(p.endProjectSample,96000,'last exclusive'); checks++;
  eq(p.status,'PROJECTED_REFERENCE','edge valid'); checks++;
  eq(ref.projectObservation(obs,asset,a,48000,95999).status,'NO_PROJECTION','edge minus one'); checks++;
  eq(ref.projectObservation(obs,asset,{sourceFrame:1,projectSample:0},48000,96000).status,'NO_PROJECTION','negative no clipping'); checks++;
  const pcm=28800000n*2n*4n*8n;
  const peaks=ref.peaksBytes(28800000,2,[256,1024,4096])*8n;
  eq(pcm,1843200000n,'PCM budget');checks++;
  eq(peaks,9450048n,'peaks budget');checks++;
  eq(ref.peaksBytes(257,1,[256]),8n,'ceil partial bucket');checks++;
  return {checks,pcmBytes:String(pcm),peakBytes:String(peaks)};
}

// ESM entry for the fixture only; audit runner additionally calls checkPreflight
// on the exact #50 function bodies (alignment reference does not export them).
console.log(JSON.stringify(checkFixture({fixture,tickToSample})));
