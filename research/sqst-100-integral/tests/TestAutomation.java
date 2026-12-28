package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestAutomation {
 static int pass;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++pass)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(IllegalArgumentException ex){return true;}}
 public static void main(String[] args){
  var v=new Automation.Key(0,-1);var pan=new Automation.Key(0,-2);
  var ps=List.of(new Automation.Point(960,0,0,-1,50),new Automation.Point(1920,0,0,-1,75),new Automation.Point(960,0,0,-2,-20));
  var r=new Automation.Runner(ps,120,k->k.param()==-1?100:0);
  Map<Automation.Key,Integer> emitted=new TreeMap<>();
  r.at(0,emitted::put);ok(emitted.get(v)==100&&emitted.get(pan)==0,"base values");
  emitted.clear();r.at(Automation.frame(960,120)-128,emitted::put);ok(emitted.isEmpty(),"no early transition");
  r.at(Automation.frame(960,120),emitted::put);ok(emitted.get(v)==50&&emitted.get(pan)==-20,"exact rounded block");
  emitted.clear();r.at(Automation.frame(1920,120),emitted::put);ok(emitted.get(v)==75&&emitted.size()==1,"only changed values");
  emitted.clear();r.at(0,emitted::put);ok(emitted.get(v)==100&&emitted.get(pan)==0,"loop/rewind restores baseline");
  ok(reject(()->new Automation.Point(960,0,0,-1,101)),"bad volume");
  ok(reject(()->new Automation.Point(960,0,0,14,128)),"bad effect");
  ok(reject(()->new Automation.Runner(List.of(ps.get(0),ps.get(0)),120,k->0)),"duplicate point");
  ok(Automation.frame(960,120)==(22050+64)/128*128,"same rational clock as notes");
 }
}
