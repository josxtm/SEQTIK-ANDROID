const $ = id => document.getElementById(id);
function freezeTree(value) {
  if (value && typeof value === 'object') {
    Object.values(value).forEach(freezeTree);
    Object.freeze(value);
  }
  return value;
}
const project = freezeTree(JSON.parse($('snapshot').textContent));
const bounds = freezeTree(JSON.parse($('bounds').textContent));
const { tracks, durationTicks: end, ppqn: beat } = project;
const bar = beat * 4, step = beat / 4;
const midi = tracks.filter(t => t.kind === 'midi');
const colors = ['#ff887d','#ffcb72','#fb99ca','#63efbe','#83cdff','#b3a0ff','#79b6d6','#a5b1e4'];
const mix = new Map(tracks.map(t => [t.id, { mute: false, solo: false, gain: 0 }]));
// A note ID is scoped to state.id (the selected track), never to a tick.
const state = { tick: 5760, id: 'midi-3', noteId: null, view: 'Arrange', start: 0, span: 4 * bar };
const selected = () => tracks.find(t => t.id === state.id);
const color = track => colors[tracks.indexOf(track)];
const pad = (n, width = 3) => String(n).padStart(width, '0');
const clamp = (x, max) => Math.min(max, Math.max(0, x));
const pct = n => (100 * n) + '%';
const timeline = () => ['Arrange','Piano'].includes(state.view);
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
  state.tick = clamp(Math.round(tick), end);
  if (outside()) windowAt(state.tick - state.span/2);
  render();
}
function zoom(factor) {
  const anchor = outside() ? 0.5 : (state.tick-state.start)/state.span;
  state.span = Math.max(bar, Math.min(16*bar, state.span*factor));
  windowAt(Math.floor((state.tick-anchor*state.span)/bar)*bar);
  if (outside()) windowAt(state.tick);
  render();
}

const icons = {
  Arrange: 'M3 4h11v3H3z M8 10h13v3H8z M3 16h13v3H3z',
  Piano: 'M3 4h18v16H3z M9 4v16 M15 4v16 M7 4v9h2 M13 4v9h2',
  Steps: 'M3 4h7v7H3z M14 4h7v7h-7z M3 15h7v6H3z M14 15h7v6h-7z',
  Mixer: 'M5 3v9m0 4v5M12 3v3m0 4v11M19 3v12m0 4v2 M2 14h6M9 8h6M16 17h6',
  FM1: 'M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0 M7 11v2M10 7v2M14 7v2M17 11v2M12 18v3'
};
const views = Object.keys(icons);
$('tabs').innerHTML = views.map(v => `<button role="tab" id="${v}" aria-controls="panel">
  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
    stroke-width="1.8" stroke-linejoin="round" aria-hidden="true"><path d="${icons[v]}"/></svg>${v}</button>`).join('');
