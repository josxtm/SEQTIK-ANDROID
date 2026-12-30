// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
/** Same-track/same-pitch resolution before any project or transport mutation. */
final class Overlap {
 enum Mode {BLOCK,TRIM,MERGE,REPLACE}
 static final String[] LABELS={"Bloquear","Recortar","Fusionar","Reemplazar"};
 record Span(int start,int end,int velocity,int pitch,int order,boolean edited){}
 record Shape(int start,int length,int velocity,int order){}
 static List<Note> resolve(List<Note> previous,List<Note> proposed,Mode mode){
  // Validate all non-overlap geometry even in modes that can remove notes.
  for(Note n:proposed)Edit.validate(List.of(n));
  try{Edit.validate(proposed);return List.copyOf(proposed);}catch(IllegalArgumentException ex){if(mode==Mode.BLOCK)throw ex;}
  Map<Note,Integer> old=new HashMap<>();for(Note n:previous)old.merge(n,1,Integer::sum);
  Map<Integer,List<Span>> byPitch=new TreeMap<>();
  for(int i=0;i<proposed.size();i++){Note n=proposed.get(i);int count=old.getOrDefault(n,0);if(count>0)old.put(n,count-1);
   for(int pitch:n.pitches())byPitch.computeIfAbsent(pitch,k->new ArrayList<>()).add(new Span(n.start(),n.start()+n.length(),n.velocity(),pitch,i,count==0));
  }
  ArrayList<Span> all=new ArrayList<>();
  for(var spans:byPitch.values()){
   ArrayList<Span> out=new ArrayList<>();
   if(mode==Mode.REPLACE){
    spans.sort(Comparator.comparing(Span::edited).thenComparingInt(Span::order));
    for(Span n:spans){out.removeIf(v->v.start<n.end&&n.start<v.end);out.add(n);}
   }else{
    spans.sort(Comparator.comparingInt(Span::start).thenComparing(Span::edited).thenComparingInt(Span::order));
    for(Span n:spans){
     if(out.isEmpty()||out.get(out.size()-1).end<=n.start){out.add(n);continue;}
     Span a=out.remove(out.size()-1);
     if(mode==Mode.TRIM){if(a.start<n.start)out.add(new Span(a.start,n.start,a.velocity,a.pitch,a.order,a.edited));out.add(n);}
     else{Span preferred=n.edited||!a.edited?n:a;out.add(new Span(a.start,Math.max(a.end,n.end),preferred.velocity,a.pitch,preferred.order,a.edited||n.edited));}
    }
   }
   all.addAll(out);
  }
  all.sort(Comparator.comparingInt(Span::order).thenComparingInt(Span::start).thenComparingInt(Span::pitch));
  Map<Shape,List<Integer>> grouped=new LinkedHashMap<>();
  for(Span n:all)grouped.computeIfAbsent(new Shape(n.start,n.end-n.start,n.velocity,n.order),k->new ArrayList<>()).add(n.pitch);
  ArrayList<Note> result=new ArrayList<>();for(var e:grouped.entrySet()){Shape k=e.getKey();result.add(new Note(k.start,k.length,k.velocity,List.copyOf(e.getValue())));}
  Edit.validate(result);return List.copyOf(result);
 }
}
