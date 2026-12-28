// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Offline symbolic transformations. Never writes the project or dispatches notes. */
final class RhythmTools {
 private RhythmTools(){}
 private static int clamp(int x,int a,int b){return Math.max(a,Math.min(x,b));}
 private static void grid(int g){req(g>=30&&g<=960&&3840%(2*g)==0,"Subdivisión no admitida");}
 static Proposal swing(Proposal source,int subdivision,int percent){
  grid(subdivision);req(percent>=50&&percent<=75,"Swing 50–75%");
  int delay=(2*subdivision*(percent-50)+50)/100;
  ArrayList<Plan.Note> notes=new ArrayList<>();
  for(var n:source.notes()){
   int start=n.start();if(start%(2*subdivision)==subdivision)start+=delay;
   if(start!=n.start())req(n.start()/3840==start/3840&&((n.start()+n.length()-1)/3840==(start+n.length()-1)/3840),"Swing cruza fin de compás");
   notes.add(new Plan.Note(start,n.length(),n.velocity(),n.pitches()));
  }
  TreeMap<Integer,Integer> order=new TreeMap<>();
  for(int i=0;i<notes.size();i++)order.put(source.notes().get(i).start(),notes.get(i).start());
  int last=-1;for(int tick:order.values()){req(tick>last,"Swing cambiaría el orden de ataques");last=tick;}
  Edit.validate(notes);
  return new Proposal(source.context(),notes);
 }
 static Proposal humanize(Proposal source,int seed,int maxTicks,int maxVelocity){
  req(maxTicks>=0&&maxTicks<=120&&maxVelocity>=0&&maxVelocity<=32,"Humanizer fuera de rango");
  Edit.validate(source.notes());var ns=source.notes();
  TreeMap<Integer,List<Integer>> groups=new TreeMap<>();
  Map<Integer,List<Integer>> byPitch=new HashMap<>();
  for(int i=0;i<ns.size();i++){var n=ns.get(i);groups.computeIfAbsent(n.start(),k->new ArrayList<>()).add(i);for(int p:n.pitches())byPitch.computeIfAbsent(p,k->new ArrayList<>()).add(i);}
  int[] lo=new int[ns.size()],hi=new int[ns.size()];
  for(int i=0;i<ns.size();i++){
   var n=ns.get(i);lo[i]=Math.max(-maxTicks,Math.max(source.context().startTick(),n.start()/3840*3840)-n.start());
   int end=Math.min(source.context().endTick(),((n.start()+n.length()-1)/3840+1)*3840);
   hi[i]=Math.min(maxTicks,end-n.start()-n.length());
  }
  // Divide each available gap between its neighbours, guaranteeing no overlap
  // even when separate random offsets move toward each other.
  for(var ids:byPitch.values()){
   ids.sort(Comparator.comparingInt(i->ns.get(i).start()));
   for(int j=1;j<ids.size();j++){int a=ids.get(j-1),b=ids.get(j);
    int gap=ns.get(b).start()-ns.get(a).start()-ns.get(a).length();
    hi[a]=Math.min(hi[a],gap/2);lo[b]=Math.max(lo[b],-(gap-gap/2));}
  }
  ArrayList<Plan.Note> out=new ArrayList<>(ns);Random rng=new Random(seed);
  Integer previous=null;
  for(var e:groups.entrySet()){
   int tick=e.getKey(),lower=-maxTicks,upper=maxTicks;
   Integer next=groups.higherKey(tick);
   if(previous!=null)lower=Math.max(lower,-((tick-previous-1)-(tick-previous-1)/2));
   if(next!=null)upper=Math.min(upper,(next-tick-1)/2);
   for(int i:e.getValue()){lower=Math.max(lower,lo[i]);upper=Math.min(upper,hi[i]);}
   req(lower<=upper,"Humanizer sin margen");
   int delta=clamp(rng.nextInt(2*maxTicks+1)-maxTicks,lower,upper);
   int dv=rng.nextInt(2*maxVelocity+1)-maxVelocity;
   for(int i:e.getValue()){var n=ns.get(i);out.set(i,new Plan.Note(n.start()+delta,n.length(),clamp(n.velocity()+dv,1,127),n.pitches()));}
   previous=tick;
  }
  Edit.validate(out);return new Proposal(source.context(),out);
 }
 /** A bounded original diatonic step exercise; no source-song imitation. */
 static Proposal generate(Context c,int root,int scale,int low,int high,int step,int gate,int density,int velocity,int seed){
  grid(step);req(root>=0&&root<12&&low>=1&&high<=127&&low<=high&&high-low<=36&&gate>=1&&gate<=100&&density>=1&&density<=100&&velocity>=1&&velocity<=127,"Generador fuera de rango");
  int mask=0;for(int p:CompositionEngine.scale(scale))mask|=1<<((p+root)%12);
  ArrayList<Integer> allowed=new ArrayList<>();for(int p=low;p<=high;p++)if((mask&(1<<(p%12)))!=0)allowed.add(p);
  req(!allowed.isEmpty(),"Registro sin notas de la escala");
  Random r=new Random(seed);ArrayList<Plan.Note> result=new ArrayList<>();
  int len=Math.max(1,step*gate/100),ix=r.nextInt(allowed.size());
  for(int at=c.startTick();at+len<=c.endTick();at+=step){
   if(result.isEmpty()||r.nextInt(100)<density){result.add(new Plan.Note(at,len,velocity,List.of(allowed.get(ix))));ix=clamp(ix+r.nextInt(5)-2,0,allowed.size()-1);}
  }
  req(!result.isEmpty(),"Sin espacio para propuesta");Edit.validate(result);return new Proposal(c,result);
 }
}
