import {readFileSync,writeFileSync} from 'node:fs';import {execFileSync} from 'node:child_process';import {createHash} from 'node:crypto';import {dirname,resolve} from 'node:path';import {fileURLToPath} from 'node:url';import assert from 'node:assert/strict';
const root=dirname(fileURLToPath(import.meta.url)),studio=resolve(root,'..');process.chdir(studio);
// Build V0.3 intact, then opt-in V0.4 adds receipt display only.
execFileSync(process.execPath,['transfer-v3/build.mjs'],{stdio:'inherit'});
const html=readFileSync('dist/track-studio-fm1-transfer-v3.html','utf8'),match=html.match(/<script type="module">([\s\S]*?)<\/script>/);
const H=(b,encoding='hex')=>createHash('sha256').update(b).digest(encoding);
assert.ok(match&&html.includes('sha256-'+H(match[1],'base64')));
let s=match[1];const replace=(a,b)=>{assert.equal(s.split(a).length,2,'HOOK '+a);s=s.replace(a,()=>b)};
replace('function makeTransferPanel(projectKey,isReviewScenario){',readFileSync('transfer-v4/receipt.mjs','utf8').replace(/^export /gm,'')+'\nfunction makeTransferPanel(projectKey,isReviewScenario){');
replace('Compositor FM1 · V0.3','Compositor FM1 · V0.4');
replace(' r.append(out);\n for(const f of [name,tempo,notes,velocity])',` r.append(out);
 const lab=node('section',{id:'transfer-safe-lab','aria-label':'Transferencia segura virtual'},node('h3',{},'V0.4 · Transferencia segura en laboratorio'),
 node('p',{class:'transfer-muted'},'1. Descarga el plan. 2. Inicializa destino virtual y prepara respaldo. 3. Comprueba identidad y generación. 4. Ejecuta en la copia, verifica reapertura y publica. 5. Recupera o revierte la copia virtual según el diario. No hay envío al FM-1 físico desde esta aplicación.'));
 const files=node('input',{id:'transfer-receipt-files',type:'file',multiple:'multiple',accept:'.json,application/json','aria-label':'Diario y recibo de etapa'});files.disabled=!seal;
 const result=node('div',{id:'transfer-receipt-result',role:'status'},'Comprobación de estructura e integridad solamente; no es autenticación ni permiso de escritura.');
 files.onchange=async()=>{const active=seal,ticket=gen;try{
  if(!active||pending())throw Error('PLAN_PENDIENTE');
  const items=Array.from(files.files);if(items.length<1||items.length>2||items.some(x=>x.size>2*1024*1024))throw Error('ELIGE_DIARIO_Y_RECIBO');
  let j=null,proof=null;
  for(const item of items){const b=new Uint8Array(await item.arrayBuffer());strictParse(b);const a=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b));if(a.schema==='seqtik.virtual-journal/v1'){if(j)throw Error('DIARIO_DUPLICADO');j=a;}else{if(proof)throw Error('RECIBO_DUPLICADO');proof=b;}}
  if(!j)throw Error('DIARIO_AUSENTE');
  const x=await inspectReceipt(active,j,proof,hashText);if(ticket!==gen)return;
  result.textContent=x.status+' · '+x.state+' · generación '+x.generation+(x.notes!==undefined?' · '+x.notes+' notas / '+x.cells+' celdas':'')+' · respaldo '+x.backup+' · SIN TX FÍSICO';
 }catch(e){if(ticket===gen)result.textContent='RECHAZADO · '+e.message;}};
 lab.append(label('DIARIO LOCAL journal.json Y stage-receipt.json',files),result);r.append(lab);
 for(const f of [name,tempo,notes,velocity])`);
replace("r.querySelector('#transfer-download').disabled=true;out.textContent=", "r.querySelector('#transfer-download').disabled=true;files.disabled=true;result.textContent='Recibo invalidado por edición';out.textContent=");
assert.doesNotMatch(s,/<\/script/i);
const result=html.replace(match[0],()=>'<script type="module">'+s+'</script>').replace('sha256-'+H(match[1],'base64'),'sha256-'+H(s,'base64')).replace('FM1 Transfer Lab V0.3</title>','FM1 Transfer Lab V0.4</title>');
writeFileSync('dist/track-studio-fm1-transfer-v4.html',result);
console.log('v3_sha256',H(html),'v4_sha256',H(result));
