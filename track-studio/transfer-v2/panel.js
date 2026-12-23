function makeTransferPanel(projectKey,isReviewScenario){
 let p=newProject(),s=0,t=0,i=0,id='felucca',ss=[0],ts=[0,1],accept=false,seal=null,gen=0,message='',info=null;
 const key='seqtik-authored-v1-'+projectKey;
 const slots=()=>{try{return JSON.parse(localStorage.getItem(key)||'{}')}catch(e){throw Error('ALMACENAMIENTO_LOCAL_NO_DISPONIBLE')}};
 const node=(tag,attrs={},...children)=>{const a=document.createElement(tag);for(const [k,v] of Object.entries(attrs))a.setAttribute(k,String(v));a.append(...children);return a;};
 const root=()=>node('section',{id:'fm1-transfer-lab','aria-label':'Editor de composición independiente'});
 const btn=(id,label,fn,disabled=false)=>{const b=node('button',{id,type:'button'},label);b.disabled=disabled;b.onclick=fn;return b;};
 const label=(title,x)=>node('label',{},node('small',{},title),x);
 const row=(...x)=>node('div',{class:'transfer-controls'},...x);
 const sel=(id,options,value,fn)=>{const a=node('select',{id,'aria-label':id});for(const [k,v] of options){const o=node('option',{value:k},v);o.selected=String(k)===String(value);a.append(o);}a.onchange=()=>fn(a.value);return a;};
 const mutate=()=>{gen++;seal=null;info=null;message='';accept=false;};
 const set=(x)=>{p=validateProject(x);s=t=i=0;mutate();};
 function drawMain(){
 const r=root();for(const e of ['click','input','change','keydown'])r.addEventListener(e,ev=>ev.stopPropagation());
 const draw=()=>{
 r.replaceChildren(node('h2',{},'Compositor FM1 · V0.2'),node('p',{class:'transfer-state'},'LABORATORIO VIRTUAL · SIN ENVÍO FÍSICO'));
 if(isReviewScenario){r.append(node('p',{id:'transfer-restricted'},'Observaciones de MUSIC ANALYZER no exportables. Usa una composición independiente.'));return;}
 const action=fn=>{try{fn();}catch(e){message=e.message;}draw();};
 const asyncAction=async fn=>{const ticket=++gen;seal=null;info=null;message='';try{await fn(ticket);}catch(e){if(ticket===gen)message=e.message;}draw();};
 const name=node('input',{id:'transfer-name',value:p.name,maxlength:80,'aria-label':'Nombre del proyecto'});
 name.onchange=()=>action(()=>{p=validateProject({...p,name:name.value});mutate()});
 const tempo=node('input',{id:'transfer-bpm',type:'number',min:40,max:240,value:p.bpm,'aria-label':'Tempo'});
 tempo.onchange=()=>action(()=>{p=validateProject({...p,bpm:Number(tempo.value)});mutate()});
 const download=(value,filename)=>{const url=URL.createObjectURL(new Blob([JSON.stringify(value,null,2)+'\n'],{type:'application/json'}));const a=node('a',{href:url,download:filename});document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),1000);};
 const saveSlot=async(ticket)=>{const e=await packProject(p);if(ticket!==gen)return;const all=slots();all['slot'+slot.value]=e;localStorage.setItem(key,JSON.stringify(all));const back=slots()['slot'+slot.value];await unpackProject(back);message='Proyecto local guardado y releído.';};
 const slot=sel('transfer-slot',[[1,'Proyecto 1'],[2,'Proyecto 2'],[3,'Proyecto 3']],slotIndex,v=>slotIndex=Number(v));
 const file=node('input',{id:'transfer-import-project',type:'file',accept:'.json,application/json','aria-label':'Abrir proyecto JSON'});
 file.onchange=()=>asyncAction(async ticket=>{const f=file.files[0];need(f&&f.size<=256*1024,'PROJECT_SIZE');const b=new Uint8Array(await f.arrayBuffer());strictParse(b);const x=await unpackProject(JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b)));if(ticket===gen){set(x);message='Proyecto verificado y abierto.';}});
 const midi=node('input',{id:'transfer-import-midi',type:'file',accept:'.mid,.midi,audio/midi','aria-label':'Importar MIDI propio'});
 const owner=node('input',{id:'transfer-owner-midi',type:'checkbox'});owner.checked=ownerConfirmed;owner.onchange=()=>{ownerConfirmed=owner.checked;};
 midi.onchange=()=>asyncAction(async ticket=>{need(ownerConfirmed,'Confirma que es un MIDI propio o autorizado');const f=midi.files[0];need(f&&f.size<=2*1024*1024,'MIDI_SIZE');const x=await importMidi(new Uint8Array(await f.arrayBuffer()),p.steps,f.name.slice(0,80));if(ticket===gen){set(x);message='MIDI importado sin cuantizar ataques. Revisa las pérdidas antes de transferir.';}});
 r.append(node('p',{class:'transfer-muted'},'Dos secciones A/B y dos pistas. Longitud de patrón 16, 32 o 64 pasos. Rejilla 4/4 a semicorcheas. Guarda como JSON para copia portátil; los tres espacios locales dependen del navegador. La importación sustituye el borrador solo si pasa todas las comprobaciones.'),
 row(label('NOMBRE',name),label('BPM',tempo),label('PASOS',sel('transfer-length',LENGTHS.map(n=>[n,n+' pasos']),p.steps,n=>action(()=>{p=resize(p,Number(n));i=Math.min(i,p.steps-1);mutate();}))),
 btn('transfer-demo','Frase QA',()=>action(()=>set(demo(p.steps)))),btn('transfer-clear','Nuevo vacío',()=>action(()=>set(newProject('Nueva composición',p.steps))))),
 row(label('ESPACIO LOCAL',slot),btn('transfer-save-project','Guardar / sobrescribir espacio',()=>asyncAction(saveSlot)),btn('transfer-load-project','Abrir espacio',()=>asyncAction(async ticket=>{const e=slots()['slot'+slot.value];need(e,'ESPACIO_VACÍO');const x=await unpackProject(e);if(ticket===gen){set(x);message='Proyecto recuperado.';}})),btn('transfer-export-project','Descargar proyecto JSON',()=>asyncAction(async ticket=>{const e=await packProject(p);if(ticket===gen)download(e,'SEQTIK-PROYECTO.json');})),label('ABRIR JSON',file)),
 row(label('MIDI PROPIO / AUTORIZADO',owner),label('IMPORTAR MIDI',midi)),
 node('p',{class:'transfer-muted'},'MIDI 0/1 PPQ, tempo fijo 4/4, hasta dos combinaciones pista/canal. Rechaza ataques fuera de rejilla, percusión, sustain y solapamientos ambiguos; conserva las duraciones exactas en el JSON. No interpreta SysEx.'));
 r.append(row(label('EDITAR SECCIÓN',sel('transfer-edit-section',[[0,'A'],[1,'B']],s,v=>{s=Number(v);i=0;draw()})),label('EDITAR PISTA',sel('transfer-edit-track',[[0,'Pista 1'],[1,'Pista 2']],t,v=>{t=Number(v);i=0;draw()}))));
 const grid=node('div',{class:'transfer-grid','aria-label':p.steps+' pasos'});
 for(let j=0;j<p.steps;j++){const c=p.cells[s][t][j];const b=btn('transfer-step-'+j,String(j+1).padStart(2,'0')+' · '+(c.map(n=>noteName(n.pitch)).join(' ')||'—'),()=>{i=j;draw()});b.className=c.length?'transfer-on':'';b.setAttribute('aria-pressed',String(i===j));grid.append(b);}
 r.append(grid);
 const c=p.cells[s][t][i],notes=node('input',{id:'transfer-pitches',value:c.map(n=>n.pitch).join(', '),'aria-label':'Alturas MIDI'}),velocity=node('input',{id:'transfer-velocity',type:'number',min:1,max:127,value:c[0]?.velocity||96,'aria-label':'Velocidad MIDI'});
 const apply=()=>action(()=>{p=edit(p,s,t,i,parsePitches(notes.value),Number(velocity.value));mutate()});
 r.append(row(label('PASO '+(i+1)+' · ALTURAS MIDI',notes),label('VELOCIDAD COMÚN',velocity),btn('transfer-apply','Aplicar paso (duración desconocida)',apply),btn('transfer-rest','Silencio',()=>action(()=>{p=edit(p,s,t,i,[],0);mutate()}))));
 if(c.some(n=>n.durationTicks!==null))r.append(node('small',{},'Nota original: '+c.map(n=>n.pitch+' / '+n.durationTicks+' ticks / vel '+n.velocity).join(' · ')+' · editar sustituye esas propiedades.'));
 const ack=node('input',{id:'transfer-accept-loss',type:'checkbox'});ack.checked=accept;ack.onchange=()=>{gen++;seal=null;info=null;accept=ack.checked;draw();};
 r.append(row(label('FIRMWARE',sel('transfer-profile',Object.entries(PROFILE2).map(([k,v])=>[k,k.toUpperCase()+' '+v.version]),id,v=>{id=v;mutate();draw()})),label('SECCIONES',sel('transfer-sections',[['0','A'],['1','B'],['0,1','A + B']],ss.join(','),v=>{ss=v.split(',').map(Number);mutate();draw()})),label('PISTAS',sel('transfer-tracks',[['0','1'],['1','2'],['0,1','1 + 2']],ts.join(','),v=>{ts=v.split(',').map(Number);mutate();draw()})),label('ACEPTO PÉRDIDAS MOSTRADAS',ack)));
 const pending=()=>notes.value!==c.map(n=>n.pitch).join(', ')||Number(velocity.value)!==(c[0]?.velocity||96)||name.value!==p.name||Number(tempo.value)!==p.bpm;
 r.append(row(btn('transfer-preview','Previsualizar',async()=>{if(pending()){message='Aplica primero la edición pendiente.';seal=null;draw();return;}const ticket=++gen;seal=null;message='';info=preview2(p,id,ss,ts,accept);if(!info.errors.length){try{const e=await makePlan(p,id,ss,ts,accept);if(ticket!==gen)return;seal=e;}catch(e){message=e.message;}}draw()}),btn('transfer-download','Descargar plan para emulador',()=>{if(seal&&!pending())download(seal,'SEQTIK-FM1-PLAN-'+id+'.json')},!seal),btn('transfer-send','Enviar al dispositivo · bloqueado',()=>{},true)));
 const out=node('div',{id:'transfer-result',role:'status','aria-live':'polite'});
 if(message)out.append(node('p',{},message));
 if(info)out.append(node('strong',{},(info.errors.length?'BLOCKED':'PREVIEW_ONLY')+' · '+info.noteCount+' notas'),...info.errors.map(x=>node('p',{class:'transfer-error'},x)),...info.warnings.map(x=>node('p',{class:'transfer-muted'},x)));
 if(seal)out.append(node('small',{},seal.sha256));
 r.append(out);
 for(const f of [name,tempo,notes,velocity])f.oninput=()=>{gen++;seal=null;info=null;r.querySelector('#transfer-download').disabled=true;out.textContent='Edición pendiente: aplica antes de previsualizar.';};
 };
 draw();return r;
 }
 let slotIndex=1,ownerConfirmed=false;
 return drawMain;
}
