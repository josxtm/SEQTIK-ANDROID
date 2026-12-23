/* Only diagnostic consistency. Never authentication or physical permission. */
export async function inspectReceipt(envelope,journal,proof,hashBytes){
 const check=(v,code)=>{if(!v)throw Error(code)},sha=s=>typeof s==='string'&&/^[0-9a-f]{64}$/.test(s);
 const p=envelope?.plan,m=p?.selectionMap,b=journal?.before,a=journal?.after;
 check(envelope?.schema==='seqtik.fm1-transfer-envelope/v1'&&sha(envelope.sha256)&&p?.scope==='LAB_ONLY_NO_TX'&&p?.physicalTxAllowed===false,'PLAN_NOT_SEALED');
 check(journal?.schema==='seqtik.virtual-journal/v1'&&journal.planSha256===envelope.sha256&&/^[a-f0-9]{32}$/.test(journal.id),'PLAN_MISMATCH');
 const ptr=x=>x?.schema==='seqtik.virtual-target/v1'&&x.scope==='VIRTUAL_ONLY'&&x.profile===m.firmware&&x.version===p.preview.version&&/^[a-f0-9]{32}$/.test(x.targetId)&&Number.isSafeInteger(x.generation)&&x.generation>=0&&sha(x.snapshotSha256);
 check(ptr(b),'TARGET_MISMATCH');
 if(!['COMMITTED','RECOVERED_COMMITTED','ROLLED_BACK'].includes(journal.state))return {status:'NOT_COMMITTED',state:String(journal.state),generation:b.generation,backup:b.snapshotSha256};
 check(ptr(a)&&a.targetId===b.targetId&&a.generation===b.generation+1&&sha(journal.stageReceiptSha256),'GENERATION');
 check(proof instanceof Uint8Array&&proof.length<=2*1024*1024,'STAGE_RECEIPT_REQUIRED');
 check(await hashBytes(proof)===journal.stageReceiptSha256,'STAGE_HASH');
 const r=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(proof));
 check(r.status==='PASS'&&r.profile===b.profile&&r.version===b.version&&r.planSha256===envelope.sha256&&r.snapshotSha256===a.snapshotSha256&&r.notes===p.preview.noteCount&&r.cells===p.preview.grid.flat().reduce((n,t)=>n+t.length,0)&&r.verifiedReopen===true&&r.physicalTxAllowed===false,'STAGE_MISMATCH');
 let generation=a.generation;
 if(journal.state==='ROLLED_BACK'){const z=journal.rollback;check(ptr(z)&&z.targetId===b.targetId&&z.generation===a.generation+1&&z.snapshotSha256===b.snapshotSha256,'ROLLBACK_MISMATCH');generation=z.generation;}
 return {status:'CONSISTENT_UNAUTHENTICATED_VIRTUAL',state:journal.state,generation,notes:r.notes,cells:r.cells,backup:b.snapshotSha256,staged:a.snapshotSha256};
}
