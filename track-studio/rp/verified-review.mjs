import {review,exactProducer,exactProfile,proposal} from './adapter.mjs';
import {parse} from './json.mjs';

// Trusted bootstrap supplies the public key, never the incoming envelope.
export function verifiedReview(destination, publicKey) {
  const slot=review(destination);
  let epoch=0;
  const rejected=()=>({status:'REJECTED',code:'ATTESTATION',state:slot.state});
  return {
    reset(next){epoch++;slot.reset(next);},
    get state(){return slot.state;},
    async admit(raw,context,receiptBytes,signature){
      const ticket=++epoch;
      slot.invalidate();
      try {
        if (![raw,context,receiptBytes,signature].every(x=>x instanceof Uint8Array && x.buffer instanceof ArrayBuffer) ||
            raw.length+context.length>16*1024*1024 || receiptBytes.length>8192 || signature.length!==64) return rejected();
        const [r,c,b,s]=[raw,context,receiptBytes,signature].map(x=>new Uint8Array(x));
        if (!await crypto.subtle.verify('Ed25519',publicKey,s,b)) return ticket===epoch?rejected():{status:'STALE',code:'STALE',state:null};
        if(ticket!==epoch)return {status:'STALE',code:'STALE',state:null};
        parse(b); // Reject duplicate keys and malformed tokens before ordinary decoding.
        const receipt=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b));
        if(receipt.producerCommit!==exactProducer || receipt.emissionProfile!==exactProfile || receipt.exportSchema!==proposal ||
           receipt.issuer!=='RP01-QA-PROVIDER' || receipt.execution!=='observed-exact-time')return rejected();
        const result=await slot.admit(r,c,receipt);
        return ticket===epoch?result:{status:'STALE',code:'STALE',state:null};
      }catch{return ticket===epoch?rejected():{status:'STALE',code:'STALE',state:null};}
    }
  };
}
