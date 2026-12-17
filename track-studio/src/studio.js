const $ = id => document.getElementById(id);
function freezeTree(value) {
  if (value && typeof value === 'object') {
    Object.values(value).forEach(freezeTree);
    Object.freeze(value);
  }
  return value;
}
const project = freezeTree(JSON.parse(isPilot ? pilot.snapshot : $('snapshot').textContent));
const bounds = isPilot ? pilot.bounds : freezeTree(JSON.parse($('bounds').textContent));
const { tracks, durationTicks: end, ppqn: beat } = project;
const bar = beat * 4, step = beat / 4;
const midi = tracks.filter(t => t.kind === 'midi');
const colors = ['#ff887d','#ffcb72','#fb99ca','#63efbe','#83cdff','#b3a0ff','#79b6d6','#a5b1e4'];
const pitchViews = new Map(midi.map(t => [t.id, initialViewport(t)]));
const mix = new Map(tracks.map(t => [t.id, { mute: false, solo: false, gain: 0 }]));
// A note ID is scoped to state.id (the selected track), never to a tick.
const maxSpan = Math.min(16 * bar, end);
const state = { tick: Math.min(typeof isPilot !== 'undefined' && isPilot ? 0 : 5760, end), id: (midi.find(t => t.id === 'midi-3') ?? midi[0] ?? tracks[0]).id, noteId: null, view: 'Arrange', start: 0, span: Math.min(4 * bar, maxSpan) };
const selected = () => tracks.find(t => t.id === state.id);
const color = track => colors[tracks.indexOf(track)];
const pad = (n, width = 3) => String(n).padStart(width, '0');
const clamp = (x, max) => Math.min(Math.max(0, max), Math.max(0, x));
const pct = n => (100 * n) + '%';
const timeline = () => ['Arrange','Piano','Comparar'].includes(state.view);
const outside = () => state.tick < state.start ||
  (state.tick >= state.start + state.span && state.start + state.span < end);
function position(tick) {
  if (tick === end) return 'FIN';
  return [pad(1 + Math.floor(tick/bar)), pad(1 + Math.floor(tick%bar/beat), 2), pad(tick%beat)].join(' . ');
}
function windowAt(start) {
  state.start = clamp(Math.round(start/bar)*bar, end-state.span);
}
function selectTrack(id) {
  if (state.id !== id) state.noteId = null;
  state.id = id;
}
function seek(tick, noteId = null) {
  state.noteId = noteId;
  if (noteId != null) {
    const n = selected().notes.find(note => note.id === noteId);
    pitchViews.set(state.id, revealPitch(pitchViews.get(state.id),n.pitch));
  }
  state.tick = clamp(Math.round(tick), end);
  if (outside()) windowAt(state.tick - state.span/2);
  render();
}
function zoom(factor) {
  const anchor = outside() ? 0.5 : (state.tick-state.start)/state.span;
  state.span = Math.max(bar, Math.min(maxSpan, Math.round(state.span*factor/bar)*bar));
  windowAt(Math.floor((state.tick-anchor*state.span)/bar)*bar);
  if (outside()) windowAt(Math.floor(state.tick/bar)*bar);
  render();
}

function projectMarks(p) {
  const size=p.ppqn*4,total=p.durationTicks;
  return [...new Set([0,...[1,2,3].map(i=>Math.round(total/size*i/4)*size),total])].sort((a,b)=>a-b).map(tick=>{
    const change=p.tempoMap.find(s=>s.tick===tick&&tick!==0);
    return {tick,label:tick===total?'FIN':pad(1+tick/size)+(change?' · '+change.bpm.replace('.',',')+' BPM':''),left:pct(tick/total)};
  });
}
const icons = {
  Arrange: 'M3 4h11v3H3z M8 10h13v3H8z M3 16h13v3H3z',
  Piano: 'M3 4h18v16H3z M9 4v16 M15 4v16 M7 4v9h2 M13 4v9h2',
  Steps: 'M3 4h7v7H3z M14 4h7v7h-7z M3 15h7v6H3z M14 15h7v6h-7z',
  Mixer: 'M5 3v9m0 4v5M12 3v3m0 4v11M19 3v12m0 4v2 M2 14h6M9 8h6M16 17h6',
  Comparar: 'M3 5h18M3 19h18M3 12h3l2-4 4 8 3-7 2 3h4',
  FM1: 'M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0 M7 11v2M10 7v2M14 7v2M17 11v2M12 18v3'
};
const views = ['Arrange','Piano','Steps','Mixer','FM1','Comparar'];
$('tabs').replaceChildren(...views.map(v => el('button',
  {role:'tab', id:v, 'aria-controls':'panel'}, inlineIcon(icons[v]), v)));
