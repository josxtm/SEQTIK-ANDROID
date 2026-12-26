// Candidate adapter; not a CLI. The caller must be an admitted, isolated supervisor.
// This file is NOT executed against firmware during SQST-003 pre-admission.
import {createHash} from 'node:crypto';
import {performance} from 'node:perf_hooks';
import {interleave,Window} from './pcm.mjs';
const SHA=x=>createHash('sha256').update(x).digest('hex');
export const PINS=Object.freeze({engine:'02b623a0d59d280ccbd37dc0d491f9b2295bee9f2ed71562fb1d79de61a34de6',firmware:'fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe'});
// Separate binding, not exported initialisation program. No admission proof is minted here.
export async function openInAdmittedSupervisor({wasm,firmware,generation,assertAdmitted}){
 if(typeof assertAdmitted!=='function')throw Error('external admission absent');
 await assertAdmitted({profile:'STOCK_AUDIO_R1',pins:PINS,generation});
 if(!Number.isSafeInteger(generation)||generation<1)throw Error('generation');
 if(wasm.byteLength!==3696264||firmware.byteLength!==610286||SHA(wasm)!==PINS.engine||SHA(firmware)!==PINS.firmware)throw Error('input pin');
 const mod=await WebAssembly.compile(wasm);
 // No guest JIT: reject any attempt to use the import, not a fallback compiler.
 const i=await WebAssembly.instantiate(mod,{env:{fm1_jit_compile(){throw Error('guest JIT forbidden')}}});
 let e=i.exports; e.fm1_jit(0,0);e.fm1_ahead(0);
 const ptr=e.fm1_alloc(firmware.byteLength);if(!ptr)throw Error('allocation');
 new Uint8Array(e.memory.buffer,ptr,firmware.byteLength).set(firmware);
 if(e.fm1_boot_fwsc(ptr,firmware.byteLength,0,0,240)!==0||e.fm1_halted())throw Error('boot failure');
 const w=new Window(generation);let closed=false,warmCount=0,renderStarted=false;
 const live=()=>{if(closed||!e)throw Error('closed')};
 // Boot warm-up is external and bounded; no promise of a valid buffer immediately after load.
 return {generation,nominalHz:44100,effectiveHz:null,capabilities:[],
  warmup(frames=1024){live();if(renderStarted||++warmCount>64)throw Error('warmup budget');if(!Number.isInteger(frames)||frames<1||frames>1024)throw Error('frames');const valid=e.fm1_render(frames,20000000);return {valid,virtualMs:e.fm1_ms(),halted:!!e.fm1_halted(),starved:e.fm1_starved()}},
  render(start,frames,events=[]){live();if(!Array.isArray(events)||events.length>64)throw Error('event budget');renderStarted=true;w.begin(start,frames);let statuses=[];for(const ev of events){const status=w.admit(ev.generation,ev.frame,ev.bytes);statuses.push(status);if(status!=='QUEUED')throw Error(status)}
   // Validate all admitted events before delivery; no partial event list on invalid input.
   const t0=performance.now(),ms0=e.fm1_ms(),s0=e.fm1_starved();
   for(const ev of events)for(const b of ev.bytes)e.fm1_midi(b);
   const valid=e.fm1_render(frames,20000000),elapsedMs=performance.now()-t0;
   const pcm=interleave(new Float32Array(e.memory.buffer,e.fm1_out_l(),frames),new Float32Array(e.memory.buffer,e.fm1_out_r(),frames),valid,frames);
   const starved=e.fm1_starved()-s0,halted=!!e.fm1_halted();const continuous=w.finish(valid,starved+(halted?1:0));
   return {...pcm,elapsedMs,virtualMs:e.fm1_ms()-ms0,starved,halted,continuous,statuses};},
  panic(){live();for(let c=0;c<16;c++){e.fm1_midi(0xb0|c);e.fm1_midi(120);e.fm1_midi(0)}return 'QUEUED_UNVERIFIED'},
  close(){closed=true;e=null; /* supervisor destroys Worker/process and confirms cleanup */}
 };
}
