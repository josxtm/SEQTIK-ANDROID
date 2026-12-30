package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestQuotaR2 {
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);}
 static Plan plan(int id,Plan.Note... n){Plan p=new Plan();Plan.Track t=new Plan.Track("Pista prueba",id);t.notes.addAll(List.of(n));p.tracks.add(t);return p;}
 static Plan.Note n(int t,int l,int... pitches){return new Plan.Note(t,l,96,Arrays.stream(pitches).boxed().toList());}
 static String reject(Plan p){try{p.timeline();throw new AssertionError("admitió exceso");}catch(IllegalArgumentException ex){return ex.getMessage();}}
 public static void main(String[] args){
  int bass=Dsp008Catalog.BASS*256;
  int[] pitches={65,66,67,63,65};
  Plan seq=plan(bass);for(int i=0;i<5;i++)seq.tracks.get(0).notes.add(n(i*240,240,pitches[i]));
  ok(seq.timeline().stream().filter(e->e.getVelocity()>0).count()==5,"cinco notas consecutivas F4 F#4 G4 D#4 F4 admitidas en BASS303");
  Plan overlap=plan(bass,n(0,480,65),n(240,240,66));String message=reject(overlap);
  System.out.println("R1 rechazo solape: "+message);
  ok(message.contains("BASS303")&&message.contains("2/1")&&message.contains("Pista prueba"),"exceso legítimo diferencia motor, pista, simultaneidad y límite");
  ok(plan(bass,n(0,240,65),n(240,240,65)).timeline().stream().filter(e->e.getVelocity()>0).count()==2,"reataque contiguo misma nota");
  for(var engine:Dsp008Catalog.ENGINES){
    int[] yes=java.util.stream.IntStream.range(60,60+engine.voices()).toArray();
    int[] no=java.util.stream.IntStream.range(60,61+engine.voices()).toArray();
    ok(plan(engine.id(),n(0,960,yes)).timeline().stream().filter(e->e.getVelocity()>0).count()==engine.voices(),"límite exacto "+engine.name()+" "+engine.voices());
    ok(reject(plan(engine.id(),n(0,960,no))).contains((engine.voices()+1)+"/"+engine.voices()),"exceso rechazado "+engine.name());
  }
  Plan separate=plan(bass,n(0,960,60));var other=new Plan.Track("Otra",bass);other.notes.add(n(0,960,64));separate.tracks.add(other);
  ok(separate.timeline().stream().filter(e->e.getVelocity()>0).count()==2,"cuota independiente por pista DSP");
  ok(separate.dspCount()==2,"dos contextos originales");

 }
}
