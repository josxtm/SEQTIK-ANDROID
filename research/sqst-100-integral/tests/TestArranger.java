package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestArranger {
 static int pass;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++pass)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(IllegalArgumentException ex){return true;}}
 static Plan.Note n(int t,int l,int p){return new Plan.Note(t,l,90,List.of(p));}
 public static void main(String[] args){
  var tracks=List.of(List.of(n(0,240,60),n(3840,480,62)),List.of(n(240,120,36)));
  var intro=Arranger.capture("Intro",tracks,0,3840);
  var main=Arranger.capture("Desarrollo",tracks,3840,3840);
  var r=Arranger.flatten(2,List.of(new Arranger.Scene(intro,1),new Arranger.Scene(main,2)));
  ok(r.bars()==3&&r.notes().get(0).equals(List.of(n(0,240,60),n(3840,480,62),n(7680,480,62)))&&r.notes().get(1).equals(List.of(n(240,120,36))),"scenes repeat and preserve lanes");
  ok(tracks.get(0).size()==2,"original intact");
  ok(reject(()->Arranger.capture("bad",List.of(List.of(n(3700,240,60))),0,3840)),"reject crossing source boundaries");
  ok(reject(()->Arranger.flatten(1,List.of(new Arranger.Scene(intro,1)))),"reject wrong geometry");
  ok(reject(()->Arranger.flatten(2,List.of(new Arranger.Scene(intro,16),new Arranger.Scene(main,16),new Arranger.Scene(intro,1)))),"reject 33 bars");
  var silence=Arranger.capture("Break",tracks,7680,3840);
  ok(Arranger.flatten(2,List.of(new Arranger.Scene(intro,1),new Arranger.Scene(silence,1),new Arranger.Scene(main,1))).notes().get(0).get(1).start()==7680,"empty intermediate bar retained");
  ok(reject(()->new Arranger.Scene(main,0)),"invalid repetition");
 }
}
