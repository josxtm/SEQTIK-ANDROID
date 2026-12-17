// Tests the actual shell declarations, not a separately implemented oracle.
// No DOM, browser, input files or third-party packages.
import { readFileSync } from 'node:fs';
import { strict as assert } from 'node:assert';
const source = readFileSync(new URL('../src/studio.js', import.meta.url), 'utf8');
const body = source.slice(source.indexOf('const maxSpan ='), source.indexOf('const icons ='));
assert.ok(body.includes('function zoom(') && body.includes('function windowAt('));
const make = new Function('end','bar','beat','step','tracks','midi','pitchViews','revealPitch','render',body+'\nreturn {state, maxSpan, windowAt, zoom, seek, outside, position};');
let n = 0;
const check = (v,m) => {assert.ok(v,m);n++;};
for (const bars of [1,2,3,4,5,7,8,15,16,17,128,1024]) {
  const end=bars*3840, bar=3840, beat=960, step=240;
  const midi=[{id:'midi-3',notes:[]}], tracks=midi;
  const x=make(end,bar,beat,step,tracks,midi,new Map(),()=>{},()=>{});
  const valid=()=> {
    const {tick,start,span}=x.state;
    check(tick>=0 && tick<=end,'cursor');
    check(span>=bar && span<=Math.min(16*bar,end) && span%bar===0,'span');
    check(start>=0 && start<=end-span && start%bar===0,'start');
    check(span/end<=1,'overview');
  };
  valid();
  for(const tick of [0,1,Math.floor(end/2),end-1,end]) {
    x.seek(tick);valid();
    for(const f of [.5,.5,2,2,2,.5]) {x.zoom(f);valid();}
    x.windowAt(-bar);valid();
    x.windowAt(end+bar);valid();
    x.windowAt(tick-x.state.span/2);valid();
  }
  x.seek(end);check(x.position(end)==='FIN','exclusive end');
  check(x.state.tick===end,'FIN cursor');
}
console.log('MA-G02 navigation: '+n+'/'+n+' checks PASS (shell logic only)');
