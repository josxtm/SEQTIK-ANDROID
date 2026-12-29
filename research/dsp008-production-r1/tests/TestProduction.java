// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.concurrent.atomic.*;
public class TestProduction {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static void rejects(Runnable x,String m){try{x.run();throw new AssertionError(m);}catch(IllegalArgumentException|IllegalStateException expected){ok(true,m);}}
 static class Fake implements Dsp008Bus.Backend {
  long seq;int calls,closed,released;boolean fail;Map<Long,Integer> handles=new HashMap<>();
  public long open(int k){handles.put(++seq,k);return seq;}
  public int command(long h,int k,int op,int a,int b){if(!Objects.equals(handles.get(h),k))throw new AssertionError("route");calls++;if(op==Dsp008Bus.CLOSE){handles.remove(h);closed++;}if(op==Dsp008Bus.RELEASE)released++;return 0;}
  public int renderMono(long h,int k,ByteBuffer target,int frames){
   // Scalar sentinel control only, no provider or music execution.
   float scale=switch(k){case 2->1;case 5->32768;case 3->48000;case 4->96000;default->throw new AssertionError();};
   var f=target.asFloatBuffer();for(int i=0;i<frames;i++)f.put(i,.25f);f.put(frames,fail?Float.NaN:.25f*scale);return 0;
  }
 }
 public static void main(String[] args)throws Exception{
  var plan=new Plan();for(var e:Dsp008Catalog.ENGINES){var t=new Plan.Track(e.name(),e.id());t.notes.add(new Plan.Note(0,960,127,List.of(48)));plan.tracks.add(t);}
  var f=new Plan.Track("Felucca",0);f.notes.add(new Plan.Note(0,960,90,List.of(60)));plan.tracks.add(f);
  var edges=plan.playbackTimeline();ok(plan.dspCount()==4&&plan.parts[4]==0&&edges.stream().filter(e->e.getOwner()>0).count()==10,"Score exact-time four DSP tracks + Felucca");
  var dir=Path.of(args[0]);var report=Dsp008Admission.inspectInstalled(dir,true,"arm64-v8a",4096,p->new int[]{-7,-7,-7,-7});
  Constructor<Dsp008MusicPermit> ctor=Dsp008MusicPermit.class.getDeclaredConstructor(Dsp008Admission.Report.class,boolean.class,Plan.class);ctor.setAccessible(true);
  var permit=ctor.newInstance(report,true,plan);
  AtomicBoolean foreign=new AtomicBoolean(true);Thread th=new Thread(()->foreign.set(permit.consumeNative(2)));th.start();th.join();
  ok(!foreign.get(),"foreign thread permit rejected");
  for(var e:Dsp008Catalog.ENGINES){ok(permit.consumeNative(e.key()),"exact reserved key "+e.key());ok(!permit.consumeNative(e.key()),"one use "+e.key());}
  permit.close();ok(!permit.consumeNative(2),"closed permit");
  for(var invalid:List.of(new Dsp008Admission.Report("PIN_BLOCKED","",List.of()),new Dsp008Admission.Report("SEALED_LOAD_VERIFIED","",List.of(-7,-7,-7,0)))){
   try{ctor.newInstance(invalid,true,plan);throw new AssertionError("invalid admitted");}catch(InvocationTargetException expect){ok(expect.getCause() instanceof IllegalArgumentException,"invalid permit report rejected");}
  }
  try{ctor.newInstance(report,false,plan);throw new AssertionError("tablet");}catch(InvocationTargetException e){ok(e.getCause() instanceof IllegalArgumentException,"unapproved tablet rejected");}
  Fake fake=new Fake();var bus=new Dsp008Bus(fake);
  for(int i=0;i<4;i++){bus.prepare(i,plan.tracks.get(i));bus.mix(i,100,0,false);bus.event(i,48,127);}
  bus.block();ok(bus.count()==4&&bus.stereo[0]>0&&bus.stereo[0]==bus.stereo[1],"four real Java routes, fake numeric common bus");
  bus.mix(0,100,-64,false);bus.block();ok(bus.stereo[0]>bus.stereo[1],"PAN affects selected lane");
  for(int i=0;i<4;i++)bus.mix(i,100,0,true);bus.block();ok(bus.stereo[0]==0&&bus.stereo[1]==0,"mute all lanes output zero");
  bus.set(0,0,127);rejects(()->bus.set(3,0,0),"CZ parameter unavailable");
  for(int i=0;i<4;i++)bus.event(i,48,0);
  fake.fail=true;rejects(bus::block,"invalid telemetry fails closed");ok(bus.stereo[0]==0,"failed block cleared");
  bus.close();ok(fake.closed==4&&fake.handles.isEmpty()&&fake.released==4,"Panic/close every context");
  var own=new NoteOwnership(i->NoteOwnership.Kind.DSP008,i->Dsp008Catalog.ENGINES.get(i).voices());
  ArrayList<Sampler.Event> sent=new ArrayList<>();Live.Sink sink=sent::add;
  var a=own.admission(1,NoteOwnership.Source.SCORE,new Sampler.Event(0,1,0,1,48,127,1));
  var b=own.admission(1,NoteOwnership.Source.CONTACT,new Sampler.Event(0,2,0,1,50,100,1));
  ok(!own.onGroup(List.of(a,b),sink)&&sent.isEmpty(),"BASS chord rejects atomically before dispatch");
  ok(own.onGroup(List.of(a),sink)&&sent.size()==1,"single BASS admission");
  var same=own.admission(1,NoteOwnership.Source.CONTACT,new Sampler.Event(0,3,0,1,48,100,1));
  ok(own.onGroup(List.of(same),sink)&&sent.size()==1,"shared score/live same pitch refcount");
  own.off(a.key(),0,1,0,sink);ok(sent.size()==1,"no premature off");
  own.off(same.key(),0,1,0,sink);ok(sent.size()==2&&sent.get(1).velocity()==0,"last owner releases");
  plan.tracks.get(0).notes.add(new Plan.Note(0,960,90,List.of(50)));rejects(plan::playbackTimeline,"score preflight BASS limit");
  ok(Output.candidateHeadroom(30000,10000,32766,1)<.277,"positive headroom");
  ok(Output.candidateHeadroom(-30000,-10000,32766,1)<.277,"negative headroom");
  ok(Output.candidateHeadroom(0,100,32766,1)==1,"no unnecessary attenuation");
  ok(Output.candidateHeadroom(40000,100,32766,1)==0,"historical overload not altered by added bus");
  ok(InstrumentIcon.kind(plan.tracks.get(0))==InstrumentIcon.Role.BASS&&InstrumentIcon.kind(plan.tracks.get(1))==InstrumentIcon.Role.DRUMS,"instrument icon by real engine");
  plan.tracks.get(0).notes.remove(1);
  plan.tracks.get(1).params[0]=-384;plan.tracks.get(1).volume=67;plan.tracks.get(2).pan=-30;
  plan.automation=List.of(new Automation.Point(0,1,plan.tracks.get(1).id,0,-384),new Automation.Point(960,1,plan.tracks.get(1).id,0,384));
  var restored=Plan.open(plan.save(),Set.of(0));
  ok(restored.save().equals(plan.save())&&restored.tracks.get(1).params[0]==-384&&restored.tracks.get(2).pan==-30,"project v2 exact IDs, signed parameters, mixer and automation roundtrip");
  var reg=new Plan();var rt=new Plan.Track("Original",0);rt.notes.add(new Plan.Note(0,960,90,List.of(60,64,67)));reg.tracks.add(rt);
  ok(reg.playbackTimeline().stream().filter(e->e.getOwner()>0).count()==6&&reg.dspCount()==0&&reg.parts[0]==0,"legacy Felucca score routing");
  var runner=new Automation.Runner(restored.automation,120,k->0);List<Integer> values=new ArrayList<>();
  runner.at(0,(k,v)->values.add(v));runner.at(Automation.frame(960,120),(k,v)->values.add(v));
  ok(values.equals(List.of(-384,384)),"automation DSP exact-time signed parameters");
  var budget=new Dsp008Budget();
  for(int x=0;x<191;x++)if(!budget.block(Dsp008Budget.DEADLINE_NS+1))throw new AssertionError("early cutoff");
  ok(!budget.block(Dsp008Budget.DEADLINE_NS+1),"watchdog bounded overload");
  budget.reset();for(int x=0;x<512;x++)if(!budget.block(1000))throw new AssertionError("healthy budget");
  ok(true,"watchdog healthy and reset");
  Path sandbox=Files.createTempDirectory("seqtik-music-project"),target=Files.createTempDirectory("seqtik-music-copy");
  byte[] project=restored.save().getBytes(java.nio.charset.StandardCharsets.UTF_8);
  var backup=new ProjectBackup(Set.of(Plan.DSP),Set.of(0),wav->{throw new AssertionError("unexpected WAV");});
  backup.validateProject(sandbox,project);
  Path zip=target.resolve("test.zip");backup.export(sandbox,project,"Music 14","org.mwave.seqtik.studio.qa4",zip);
  var verified=backup.inspect(zip);Path opened=backup.restore(sandbox,verified,"Restored",ProjectBackup.NO_FAULT);
  ok(Arrays.equals(Files.readAllBytes(opened),project),"actual backup and restore, candidate project binary identical");
  try{backup.restore(sandbox,verified,"Restored",ProjectBackup.NO_FAULT);throw new AssertionError("overwrite");}
  catch(java.io.IOException expected){ok(Arrays.equals(Files.readAllBytes(opened),project),"duplicate restore leaves original intact");}
  ok(backup.restoreDraftCopy(sandbox,project,"Draft")||Files.exists(sandbox.resolve("Draft.seq")),"recover candidate project draft");
  System.out.println("TOTAL "+n+" host controls; no ART or audio");
 }
}
