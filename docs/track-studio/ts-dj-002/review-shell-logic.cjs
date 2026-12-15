// TS-DJ-002: execute exact generated module with a minimal DOM double.
// Node standard library only. Does not verify DOM, layout, Chrome or input handling.
const assert=require('node:assert/strict');
const fs=require('node:fs');
const {createHash}=require('node:crypto');
const vm=require('node:vm');
const html=fs.readFileSync(process.argv[2],'utf8');
assert.equal(createHash('sha256').update(html).digest('hex'),
             '36fdc12e20da527856e2e81cd52bbbbbe01f398b652b823733b654c7f40d02a6');
function capture(re) { const m=html.match(re);assert.ok(m);return m[1]; }
const projectText=capture(/<script id="snapshot" type="application\/json">(.*?)<\/script>/s);
const script=capture(/<script type="module">(.*?)<\/script>/s);
const bounds=capture(/<script id="bounds" type="application\/json">(.*?)<\/script>/s);

function session(projectText) {
  const elements=new Map();
  const el=id=>{
    if(!elements.has(id))elements.set(id,{id,textContent:'',style:{}, attrs:{},
      setAttribute(k,v){this.attrs[k]=v},focus(){},contains(){return false},
      querySelector(){return null},querySelectorAll(){return []}});
    return elements.get(id);
  };
  el('snapshot').textContent=projectText;
  el('bounds').textContent=bounds;
  const ctx=vm.createContext({document:{getElementById:el,activeElement:null}});
  // Agent-owned synthetic input; exact application source, no internal export.
  vm.runInContext(script,ctx,{timeout:1000});
  function click(target,data) {
    if(data) el(target).onclick({target:{closest(sel){return sel==='button'?{...data}:null}}});
    else el(target).onclick();
  }
  function view(id){click('tabs',{id});}
  function panel(dataset){click('panel',{dataset});}
  function choose(id){el('track').value=id;el('track').onchange();}
  function seek(tick){const e=el('tick');e.value=String(tick);e.valueAsNumber=tick;e.onchange();}
  function key(key){el('seek').onkeydown({key,preventDefault(){}});}
  return {el,click,view,panel,choose,seek,key};
}
const s=session(projectText);
assert.match(s.el('stats').textContent,/8 pistas.*3200 notas/);
assert.equal(Number(s.el('seek').max),491520);
assert.equal(s.el('position').textContent,'002 . 03 . 000');
for(const v of ['Piano','Steps','Mixer','FM1','Arrange']){
  s.view(v);
  assert.equal(s.el('tick').value,5760);
  assert.equal(s.el('track').value,'midi-3');
}
s.click('in');s.click('next');s.click('center');
assert.equal(s.el('tick').value,5760);
s.seek(245759);assert.equal(s.el('tempo').textContent,'141 BPM');
s.key('ArrowRight');assert.equal(s.el('tempo').textContent,'138,5 BPM');
s.seek(245760);assert.equal(s.el('tempo').textContent,'138,5 BPM');
s.key('End');assert.equal(s.el('position').textContent,'FIN');
s.key('Home');assert.equal(s.el('tick').value,0);
s.choose('audio-0');
for(const v of ['Piano','Steps','FM1']){
  s.view(v);assert.equal(s.el('track').value,'audio-0');
  if(v!=='FM1')assert.match(s.el('panel').innerHTML,/no contiene notas/);
}
s.view('Mixer');s.panel({toggle:'mute',track:'midi-0'});s.panel({toggle:'solo',track:'midi-2'});
assert.match(s.el('panel').innerHTML,/id="mute-midi-0"[^>]+aria-pressed="true"/s);
assert.match(s.el('panel').innerHTML,/id="solo-midi-2"[^>]+aria-pressed="true"/s);
assert.match(session(projectText).el('panel').innerHTML,/id="mute-midi-0"[^>]+aria-pressed="false"/s);
const p=JSON.parse(projectText),notes=p.tracks.find(t=>t.id==='midi-3').notes;
const i=notes.findIndex(n=>n.id==='n3-5760');
notes.splice(i+1,0,{...notes[i],id:'audit-5761',startTick:5761,pitch:38});
const q=session(JSON.stringify(p));
q.view('Steps');
assert.match(q.el('panel').innerHTML,/\+0 · n3-5760.*\+1 · audit-5761/s);
q.view('Piano');
assert.match(q.el('panel').innerHTML,/id="audit-5761"/);
q.panel({track:'midi-3',note:'5761'});
assert.equal(q.el('tick').value,5761);
const detail=q.el('context').textContent;
console.log(JSON.stringify({scope:'JS DOM double, not browser',headlessBrowser:'NOT_RUN',
  partial:['CJ01','CJ02','CJ03','CJ04','CJ05','CJ06'],CJ07:'NOT_RUN',
  CJ04Extra:{tick:5761,expectedNoteId:'audit-5761',detail,
    status:detail.startsWith('audit-5761')?'PASS':'FAIL_NOTE_ID'}}));
if(!detail.startsWith('audit-5761'))process.exitCode=2;
