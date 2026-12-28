package org.mwave.seqtik.soundlab;
import java.util.*;
import java.nio.file.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
public final class TestCompositionEngineR13 {
 static void need(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void reject(Runnable r){try{r.run();}catch(IllegalArgumentException e){return;}throw new AssertionError("expected rejection");}
 static Context context(int end){return new Context("a".repeat(64),1,0,end,42);}
 static List<Integer> list(String s){return Arrays.stream(s.split(",")).map(Integer::parseInt).toList();}
 static String notes(List<Plan.Note> notes){return String.join("|",notes.stream().map(n->String.join(",",n.pitches().stream().map(String::valueOf).toList())).toList());}
 public static void main(String[] args)throws Exception{
  int count=0;
  for(String row:Files.readAllLines(Path.of(args[0]))){
   String[] p=row.split("\t");int root=Integer.parseInt(p[0]),scale=Integer.parseInt(p[1]),between=Integer.parseInt(p[2]),size=Integer.parseInt(p[3]),lo=Integer.parseInt(p[4]),hi=Integer.parseInt(p[5]),beam=Integer.parseInt(p[7]);
   var result=CompositionEngine.harmony(new CompositionEngine.HarmonyRequest(context(38400),root,scale,list(p[8]),list(p[9]),between,size,lo,hi,CompositionEngine.Profile.valueOf(p[6]),beam,960,90));
   need(notes(result.proposal().notes()).equals(p[10]),"F08 voicings row "+count+" got "+notes(result.proposal().notes()));
   need(result.score()==Integer.parseInt(p[11]),"F08 score row "+count);
   need(result.between()==Integer.parseInt(p[12]),"F08 count row "+count);
   count++;
  }
  System.out.println("PASS "+count+" exact F08 harmony differential vectors");
  var ns=List.of(67,60,64,60);
  need(CompositionEngine.arpOrder(ns,ArpMode.ORDER,2,42).equals(List.of(67,60,64,79,72,76)),"ORDER");
  need(CompositionEngine.arpOrder(ns,ArpMode.UP,1,42).equals(List.of(60,64,67)),"UP");
  need(CompositionEngine.arpOrder(ns,ArpMode.DOWN,1,42).equals(List.of(67,64,60)),"DOWN");
  need(CompositionEngine.arpOrder(ns,ArpMode.UP_DOWN,1,42).equals(List.of(60,64,67,64)),"UPDN");
  var r=CompositionEngine.arpOrder(ns,ArpMode.RANDOM,2,42);need(r.equals(CompositionEngine.arpOrder(ns,ArpMode.RANDOM,2,42))&&new HashSet<>(r).equals(Set.of(60,64,67,72,76,79)),"RANDOM");
  need(CompositionEngine.arpOrder(List.of(120,127),ArpMode.UP,4,0).equals(List.of(120,127)),"octave overflow");
  need(CompositionEngine.arpOrder(List.of(60,72),ArpMode.ORDER,2,0).equals(List.of(60,72,84)),"octave dedup");
  var p=CompositionEngine.arp(new ArpRequest(new Context("a".repeat(64),1,960,1920,42),ns,ArpMode.UP,1,240,50),99);
  need(p.notes().size()==4&&p.notes().get(0).start()==960&&p.notes().get(3).start()==1680&&p.notes().stream().allMatch(n->n.length()==120&&n.velocity()==99),"ticks gate velocity");
  reject(()->CompositionEngine.arpOrder(List.of(0),ArpMode.UP,1,0));
  reject(()->CompositionEngine.arpOrder(List.of(60),ArpMode.UP,5,0));
  reject(()->CompositionEngine.harmony(new CompositionEngine.HarmonyRequest(context(960),0,0,List.of(60,64,67),List.of(59,62,67),2,3,48,84,CompositionEngine.Profile.BALANCED,12,960,90)));
  need(CompositionEngine.degreeVoicing(0,0,0,3,60,1).equals(List.of(64,67,72)),"theory inversion");
  need(CompositionEngine.degreeVoicing(0,0,0,5,48,0).equals(List.of(48,52,55,59,62)),"compound ninth");
  System.out.println("PASS ARP 5 modes, deterministic seed, rates/gates/range/dedup; reject out-of-range; theory inversion & compound extension");
 }
}
