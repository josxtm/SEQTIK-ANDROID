package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
public final class TestRhythmTools {
 static int pass;
 static void ok(boolean v,String m){if(!v)throw new AssertionError(m);System.out.println("PASS "+(++pass)+" "+m);}
 static boolean rejects(Runnable x){try{x.run();return false;}catch(IllegalArgumentException ex){return true;}}
 static Context c(){return new Context("a".repeat(64),1,0,3840,7);}
 static Plan.Note n(int t,int l,int v,Integer...p){return new Plan.Note(t,l,v,List.of(p));}
 public static void main(String[] args){
  var source=new Proposal(c(),List.of(n(0,120,100,60,64),n(240,120,80,62),n(480,240,90,60),n(720,100,127,65),n(901,90,1,67)));
  var swung=RhythmTools.swing(source,240,67);
  ok(swung.notes().get(0).equals(source.notes().get(0))&&swung.notes().get(1).start()==322&&swung.notes().get(3).start()==802&&swung.notes().get(4).start()==901,"swing only exact offbeats");
  ok(RhythmTools.swing(source,240,50).equals(source),"straight unchanged");
  ok(rejects(()->RhythmTools.swing(new Proposal(c(),List.of(n(240,60,80,60),n(241,60,80,62))),240,67)),"reject attack reorder");
  ok(rejects(()->RhythmTools.swing(source,240,100)),"reject invalid ratio");
  ok(rejects(()->RhythmTools.swing(new Proposal(c(),List.of(n(240,240,80,60),n(480,100,80,60))),240,67)),"reject collision instead of shortening");
  ok(rejects(()->RhythmTools.swing(new Proposal(c(),List.of(n(3600,240,80,60))),240,67)),"reject crossing end");
  var rhythm=new Proposal(c(),List.of(n(0,220,1,60),n(240,220,127,60),n(480,120,80,60),n(480,120,70,64)));
  var a=RhythmTools.humanize(rhythm,7,30,20); var b=RhythmTools.humanize(rhythm,7,30,20);
  ok(a.equals(b)&&RhythmTools.humanize(rhythm,7,0,0).equals(rhythm),"humanize deterministic and zero identity");
  for(int i=0;i<rhythm.notes().size();i++){var x=rhythm.notes().get(i);var y=a.notes().get(i);if(x.length()!=y.length()||!x.pitches().equals(y.pitches())||Math.abs(x.start()-y.start())>30||Math.abs(x.velocity()-y.velocity())>20||y.velocity()<1||y.velocity()>127)throw new AssertionError("bounds");}
  Edit.validate(a.notes());ok(a.notes().get(2).start()==a.notes().get(3).start(),"humanize keeps pitch duration and simultaneous onset, collision-free");
  var g=RhythmTools.generate(c(),0,1,48,60,240,75,60,80,42);
  ok(g.equals(RhythmTools.generate(c(),0,1,48,60,240,75,60,80,42))&&!g.notes().isEmpty(),"generative reproducible");
  ok(g.notes().stream().allMatch(x->x.start()%240==0&&x.length()==180&&List.of(0,2,3,5,7,8,10).contains(x.pitches().get(0)%12)),"generative in scale and grid");
  ok(rejects(()->RhythmTools.generate(c(),0,1,48,60,0,75,60,80,42)),"generative bad grid rejected");
  ok(source.notes().get(1).start()==240,"original immutable");
 }
}
