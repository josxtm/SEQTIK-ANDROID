// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Patterns and finite scenes projected into original Score v2 note lanes.
 * No DSP, playback, or implicit modification of a source project. */
final class Arranger {
 static final int BAR=3840;
 private Arranger(){}
 record Pattern(String name,int ticks,List<List<Plan.Note>> notes){
  Pattern{
   req(name!=null&&!name.isBlank()&&name.length()<=64&&name.codePoints().noneMatch(Character::isISOControl),"Nombre de patrón");
   req(ticks>0&&ticks%BAR==0&&ticks<=Edit.END&&notes.size()>0&&notes.size()<=CoreLimits.TRACKS,"Patrón fuera de rango");
   int count=0;var safe=new ArrayList<List<Plan.Note>>();
   for(var lane:notes){
    var copy=lane.stream().map(n->new Plan.Note(n.start(),n.length(),n.velocity(),List.copyOf(n.pitches()))).toList();
    for(var n:copy){req(n.start()>=0&&n.length()>0&&(long)n.start()+n.length()<=ticks&&!n.pitches().isEmpty()&&n.pitches().size()<=16,"Nota fuera de patrón");count+=n.pitches().size();}
    Edit.validate(copy);safe.add(copy);
   }req(count<=CoreLimits.PITCHES,"Patrón demasiado grande");notes=List.copyOf(safe);
  }
 }
 record Scene(Pattern pattern,int repetitions){Scene{Objects.requireNonNull(pattern);req(repetitions>=1&&repetitions<=CoreLimits.REPEATS,"Repeticiones 1–256");}}
 record Result(int bars,List<List<Plan.Note>> notes){}
 static Pattern capture(String name,List<? extends List<Plan.Note>> lanes,int start,int length){
  req(start>=0&&start%BAR==0&&length>0&&length%BAR==0&&(long)start+length<=Edit.END,"Rango de compases inválido");int end=start+length;
  ArrayList<List<Plan.Note>> out=new ArrayList<>();
  for(var lane:lanes){
   ArrayList<Plan.Note> notes=new ArrayList<>();
   for(var n:lane){long finish=(long)n.start()+n.length();if(finish<=start||n.start()>=end)continue;
    req(n.start()>=start&&finish<=end,"Nota atraviesa límite; amplía rango");
    notes.add(new Plan.Note(n.start()-start,n.length(),n.velocity(),n.pitches()));}
   out.add(notes);
  }
  return new Pattern(name,length,out);
 }
 static Result flatten(int laneCount,List<Scene> scenes){
  req(laneCount>=1&&laneCount<=CoreLimits.TRACKS&&!scenes.isEmpty()&&scenes.size()<=CoreLimits.SCENES,"Escenas inválidas");
  ArrayList<ArrayList<Plan.Note>> lanes=new ArrayList<>();for(int i=0;i<laneCount;i++)lanes.add(new ArrayList<>());
  int offset=0,count=0;
  for(var scene:scenes){
   var p=scene.pattern;req(p.notes.size()==laneCount&&(long)offset+(long)p.ticks*scene.repetitions<=Edit.END,"Arreglo supera 2048 compases o cambia pistas");
   for(int r=0;r<scene.repetitions;r++){
    for(int i=0;i<laneCount;i++)for(var n:p.notes.get(i)){count+=n.pitches().size();req(count<=CoreLimits.PITCHES,"Arreglo excede eventos");lanes.get(i).add(new Plan.Note(offset+n.start(),n.length(),n.velocity(),n.pitches()));}
    offset+=p.ticks;
   }
  }
  ArrayList<List<Plan.Note>> out=new ArrayList<>();for(var lane:lanes){Edit.validate(lane);out.add(List.copyOf(lane));}
  return new Result(offset/BAR,List.copyOf(out));
 }
}
