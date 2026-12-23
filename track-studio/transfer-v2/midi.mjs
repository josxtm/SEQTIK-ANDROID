import {LENGTHS,newProject,validateProject,hashText} from "./project.mjs";
const need=(ok,code)=>{if(!ok)throw Error(code)};
const int=(n,a,b)=>Number.isSafeInteger(n)&&n>=a&&n<=b;
/* Strict bounded SMF format 0/1 subset. No lossy onset quantization or invented Note Off. */
export async function importMidi(bytes,steps,name='MIDI propio'){
 need(bytes instanceof Uint8Array&&bytes.length<=2*1024*1024&&bytes.length>=14&&LENGTHS.includes(steps),'MIDI_SIZE');
 const v=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);let pos=0,limit=bytes.length;
 const u8=()=>{need(pos<limit,'TRUNCATED');return bytes[pos++];};
 const u16=()=>u8()*256+u8();
 const u32=()=>u16()*65536+u16();
 const tag=()=>String.fromCharCode(u8(),u8(),u8(),u8());
 const vlq=()=>{let n=0;for(let i=0;i<4;i++){const b=u8();n=n*128+(b&127);if(!(b&128))return n;}throw Error('VLQ');};
 need(tag()==='MThd'&&u32()===6,'HEADER');const format=u16(),tracks=u16(),ppqn=u16();
 need((format===0&&tracks===1||format===1&&int(tracks,1,32))&&int(ppqn,1,32767),'FORMAT_PPQ');
 const tempos=[],meters=[],notes=[];let ignored=0,events=0;
 for(let tr=0;tr<tracks;tr++){
  need(tag()==='MTrk','TRACK');const size=u32(),end=pos+size;need(end<=bytes.length,'TRUNCATED_TRACK');limit=end;
  let tick=0,running=0,finished=false;const active=new Map();
  while(pos<end){
   need(++events<=100000,'EVENT_LIMIT');tick+=vlq();need(tick<=ppqn*32,'TIME_LIMIT');
   let status=u8(),data=null;if(status<128){need(running,'RUNNING_STATUS');data=status;status=running;}
   if(status===255){
    running=0;const type=u8(),len=vlq();need(pos+len<=end,'META_LENGTH');
    if(type===47){need(len===0&&pos===end,'END_TRACK');finished=true;break;}
    if(type===81){need(len===3,'TEMPO');const n=u8()*65536+u8()*256+u8();need(n>0,'TEMPO');tempos.push([tick,n]);}
    else if(type===88){need(len===4,'METER');const a=u8(),b=u8();u8();u8();meters.push([tick,a,b]);}
    else pos+=len;
    continue;
   }
   need(status>=128&&status<240,'SYSEX_OR_SYSTEM_NOT_SUPPORTED');running=status;
   const kind=status&240,ch=status&15,d1=data??u8(),d2=kind===192||kind===208?0:u8();
   need(d1<128&&d2<128,'DATA_BYTE');
   if(kind===144&&d2>0){
    need(ch!==9,'DRUM_CHANNEL_NOT_SUPPORTED');const key=ch+':'+d1;need(!active.has(key),'OVERLAPPING_SAME_NOTE');active.set(key,{tick,pitch:d1,velocity:d2,ch});
   }else if(kind===128||kind===144){
    const key=ch+':'+d1,a=active.get(key);need(a&&tick>a.tick,'NOTE_OFF');active.delete(key);notes.push({...a,end:tick,source:tr+':'+ch});
   }else{ignored++;need(kind!==176||![64,66,69,120,121,123].includes(d1),'SUSTAIN_OR_RESET_NOT_SUPPORTED');}
  }
  need(finished&&active.size===0,'UNTERMINATED_NOTES');limit=bytes.length;
 }
 need(pos===bytes.length&&notes.length>0,'TRAILING_OR_EMPTY');
 need(tempos.every(([t,n])=>t===0&&n===tempos[0][1]),'VARIABLE_TEMPO');
 need(meters.every(([t,a,b])=>t===0&&a===4&&b===2),'METER_NOT_4_4');
 const tempo=tempos[0]?.[1]??500000,bpm=Math.round(60e6/tempo);need(int(bpm,40,240),'BPM');
 const sources=[...new Set(notes.map(n=>n.source))].sort();need(sources.length<=2,'MORE_THAN_TWO_TRACK_CHANNELS');
 let p=newProject(name,steps);p.bpm=bpm;p.origin='owner-midi';p.midi={sha256:await hashText(bytes),format,ppqn,tempoMicroseconds:tempo,sourceTracks:sources,ignoredControlEvents:ignored};
 for(const n of notes){
  const start=n.tick*960/ppqn,duration=(n.end-n.tick)*960/ppqn;
  need(Number.isSafeInteger(start)&&start%240===0&&Number.isSafeInteger(duration),'OFF_GRID_OR_FRACTIONAL_TICK');
  const index=start/240;need(index<2*steps&&start+duration<=2*steps*240,'MIDI_OUTSIDE_PROJECT');
  const cell=p.cells[Math.floor(index/steps)][sources.indexOf(n.source)][index%steps];
  cell.push({pitch:n.pitch,velocity:n.velocity,durationTicks:duration});
 }
 return validateProject(p);
}
