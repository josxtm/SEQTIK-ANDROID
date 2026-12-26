// A real-session campaign consumer. No direct CLI, no embedded engine/firmware, no synthetic producer.
// A separately approved supervisor must open/destroy the session and capture return privately.
import {createHash} from 'node:crypto';
import {performance} from 'node:perf_hooks';
import {sizes,rateInterval} from './pcm.mjs';
const NOTE=60,FRAME_CAP=44100*15; // one isolated note at a time; diagnostic only
function summary(values){if(!values.length)return null;const sorted=values.slice().sort((a,b)=>a-b);return {min:sorted[0],median:sorted[Math.floor(sorted.length/2)],max:sorted.at(-1),p95:sorted[Math.ceil(.95*sorted.length)-1]}}
export async function level1(session,{assertAdmitted,signal}={}){
 if(typeof assertAdmitted!=='function')throw Error('admission absent');await assertAdmitted();
 const check=()=>{if(signal?.aborted)throw Error('cancelled')};let records=[],start=0;
 try {
 let warm=[];for(let i=0;i<64;i++){check();const x=session.warmup(1024);warm.push(x);if(x.halted)throw Error('halt in warmup');if(i>=8&&warm.slice(-4).every(v=>v.valid===1024))break}
 if(warm.length<4||!warm.slice(-4).every(v=>v.valid===1024))throw Error('no sustained warmup');
 const gen=session.generation,hash=createHash('sha256');let validTotal=0,virtualTotal=0,clipTotal=0,missing=0,stars=0;const cpu0=process.cpuUsage(),wall0=performance.now();
 const render=(frames,bytes,label)=>{check();if(start+frames>FRAME_CAP)throw Error('campaign frame budget');let events=bytes?[{generation:gen,frame:start,bytes}]:[];const x=session.render(start,frames,events);const b=Buffer.alloc(x.samples.length*4);for(let n=0;n<x.samples.length;n++)b.writeFloatLE(x.samples[n],n*4);hash.update(b);const row={label,start,frames,valid:x.valid,peak:x.peak,rms:x.rms,clipped:x.clipped,missing:x.missing,elapsedMs:x.elapsedMs,virtualMs:x.virtualMs,starved:x.starved,continuous:x.continuous,statuses:x.statuses};records.push(row);start+=frames;validTotal+=x.valid;virtualTotal+=x.virtualMs;clipTotal+=x.clipped;missing+=x.missing;stars+=x.starved;if(!x.continuous||x.halted)throw Error('continuity failed');return row};

  // Progress sizes within one admitted instance. Each test has quiet baseline, isolated note, release.
  for(const size of sizes){const blocks=Math.ceil(44100*.20/size);for(let i=0;i<blocks;i++)render(size,null,'baseline');for(let i=0;i<blocks;i++)render(size,i===0?[0x90,NOTE,64]:null,'note');for(let i=0;i<blocks;i++)render(size,i===0?[0x80,NOTE,0]:null,'release')}
  // Distinct isolated diagnostic pitches/velocities, not a musical phrase. Analysis remains pending.
  for(const [note,velocity] of [[48,32],[72,100]]){for(let i=0;i<12;i++)render(512,i===0?[0x90,note,velocity]:null,'diagnostic-note');for(let i=0;i<12;i++)render(512,i===0?[0x80,note,0]:null,'diagnostic-release')}
  const panic=session.panic();for(let i=0;i<32;i++)render(512,null,'panic-tail');
  const cpu=process.cpuUsage(cpu0);return {schema:'sqst.audio.level1/v1',generation:gen,nominalHz:44100,effectiveHz:null,coarseRate:rateInterval(validTotal,virtualTotal),warm,records,validTotal,virtualTotal,clipTotal,missing,starved:stars,wallMs:performance.now()-wall0,cpuMicros:cpu.user+cpu.system,rssBytes:process.memoryUsage().rss,blockWallMs:summary(records.map(x=>x.elapsedMs)),pcmSha256:hash.digest('hex'),panic,notes:'Diagnostics only; UART alignment, actual sample rate, pitch/velocity and panic require independent assessment; host RSS includes Node; no hardware observation.'};
 }finally{session.close()}
}