$('track').replaceChildren(...tracks.map((t,i) => el('option',{value:t.id}, pad(i+1,2)+' · '+t.name)));
$('stats').textContent = `${tracks.length} pistas   /   ${midi.reduce((n,t) => n+t.notes.length,0)} notas   /   ${beat} PPQN`;
$('tick').max = $('seek').max = end;
const projectLabel = (isPilot?'MA':'TS02')+' · '+(end/bar)+' compases';
$('project-name').textContent = projectLabel;
$('scenario-label').textContent = 'LAB · '+projectLabel;
$('scale').replaceChildren(...projectMarks(project).map(mark=>el('span',{style:{left:mark.left}},mark.label)));
$('scenario-switch').hidden = !pilot;
$('scenario-switch').textContent = isPilot?'Abrir TS02':'Abrir MA';
$('scenario-switch').onclick = () => {if(pilot) location.hash = isPilot?'ts02':'ma';};
window.addEventListener('hashchange',()=>{
  if(Boolean(pilot && location.hash==='#ma')!==isPilot) location.reload();
});
function changeView(view) {
  state.view = view;
  render();
  $(view).focus();
}
$('tabs').onclick = event => {
  const tab = event.target.closest('button');
  if (tab) changeView(tab.id);
};
$('tabs').onkeydown = event => {
  const i = views.indexOf(state.view);
  const target = { ArrowRight: i+1, ArrowLeft: i-1, Home: 0, End: views.length-1 }[event.key];
  if (target === undefined) return;
  event.preventDefault();
  changeView(views[(target + views.length) % views.length]);
};
$('track').onchange = () => { selectTrack($('track').value); render(); };
$('tick').onchange = () => seek($('tick').value === '' ? state.tick : $('tick').valueAsNumber);
$('tick').onkeydown = event => {
  if (event.key === 'Enter') seek($('tick').value === '' ? state.tick : $('tick').valueAsNumber);
};
$('seek').oninput = () => seek($('seek').valueAsNumber);
function navigate(event) {
  const delta = { ArrowLeft:-step, ArrowRight:step, ArrowDown:-step, ArrowUp:step,
    PageUp:bar, PageDown:-bar, Home:-end, End:end }[event.key];
  if (delta === undefined) return;
  event.preventDefault();
  seek(state.tick + delta);
}
$('seek').onkeydown = navigate;
$('first').onclick = () => seek(0);
$('last').onclick = () => seek(end);
$('back').onclick = () => seek(state.tick-step);
$('forward').onclick = () => seek(state.tick+step);
$('prev').onclick = () => { windowAt(state.start-bar); render(); };
$('next').onclick = () => { windowAt(state.start+bar); render(); };
$('center').onclick = () => { windowAt(state.tick-state.span/2); render(); };
$('in').onclick = () => zoom(0.5);
$('out').onclick = () => zoom(2);

