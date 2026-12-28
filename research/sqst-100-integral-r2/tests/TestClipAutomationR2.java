package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestClipAutomationR2{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean rejects(Runnable r){try{r.run();return false;}catch(Exception e){return true;}}
 public static void main(String[] args)throws Exception{
  var p=Plan.initial();var base=new Plan.Note(120,240,90,List.of(60));p.tracks.get(1).notes.add(base);
  var pat=Arranger.capture("A",p.tracks.stream().map(t->t.notes).toList(),0,3840);
  var clip=ClipArrangement.create(p.tracks.size(),true,List.of(pat),List.of(new Arranger.Scene(pat,2)));
  p.arrangement=clip;
  ok(p.tracks.get(1).notes.equals(List.of(base))&&p.effectiveNotes().get(1).size()==2&&p.usedBars()==2,"base intact, repeat projected");
  String bytes=clip.encode();var parsed=ClipArrangement.decode(BackupJson.parse(bytes.getBytes()),6);
  ok(parsed.encode().equals(bytes)&&parsed.project().notes().get(1).get(1).start()==3960,"strict roundtrip exact tick");
  ok(rejects(()->{try{ClipArrangement.decode(BackupJson.parse(bytes.getBytes()),5);}catch(Exception e){throw new IllegalArgumentException(e);}}),"lane geometry rejection");
  p.arrangement=clip.active(false);ok(p.effectiveNotes().get(1).equals(List.of(base))&&p.usedBars()==1,"disable no deletion");
  var a=new Automation.Point(0,1,2,-1,0,true);var b=new Automation.Point(1920,1,2,-1,100);
  var r=new Automation.Runner(List.of(a,b),120,k->75);Map<Automation.Key,Integer> got=new HashMap<>();
  r.at(0,got::put);ok(got.get(a.key())==0,"linear initial");
  r.at(Automation.frame(960,120),got::put);ok(Math.abs(got.get(a.key())-50)<=1,"bounded midpoint");
  r.at(Automation.frame(1920,120),got::put);ok(got.get(a.key())==100,"linear endpoint");
  r.at(0,got::put);ok(got.get(a.key())==0,"rewind reset");
  var step=new Automation.Runner(List.of(new Automation.Point(0,1,2,-1,0),b),120,k->75);step.at(Automation.frame(960,120),got::put);ok(got.get(a.key())==0,"legacy step unchanged");
  ok(rejects(()->new Automation.Point(0,1,0,0,10,true)),"unadmitted interpolation rejected");
 }
}
