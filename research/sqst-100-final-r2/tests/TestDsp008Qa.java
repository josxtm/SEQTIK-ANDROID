package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
public final class TestDsp008Qa {
 static int n;
 static void ok(boolean v,String m){if(!v)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static void reject(Runnable r,String m){try{r.run();throw new AssertionError(m);}catch(IllegalArgumentException|IllegalStateException expected){ok(true,m);}}
 public static void main(String[] args)throws Exception{
  var clock=new AtomicLong(1000000000L);
  var good=new Dsp008Admission.Report("SEALED_LOAD_VERIFIED","neutral fake",List.of(-7,-7,-7,-7));
  var bad=new Dsp008Admission.Report("GATE_BLOCKED","neutral fake",List.of(-7,-7,-7,0));
  int id=Dsp008Catalog.BASS*256;
  int[] values=new int[16];Arrays.fill(values,Plan.Track.DEFAULT);values[0]=77;
  reject(()->new Dsp008Qa.Receipt(bad,clock::get).confirm(id,values,true,true,true),"bad diagnostic cannot authorize");
  reject(()->new Dsp008Qa.Receipt(good,clock::get).confirm(id,values,false,true,true),"device guard");
  reject(()->new Dsp008Qa.Receipt(good,clock::get).confirm(id,values,true,false,true),"explicit local confirmation");
  reject(()->new Dsp008Qa.Receipt(good,clock::get).confirm(id,values,true,true,false),"busy context");
  var expired=new Dsp008Qa.Receipt(good,clock::get);clock.addAndGet(121_000_000_000L);
  reject(()->expired.confirm(id,values,true,true,true),"expired diagnostic");
  var receipt=new Dsp008Qa.Receipt(good,clock::get);
  var p=receipt.confirm(id,values,true,true,true);
  reject(()->receipt.confirm(Dsp008Catalog.DRUM*256,new int[16],true,true,true),"one diagnostic one permit");
  var model=p.plan();ok(model.tracks.size()==1&&model.master==Dsp008Qa.MASTER&&model.tracks.get(0).params[0]==77&&model.tracks.get(0).notes.isEmpty(),"disposable one-track bounded project");
  p.validate(model);model.master=100;reject(()->p.validate(model),"reject master mutation");model.master=Dsp008Qa.MASTER;
  ok(!p.consumeNative(2),"must bind owner before native");
  p.bindOwner(model);
  ok(!p.consumeNative(5),"wrong provider rejected");
  var foreign=new java.util.concurrent.atomic.AtomicBoolean(true);Thread t=new Thread(()->foreign.set(p.consumeNative(2)));t.start();t.join();ok(!foreign.get(),"foreign thread cannot consume");
  ok(p.consumeNative(2)&&!p.consumeNative(2),"same owner exact key and single consumption");
  p.cancel();ok(!p.active(),"cancel invalidates permit");
  for(var engine:Dsp008Catalog.ENGINES){int[] a=new int[16];Arrays.fill(a,Plan.Track.DEFAULT);var q=new Dsp008Qa.Receipt(good,clock::get).confirm(engine.id(),a,true,true,true);q.bindOwner(q.plan());ok(q.consumeNative(engine.key()),engine.name()+" exact key");q.cancel();}
  int[] invalid=values.clone();invalid[0]=128;reject(()->new Dsp008Qa.Receipt(good,clock::get).confirm(id,invalid,true,true,true),"parameter outside contract");
  var q=new Dsp008Qa.Receipt(good,clock::get).confirm(id,values,true,true,true);q.bindOwner(q.plan());clock.addAndGet(9_000_000_000L);ok(!q.active()&&!q.consumeNative(2),"owner lease expiry");
  ok(!Dsp008Catalog.AUDIO_ADMITTED,"production remains sealed");
 }
}