function trackButton(t) {
  return button(t.name,{class:'name', id:'pick-'+t.id, 'data-pick':t.id, 'aria-pressed':t.id===state.id});
}
function switches(t) {
  return ['mute','solo'].map((key,i) => button(i ? 'S' : 'M', {
    id:key+'-'+t.id, 'data-toggle':key, 'data-track':t.id,
    'aria-label':(i ? 'Solo ' : 'Silenciar ')+t.name, 'aria-pressed':mix.get(t.id)[key]
  }));
}
function quiet(t) {
  const m = mix.get(t.id);
  return m.mute || (!m.solo && tracks.some(track => mix.get(track.id).solo));
}
function row(t, type, ...content) {
  const node = div(type,...content);
  node.classList.toggle('chosen',t.id===state.id);
  node.classList.toggle('quiet',quiet(t));
  node.style.setProperty('--ink',color(t));
  return node;
}
function interval(start, finish) {
  const a = Math.max(state.start,start), b = Math.min(state.start+state.span,finish);
  if (!(a < b)) return null;
  return {left:pct((a-state.start)/state.span), width:pct((b-a)/state.span)};
}
function noteInfo(n) {
  return `${n.id} · tick ${n.startTick} · altura ${n.pitch} · ${n.durationTicks} ticks · vel. ${n.velocity}`;
}
function pianoContext(t, tick) {
  if (t.kind === 'audio') return 'Stem sin PCM';
  const active = t.notes.filter(n => n.startTick <= tick && tick < n.startTick + n.durationTicks);
  const chosen = active.find(n => n.id === state.noteId);
  if (chosen) return noteInfo(chosen);
  if (active.length > 1) return `${active.length} notas bajo el cursor`;
  return active.length ? noteInfo(active[0]) : 'Sin nota en el cursor';
}
function notes(t, piano, events = t.notes) {
  const items = [];
  if (t.kind === 'audio') {
    for (const clip of t.clips) {
      const {start,end:finish,seconds} = bounds[clip.id];
      const style = interval(start,finish);
      if (style) items.push(el('span',{class:'clip',style},'SIN PCM · '+seconds+' s'));
    }
    return items;
  }
  const range = piano ? null : limits(t);
  for (const n of events) {
    const finish = n.startTick+n.durationTicks;
    const style = interval(n.startTick,finish);
    if (!style) continue;
    style.top = piano ? '16%' : pct(arrangeY(n.pitch,range)-0.09);
    items.push(button('', {
      id:'note:'+t.id+':'+n.id, class:'note', title:noteInfo(n), style,
      'aria-label':t.name+' · '+noteInfo(n), 'data-note-id':n.id, 'data-track':t.id,
      'aria-current':t.id===state.id && n.id===state.noteId, 'data-note':n.startTick,
      'data-left':n.startTick<state.start, 'data-right':finish>state.start+state.span
    }));
  }
  return items;
}
function timeGrid(cls, label, rows) {
  const bars = state.span/bar;
  const ruler = el('div',{id:'ruler',role:'slider',tabindex:0,'aria-label':'Regla en ticks',
    'aria-valuemin':0,'aria-valuemax':end,'aria-valuenow':state.tick,'aria-valuetext':position(state.tick)},
    ...Array.from({length:bars},(_,i) => el('span',{}, pad(1+state.start/bar+i))));
  const overlay = div('overlay');
  if (!outside()) overlay.append(el('i',{class:'cursor',style:{
    left:'clamp(1px,'+pct((state.tick-state.start)/state.span)+',calc(100% - 1px))'
  }}));
  return el('div',{class:'timeline '+cls,style:{
    '--bars':bars,'--rows':rows.length/2,'--ink':color(selected())
  }},div('head',label),ruler,...rows,overlay);
}
function arrangeView() {
  return timeGrid('arrange','PISTAS · '+pad(tracks.length,2),tracks.flatMap(t => [
    row(t,'track',trackButton(t),...switches(t)),row(t,'lane',...notes(t,false))
  ]));
}
function movePitch(top, rows=pitchViews.get(state.id).rows) {
  pitchViews.set(state.id,viewport(top,rows));
  render();
}
function pianoView() {
  const t = selected();
  if (t.kind === 'audio') return emptyStem();
  const view = pitchViews.get(t.id);
  const projection = projectWindow(t,state.start,state.start+state.span,view);
  const rows = projection.rows.flatMap(({pitch,notes:events}) => {
    const name = ['C','C♯','D','D♯','E','F','F♯','G','G♯','A','A♯','B'][pitch%12];
    return [div(name.includes('♯')?'key black':'key', name+(Math.floor(pitch/12)-1)+' · '+pitch),
      div('lane',...notes(t,true,events))];
  });
  const control = (id,text,label) => button(text,{id,'data-pitch':id,'aria-label':label,title:label});
  const summary = projection.empty ? 'Pista MIDI vacía' : '↑ '+projection.above+'   ↓ '+projection.below+' fuera de vista';
  const toolbar = div('pitchBar',
    control('pitchDown','−','Bajar un semitono'),
    el('input',{id:'pitch',type:'range',min:view.rows-1,max:127,value:view.top,
      'aria-label':'Altura superior','aria-valuetext':view.bottom+' a '+view.top}),
    control('pitchUp','+','Subir un semitono'),
    el('b',{id:'range'},view.bottom+' – '+view.top),
    el('span',{id:'hiddenNotes','aria-live':'polite'},summary),
    control('reveal','Centrar nota','Mostrar selección o altura inicial'),
    el('select',{id:'rows','aria-label':'Filas de altura'},
      ...[8,12,16,20,24].map(n => el('option',{value:n,selected:n===view.rows?'':null},n+' filas'))));
  return div('pitchView',timeGrid('piano','ALTURA',rows),toolbar);
}
function emptyStem() {
  return div('empty',el('strong',{},selected().name+' · SIN PCM'),
    el('p',{},'Este stem de referencia no contiene notas. Elige una pista MIDI.'),
    div('',...midi.map(trackButton)));
}
function stepsView() {
  if (selected().kind === 'audio') return emptyStem();
  const first = Math.floor(Math.min(state.tick,end-1)/bar)*bar;
  const current = state.tick === end ? -1 : Math.floor((state.tick-first)/step);
  const indices = Array.from({length:16}, (_,i) => i);
  let detail = 'FIN · Sin paso activo';
  const rows = midi.map(t => {
    const groups = indices.map(() => []);
    for (const n of t.notes) {
      const offset = n.startTick-first;
      if (offset >= 0 && offset < bar) groups[Math.floor(offset/step)].push(n);
    }
    const cells = groups.map((starts,i) => {
      const tick = first+i*step;
      const active = i===current && t.id===state.id;
      if (active) detail = 'Paso '+pad(i+1,2)+' · '+(starts.map(n =>
        '+'+(n.startTick-tick)+' · '+noteInfo(n)).join(' / ') || 'Sin inicios');
      return button(starts.length>1 ? starts.length : starts.length ? '●' : '',{
        id:'cell-'+t.id+'-'+i, 'data-cell':tick, 'data-track':t.id,
        'aria-label':t.name+', paso '+(i+1)+', '+starts.length+' inicios',
        'aria-pressed':active, class:starts.length?'cell on':'cell'
      });
    });
    return row(t,'stepRow',trackButton(t),...cells);
  });
  const head = div('stepRow',el('small',{},'INICIOS'),...indices.map(i =>
    el('b',{class:current===i?'now':''},pad(i+1,2))));
  return div('steps',div('stepScroll',el('div',{class:'matrix',style:{'--midi-rows':midi.length}},head,...rows)),div('detail',detail));
}
function gainText(n) { return n.toFixed(1)+' dB'; }
function mixerView() {
  return el('div',{class:'mixer',style:{'--track-count':tracks.length}},...tracks.map(t => {
    const {gain} = mix.get(t.id);
    return row(t,'strip',trackButton(t),el('small',{},t.kind==='audio'?'SIN PCM':'MIDI'),
      el('input',{type:'range',min:-60,max:12,step:0.5,value:gain,id:'gain-'+t.id,'data-gain':t.id,
        'aria-label':'Nivel local '+t.name,'aria-valuetext':gainText(gain)}),
      el('output',{for:'gain-'+t.id,id:'db-'+t.id},gainText(gain)),
      div('',...switches(t)),el('small',{},quiet(t)?'Silenciada':'Activa'));
  }));
}
function fmView() {
  return el('div',{class:'fm',style:{'--track-count':tracks.length}},div('',...['PISTA','CANAL DE ORIGEN','DESTINO','SALIDA'].map(label => el('small',{},label))),
    ...tracks.map(t => row(t,'route',trackButton(t),el('span',{},isPilot?'Sin canal acreditado':t.channel ?? 'Sin canal · SIN PCM'),
      el('span',{},'Sin asignar'),el('span',{},'Desactivada'))));
}
const panel = $('panel');
panel.oninput = ({target}) => {
  const id = target.dataset.gain;
  if (!id) return;
  mix.get(id).gain = target.valueAsNumber;
  const label = gainText(target.valueAsNumber);
  $('db-'+id).value = label;
  target.setAttribute('aria-valuetext', label);
};
panel.onchange = ({target}) => {
  if (target.id === 'pitch') movePitch(target.valueAsNumber);
  if (target.id === 'rows') {
    const {top,rows} = pitchViews.get(state.id);
    const count = Number(target.value);
    movePitch(top+(count-rows)/2, count);
  }
  if (target.id === 'observation') {
    lab.index = target.selectedIndex;
    render();
  }
  if (target.id === 'stem') {
    comparison.stem = target.value;
    render();
  }
};
panel.addEventListener('wheel', event => {
  if (!event.target.closest('.piano') || event.ctrlKey || !event.deltaY) return;
  event.preventDefault();
  movePitch(pitchViews.get(state.id).top-Math.sign(event.deltaY));
},{passive:false});
panel.onclick = event => {
  const ruler = event.target.closest('#ruler');
  if (ruler) {
    const rect = ruler.getBoundingClientRect();
    seek(state.start + state.span*(event.clientX-rect.left)/rect.width);
    return;
  }
  const button = event.target.closest('button');
  if (!button) return;
  if (button.dataset.pitch) {
    const t = selected(), view = pitchViews.get(t.id);
    if (button.id === 'reveal') {
      const n = t.notes.find(n => n.id===state.noteId);
      movePitch(n ? revealPitch(view,n.pitch).top : initialViewport(t).top);
    } else movePitch(view.top+(button.id==='pitchUp'?1:-1));
    return;
  }
  if (button.dataset.compare) {
    compareAction(button.dataset.compare);
    return;
  }
  const { pick, toggle, track, note, noteId, cell } = button.dataset;
  if (toggle) {
    const m = mix.get(track);
    m[toggle] = !m[toggle];
  } else if (pick) {
    selectTrack(pick);
  } else {
    selectTrack(track);
    seek(Number(note ?? cell), noteId);
    return;
  }
  render();
};
panel.onkeydown = event => {
  const current = event.target;
  if (current.id === 'ruler') return navigate(event);
  if (!current.matches('.cell,.note')) return;
  const delta = {ArrowLeft:-1, ArrowRight:1, ArrowUp:-16, ArrowDown:16}[event.key];
  if (!delta || (current.matches('.note') && Math.abs(delta)>1)) return;
  event.preventDefault();
  const items = [...current.closest('.matrix,.lane').querySelectorAll('.cell,.note')];
  const target = items[items.indexOf(current)+delta];
  if (target) {
    current.tabIndex = -1;
    target.tabIndex = 0;
    target.focus();
  }
};

