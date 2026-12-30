package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
final class TestQa8Red {
 public static void main(String[] args)throws Exception{
  int failures=0;
  Plan p=Plan.initial();
  if(p.nativeReserved(1)){System.out.println("RED: fresh Plan announces a native part before any reservation");failures++;}
  p.tracks.get(0).notes.add(new Note(0,240,96,List.of(36)));
  p.playbackTimeline();
  Output o=new Output(null,p);o.readyForKeys=true;
  Plan candidate=Plan.open(p.save(),Set.of(0,1,2,1280,2560));
  candidate.tracks.get(1).notes.add(new Note(3840,240,96,List.of(48)));
  try{o.publishScore(candidate);System.out.println("unexpected QA7 admission");}catch(IllegalArgumentException ex){System.out.println("RED: first note on empty track during PLAY: "+ex.getMessage());failures++;}
  o.stop=true;
  if(ResourcePanel.transportState(o).equals("REPOSO")){System.out.println("REPRO: stopped output remains non-null while header reports REPOSO");}
  if(failures!=0)throw new AssertionError("QA7 existing failures "+failures);
 }
}