$('track').innerHTML = tracks.map((t,i) => `<option value="${t.id}">${pad(i+1,2)} · ${t.name}</option>`).join('');
$('stats').textContent = `${tracks.length} pistas   /   ${midi.reduce((n,t) => n+t.notes.length,0)} notas   /   ${beat} PPQN`;
$('tick').max = $('seek').max = end;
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
  return `<button class="name" id="pick-${t.id}" data-pick="${t.id}" aria-pressed="${t.id === state.id}">${t.name}</button>`;
}
function switches(t) {
  return ['mute','solo'].map((key,i) => `<button id="${key}-${t.id}" data-toggle="${key}" data-track="${t.id}"
    aria-label="${i ? 'Solo' : 'Silenciar'} ${t.name}" aria-pressed="${mix.get(t.id)[key]}">${i ? 'S' : 'M'}</button>`).join('');
}
function quiet(t) {
  const m = mix.get(t.id);
  return m.mute || (!m.solo && tracks.some(track => mix.get(track.id).solo));
}
function row(t, type, content) {
  return `<div class="${type} ${state.id === t.id ? 'chosen' : ''} ${quiet(t) ? 'quiet' : ''}"
    style="--ink:${color(t)}">${content}</div>`;
}
function interval(start, finish) {
  const a = Math.max(state.start, start), b = Math.min(state.start+state.span, finish);
  return b > a ? `left:${pct((a-state.start)/state.span)};width:${pct((b-a)/state.span)}` : '';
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
  if (t.kind === 'audio') {
    return t.clips.map(clip => {
      const {start, end:finish, seconds} = bounds[clip.id];
      const style = interval(start, finish);
      return style ? `<span class="clip" style="${style}">SIN PCM · ${seconds} s</span>` : '';
    }).join('');
  }
  const low = t.notes[0].pitch;
  return events.map(n => {
    const style = interval(n.startTick, n.startTick+n.durationTicks);
    if (!style) return '';
    const top = piano ? 16 : 54-(n.pitch-low)*10;
    // Neither component may contain ':' in the TS02 contract.
    const current = t.id === state.id && n.id === state.noteId;
    return `<button id="note:${t.id}:${n.id}" class="note" title="${noteInfo(n)}" aria-label="${t.name} · ${noteInfo(n)}"
      data-note-id="${n.id}" aria-current="${current}"
      data-note="${n.startTick}" data-track="${t.id}" style="${style};top:${top}%"></button>`;
  }).join('');
}
function line(fraction) {
  return `<i class="cursor" style="left:clamp(1px,${pct(fraction)},calc(100% - 1px))"></i>`;
}
function tracksView(piano) {
  const t = selected();
  if (piano && t.kind === 'audio') return emptyStem();
  const bars = state.span/bar;
  const ruler = Array.from({length:bars}, (_,i) => `<span>${pad(1+state.start/bar+i)}</span>`).join('');
  const head = `<div class="head">${piano ? 'ALTURA' : 'PISTAS · 08'}</div>
    <div id="ruler" role="slider" tabindex="0" aria-label="Regla en ticks" aria-valuemin="0"
      aria-valuemax="${end}" aria-valuenow="${state.tick}" aria-valuetext="${position(state.tick)}">${ruler}</div>`;
  let rows = '';
  if (piano) {
    const low = t.notes[0].pitch;
    for (let pitch=low+7; pitch>=low; pitch--) {
      const name = ['C','C♯','D','D♯','E','F','F♯','G','G♯','A','A♯','B'][pitch%12];
      rows += `<div class="key ${name.includes('♯') ? 'black' : ''}">${name}${Math.floor(pitch/12)-1} · ${pitch}</div>
        <div class="lane">${notes(t, true, t.notes.filter(n => n.pitch === pitch))}</div>`;
    }
  } else {
    rows = tracks.map(track => row(track,'track',trackButton(track)+switches(track))
      + row(track,'lane',notes(track,false))).join('');
  }
  const cursor = outside() ? '' : line((state.tick-state.start)/state.span);
  return `<div class="timeline ${piano ? 'piano' : ''}" style="--bars:${bars};--ink:${color(t)}">
    ${head}${rows}<div class="overlay">${cursor}</div></div>`;
}
function emptyStem() {
  return `<div class="empty"><strong>${selected().name} · SIN PCM</strong>
    <p>Este stem de referencia no contiene notas. Elige una pista MIDI.</p>
    <div>${midi.map(trackButton).join('')}</div></div>`;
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
      const active = i === current && t.id === state.id;
      if (active) detail = `Paso ${pad(i+1,2)} · ` + (starts.map(n =>
        `+${n.startTick-tick} · ${noteInfo(n)}`).join(' / ') || 'Sin inicios');
      return `<button id="cell-${t.id}-${i}" data-cell="${tick}" data-track="${t.id}"
        aria-label="${t.name}, paso ${i+1}, ${starts.length} inicios" aria-pressed="${active}"
        class="cell ${starts.length ? 'on' : ''}">${starts.length > 1 ? starts.length : starts.length ? '●' : ''}</button>`;
    }).join('');
    return row(t,'stepRow',trackButton(t)+cells);
  }).join('');
  return `<div class="steps"><div class="stepScroll"><div class="matrix">
    <div class="stepRow"><small>INICIOS</small>${indices.map(i => `<b class="${current===i?'now':''}">${pad(i+1,2)}</b>`).join('')}</div>
    ${rows}</div></div><div class="detail">${detail}</div></div>`;
}
function gainText(n) { return n.toFixed(1)+' dB'; }
function mixerView() {
  return '<div class="mixer">'+tracks.map(t => {
    const {gain} = mix.get(t.id);
    return row(t,'strip',`${trackButton(t)}<small>${t.kind==='audio'?'SIN PCM':'MIDI'}</small>
      <input type="range" min="-60" max="12" value="${gain}" step="0.5" id="gain-${t.id}" data-gain="${t.id}"
        aria-label="Nivel local ${t.name}" aria-valuetext="${gainText(gain)}">
      <output for="gain-${t.id}" id="db-${t.id}">${gainText(gain)}</output>
      <div>${switches(t)}</div><small>${quiet(t)?'Silenciada':'Activa'}</small>`);
  }).join('')+'</div>';
}
function fmView() {
  return `<div class="fm"><div><small>PISTA</small><small>CANAL DE ORIGEN</small><small>DESTINO</small><small>SALIDA</small></div>
    ${tracks.map(t => row(t,'route',`${trackButton(t)}<span>${t.channel ?? 'Sin canal · SIN PCM'}</span>
      <span>Sin asignar</span><span>Desactivada</span>`)).join('')}</div>`;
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
panel.onclick = event => {
  const ruler = event.target.closest('#ruler');
  if (ruler) {
    const rect = ruler.getBoundingClientRect();
    seek(state.start + state.span*(event.clientX-rect.left)/rect.width);
    return;
  }
  const button = event.target.closest('button');
  if (!button) return;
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

const panels = {Arrange:()=>tracksView(false), Piano:()=>tracksView(true),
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
  $('out').disabled = span === 16*bar;
  $('hint').textContent = {
    Steps: tick===end ? 'FIN' : 'Compás '+(1+Math.floor(tick/bar))+'  /  1/16',
    Mixer:'Mezcla local · sin audio', FM1:'DISCONNECTED · solo lectura'
  }[view] ?? '';
  $('context').textContent = {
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
  panel.innerHTML = panels[view]();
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
