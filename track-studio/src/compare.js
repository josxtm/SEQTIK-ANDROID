// Display-only traces. Samples of a fixed mathematical pattern on the tick grid.
// No PCM, inferred signal, device, timer or second playhead.
const comparison = {stem:'audio-0', peaks:true};
function trace(seed, from, to) {
  const shape = el('div',{class:state.span>=8*bar?'peaks dense':'peaks','aria-label':'Picos sintéticos sin PCM'});
  if (!comparison.peaks) return shape;
  const stride = 60;
  const stop = Math.min(state.start+state.span,to);
  for (let tick=Math.max(state.start,from); tick<stop; tick+=stride) {
    const i = tick/stride;
    const pulse = (1-(i%16)/16)**2;
    const ripple = Math.abs(Math.sin(i*1.7+seed)*Math.cos(i*0.39+seed));
    const height = 0.06+0.8*(pulse*0.56+ripple*0.44);
    const style = interval(tick,Math.min(tick+stride,stop));
    shape.append(el('i',{style:{...style, height:pct(height)}}));
  }
  return shape;
}
function compareAction(action) {
  if (action === 'admit') return admit();
  if (action === 'trial') return compareTempo();
  if (action === 'locate') {
    const n = currentRow()?.tickView.note;
    if (n) {
      selectTrack(n.trackId);
      seek(n.startTick);
    }
    return;
  }
  if (action === 'peaks') {
    comparison.peaks = !comparison.peaks;
    render();
  }
}
function compareView() {
  const t = selected(), audio = tracks.filter(item=>item.kind==='audio');
  const stem = audio.find(item=>item.id===comparison.stem) ?? audio[0];
  const clip = stem?.clips?.length ? bounds[stem.clips[0].id] : null;
  const label = (name,desc) => div('sourceLabel',el('b',{},name),el('span',{},desc));
  const placeholder = (ink, ...items) => el('div',{class:'lane placeholder',style:{'--ink':ink}},...items);
  const rows = [
    label('Original','Referencia · sin PCM'),placeholder('#75c7fc',isPilot?div('unavailable','PCM no disponible'):trace(1,0,end)),
    label('Stem',stem?stem.name+' · sin PCM':'No disponible'),placeholder(stem?color(stem):'#94a3b8',clip?trace(4,clip.start,clip.end):div('unavailable','Sin stem ni clip')),
    label('Notas',t.kind==='midi'?t.name:'Elige pista MIDI'),row(t,'lane',...(t.kind==='midi'?notes(t,false):[])),
    label('Reconstrucción','Ausente · sin PCM'),placeholder('#c4a4ff',div('unavailable','Sin reconstrucción'))
  ];
  if (lab.accepted) {
    const {source,tickView} = currentRow();
    const n = tickView.note;
    const style = n && interval(n.startTick,n.startTick+n.durationTicks);
    const marker = style ? el('span',{id:'preview',style,title:source.id}) :
      div('previewEmpty',n ? 'Fuera de ventana' : 'Sin duración en ticks');
    rows.push(label('Observación',source.id+' · '+source.trackId),placeholder('#ffd078',marker));
  }
  const stemPicker = el('select',{id:'stem','aria-label':'Stem de referencia',disabled:audio.length?null:''},
    ...(!audio.length?[el('option',{},'Sin stem')]:audio.map(a =>
      el('option',{value:a.id,selected:a===stem?'':null},a.name))));
  const controls = div('compareBar',
    button('Picos sintéticos',{id:'peaks','data-compare':'peaks','aria-pressed':comparison.peaks&&!isPilot,disabled:isPilot?'':null}),
    stemPicker,...labControls(),el('small',{},lab.accepted?'SOLO LECTURA · SIN PCM':isPilot?'SIN PCM · SIN STEM':'PATRONES DE PRUEBA · SIN PCM'));
  return div(lab.accepted?'comparison loaded':'comparison',timeGrid('compare','COMPARACIÓN',rows),
    controls,...(lab.accepted?[inspector()]:[]));
}
