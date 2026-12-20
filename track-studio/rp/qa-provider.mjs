// Run only on a trusted isolated QA host. Config is operator-owned, not importer input.
import {readFileSync,writeFileSync,mkdtempSync,rmSync,realpathSync,mkdirSync,renameSync,lstatSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
import {createHash,sign,createPrivateKey} from 'node:crypto';
import {join,resolve,dirname,basename} from 'node:path';
import {tmpdir} from 'node:os';
const pin='d5cf7cb66f4b8f38c4ca704c723fcdf9ff820721';
const schema='FM1-CANDIDATE-EXPORT-PROPOSAL/0';
const hash=b=>createHash('sha256').update(b).digest('hex');
const check=(v,m)=>{if(!v)throw Error(m)};
const cfg=JSON.parse(readFileSync(process.argv[2],'utf8'));
const root=realpathSync(cfg.checkout),python=realpathSync(cfg.python);
const git=(...args)=>execFileSync('git',['-C',root,...args],{encoding:'utf8'}).trim();
const verifyCheckout=()=>{check(git('rev-parse','HEAD')===pin,'producer pin');check(!git('status','--porcelain','--untracked-files=all'),'dirty checkout');};
verifyCheckout();
const wav=readFileSync(cfg.wav),archive=readFileSync(cfg.archive);
check(hash(wav)===cfg.wavSha256&&hash(archive)===cfg.archiveSha256,'unapproved fixture');
const dir=mkdtempSync(join(tmpdir(),'rp01-qa-'));
try{
 const w=join(dir,'fixture.wav'),a=join(dir,'fixture.zip'),o=join(dir,'observations.json');
 writeFileSync(w,wav,{mode:0o400});writeFileSync(a,archive,{mode:0o400});
 const script=join(root,'fm1-music-analizer/hybrid/export_candidates.py');
 execFileSync(python,['-E','-s','-B',script,w,a,'--out',o,'--exact-time'],{cwd:dir,timeout:120000,stdio:'pipe'});
 verifyCheckout();
 check(hash(readFileSync(w))===cfg.wavSha256&&hash(readFileSync(a))===cfg.archiveSha256,'fixture changed');
 const raw=readFileSync(o),out=JSON.parse(raw);
 check(out.schema===schema&&out.source.wav_sha256===cfg.wavSha256&&out.source.archive_sha256===cfg.archiveSha256,'output provenance');
 // Context template comes from the trusted QA operator; never from an import request.
 const c=JSON.parse(readFileSync(cfg.contextTemplate,'utf8'));
 check(c.kind==='synthetic'&&c.producerCommit===pin&&c.exportSchema===schema&&c.wavSha256===cfg.wavSha256&&c.archiveSha256===cfg.archiveSha256,'context provenance');
 c.candidateExportSha256=hash(raw);
 const ctx=Buffer.from(JSON.stringify(c)),now=Date.now();
 const receipt=Buffer.from(JSON.stringify({issuer:'RP01-QA-PROVIDER',execution:'observed-exact-time',scope:'synthetic-review',authorized:true,principal:c.principal,runId:c.runId,batchId:c.batchId,projectId:c.project.id,revision:c.project.revision,tempoRevision:c.project.tempo.revision,producerCommit:pin,emissionProfile:'exact-time',exportSchema:schema,rawHash:hash(raw),contextHash:hash(ctx),validFrom:now,expiresAt:now+300000}));
 const key=createPrivateKey(readFileSync(cfg.privateKey));check(key.asymmetricKeyType==='ed25519','key type');
 const signature=sign(null,receipt,key);
 const dest=resolve(cfg.outputDir),parent=realpathSync(dirname(dest)),target=join(parent,basename(dest)),lock=target+'.rp01-lock';
 mkdirSync(lock,{mode:0o700});
 let stage;
 try {
  try {lstatSync(target);throw Error('destination exists');}catch(e){if(e.code!=='ENOENT')throw e;}
  stage=mkdtempSync(join(parent,'.rp01-envelope-'));
  for(const [name,bytes] of [['observations.json',raw],['context.json',ctx],['receipt.json',receipt],['receipt.sig',signature]])writeFileSync(join(stage,name),bytes,{flag:'wx',mode:0o600});
  renameSync(stage,target);stage=undefined;
 }finally{if(stage)rmSync(stage,{recursive:true,force:true});rmSync(lock,{recursive:true,force:true});}
}finally{rmSync(dir,{recursive:true,force:true});}
