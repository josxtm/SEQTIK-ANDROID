import {readFileSync,writeFileSync,mkdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
import {fileURLToPath} from 'node:url';
import {dirname,resolve} from 'node:path';
const studio=resolve(dirname(fileURLToPath(import.meta.url)),'..');
process.chdir(studio);
// Existing default build remains byte-identical. No modification of original GUI source.
execFileSync(process.execPath,['build.mjs'],{stdio:'inherit'});
const html=readFileSync('dist/track-studio.html','utf8');
const input=html.match(/<script type="module">([\s\S]*?)<\/script>/);
assert.ok(input,'module missing');
const sha=(s,encoding='hex')=>createHash('sha256').update(s).digest(encoding);
assert.ok(html.includes('sha256-'+sha(input[1],'base64')),'base CSP');
const core=readFileSync('transfer/planner.mjs','utf8').replace(/^export /gm,'');
const core2=readFileSync('transfer-v2/project.mjs','utf8').replace(/^export /gm,'');
const midi=readFileSync('transfer-v2/midi.mjs','utf8').replace(/^import .*\n/gm,'').replace(/^const (need|int)=.*\n/gm,'').replace(/^export /gm,'');
const strict=readFileSync('rp/json.mjs','utf8').replace(/^export /gm,'');
const ui='const strictParse=(()=>{'+strict+';return parse;})();\n'+core2+'\n'+midi+'\n'+readFileSync('transfer-v2/panel.js','utf8');
const anchor='const panels = {Arrange:arrangeView, Piano:pianoView, Comparar:compareView,\n  Steps:stepsView, Mixer:mixerView, FM1:fmView};';
assert.equal(input[1].split(anchor).length,2,'baseline hook drift');
const hook='const transferPanel = (()=>{\n'+core+'\n'+ui+'\nreturn makeTransferPanel(project.id,isPilot);\n})();\n'
  + `let transferOpen = false;
function transferView() {
  if(!transferOpen){
    const routes=fmView();
    const h=routes.firstElementChild;
    const open=button('Transferencia FM1',{id:'transfer-open',type:'button'});
    open.addEventListener('click',event=>{event.stopPropagation();transferOpen=true;render();$('transfer-back')?.focus();});
    h.firstElementChild.replaceWith(div('transfer-launch',el('small',{},'PISTA'),open));
    return routes;
  }
  const back=button('Volver a rutas',{id:'transfer-back',type:'button'});
  back.addEventListener('click',event=>{event.stopPropagation();transferOpen=false;render();$('transfer-open')?.focus();});
  return div('fm-transfer-wrap',back,transferPanel());
}
`+anchor.replace('FM1:fmView','FM1:transferView');
const script=input[1].replace(anchor,()=>hook);
assert.doesNotMatch(script,/<\/script/i);
const css=readFileSync('transfer-v2/panel.css','utf8');
assert.doesNotMatch(css,/<\/style/i);
const result=html.replace(input[0],()=>'<script type="module">'+script+'</script>')
 .replace('sha256-'+sha(input[1],'base64'),'sha256-'+sha(script,'base64'))
 .replace('</style>',()=>css+'\n</style>')
 .replace('<title>SEQTIK · Track Studio V0.3</title>','<title>SEQTIK · Track Studio V0.3 · FM1 Transfer Lab V0.2</title>');
mkdirSync('dist',{recursive:true});writeFileSync('dist/track-studio-fm1-transfer-v2.html',result);
console.log('base_sha256',sha(html));console.log('candidate_sha256',sha(result));
