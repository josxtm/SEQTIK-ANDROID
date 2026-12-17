// Single writer. Only the pinned bytes embedded in the hash-protected script
// may enter the module. Never materialize its opaque state from storage.
const lab = {accepted:undefined, alternate:null, busy:false, index:0, status:'READY', code:''};
const trialBpm = isPilot?'100':'120';
async function admit() {
  if (lab.busy) return;
  lab.busy = true;
  render();
  try {
    const bytes = Uint8Array.from(atob(sealed.raw), c => c.charCodeAt(0));
    const result = await ingestSyntheticBatch(bytes,sealed.receipt,sealed.context,lab.accepted);
    lab.status = result.status;
    lab.code = result.diagnostic.code;
    if (result.ok && result.status==='ADMITTED') {
      lab.accepted = result.state;
      lab.index = 0;
      lab.alternate = null;
    }
  } catch {
    lab.status = 'REJECTED';
    lab.code = 'INVALID_INPUT';
  } finally {
    lab.busy = false;
    render();
  }
}
// Alternate timing is displayed only as a numerical comparison. It must not
// change the project clock, cursor, or the positions of the aligned lanes.
function compareTempo() {
  if (!lab.accepted || lab.busy) return;
  if (lab.alternate) {
    lab.alternate = null;
  } else {
    const {context} = sealed;
    const trial = {...context,project:{...context.project,tempoRevision:'trial-'+trialBpm,tempoMap:[{tick:0,bpm:trialBpm}]}};
    const result = reprojectSyntheticState(lab.accepted,trial);
    if (result.ok && result.status==='REPROJECTED') lab.alternate = result.state;
    else {
      lab.status = result.status;
      lab.code = result.diagnostic.code;
    }
  }
  render();
}
function currentRow() {
  return lab.accepted?.batches[0].rows[lab.index];
}
function sampleTicks(view) {
  const n = view.note;
  return n ? n.startTick+'–'+(n.startTick+n.durationTicks) : 'Sin intervalo';
}
function labControls() {
  const labels = {ADMITTED:'Admitido',DUPLICATE:'Sin cambios',REJECTED:'Rechazado',CONFLICT:'Conflicto',READY:'Sin cargar'};
  const status = el('output',{id:'result','data-status':lab.status,'data-code':lab.code,
    title:lab.code},lab.busy?'Verificando…':labels[lab.status]);
  const load = button(lab.accepted?'Revalidar':'Cargar lote sintético',{
    id:'admit','data-compare':'admit','aria-disabled':lab.busy});
  if (!lab.accepted) return [load,status];
  return [load,status,button(trialBpm+' BPM',{id:'trial','data-compare':'trial',title:'Comparar tiempos sin cambiar el proyecto',
    'aria-pressed':!!lab.alternate,'aria-label':'Comparar proyección a '+trialBpm+' BPM',disabled:lab.busy?'':null})];
}
function inspector() {
  const batch = lab.accepted.batches[0];
  const {source,projection,tickView} = currentRow();
  const choice = el('select',{id:'observation','aria-label':'Observación sintética'},
    ...batch.rows.map((r,i) => el('option',{value:i,selected:lab.index===i?'':null},r.source.id)));
  const trial = lab.alternate?.batches[0].rows[lab.index].tickView;
  const fact = (id,name,value) => div('fact',el('small',{},name),el('b',{id},value));
  return div('inspector',
    div('observation',choice,button('Ir',{id:'locate','data-compare':'locate',
      'aria-label':'Ir al inicio de la observación', disabled:tickView.note?null:''})),
    fact('origin',source.assetId+' · frames',source.startFrame+'–'+source.endFrame),
    fact('samples','Muestras · 48 kHz',projection.startProjectSample+'–'+projection.endProjectSample),
    fact('values','Vel. / confianza',String(source.velocity)+' / '+String(source.confidence)),
    fact('ticks','Ticks · original',sampleTicks(tickView)),
    fact('trialTicks',trial?'Ticks · '+trialBpm+' BPM':'Altura / pista',trial?sampleTicks(trial):source.pitch+' / '+source.trackId));
}
