package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestStemFreezeR3{
 static int n;static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(RuntimeException e){return true;}}
 static class Stage implements StemFreeze.Sink{int calls;boolean sealed,rolled;public void block(int lane,long frame,int count){calls++;}public void seal(){sealed=true;}public void rollback(){rolled=true;}}
 public static void main(String[] args)throws Exception{
  Plan p=Plan.initial();var t=p.tracks.get(1);t.file="a".repeat(64);t.notes.add(new Plan.Note(0,120,90,List.of(60)));
  ok(StemFreeze.assess(p,1)==StemFreeze.Topology.SINGLE_PCM_DRY,"one PCM lane logical independence");
  p.tracks.get(2).notes.add(new Plan.Note(0,120,90,List.of(61)));ok(StemFreeze.assess(p,1)==StemFreeze.Topology.SHARED_MIX,"native/PCM mixing shares master");
  ok(StemFreeze.assess(p,2)==StemFreeze.Topology.NATIVE_SHARED,"native FX/voices unsupported");
  p.tracks.get(2).file="b".repeat(64);ok(StemFreeze.assess(p,1)==StemFreeze.Topology.SHARED_MIX,"two PCM lanes coupled by voice pool and limiter");
  p.tracks.get(2).mute=true;ok(StemFreeze.assess(p,1)==StemFreeze.Topology.SHARED_MIX,"muted reserve still conservatively counted");
  p.tracks.get(2).notes.clear();ok(StemFreeze.assess(p,1)==StemFreeze.Topology.SINGLE_PCM_DRY,"original single-lane case retained");
  var stage=new Stage();var pass=new StemFreeze.Capture(true,1,256,stage);
  pass.accept(1,0,128);pass.accept(1,128,128);pass.finish();ok(stage.sealed&&!stage.rolled&&stage.calls==2,"finite fake sink exact coverage");
  var gap=new Stage();var g=new StemFreeze.Capture(true,1,256,gap);ok(reject(()->g.accept(1,128,128))&&gap.rolled&&!gap.sealed,"reject missing initial block, rollback");
  var foreign=new Stage();var f=new StemFreeze.Capture(true,1,256,foreign);ok(reject(()->f.accept(2,0,128))&&foreign.rolled,"foreign lane cannot publish");
  var partial=new Stage();var z=new StemFreeze.Capture(true,1,256,partial);z.accept(1,0,128);ok(reject(z::finish)&&partial.rolled&&!partial.sealed,"incomplete capture cannot seal");
  var canceled=new Stage();var c=new StemFreeze.Capture(true,1,256,canceled);c.cancel();c.cancel();ok(canceled.rolled&&!canceled.sealed&&reject(()->c.accept(1,0,128)),"cancel idempotent");
  ok(reject(()->new StemFreeze.Capture(false,1,256,new Stage()))&&!StemFreeze.PRODUCTION_ADMITTED,"production gate remains closed");
  byte[] original={1,2,3},frozen={7,8,9};String outSha="f".repeat(64);
  var receipt=StemFreeze.Receipt.seal(original,frozen,1,outSha,256);original[0]=99;
  ok(Arrays.equals(receipt.restore(frozen,outSha),new byte[]{1,2,3}),"restore sealed exact immutable original");
  ok(reject(()->receipt.restore(new byte[]{7,8,10},outSha))&&reject(()->receipt.restore(frozen,"e".repeat(64))),"later project edit or changed asset rejects full restore");
 }
}
