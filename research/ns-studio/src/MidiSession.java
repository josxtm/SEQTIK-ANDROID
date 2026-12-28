// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Serialized, injected logical MIDI port. No Android device is opened.
 * Production admission is false; fake ports exercise real parser, ownership,
 * clock, CC and BIG SCREEN state machine without hardware. */
final class MidiSession implements AutoCloseable{
 static final boolean PORTS_ADMITTED=false;
 interface Port{void send(byte[] message);void close();}
 interface Control{void set(MidiWire.Learn binding,int value);}
 record Route(int channel,int lane,int instrument){
  Route{req(channel>=0&&channel<16&&lane>=0&&lane<16&&instrument>=0&&instrument<=65535,"Ruta MIDI inválida");}
 }
 enum MirrorState{OFF,WAIT_INFO,WAIT_FRAME,FRAME}
 private record Press(int owner,int lane,int channel,int pitch){}
 static final long HEARTBEAT=1_000_000_000L,MIRROR_TIMEOUT=3_000_000_000L;
 private final Thread owner=Thread.currentThread();private final Port port;
 private final Live live;private final Live.Sink sink;private final Control controls;private final CoreTransport clock;
 private final Route[] routes=new Route[16];private final List<MidiWire.Learn> learn;
 private final Map<Integer,Press> notes=new HashMap<>();private int token=1;private boolean closed;
 private final List<MidiWire.Message> batch=new ArrayList<>();private final MidiWire parser=new MidiWire(m->{req(batch.size()<512,"Bloque MIDI excede eventos");batch.add(m);});
 private final BigScreenV2 screen=new BigScreenV2();private MirrorState mirror=MirrorState.OFF;private long observed=-1,lastHello,lastResponse;
 MidiSession(boolean admitted,Port port,List<Route> routes,List<MidiWire.Learn> learn,Live live,Live.Sink sink,Control controls){
  req(admitted,"Puerto no admitido");this.port=Objects.requireNonNull(port);this.live=Objects.requireNonNull(live);this.sink=Objects.requireNonNull(sink);this.controls=Objects.requireNonNull(controls);clock=new CoreTransport(CoreTransport.Mode.EXTERNAL_LOGICAL,live);
  req(routes.size()<=16&&learn.size()<=64,"Rutas fuera de rango");Set<Integer> lanes=new HashSet<>();for(Route r:routes){req(this.routes[r.channel]==null&&lanes.add(r.lane),"Ruta duplicada");this.routes[r.channel]=r;}
  Set<Integer> cc=new HashSet<>();Set<String> targets=new HashSet<>();
  for(var m:learn){Route r=this.routes[m.channel()];req(r!=null&&r.lane==m.lane()&&r.instrument==m.instrument()&&cc.add(m.channel()*128+m.cc())&&targets.add(m.lane()+":"+m.param()),"Mapa CC ambiguo o instrumento cambiado");}
  this.learn=List.copyOf(learn);
 }
 private void owner(){req(Thread.currentThread()==owner&&!closed,"Sesión cerrada o propietario incorrecto");}
 private void now(long t){req(t>=0&&t>=observed,"Reloj no monótono");observed=t;}
 CoreTransport.Snapshot snapshot(){return clock.snapshot();}
 MirrorState mirrorState(){return mirror;}
 short[] frame(){return mirror==MirrorState.FRAME?screen.frame():null;}
 private void hello(boolean full,long t){port.send(new byte[]{(byte)0xf0,0x7d,0x42,0x53,0,2,(byte)(full?1:0),(byte)0xf7});lastHello=t;}
 void mirrorStart(long t){
  owner();now(t);screen.disconnect();mirror=MirrorState.WAIT_INFO;lastResponse=t;
  try{hello(true,t);}catch(RuntimeException e){mirrorOff();throw e;}
 }
 private void mirrorOff(){screen.disconnect();mirror=MirrorState.OFF;}
 void poll(long t){
  owner();now(t);if(clock.checkTimeout(t,sink)==CoreTransport.Result.LOST)notes.clear();
  if(mirror!=MirrorState.OFF){
   if(t-lastResponse>=MIRROR_TIMEOUT)mirrorOff();
   else if(t-lastHello>=HEARTBEAT)try{hello(false,t);}catch(RuntimeException e){mirrorOff();throw e;}
  }
 }
 void receive(byte[] bytes,long t){
  owner();now(t);batch.clear();
  try{
   parser.receive(bytes,0,bytes.length);
   List<Integer> commands=new ArrayList<>();List<Sampler.Event> events=new ArrayList<>();
   for(var m:batch){int st=m.status();if(st==0xfa||st==0xfb||st==0xfc||st==0xf8)commands.add(st);}
   if(commands.contains(CoreTransport.STOP)){
    clock.externalBlock(commands,List.of(),t,sink);notes.clear();return;
   }
   int startIndex=-1;for(int i=0;i<batch.size();i++)if(batch.get(i).status()==CoreTransport.START)startIndex=i;
   if(startIndex>=0)notes.clear();
   boolean running=clock.externalBlock(commands,List.of(),t,sink);
   if(!running)notes.clear();
   for(int index=0;index<batch.size();index++){var m=batch.get(index);
    int st=m.status(),kind=st&0xf0;
    if(st==0xf0&&mirror!=MirrorState.OFF){var result=screen.accept(m.bytes());switch(result){
     case INFO->{lastResponse=t;if(mirror!=MirrorState.FRAME)mirror=MirrorState.WAIT_FRAME;}
     case RECT,WAIT_FULL->{lastResponse=t;}
     case FRAME->{lastResponse=t;mirror=MirrorState.FRAME;}
     case REJECTED->{mirrorOff();}
     default->{}
    }continue;}
    if(kind==0xb0&&st<0xf0){for(var map:learn){Integer v=map.value(m);if(v!=null)controls.set(map,v);}continue;}
    if(!running||index<startIndex||kind!=0x80&&kind!=0x90||st>=0xf0)continue;
    int ch=st&15,key=m.data(1),vel=m.data(2);Route r=routes[ch];if(r==null||key<1)continue;
    int id=ch*128+key;Press prior=notes.get(id);
    if(m.noteOff()){if(prior!=null){notes.remove(id);events.add(new Sampler.Event(0,prior.owner,prior.lane,prior.channel,prior.pitch,0,1));}}
    else if(prior==null){req(notes.size()<32&&token<Integer.MAX_VALUE,"Límite de notas MIDI");Press p=new Press(token++,r.lane,r.lane+1,key);notes.put(id,p);events.add(new Sampler.Event(0,p.owner,p.lane,p.channel,p.pitch,vel,1));}
   }
   // Dispatch contiguous on/off groups in wire order. Live.scoreBlock handles offs first; never mix a same-packet tap in its input.
   for(int i=0;i<events.size();){int j=i+1;boolean on=events.get(i).velocity()>0;while(j<events.size()&&(events.get(j).velocity()>0)==on)j++;live.scoreBlock(events.subList(i,j),sink);i=j;}
  }catch(RuntimeException e){fail();throw e;}finally{batch.clear();}
 }
 private void fail(){
  parser.reset();notes.clear();mirrorOff();try{clock.midi(CoreTransport.STOP,Math.max(0,observed),sink);}finally{closed=true;port.close();}
 }
 @Override public void close(){if(closed)return;owner();fail();}
 /** Independent output clock, never forwards input messages. Absolute TIK
  * cursor conversion; a backward seek requires explicit START. */
 static final class ClockOut {
  final Port port;boolean running;long pulses,last;
  ClockOut(boolean admitted,Port port){req(admitted,"TX no admitido");this.port=Objects.requireNonNull(port);}
  void start(){port.send(new byte[]{(byte)0xfa});pulses=last=0;running=true;}
  void advance(long tick){req(running&&tick>=last,"Clock TX no monótono");long target=tick/CoreTransport.TICKS_PER_PULSE;req(target-pulses<=512,"Clock backlog");while(pulses<target){port.send(new byte[]{(byte)0xf8});pulses++;}last=tick;}
  void stop(){if(running){running=false;port.send(new byte[]{(byte)0xfc});}}
 }
}
