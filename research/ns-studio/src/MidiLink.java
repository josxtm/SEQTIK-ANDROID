// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.mwave.seqtik.soundlab.Plan.req;

/** MIDI1 port lifetime and ingress/egress isolation. One render/control owner;
 * Binder callbacks may only copy bounded bytes into the inbox. Production gate
 * remains false until actual device admission. No echo from incoming MIDI. */
final class MidiLink implements AutoCloseable{
 static final boolean PORTS_ADMITTED=false;
 interface Port{void send(byte[] m);void close();}
 record Route(int channel,int lane){Route{req(channel>=0&&channel<16&&lane>=0&&lane<16,"Ruta MIDI inválida");}}
 private record Tx(int owner,int channel,int pitch){}
 private record Packet(byte[] body){}
 private static final AtomicLong LEASES=new AtomicLong();
 private final long lease=LEASES.incrementAndGet();
 private final Thread owner=Thread.currentThread();
 private final Port port;private final Live live;private final Live.Sink sink;
 private final int[] lanes=new int[16];private final ArrayDeque<Packet> inbox=new ArrayDeque<>();
 private final Map<Integer,Integer> rx=new HashMap<>();private final Set<Tx> tx=new LinkedHashSet<>();
 private final Map<Integer,Integer> refs=new LinkedHashMap<>();
 private final MidiWire parser=new MidiWire(this::message);
 private int token;private long generation;private boolean closing,closed;private int queuedBytes;
 MidiLink(boolean admitted,Port port,Live live,Live.Sink sink,List<Route> routes){
  req(admitted&&lease>0,"MIDI no admitido");this.port=Objects.requireNonNull(port);this.live=Objects.requireNonNull(live);this.sink=Objects.requireNonNull(sink);
  Arrays.fill(lanes,-1);Set<Integer> used=new HashSet<>();
  for(Route r:routes){req(lanes[r.channel]==-1&&used.add(r.lane),"Ruta ambigua");lanes[r.channel]=r.lane;}
  live.attachMidi(lease);generation=live.midiGeneration();
 }
 long lease(){return lease;}
 private void owner(){req(Thread.currentThread()==owner,"Propietario MIDI incorrecto");}
 synchronized boolean offer(long stamp,byte[] buf,int offset,int size){
  if(stamp!=lease||closing||closed)return false;
  if(buf==null||offset<0||size<=0||offset>buf.length-size||size>4096||inbox.size()>=64||queuedBytes+size>65536){closing=true;inbox.clear();queuedBytes=0;return false;}
  inbox.add(new Packet(Arrays.copyOfRange(buf,offset,offset+size)));queuedBytes+=size;return true;
 }
 synchronized void disconnect(long stamp){if(stamp==lease&&!closed){closing=true;inbox.clear();queuedBytes=0;}}
 void drain(){
  owner();
  if(generation!=live.midiGeneration()){rx.clear();parser.reset();generation=live.midiGeneration();}
  try{for(int i=0;i<64;i++){Packet p;boolean stop;synchronized(this){stop=closing||closed;p=stop?null:inbox.poll();if(p!=null)queuedBytes-=p.body.length;}
    if(stop){close();return;}if(p==null)return;parser.receive(p.body,0,p.body.length);
   }}catch(RuntimeException e){try{close();}catch(RuntimeException x){if(x!=e)e.addSuppressed(x);}throw e;}
 }
 private void message(MidiWire.Message m){
  int st=m.status(),kind=st&0xf0,ch=st&15;
  if(st==0xfc||st==0xff){releaseInput();return;} // transport STOP/reset does not release score owners
  if(st>=0xf0||lanes[ch]<0)return;
  if(kind==0xb0&&(m.data(1)==120||m.data(1)==123)){releaseChannel(ch);return;}
  if(kind!=0x80&&kind!=0x90)return;
  int pitch=m.data(1),v=m.data(2);if(pitch<1)return;int key=ch*128+pitch,lane=lanes[ch];Integer previous=rx.get(key);
  if(m.noteOff()){if(previous!=null){live.midiBlock(lease,List.of(new Sampler.Event(0,previous,lane,lane+1,pitch,0,1)),sink);rx.remove(key);}return;}
  if(previous!=null)return;
  req(rx.size()<32&&token<Integer.MAX_VALUE,"Límite MIDI IN");int id=++token;
  live.midiBlock(lease,List.of(new Sampler.Event(0,id,lane,lane+1,pitch,v,1)),sink);rx.put(key,id);
 }
 private void releaseChannel(int c){for(var key:new ArrayList<>(rx.keySet()))if(key/128==c){int lane=lanes[c];live.midiBlock(lease,List.of(new Sampler.Event(0,rx.remove(key),lane,lane+1,key%128,0,1)),sink);}}
 private void releaseInput(){for(int c=0;c<16;c++)if(lanes[c]>=0)releaseChannel(c);}
 /** Explicit TX only; independent owner refcounts, zero velocity OFF. No implicit RX forwarding. */
 void tx(int token,int channel,int pitch,int velocity){
  owner();synchronized(this){req(!closed&&!closing,"MIDI OUT cerrado");}
  req(token>0&&channel>=0&&channel<16&&pitch>=1&&pitch<=127&&velocity>=0&&velocity<=127,"MIDI OUT inválido");
  Tx k=new Tx(token,channel,pitch);int route=channel*128+pitch;
  try{
   if(velocity>0){if(tx.contains(k))return;req(tx.size()<128,"MIDI OUT saturado");tx.add(k);int count=refs.merge(route,1,Integer::sum);if(count==1)port.send(new byte[]{(byte)(0x90|channel),(byte)pitch,(byte)velocity});}
   else if(tx.remove(k)){int count=refs.get(route)-1;if(count==0){port.send(new byte[]{(byte)(0x80|channel),(byte)pitch,0});refs.remove(route);}else refs.put(route,count);}
  }catch(RuntimeException e){try{close();}catch(RuntimeException x){if(x!=e)e.addSuppressed(x);}throw e;}
 }
 @Override public void close(){
  owner();synchronized(this){if(closed)return;closed=closing=true;inbox.clear();queuedBytes=0;}
  RuntimeException failure=null;
  try{live.detachMidi(lease,sink);}catch(RuntimeException e){failure=e;}finally{rx.clear();parser.reset();}
  for(int route:new ArrayList<>(refs.keySet()))try{port.send(new byte[]{(byte)(0x80|route/128),(byte)(route%128),0});}catch(RuntimeException e){if(failure==null)failure=e;else if(e!=failure)failure.addSuppressed(e);}
  refs.clear();tx.clear();try{port.close();}catch(RuntimeException e){if(failure==null)failure=e;else if(e!=failure)failure.addSuppressed(e);}
  if(failure!=null)throw failure;
 }
}
