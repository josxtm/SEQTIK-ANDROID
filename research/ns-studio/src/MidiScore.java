// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Strict bounded SMF 0/1 subset. TIK960; never rounds a foreign tick or
 * pretends dynamics/program changes can be translated to a Felucca preset. */
final class MidiScore {
 static final int LIMIT=1<<20;
 record Lane(String name,int channel,List<Plan.Note> notes){
  Lane{req(name!=null&&!name.isBlank()&&name.length()<=128&&name.codePoints().noneMatch(Character::isISOControl)&&channel>=0&&channel<16,"Pista MIDI inválida");notes=List.copyOf(notes);req(!notes.isEmpty(),"Pista MIDI vacía");for(var n:notes)req(!n.pitches().isEmpty()&&n.pitches().size()<=16,"Acorde inválido");Edit.validate(notes);}
 }
 record Song(int bpm,List<Lane> lanes){
  Song{req(bpm>=30&&bpm<=300&&!lanes.isEmpty()&&lanes.size()<=16,"Canción MIDI fuera de rango");lanes=List.copyOf(lanes);}
 }
 private record Edge(int tick,int key,int value){}
 private static int tempo(int bpm){return (60_000_000+bpm/2)/bpm;}
 private static void integer(ByteArrayOutputStream o,int v,int n){for(int i=n-1;i>=0;i--)o.write(v>>(8*i));}
 private static void vlq(ByteArrayOutputStream o,int v){req(v>=0&&v<=0xfffffff,"Delta MIDI");int shift=0;for(int x=v;x>=128;x>>>=7)shift+=7;for(;shift>0;shift-=7)o.write((v>>shift&127)|128);o.write(v&127);}
 private static void tag(ByteArrayOutputStream o,String s){o.writeBytes(s.getBytes(StandardCharsets.US_ASCII));}
 private static void meta(ByteArrayOutputStream o,int type,byte[] b){o.write(0xff);o.write(type);vlq(o,b.length);o.writeBytes(b);}
 private static void track(ByteArrayOutputStream o,ByteArrayOutputStream t){tag(o,"MTrk");integer(o,t.size(),4);o.writeBytes(t.toByteArray());}
 static byte[] write(Song song){
  var o=new ByteArrayOutputStream();tag(o,"MThd");integer(o,6,4);integer(o,1,2);integer(o,song.lanes.size()+1,2);integer(o,960,2);
  var t=new ByteArrayOutputStream();t.write(0);int us=tempo(song.bpm);meta(t,0x51,new byte[]{(byte)(us>>16),(byte)(us>>8),(byte)us});t.write(0);meta(t,0x58,new byte[]{4,2,24,8});t.write(0);meta(t,0x2f,new byte[0]);track(o,t);
  int total=0;Set<Integer> channels=new HashSet<>();
  for(var lane:song.lanes){req(channels.add(lane.channel),"Canal MIDI duplicado al exportar");t=new ByteArrayOutputStream();t.write(0);meta(t,3,lane.name.getBytes(StandardCharsets.UTF_8));var edges=new ArrayList<Edge>();
   for(var n:lane.notes){for(int p:n.pitches()){req(++total<=8192,"Demasiadas notas");edges.add(new Edge(n.start(),p,n.velocity()));edges.add(new Edge(n.start()+n.length(),p,0));}}
   edges.sort(Comparator.comparingInt(Edge::tick).thenComparingInt(e->e.value==0?0:1).thenComparingInt(Edge::key));int last=0;
   for(var e:edges){vlq(t,e.tick-last);last=e.tick;t.write((e.value==0?0x80:0x90)|lane.channel);t.write(e.key);t.write(e.value);}
   t.write(0);meta(t,0x2f,new byte[0]);track(o,t);
  }req(o.size()<=LIMIT,"Archivo MIDI demasiado grande");return o.toByteArray();
 }
 private static final class Cursor{
  final byte[] b;int p,end;
  Cursor(byte[] b,int at,int end){this.b=b;this.p=at;this.end=end;}
  int get(){req(p<end,"MIDI truncado");return b[p++]&255;}
  int u16(){return get()<<8|get();}
  long u32(){return ((long)u16()<<16)|u16();}
  int vlq(){int v=0;for(int i=0;i<4;i++){int x=get();v=(v<<7)|(x&127);if(x<128)return v;}throw new IllegalArgumentException("VLQ MIDI demasiado largo");}
  byte[] bytes(int n){req(n>=0&&n<=end-p,"MIDI truncado");byte[] a=Arrays.copyOfRange(b,p,p+n);p+=n;return a;}
  void tag(String expected){req(Arrays.equals(bytes(4),expected.getBytes(StandardCharsets.US_ASCII)),"Chunk MIDI inválido");}
 }
 private record Held(int start,int velocity){}
 private record Key(int channel,int note){}
 private record Group(int tick,int duration,int velocity){}
 static Song read(byte[] b){
  req(b!=null&&b.length<=LIMIT&&b.length>=14,"Tamaño MIDI inválido");Cursor c=new Cursor(b,0,b.length);c.tag("MThd");req(c.u32()==6,"Cabecera MIDI inválida");int format=c.u16(),num=c.u16(),division=c.u16();req((format==0&&num==1||format==1&&num>=1&&num<=17)&&division>=1&&division<=32767,"Formato MIDI no admitido (0/1 PPQ)");
  Integer us=null;List<Lane> out=new ArrayList<>();int total=0;Set<Integer> usedChannels=new HashSet<>();
  for(int tr=0;tr<num;tr++){
   c.tag("MTrk");long size=c.u32();req(size<=c.end-c.p,"Track truncada");Cursor t=new Cursor(b,c.p,c.p+(int)size);c.p+=(int)size;
   int running=-1;long raw=0;String name="MIDI "+(tr+1);boolean eot=false;
   Map<Key,Held> held=new HashMap<>();Map<Integer,List<Plan.Note>> notes=new TreeMap<>();
   while(t.p<t.end){
    raw+=t.vlq();req(raw<=((long)CoreLimits.LEGACY_END*division)/960,"MIDI supera 32 compases");long product=raw*960;req(product%division==0,"Tick no representable exactamente en TIK960");int tick=(int)(product/division);
    int status=t.get(),d1=-1;
    if(status<128){req(running>=0,"Running status inválido");d1=status;status=running;}
    if(status==0xff){
     running=-1;int type=t.get(),len=t.vlq();byte[] val=t.bytes(len);
     if(type==0x2f){req(len==0&&t.p==t.end,"Fin de pista inválido");eot=true;break;}
     if(type==0x51){req(len==3&&tick==0,"Tempo variable no admitido");int v=(val[0]&255)<<16|(val[1]&255)<<8|(val[2]&255);req(v>0&&(us==null||us==v),"Tempos contradictorios");us=v;}
     else if(type==0x58){req(len==4&&tick==0&&val[0]==4&&val[1]==2,"Compás distinto de 4/4 no admitido");}
     else if(type==3){String v=new String(val,StandardCharsets.UTF_8).trim();req(v.length()<=128&&v.codePoints().noneMatch(Character::isISOControl),"Nombre MIDI inválido");if(!v.isEmpty())name=v;}
     else req(type>=1&&type<=9||type==0x59&&len==2,"Metadato MIDI no admitido");
     continue;
    }
    req(status>=0x80&&status<0xf0,"SysEx/sistema no admitido");int kind=status&0xf0,ch=status&15;
    req(kind==0x80||kind==0x90,"CC/programa/pitch bend no admitido; evita pérdida de expresión");running=status;
    int pitch=d1>=0?d1:t.get(),vel=t.get();req(pitch>=1&&pitch<128&&vel<128,"Dato MIDI no admitido");
    Key k=new Key(ch,pitch);
    if(kind==0x90&&vel>0){req(tick<CoreLimits.LEGACY_END&&held.putIfAbsent(k,new Held(tick,vel))==null,"Note On solapada");}
    else {Held h=held.remove(k);req(h!=null&&tick>h.start,"Note Off sin origen o duración nula");req(++total<=8192,"Demasiadas notas");notes.computeIfAbsent(ch,x->new ArrayList<>()).add(new Plan.Note(h.start,tick-h.start,h.velocity,List.of(pitch)));}
   }
   req(eot&&held.isEmpty(),"MIDI sin cierre de pista/notas");
   for(var e:notes.entrySet()){
    req(out.size()<16&&usedChannels.add(e.getKey()),"Rutas MIDI duplicadas o más de 16 canales");
    var groups=new TreeMap<Group,List<Integer>>(Comparator.comparingInt(Group::tick).thenComparingInt(Group::duration).thenComparingInt(Group::velocity));
    for(var n:e.getValue()){var g=new Group(n.start(),n.length(),n.velocity());groups.computeIfAbsent(g,k->new ArrayList<>()).addAll(n.pitches());}
    List<Plan.Note> lane=groups.entrySet().stream().map(g->{var key=g.getKey();var pitches=g.getValue().stream().sorted().toList();req(pitches.size()<=16,"Acorde demasiado grande");return new Plan.Note(key.tick,key.duration,key.velocity,pitches);}).toList();
    out.add(new Lane(notes.size()==1?name:name+" Ch"+(e.getKey()+1),e.getKey(),lane));
   }
  }
  req(c.p==c.end&&!out.isEmpty(),"MIDI vacío o bytes sobrantes");
  int bpm=us==null?120:(int)((60_000_000L+us/2)/us);req(bpm>=30&&bpm<=300&&(us==null||tempo(bpm)==us),"Tempo no representable exactamente");
  return new Song(bpm,out);
 }
 static Song fromPlan(Plan p){
  List<Lane> lanes=new ArrayList<>();HashSet<Integer> used=new HashSet<>();
  // One GM percussion channel for the complete kit; never silently merge.
  int reserved=0;for(var t:p.tracks)if(!t.notes.isEmpty()&&!t.pcm()&&Dsp008Catalog.drum(t.id))reserved++;
  req(reserved<=1,"Exporta un solo kit DRUMS por MIDI");if(reserved==1)used.add(9);
  for(var t:p.tracks)if(!t.notes.isEmpty()){
   int ch;if(!t.pcm()&&Dsp008Catalog.drum(t.id))ch=9;else{ch=0;while(ch==9||used.contains(ch))ch++;req(ch<16,"No hay canales MIDI melódicos libres");used.add(ch);}
   lanes.add(new Lane(t.name,ch,t.notes));
  }return new Song(p.bpm,lanes);
 }
 static Plan toPlan(Song song){
  Plan p=new Plan();p.bpm=song.bpm;int active=0;
  for(var lane:song.lanes){Plan.Track t=new Plan.Track(lane.name,lane.channel==9?2560:0);t.notes=new ArrayList<>(lane.notes);t.mute=++active>4;p.tracks.add(t);}
  return p;
 }
}
