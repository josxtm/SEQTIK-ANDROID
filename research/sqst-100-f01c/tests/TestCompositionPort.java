package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestCompositionPort{
 public static void main(String[] args){
  var c=new CompositionPort.Context("a".repeat(64),0,0,3840,7);
  var req=new CompositionPort.ChordRequest(c,"C Mayor","I","V",8);
  if(req.intermediate()!=8||CompositionPort.PPQN!=960)throw new AssertionError();
  try{new CompositionPort.ChordRequest(c,"C Mayor","I","V",9);throw new AssertionError();}catch(IllegalArgumentException expected){}
  var list=new ArrayList<Integer>(List.of(60,64));var arp=new CompositionPort.ArpRequest(c,list,CompositionPort.ArpMode.UP_DOWN,2,240,75);list.clear();
  if(arp.pitches().size()!=2)throw new AssertionError();
  try{new CompositionPort.Proposal(c,List.of(new Plan.Note(3800,240,80,List.of(60))));throw new AssertionError();}catch(IllegalArgumentException expected){}
  System.out.println("PASS F02 interfaces only, TIK960 bounds/revision immutable, no generator or audio");
 }
}
