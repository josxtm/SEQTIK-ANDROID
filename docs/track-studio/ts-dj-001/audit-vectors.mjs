// TS-DJ-001: independent assertions against the pinned TS-02 reference, not product code.
import { validate, fixture, tickToSample, sampleToTick, phraseProjection } from '../ts02/reference.mjs';

export function audit() {
  let checks = 0;
  const gaps = [];
  const eq = (a,b,label) => {
    if (a !== b) throw new Error(label + ': ' + a + ' != ' + b);
    checks++;
  };
  const reject = (fn,msg) => {
    try { fn(); } catch(e) { eq(e.message,msg,'rejection'); return; }
    throw new Error('accepted: ' + msg);
  };
  // Independent calculation: common denominator fixed in advance, exact
  // integer sum then quotient/remainder. Does not use the core's rational ops.
  function expectedClock(p) {
    const ds = p.tempoMap.map(e => {
      const [a,b=''] = e.bpm.split('.');
      return BigInt(a+(b+'000').slice(0,3))*960n;
    });
    const den=ds.reduce((a,b)=>a*b,1n), w=ds.map(d=>den/d*60000n*BigInt(p.sampleRate));
    return t=>{
      const n=p.tempoMap.reduce((sum,e,i)=>{
        const end=p.tempoMap[i+1]?.tick??p.durationTicks;
        return sum+BigInt(Math.max(0,Math.min(t,end)-e.tick))*w[i];
      },0n);
      return Number(n/den+((n%den)*2n>=den?1n:0n));
    };
  }
  let seed=0x54d10001;
  function next(n) { seed=(Math.imul(seed,1664525)+1013904223)>>>0;return seed%n; }
  for(const sampleRate of [8000,44100,48000,192000]) {
    const p=fixture();
    Object.assign(p,{sampleRate,durationTicks:1024*3840,assets:[],tracks:[]});
    p.tempoMap=Array.from({length:8},(_,i)=>({tick:i*500001,
      bpm:i===0?'30':i===7?'300':(30+next(270))+'.'+String(next(1000)).padStart(3,'0')}));
    eq(validate(p),true,'maximum duration');
    const oracle=expectedClock(p);
    for(const t of [0,p.durationTicks,...p.tempoMap.slice(1).flatMap(e=>[e.tick-1,e.tick,e.tick+1]),
                         ...Array.from({length:128},()=>next(p.durationTicks-1))]){
      const s=oracle(t);
      eq(tickToSample(p,t),s,'rational segment sum');
      eq(sampleToTick(p,s),t,'tick round trip');
      if(t<p.durationTicks){
        const after=oracle(t+1),mid=Math.floor((s+after)/2);
        eq(after>s,true,'strict sample order');
        eq(sampleToTick(p,mid),2*mid>=s+after?t+1:t,'nearest rounded grid');
      }
    }
  }
  {
    const p=fixture();
    Object.assign(p,{durationTicks:1024*3840,assets:[],tracks:[],sampleRate:192000});
    p.tempoMap=Array.from({length:128},(_,i)=>({tick:i*30719,bpm:'141.'+String(i).padStart(3,'0')}));
    eq(validate(p),true,'128 segments within limits');
    const expected=expectedClock(p);
    for(const i of [1,63,64,127]) for(const dt of [-1,0,1]){
      const t=p.tempoMap[i].tick+dt;
      eq(tickToSample(p,t),expected(t),'128 segment edge');
    }
    const s=expected(p.durationTicks);
    eq(tickToSample(p,p.durationTicks),s,'128 segment endpoint');
    eq(sampleToTick(p,s),p.durationTicks,'128 segment endpoint inverse');
  }
  const p=fixture(), boundary=64*3840;
  eq(tickToSample(p,boundary-1),5228915,'just before tempo');
  eq(tickToSample(p,boundary),5228936,'on tempo');
  eq(tickToSample(p,boundary+1),5228958,'just after tempo');
  eq(phraseProjection(p,'midi-3',boundary-3840,1).tempoBpm,'141','exclusive end tempo');
  eq(phraseProjection(p,'midi-3',boundary,1).tempoBpm,'138.5','inclusive start tempo');
  reject(()=>phraseProjection(p,'midi-3',boundary-3840,2),'variable tempo window');
  reject(()=>phraseProjection(p,'midi-3',1,1),'bar aligned');
  reject(()=>phraseProjection(p,'midi-3',0,9),'bars');
  reject(()=>phraseProjection(p,'audio-0',0,1),'MIDI only');
  {
    const q=fixture(), t=q.tracks[0];
    const mk=(id,startTick,durationTicks)=>({id,startTick,durationTicks,pitch:36,velocity:100,confidence:0.3});
    t.notes=[mk('touch-start',3800,40),mk('in',3840,3840),mk('touch-end',7680,40)];
    const f=phraseProjection(q,t.id,3840,1).phrase;
    eq(f.notes.length,1,'half-open member');
    eq(f.notes[0].startTick,0,'rebase');
    eq(f.notes[0].confidence,undefined,'projection strips confidence only');
    eq(t.notes[1].confidence,0.3,'source unchanged');
    t.notes.push(mk('cross-end',7679,2));
    reject(()=>phraseProjection(q,t.id,3840,1),'crossing note');
    t.notes=[mk('cross-start',3839,2)];
    reject(()=>phraseProjection(q,t.id,3840,1),'crossing note');
    t.notes=Array.from({length:4097},(_,i)=>mk('n'+i,3840,1));
    reject(()=>phraseProjection(q,t.id,3840,1),'legacy notes limit');
  }
  {
    const q=fixture();
    Object.assign(q,{sampleRate:8000,tempoMap:[{tick:0,bpm:'250'}],durationTicks:3840,
                     tracks:q.tracks.slice(6,7),assets:q.assets.slice(0,1)});
    q.assets[0].sampleRate=16000;
    Object.assign(q.tracks[0].clips[0],{sourceSampleCount:1,startProjectSample:7679});
    eq(tickToSample(q,1),2,'exact grid');
    eq(sampleToTick(q,1),1,'forward inverse tie');
    eq(tickToSample(q,3840),7680,'clip final sample boundary');
    eq(validate(q),true,'half-up 1 source frame in last slot');
    q.tracks[0].clips[0].startProjectSample++;
    reject(()=>validate(q),'clip position');
  }
  {
    const q=fixture();
    q.tempoMap=[{tick:0,bpm:'300'},{tick:1,bpm:'30'}];q.sampleRate=12000;
    eq(tickToSample(q,1),3,'forward half-sample tie');
    reject(()=>sampleToTick(q,-1),'sample');
    reject(()=>tickToSample(q,q.durationTicks+1),'tick');
  }
  {
    const q=fixture();q.tracks[0].notes.reverse();
    eq(validate(q),true,'current order accepted');
    const notes=phraseProjection(q,'midi-0',0,1).phrase.notes;
    eq(notes[0].startTick>notes.at(-1).startTick,true,'projection preserves order');
    gaps.push('NONCANONICAL_ORDER_NOT_GUARDED');
  }
  {
    const q=fixture();q.tracks[0].notes[0].confidence=null;
    reject(()=>validate(q),'confidence');
    gaps.push('NULL_CONFIDENCE_REQUIRES_ANALYSIS_SIDECAR');
  }
  {
    const q=fixture();q.tempoMap=[{tick:0,bpm:'141'},{tick:240,bpm:'141.000'}];
    reject(()=>phraseProjection(q,'midi-0',0,1),'variable tempo window');
    gaps.push('REDUNDANT_TEMPO_MARKER_REJECTED_FAIL_CLOSED');
  }
  {
    const raw=JSON.stringify(fixture()).replace('"ppqn":960','"ppqn":480,"ppqn":960');
    eq(validate(JSON.parse(raw)),true,'native JSON.parse erases duplicate-key history');
    gaps.push('STRICT_RAW_PARSER_NOT_IMPLEMENTED');
  }
  return {checks,gaps};
}
console.log(JSON.stringify(audit()));
