package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
public final class TestQaJni {
 static int n;
 static void ok(boolean v,String m){if(!v)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static Dsp008Qa.Permit confirm(Dsp008Catalog.Engine e){
  var diagnostic=new Dsp008Admission.Report("SEALED_LOAD_VERIFIED","host fake control only",List.of(-7,-7,-7,-7));
  int[] values=new int[16];Arrays.fill(values,Plan.Track.DEFAULT);
  if(!e.params().isEmpty())values[0]=e.params().get(0).def();
  return new Dsp008Qa.Receipt(diagnostic,System::nanoTime).confirm(e.id(),values,true,true,true);
 }
 public static void main(String[] args)throws Exception{
  // Host JVM + real JNI_OnLoad/registration + C bridge compiled with aborting
  // fake providers. Never call render; not Android ART or real sound.
  ok(Arrays.equals(Dsp008Bus.probeSealed(Path.of(args[0])),new int[]{-7,-7,-7,-7}),"four legacy JNI openings SEALED");
  for(var e:Dsp008Catalog.ENGINES){
   var p=confirm(e);var model=p.plan();p.bindOwner(model);
   try(var bus=Dsp008Bus.qa(p)){
    bus.prepare(0,model.tracks.get(0));
    if(!e.params().isEmpty())bus.set(0,0,e.params().get(0).def());
    var live=new Live(i->bus.available(i)?NoteOwnership.Kind.DSP008:NoteOwnership.Kind.UNAVAILABLE);
    var sink=new Live.Sink(){public void send(Sampler.Event ev){bus.event(ev.lane(),ev.pitch(),ev.velocity());}public void panic(){bus.release();}};
    ok(live.press(0,List.of(p.pitch()),64,1)>0&&live.pump(sink),"owner Note On "+e.name());
    live.pump(sink);ok(live.routes()==0&&live.logicalOwners()==0,"owner Note Off "+e.name());
    live.finish(sink);p.cancel();bus.release();
   }
   ok(Arrays.equals(Dsp008Bus.probeSealed(Path.of(args[0])),new int[]{-7,-7,-7,-7}),"closed legacy gate after "+e.name());
  }
  for(boolean panic:new boolean[]{false,true}){
   var permit=confirm(Dsp008Catalog.ENGINES.get(0));permit.bindOwner(permit.plan());
   try(var bus=Dsp008Bus.qa(permit)){
    bus.prepare(0,permit.plan().tracks.get(0));
    var live=new Live(i->NoteOwnership.Kind.DSP008);
    var sink=new Live.Sink(){public void send(Sampler.Event ev){bus.event(ev.lane(),ev.pitch(),ev.velocity());}public void panic(){bus.release();}};
    live.press(0,List.of(48),64,90);live.pump(sink);
    permit.cancel();
    if(panic){live.requestPanic();try{live.checkPanic(sink);throw new AssertionError("panic ignored");}catch(IllegalStateException expected){}}
    else live.finish(sink);
    ok(live.routes()==0&&live.logicalOwners()==0,(panic?"Panic":"STOP")+" releases held note after cancellation");
   }
  }
  var p=confirm(Dsp008Catalog.ENGINES.get(0));p.bindOwner(p.plan());
  try(var bus=Dsp008Bus.qa(p)){
   bus.prepare(0,p.plan().tracks.get(0));
   var live=new Live(i->NoteOwnership.Kind.DSP008);
   var sink=new Live.Sink(){public void send(Sampler.Event ev){bus.event(ev.lane(),ev.pitch(),ev.velocity());}public void panic(){bus.release();}};
   live.press(0,List.of(63),64,1);
   try{live.pump(sink);throw new AssertionError("injected command accepted");}
   catch(IllegalStateException expected){ok(live.faulted()&&live.routes()==0,"injected provider failure closes ownership");}
   p.cancel();
  }
  var next=confirm(Dsp008Catalog.ENGINES.get(1));next.bindOwner(next.plan());
  try(var bus=Dsp008Bus.qa(next)){bus.prepare(0,next.plan().tracks.get(0));ok(bus.available(0),"new context after failed control");next.cancel();}
  ok(!Dsp008Catalog.AUDIO_ADMITTED,"normal production never admitted");
 }
}
