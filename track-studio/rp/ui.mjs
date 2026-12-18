import { review } from './adapter.mjs';
import { destination, scenarios, packet } from './fixtures.mjs';

const $ = id => document.getElementById(id);
const model = review(destination);
const pageSize = 50;
const groups = Array.from(document.querySelectorAll('[data-group]'));
const captions = groups.map(b => b.textContent);
const statuses = {PREVIEW_ONLY:'Vista previa', BLOCKED_ALIGNMENT:'Sin alineación', FRAME_COLLAPSE:'Colapso de frames',
  NO_PROJECTION:'Sin proyección', TICK_COLLAPSE:'Colapso de ticks', OUTSIDE_TEMPO_VIEW:'Fuera del mapa',
  QUARANTINE:'Cuarentena'};
const unknown = 'Desconocido';
const show = x => typeof x === 'string' ? x : x?.raw ?? unknown;
const pair = xs => xs ? xs.join(' → ') : '—';
const group = r => r.status === 'QUARANTINE' ? 'quarantine' : r.status === 'PREVIEW_ONLY' ? 'preview' : 'blocked';
const canLocate = r => r && group(r) === 'preview';
let ordered = [], filtered = [], selected, filter, page, duration, width, left, cursor;
function element(type, text, parent) {
  const node = document.createElement(type);
  node.textContent = text;
  parent.append(node);
  return node;
}
function field(name, value, root = $('detail')) {
  const node = element('div',name,root);
  node.className = 'field';
  element('b',value,node);
}
function details() {
  const r = selected;
  $('detail').replaceChildren();
  $('projection').replaceChildren();
  $('locate').disabled = !canLocate(r) || (r.views?.[Number($('tempo').value)]?.status !== 'PREVIEW_ONLY');
  $('tempo').disabled = !r?.views;
  if (!r) return;
  const s = r.source;
  field('Clase',s.quarantine ? 'Cuarentena' : 'Aceptada por exportador');
  field('Fuente',r.assetId+' · '+s.engine);
  field('Inicio · s',show(s.onset));
  field('Fin detectado · s',show(s.end));
  field('Frames',pair(r.frames));
  field('Muestras de proyecto',pair(r.samples));
  field('raw_score',show(s.raw_score));
  field('Confianza / velocidad',unknown);
  if (s.quarantine) field('Motivo',s.reason);
  const ids = element('details','',$('detail'));
  element('summary','Identidad y procedencia',ids);
  element('p',s.candidate_id,ids);
  field('Duración declarada · s',show(s.duration),ids);
  field('Residuo · frames',pair(r.frameErrors),ids);
  field('Residuo · alineación (muestras)',pair(r.sampleErrors),ids);
  if (r.frames) field('FIN exacto',r.exactEnd ? 'Sí' : 'No',ids);
  element('p','WAV '+s.wav_sha256,ids);
  element('p','Exportación '+model.state.rawHash,ids);
  element('p','Contexto '+model.state.contextHash,ids);
  const v = r.views?.[Number($('tempo').value)];
  field('Estado',statuses[v?.status ?? r.status],$('projection'));
  field('Ticks',pair(v?.ticks),$('projection'));
  field('Residuo · muestras',pair(v?.residuals),$('projection'));
}
function ruler() {
  const end = left + width;
  $('range').textContent = left+' – '+end+'  /  '+(cursor === duration ? 'FIN' : cursor);
  $('cursor').max = duration;
  $('cursor').value = cursor;
  $('left').disabled = left === 0;
  $('right').disabled = end === duration;
  $('plus').disabled = width <= 240;
  $('minus').disabled = width >= duration;
  const scale = $('ruler');
  scale.replaceChildren();
  for (let i=0;i<8;i++) element('span',left+Math.round(i*width/8),scale).style.left = i*12.5+'%';
  // A bounded page of observations, never a waveform or an invented track.
  filtered.slice(page*pageSize,(page+1)*pageSize).forEach((r,i) => {
    if (!canLocate(r)) return;
    const [a,b] = r.views[0].ticks;
    if (b <= left || a >= end) return;
    const bar = element('b','',scale);
    bar.classList.toggle('selected',r === selected);
    bar.title = r.key;
    bar.style.left = 100*(Math.max(a,left)-left)/width+'%';
    bar.style.width = 100*(Math.min(b,end)-Math.max(a,left))/width+'%';
    bar.style.top = 23 + i%5*8+'px';
  });
  if (cursor >= left && cursor <= end) element('em','',scale).style.left = Math.min(99.75,100*(cursor-left)/width)+'%';
}
function move(t, span = width) {
  cursor = Math.max(0,Math.min(t,duration));
  width = Math.min(duration,Math.max(240,span));
  left = Math.max(0,Math.min(duration-width,cursor-Math.floor(width/2)));
  ruler();
}
function render() {
  const list = $('rows');
  list.replaceChildren();
  groups.forEach((b,i) => {
    const key = b.dataset.group;
    b.setAttribute('aria-pressed',String(filter === key));
    b.textContent = captions[i]+' '+ordered.filter(r=>key==='all'||group(r)===key).length;
  });
  const start = page * pageSize;
  for (const r of filtered.slice(start,start+pageSize)) {
    const s = r.source;
    const button = element('button','',list);
    button.className = 'row '+group(r);
    button.setAttribute('aria-pressed',String(r === selected));
    for (const value of [show(s.archive_row), show(s.onset), show(s.pitch), statuses[r.status]])
      element('span',value,button);
    button.onclick = () => {
      selected = r;
      for (const b of list.children) b.setAttribute('aria-pressed',String(b===button));
      details();
      ruler();
    };
  }
  if (!filtered.length) element('div','Sin observaciones en esta vista',list).className = 'empty';
  list.scrollTop = 0;
  $('page').textContent = filtered.length ? (start+1)+'–'+Math.min(start+pageSize,filtered.length)+' de '+filtered.length : '0';
  $('prev').disabled = !page;
  $('next').disabled = start+pageSize >= filtered.length;
  details();
  ruler();
}
function selectPage(n) {
  page = n;
  selected = filtered[n*pageSize];
  render();
}
function choose(key) {
  filter = key;
  filtered = ordered.filter(r=>key==='all'||group(r)===key);
  selectPage(0);
}
async function load(reset) {
  const name = $('scenario').value;
  if (reset) {
    model.reset(destination);
    ordered = [];
    duration = width = 32640;
    left = cursor = 0;
    $('tempo').value = '0';
    $('identity').textContent = '';
    choose('all');
  }
  $('verify').disabled = true;
  $('result').textContent = 'Verificando…';
  const receipt = pins[name];
  const result = await model.admit(...packet(name,receipt.rawHash),receipt);
  if (result.status === 'STALE') return;
  $('verify').disabled = false;
  $('result').textContent = result.status;
  if (result.status !== 'ADMITTED') return;
  const {context:c,rows} = result.state;
  $('identity').textContent = [c.project.id,c.project.revision,c.runId,'44.1 → 48 kHz','t1 · 120 → 100 BPM'].join('  /  ');
  duration = width = Number(c.project.durationTicks.raw);
  ordered = [...rows].sort((a,b) => (a.frames?.[0] ?? Infinity)-(b.frames?.[0] ?? Infinity) ||
    (a.key < b.key ? -1 : a.key > b.key ? 1 : 0));
  choose('all');
  if (name === 'mixed') {
    selected = ordered.find(canLocate);
    render();
    move(0,11520);
  }
}
for (const [value,name] of Object.entries(scenarios)) $('scenario').add(new Option(name,value));
$('scenario').onchange = () => load(true);
$('verify').onclick = () => load(false);
$('tempo').onchange = details;
$('locate').onclick = () => move(selected.views[0].ticks[0],Math.min(width,3840));
$('cursor').oninput = e => move(Number(e.target.value));
$('prev').onclick = () => selectPage(page-1);
$('next').onclick = () => selectPage(page+1);
for (const b of groups) b.onclick = () => choose(b.dataset.group);
$('plus').onclick = () => move(cursor,Math.floor(width/2));
$('minus').onclick = () => move(cursor,width*2);
$('left').onclick = () => move(left-width+Math.floor(width/2));
$('right').onclick = () => move(left+width+Math.floor(width/2));
$('home').onclick = () => move(0);
$('fin').onclick = () => move(duration);
load(true);
