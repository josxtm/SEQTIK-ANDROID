// TS-05 synthetic preflight; pure view projection, not the application or importer.
// Input: validated TS-02 MIDI track. Source is never mutated.
const assert = (ok,msg) => {if(!ok) throw Error(msg)};
const clamp=(x,lo,hi)=>Math.min(hi,Math.max(lo,x));
function viewport(top=71,rows=12){
  assert(Number.isInteger(rows)&&rows>=8&&rows<=24,"rows");
  assert(Number.isInteger(top),"top");
  top=clamp(top,rows-1,127);
  return {top,bottom:top-rows+1,rows};
}
function initialViewport(track,rows=12){
  return viewport(track.notes.length?Math.max(...track.notes.map(n=>n.pitch)):71,rows);
}
function revealPitch(view,pitch){
  assert(Number.isInteger(pitch)&&pitch>=0&&pitch<=127,"pitch");
  return viewport(pitch>view.top?pitch:pitch<view.bottom?pitch+view.rows-1:view.top,view.rows);
}
function panPitch(view,delta){
  assert(Number.isInteger(delta),"delta");
  return viewport(view.top+delta,view.rows);
}
function compareNotes(a,b){
  return a.startTick-b.startTick||a.pitch-b.pitch||(a.id<b.id?-1:a.id>b.id?1:0);
}
function projectWindow(track,start,end,view){
  assert(track.kind==="midi","midi only");
  assert(Number.isSafeInteger(start)&&Number.isSafeInteger(end)&&start>=0&&end>start,"window");
  const visible=track.notes.filter(n=>n.startTick<end&&n.startTick+n.durationTicks>start).sort(compareNotes);
  const rows=Array.from({length:view.rows},(_,i)=>({pitch:view.top-i,notes:[]}));
  let above=0,below=0;
  for(const n of visible){
    if(n.pitch>view.top){above++;continue}
    if(n.pitch<view.bottom){below++;continue}
    const a=Math.max(start,n.startTick),b=Math.min(end,n.startTick+n.durationTicks);
    rows[view.top-n.pitch].notes.push({trackId:track.id,noteId:n.id,pitch:n.pitch,
      startTick:n.startTick,durationTicks:n.durationTicks,visibleStart:a,visibleEnd:b,
      clippedLeft:a>n.startTick,clippedRight:b<n.startTick+n.durationTicks});
  }
  return {rows,above,below,emptyTrack:track.notes.length===0,visibleCount:visible.length};
}
function arrangeY(pitch,min,max){
  assert([pitch,min,max].every(x=>Number.isInteger(x)&&x>=0&&x<=127)&&min<=pitch&&pitch<=max,"range");
  return min===max?0.5:0.1+0.8*(max-pitch)/(max-min);
}
function runTests(fixture,validate){
  let count=0; const check=(ok,name)=>{assert(ok,name);count++};
  const source=fixture();check(validate(source),"base contract");const raw=JSON.stringify(source);
  const t=source.tracks.find(t=>t.id==="midi-3");
  for(let rows=8;rows<=24;rows++){
    for(let pitch=0;pitch<=127;pitch++){
      const v=revealPitch(viewport(71,rows),pitch);
      check(v.bottom>=0&&v.top<=127&&v.top-v.bottom+1===rows&&pitch>=v.bottom&&pitch<=v.top,"reveal all pitches");
    }
    const a=panPitch(viewport(71,rows),1000),b=panPitch(a,-1000);
    check(a.top===127&&b.bottom===0,"clamp pan");
  }
  const p=JSON.parse(raw),track=p.tracks.find(t=>t.id==="midi-3");
  const n=track.notes.find(n=>n.startTick===5760);
  track.notes.push({...n,id:"range-low",pitch:0},{...n,id:"range-high",pitch:127},{...n,id:"range-24",pitch:24},{...n,id:"range-60",pitch:60},
    {...n,id:"long-cross",startTick:3800,durationTicks:4000});
  check(validate(p),"range and long note contract");const original=JSON.stringify(p);
  for(const [pitch,id] of [[0,"range-low"],[127,"range-high"],[24,"range-24"],[60,"range-60"]]){
    const v=revealPitch(initialViewport(track),pitch),q=projectWindow(track,3840,7680,v);
    check(q.rows.some(row=>row.notes.some(x=>x.noteId===id)),"render extreme");
    check(q.rows.reduce((s,r)=>s+r.notes.length,0)+q.above+q.below===q.visibleCount,"no silent loss");
  }
  let q=projectWindow(track,3840,7680,revealPitch(initialViewport(track),n.pitch));
  let crossing=q.rows.flatMap(r=>r.notes).find(x=>x.noteId==="long-cross");
  check(crossing.visibleStart===3840&&crossing.visibleEnd===7680&&crossing.clippedLeft&&crossing.clippedRight,"clip both ends");
  q=projectWindow(track,7800,8000,revealPitch(initialViewport(track),n.pitch));
  check(!q.rows.flatMap(r=>r.notes).some(x=>x.noteId==="long-cross"),"exclusive end");
  check(JSON.stringify(p)===original,"view immutable");
  const empty=JSON.parse(raw),e=empty.tracks.find(t=>t.id==="midi-3");e.notes=[];
  check(validate(empty),"empty track contract");
  q=projectWindow(e,0,3840,initialViewport(e));check(q.emptyTrack&&q.visibleCount===0&&q.rows.every(r=>!r.notes.length),"empty render");
  for(let pitch=0;pitch<=127;pitch++)check(arrangeY(pitch,0,127)>=0.1-1e-12&&arrangeY(pitch,0,127)<=0.9+1e-12,"arrange bounds");
  check(arrangeY(36,36,36)===0.5,"single pitch");
  check(JSON.stringify(source)===raw,"fixture immutable");
  return count;
}
export {viewport,initialViewport,revealPitch,panPitch,compareNotes,projectWindow,arrangeY,runTests};
