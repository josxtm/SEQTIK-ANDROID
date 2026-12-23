/* Injected only by the optional candidate build. The existing project and RP are read-only. */
function makeTransferPanel(projectKey, isReviewScenario) {
  const draft=createAuthoredDraft(projectKey);
  let profileId='felucca', selectedSections=[0,1], selectedTracks=[0,1], s=0,t=0,i=0;
  let generation=0, envelope=null, message='', preview=null;
  const make=(tag,attrs={},...children)=>{
    const node=document.createElement(tag);for(const [k,v] of Object.entries(attrs)){if(v!==null)node.setAttribute(k,String(v));}
    node.append(...children);return node;
  };
  const button=(id,label,fn,disabled=false)=>{
    const b=make('button',{id,type:'button'},label);b.disabled=disabled;b.addEventListener('click',fn);return b;
  };
  const label=(title,node)=>make('label',{},make('small',{},title),node);
  const choice=(id,options,value,fn)=>{
    const input=make('select',{id,'aria-label':id});
    for(const [key,name] of options){const opt=make('option',{value:key},name);opt.selected=String(value)===String(key);input.append(opt);}
    input.addEventListener('change',()=>fn(input.value));return input;
  };
  const change=()=>{generation++;envelope=null;preview=null;message='';};
  function render(){
    const root=make('section',{id:'fm1-transfer-lab','aria-label':'Composición de práctica y vista previa FM1'});
    // Do not hand authoring buttons to the legacy panel's track/cursor dispatcher.
    for(const evt of ['click','input','change','keydown'])root.addEventListener(evt,event=>event.stopPropagation());
    const draw=()=>{
      root.replaceChildren(make('h2',{},'Enviar al FM-1 · Laboratorio'),make('p',{class:'transfer-state'},'V0.1 · PREVISUALIZACIÓN SIN ENVÍO · FM1 DISCONNECTED'));
      if(isReviewScenario){
        root.append(make('p',{id:'transfer-restricted'},'La revisión de MUSIC ANALYZER no admite exportación. Cambia a la práctica sintética de TRACK STUDIO.'));
        return;
      }
      const st=draft.snapshot();
      root.append(make('p',{class:'transfer-muted'},'Borrador de práctica independiente. No importa observaciones ni toca las pistas del proyecto. Dos secciones de un compás, dos pistas, dieciséis pasos. Se restablece si cierras o recargas.'));
      const chooser=make('div',{class:'transfer-controls'});
      const tempo=make('input',{id:'transfer-bpm',type:'number',min:40,max:240,step:1,value:st.bpm,'aria-label':'Tempo de práctica'});
      tempo.addEventListener('change',()=>{try{if(!/^[0-9]{2,3}$/.test(tempo.value))throw Error('Tempo entero requerido');draft.setTempo(Number(tempo.value));change();}catch(e){change();message=String(e.message);}draw();});
      chooser.append(label('FIRMWARE',choice('transfer-profile',Object.entries(profiles).map(([id,p])=>[id,p.name+' '+p.version]),profileId,v=>{profileId=v;change();draw();})),
       label('BPM',tempo),
       label('SECCIONES A ENVIAR',choice('transfer-sections',[['0','A'],['1','B'],['0,1','A + B']],selectedSections.join(','),v=>{selectedSections=v.split(',').map(Number);change();draw();})),
       label('PISTAS A ENVIAR',choice('transfer-tracks',[['0','Pista 1'],['1','Pista 2'],['0,1','Pistas 1 + 2']],selectedTracks.join(','),v=>{selectedTracks=v.split(',').map(Number);change();draw();})));
      root.append(chooser);
      const edit=make('div',{class:'transfer-controls'});
      edit.append(label('EDITAR SECCIÓN',choice('transfer-edit-section',[[0,'A'],[1,'B']],s,v=>{s=Number(v);i=0;draw();})),
        label('EDITAR PISTA',choice('transfer-edit-track',[[0,'Pista 1'],[1,'Pista 2']],t,v=>{t=Number(v);i=0;draw();})),
        button('transfer-demo','Cargar frase QA',()=>{draft.demo();change();draw();}),
        button('transfer-clear','Vaciar borrador',()=>{draft.clear();change();draw();}));
      root.append(edit);
      const grid=make('div',{class:'transfer-grid','aria-label':'16 pasos'});
      st.cells[s][t].forEach((c,j)=>{
        const b=button('transfer-step-'+j,String(j+1).padStart(2,'0')+' · '+(c.pitches.map(noteName).join(' ')||'—'),()=>{i=j;draw();});
        b.className=c.pitches.length?'transfer-on':'';
        b.setAttribute('aria-pressed',String(i===j));grid.append(b);
      });
      root.append(grid);
      const cur=st.cells[s][t][i];
      const input=make('input',{id:'transfer-pitches',value:cur.pitches.join(', '),placeholder:'Ej. 48, 51, 55','aria-label':'Alturas MIDI'});
      const vel=make('input',{id:'transfer-velocity',type:'number',min:1,max:127,step:1,value:cur.velocity||96,'aria-label':'Velocidad MIDI'});
      const form=make('div',{class:'transfer-controls'});
      form.append(label('PASO '+(i+1)+' · ALTURAS MIDI',input),label('VELOCIDAD COMÚN',vel),
        button('transfer-apply','Aplicar paso',()=>{try{const notes=parsePitches(input.value);if(notes.length&&!/^[0-9]{1,3}$/.test(vel.value))throw Error('Velocidad entera requerida');draft.setStep(s,t,i,notes,notes.length?Number(vel.value):0);change();}catch(e){change();message=String(e.message);}draw();}),
        button('transfer-rest','Silencio',()=>{draft.setStep(s,t,i,[],0);change();draw();}));
      root.append(form);
      // Any uncommitted editing invalidates the plan as a fail-closed guard.
      for(const field of [input,vel,tempo])field.addEventListener('input',()=>{change();root.querySelector('#transfer-download').disabled=true;root.querySelector('#transfer-result').textContent='Edición pendiente: aplica el paso o modifica el tempo y vuelve a previsualizar.';});
      const actions=make('div',{class:'transfer-controls'});
      actions.append(button('transfer-preview','Previsualizar',async()=>{
        // Do not silently drop unsaved step changes.
        if(input.value!==cur.pitches.join(', ')||(Number(vel.value)!==(cur.velocity||96))||Number(tempo.value)!==st.bpm){change();message='Aplica primero la edición pendiente.';draw();return;}
        const ticket=++generation;envelope=null;preview=draft.preview(profileId,selectedSections,selectedTracks);message='';
        if(!preview.plan){draw();return;}
        try{const x=await draft.seal(profileId,selectedSections,selectedTracks);if(ticket!==generation)return;envelope=x;}
        catch(e){if(ticket!==generation)return;message=String(e.message);}
        draw();
      }),button('transfer-download','Descargar plan QA JSON',()=>{
        if(!envelope||envelope.plan.source.revision!==draft.snapshot().revision)return;
        const blob=new Blob([JSON.stringify(envelope,null,2)+'\n'],{type:'application/json'});
        const url=URL.createObjectURL(blob);const a=make('a',{href:url,download:'SEQTIK-FM1-PREVIEW-'+envelope.plan.firmware.id+'.json'});
        document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),1000);
      },!envelope),button('transfer-send','Enviar al dispositivo · bloqueado',()=>{},true));
      root.append(actions);
      const out=make('div',{id:'transfer-result',role:'status','aria-live':'polite'});
      if(message)out.append(make('p',{class:'transfer-error'},message));
      if(preview){
        out.append(make('strong',{},preview.status+' · '+preview.noteCount+' notas · '+preview.activeCells+' pasos activos'),
          ...preview.errors.map(e=>make('p',{class:'transfer-error'},e)),...preview.warnings.map(w=>make('p',{class:'transfer-muted'},w)));
        if(envelope)out.append(make('small',{},'SHA-256 del plan: '+envelope.sha256));
      }else if(!message)out.append(make('p',{class:'transfer-muted'},'Primero programa las notas de práctica y previsualiza la selección.'));
      root.append(out);
    };
    draw();return root;
  }
  return render;
}