const panels = {Arrange:arrangeView, Piano:pianoView, Comparar:compareView,
  Steps:stepsView, Mixer:mixerView, FM1:fmView};
function render() {
  const { tick, view, start, span } = state;
  const t = selected();
  const tempo = project.tempoMap.findLast(segment => segment.tick <= tick).bpm;
  $('position').textContent = position(tick);
  $('tempo').textContent = tempo.replace('.',',')+' BPM';
  $('tick').value = $('seek').value = tick;
  $('seek').setAttribute('aria-valuetext', position(tick));
  $('track').value = t.id;
  $('track').style.color = color(t);
  $('window').style.left = pct(start/end);
  $('window').style.width = pct(span/end);
  for (const v of views) {
    $(v).setAttribute('aria-selected', v===view);
    $(v).tabIndex = v === view ? 0 : -1;
  }
  $('tools').hidden = !timeline() || (view === 'Piano' && t.kind === 'audio');
  $('center').textContent = outside() ? (tick < start ? '← Cursor' : 'Cursor →') : 'Centrar';
  $('prev').disabled = start === 0;
  $('next').disabled = start + span === end;
  $('in').disabled = span === bar;
  $('out').disabled = span >= maxSpan;
  $('hint').textContent = {
    Steps: tick===end ? 'FIN' : 'Compás '+(1+Math.floor(tick/bar))+'  /  1/16',
    Mixer:'Mezcla local · sin audio', FM1:'DISCONNECTED · solo lectura'
  }[view] ?? '';
  $('context').textContent = {
    Comparar:lab.accepted?'Lote '+lab.accepted.batches[0].batchId+'   /   Integridad SHA-256   /   Sin autenticar   /   Sin exportación':'Solo referencia visual   /   Sin PCM ni salida MIDI',
    Arrange:'Original ausente   /   Stems sin PCM   /   Notas   /   Reconstrucción ausente',
    Piano:view === 'Piano' ? pianoContext(t, tick) : '',
    Steps:'Inicios sin cuantización', Mixer:'M · Silenciar    S · Solo    /    Se restablece al recargar',
    FM1:'Sin acceso a dispositivos ni envío MIDI'
  }[view];
  const m = mix.get(t.id);
  $('announcement').textContent = `${view}, ${position(tick)}, ${t.name}, mute ${m.mute?'sí':'no'}, solo ${m.solo?'sí':'no'}`;
  const focus = panel.contains(document.activeElement) && document.activeElement.id;
  const scroller = '.stepScroll, .mixer';
  const scroll = panel.querySelector(scroller)?.scrollLeft ?? 0;
  panel.setAttribute('aria-labelledby',view);
  panel.replaceChildren(panels[view]());
  // One tab stop per event group. Arrow keys move focus, Enter activates.
  for (const group of panel.querySelectorAll('.lane, .matrix')) {
    const items = group.querySelectorAll('.note,.cell');
    const entry = group.querySelector('.note[aria-current=true]')
      ?? group.querySelector('[aria-pressed=true].cell, [data-note="'+tick+'"]') ?? items[0];
    const retained = focus && $(focus)?.matches('.cell,.note') && group.contains($(focus)) ? $(focus) : null;
    for (const item of items) item.tabIndex = item === (retained ?? entry) ? 0 : -1;
  }
  const next = panel.querySelector(scroller);
  if (next) next.scrollLeft = scroll;
  if (focus) ($(focus) ?? $(view)).focus({preventScroll:true});
}
render();
