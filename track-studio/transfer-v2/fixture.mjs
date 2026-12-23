export function syntheticMidi(steps=64,{offgrid=false,drums=false,tempoChange=false,microseconds=500000}={}){
 const b=(n,k)=>Array.from({length:k},(_,i)=>(n>>>(8*(k-i-1)))&255);
 const vlq=n=>{const a=[n&127];while(n>>=7)a.unshift((n&127)|128);return a;};
 const arr=[],events=[];
 events.push([0,[255,81,3,...b(microseconds,3)]],[0,[255,88,4,4,2,24,8]]);
 if(tempoChange)events.push([120,[255,81,3,...b(600000,3)]]);
 for(let i=0;i<steps;i+=2){const tick=i*120+(offgrid&&i===0?1:0),pitch=44+(i%12),ch=drums?9:0;
 events.push([tick,[144+ch,pitch,88+i%18]],[tick+90,[128+ch,pitch,0]]);
 if(i%8===0&&!drums)events.push([tick,[145,60,78]],[tick+60,[129,60,0]],[tick,[145,64,78]],[tick+60,[129,64,0]]);
 }
 events.sort((a,b)=>a[0]-b[0]);let last=0;
 for(const [t,e] of events){arr.push(...vlq(t-last),...e);last=t;}
 arr.push(0,255,47,0);
 return Uint8Array.from([77,84,104,100,0,0,0,6,0,0,0,1,1,224,77,84,114,107,...b(arr.length,4),...arr]);
}
