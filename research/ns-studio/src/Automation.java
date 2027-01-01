// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.function.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Step automation evaluated against the absolute TIK960 clock, on Output.owner.
 * No interpolation, no DSP, no allocation in steady-state per-block evaluation. */
final class Automation {
 static final int VOL=-1,PAN=-2,MAX=1024;
 record Key(int lane,int param) implements Comparable<Key>{
  public int compareTo(Key k){int c=Integer.compare(lane,k.lane);return c!=0?c:Integer.compare(param,k.param);}
 }
 static boolean linearAllowed(int p){return p==VOL||p==PAN||p==9||p>=12&&p<=15;}
 record Point(int tick,int lane,int instrument,int param,int value,boolean linear){
  Point(int tick,int lane,int instrument,int param,int value){this(tick,lane,instrument,param,value,false);}
  Point{
   req(tick>=0&&tick<Edit.END&&lane>=0&&lane<CoreLimits.TRACKS&&instrument>=0&&instrument<=65535&&param>=PAN&&param<FmxManifest.count(instrument),"Punto fuera de rango");
   req(param==VOL?value>=0&&value<=100:param==PAN?value>=-64&&value<=63:Dsp008Catalog.candidate(instrument)?Dsp008Catalog.valid(instrument,param,value):value>=0&&value<=127,"Valor de automatización");
   req(param<0||LiveParams.supports(instrument>>8,param),"Parámetro no disponible");req(!linear||(Dsp008Catalog.candidate(instrument)&&param>=0?false:linearAllowed(param)),"Curva no admitida");
  }
  Key key(){return new Key(lane,param);}
 }
 static List<Point> validate(List<Point> points,List<Plan.Track> tracks){
  req(points.size()<=MAX,"Máximo 1024 puntos");var ordered=ordered(points);
  for(var p:ordered){req(p.lane<tracks.size(),"Pista inexistente");var t=tracks.get(p.lane);
   req(t.id==p.instrument&&(p.param<0||!t.pcm()),"Instrumento de automatización cambiado");}
  return ordered;
 }
 static List<Point> ordered(List<Point> points){
  req(points.size()<=MAX,"Máximo 1024 puntos");var list=new ArrayList<>(points);
  list.sort(Comparator.comparing(Point::key).thenComparingInt(Point::tick));Point prior=null;
  for(var p:list){if(prior!=null)req(!prior.key().equals(p.key())||prior.tick!=p.tick,"Punto duplicado");prior=p;}
  return List.copyOf(list);
 }
 static boolean owns(List<Point> p,int lane,int param){return p.stream().anyMatch(x->x.lane==lane&&x.param==param);}
 static long frame(int tick,int bpm){req(tick>=0&&bpm>=30&&bpm<=300,"Reloj inválido");return ((long)tick*60*44100/(960L*bpm)+64)/128*128;}
 interface Sink {void set(Key key,int value);}
 static final class Runner{
  static final class Lane{
   final Key key;final long[] frames;final int[] values;final boolean[] linear;final int base;
   int cursor,last;boolean sent;
   Lane(Key k,List<Point> ps,int bpm,int base){this.key=k;this.base=base;frames=new long[ps.size()];values=new int[ps.size()];linear=new boolean[ps.size()];for(int i=0;i<ps.size();i++){frames[i]=frame(ps.get(i).tick,bpm);values[i]=ps.get(i).value;linear[i]=ps.get(i).linear;}}
  }
  private final Lane[] lanes;private long prior=-1;
  Runner(List<Point> points,int bpm,ToIntFunction<Key> base){
   var groups=new TreeMap<Key,List<Point>>();for(var p:ordered(points))groups.computeIfAbsent(p.key(),x->new ArrayList<>()).add(p);
   lanes=groups.entrySet().stream().map(e->new Lane(e.getKey(),e.getValue(),bpm,base.applyAsInt(e.getKey()))).toArray(Lane[]::new);
  }
  void at(long frame,Sink sink){
   req(frame>=0&&frame%128==0,"Frontera de bloque inválida");boolean reset=frame<prior;prior=frame;
   for(var lane:lanes){
    if(reset)lane.cursor=0;
    while(lane.cursor<lane.frames.length&&lane.frames[lane.cursor]<=frame)lane.cursor++;
    int v=lane.cursor==0?lane.base:lane.values[lane.cursor-1];
    int prev=lane.cursor-1,next=lane.cursor;if(prev>=0&&next<lane.frames.length&&lane.linear[prev]&&lane.frames[next]>lane.frames[prev]){long span=lane.frames[next]-lane.frames[prev],dt=frame-lane.frames[prev];long num=(long)(lane.values[next]-v)*dt;v+=(int)(num>=0?(num+span/2)/span:-((-num+span/2)/span));}
    if(!lane.sent||lane.last!=v){sink.set(lane.key,v);lane.sent=true;lane.last=v;}
   }
  }
  // Manual changes to non-automated controls can force a mix refresh; the
  // next call re-applies current values before render, not at a later block.
  void refresh(){for(var lane:lanes)lane.sent=false;}
 }
}
