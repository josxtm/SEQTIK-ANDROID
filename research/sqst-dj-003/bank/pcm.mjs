// Pure host-side PCM checks; no emulator or hardware opened by this module.
export const sizes=Object.freeze([128,256,512,1024]);
export const BLOCK_LIMIT=1024, EVENT_LIMIT=64;
export function interleave(left,right,valid,requested){
 if(!Number.isInteger(requested)||requested<1||requested>BLOCK_LIMIT||!Number.isInteger(valid)||valid<0||valid>requested||left.length<valid||right.length<valid)throw Error('invalid frames');
 const samples=new Float32Array(valid*2);let peak=0,clipped=0,sum=0;
 for(let i=0;i<valid;i++)for(let c=0;c<2;c++){
  const x=(c?right:left)[i];if(!Number.isFinite(x))throw Error('nonfinite PCM');
  samples[2*i+c]=x;peak=Math.max(peak,Math.abs(x));clipped+=Math.abs(x)>=1?1:0;sum+=x*x;
 }
 return {samples,valid,requested,missing:requested-valid,clipped,peak,rms:valid?Math.sqrt(sum/(2*valid)):null};
}
export function framesAtTicks(ticks,tempoNum,tempoDen,rateNum,rateDen){
 const [t,n,d,r,s]=[ticks,tempoNum,tempoDen,rateNum,rateDen].map(BigInt);
 if(t<0n||n<=0n||d<=0n||r<=0n||s<=0n)throw Error('invalid rational');
 const num=t*60n*d*r,den=960n*n*s;return {frame:num/den,remainder:num%den,denominator:den};
}
export class Window {
 #next=0;#active=null;#fault=false;
 constructor(generation){if(!Number.isSafeInteger(generation)||generation<1)throw Error('generation');this.generation=generation;}
 begin(start,frames){if(this.#fault||this.#active||start!==this.#next||!Number.isInteger(frames)||frames<1||frames>BLOCK_LIMIT||!Number.isSafeInteger(start+frames))throw Error('invalid window');this.#active={start,frames,count:0};}
 admit(generation,frame,bytes){const w=this.#active;if(generation!==this.generation)return 'STALE';if(!w||this.#fault)return 'FAULT';if(frame!==w.start)return 'UNSUPPORTED';
  if(!Array.isArray(bytes)||bytes.length!==3||!bytes.every(Number.isInteger)||bytes[0]<0x80||bytes[0]>0xbf||![0x80,0x90,0xb0].includes(bytes[0]&0xf0)||bytes.slice(1).some(x=>x<0||x>127))return 'INVALID';
  if(w.count>=EVENT_LIMIT){this.#fault=true;return 'FULL'}w.count++;return 'QUEUED';}
 finish(valid,discontinuities=0){const w=this.#active;if(!w||!Number.isInteger(valid)||valid<0||valid>w.frames||!Number.isInteger(discontinuities)||discontinuities<0)throw Error('invalid result');this.#next=w.start+w.frames;this.#active=null;if(valid!==w.frames||discontinuities>0)this.#fault=true;return !this.#fault;}
 get fault(){return this.#fault}get next(){return this.#next}
}
export function rateInterval(frames,elapsedMs){if(!Number.isSafeInteger(frames)||frames<0||!Number.isSafeInteger(elapsedMs)||elapsedMs<2)return null;return {low:1000*frames/(elapsedMs+1),high:1000*frames/(elapsedMs-1),provisional:true,note:'coarse virtual clock; queued DMA causes extra uncertainty'};}
