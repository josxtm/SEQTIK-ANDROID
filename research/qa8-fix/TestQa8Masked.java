package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
final class TestQa8Masked{
 public static void main(String[] args)throws Exception{
  Plan p=Plan.initial();
  for(int i=0;i<6;i++)p.tracks.get(i).notes=List.of(new Note(i*240,120,96,List.of(48+i)));
  p.tracks.get(4).mute=true;p.tracks.get(5).mute=true;
  var edges=p.playbackTimeline();
  Output o=new Output(null,p);o.readyForKeys=true;
  var initial=new ArrayList<Sampler.Event>();for(var e:edges)if(e.getOwner()>0)initial.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));
  o.revisions.prepare(initial,p.period,p.usedBars());
  var candidate=Plan.open(p.save(),Set.of(0,1,2,1280,2560));
  var note=new Note(1920,120,100,List.of(41));candidate.replaceNotes(1,List.of(candidate.tracks.get(1).notes.get(0),note));
  o.publishScore(candidate);
  if(o.liveScore.inbox.get().gates().size()!=5)throw new AssertionError("incorrect route count");
  if(candidate.tracks.get(4).notes.isEmpty()||candidate.tracks.get(5).notes.isEmpty())throw new AssertionError("masked original lost");
  var snap=o.liveScore.inbox.get();candidate.replaceNotes(4,List.of(note));
  try{o.publishScore(candidate);throw new AssertionError("unprepared modified masked route accepted");}catch(IllegalArgumentException ex){}
  if(snap!=o.liveScore.inbox.get())throw new AssertionError("partial publication");
  System.out.println("PASS existing masked lanes preserved · prepared edit admitted · unprepared edit atomic");
 }
}
