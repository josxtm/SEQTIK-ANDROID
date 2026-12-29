// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
import java.nio.file.*;
import static org.mwave.seqtik.soundlab.Plan.*;

/** Real project/Score/ownership classes; fake numerical backend never loads
 * JNI, calls an original DSP render, opens AudioTrack or creates an APK. */
public class TestDsp008 {
 static int passed;
 static void ok(boolean b,String msg){if(!b)throw new AssertionError(msg);passed++;System.out.println("PASS "+passed+" "+msg);}
 interface Action {void run()throws Exception;}
 static void reject(Action act,String msg)throws Exception{boolean failed=false;try{act.run();}catch(Exception good){failed=true;}ok(failed,msg);}
 static Set<Integer> legacy=Set.of(0,1,2,1280,2560);
 static Plan.Note n(int tick,int pitch){return new Plan.Note(tick,960,90,List.of(pitch));}
 static Plan four() {
   Plan p=new Plan();
   int i=0;for(var e:Dsp008Catalog.ENGINES){var t=new Plan.Track(e.name(),e.id());t.notes.add(n(i++*960,60));p.tracks.add(t);}
   return p;
 }
 static final class Fake implements Dsp008Bus.Backend {
  long next;boolean failOpen,failRender,failedValue;
  Map<Long,Integer> key=new LinkedHashMap<>();
  Map<Long,List<String>> log=new LinkedHashMap<>();
  int renderCalls;
  public long open(int k){if(failOpen)return -7;long h=++next;key.put(h,k);log.put(h,new ArrayList<>());return h;}
  public int command(long h,int k,int op,int a,int b){if(!Objects.equals(key.get(h),k))return -1;log.get(h).add(op+":"+a+":"+b);if(op==Dsp008Bus.CLOSE)key.remove(h);return 0;}
  public int renderMono(long h,int k,ByteBuffer target,int frames){
    if(!Objects.equals(key.get(h),k))return -1;
    renderCalls++;if(failRender)return -9;
    // One constant sentinel per lane tests arithmetic, not sound generation.
    for(int f=0;f<frames;f++)target.putFloat(f*4,failedValue?Float.NaN:.125f*(h%2==0?1:-1));return 0;
  }
 }
 static void project()throws Exception{
  Plan old=Plan.initial();String original=old.save();
  ok(original.equals(Plan.open(original,legacy).save()),"Legacy Felucca project byte-identical round trip");
  Plan p=four();p.tracks.get(0).params[5]=1;p.tracks.get(1).params[0]=-384;p.tracks.get(1).params[2]=255;p.tracks.get(2).params[2]=-24;
  p.tracks.get(0).volume=38;p.tracks.get(1).pan=-64;p.tracks.get(3).mute=true;
  p.automation=List.of(new Automation.Point(0,1,Dsp008Catalog.DRUM*256,0,-384));
  String saved=p.save();Plan reopened=Plan.open(saved,legacy);
  ok(saved.equals(reopened.save()),"Closed gate preserves 4 engine IDs, parameters, mix, notes, automation (no remap)");
  for(int i=0;i<4;i++)ok(reopened.tracks.get(i).id==Dsp008Catalog.ENGINES.get(i).id(),"Stable ID "+i);
  Path dir=Files.createTempDirectory("dsp008-disposable");
  try{
   ProjectBackup backup=new ProjectBackup(Set.of(Plan.DSP),legacy,b->{throw new AssertionError("sample requested");});
   backup.validateProject(dir,saved.getBytes(java.nio.charset.StandardCharsets.UTF_8));ok(true,"Existing backup validator accepts candidate without sample or new project format");
  }finally{Files.delete(dir);}
  reject(()->Dsp008Bus.production(true),"Tablet assertion alone cannot load JNI");
  reject(()->Dsp008Bus.production(false),"Non-tablet cannot load JNI");
  p.tracks.get(0).file="a".repeat(64);reject(p::save,"No sample masquerading as DSP");p.tracks.get(0).file="";
  p.tracks.get(3).params[0]=0;reject(p::save,"CZ-1 INIT setters remain blocked");p.tracks.get(3).params[0]=Track.DEFAULT;
  p.tracks.get(0).params[5]=2;reject(p::save,"Wave selector range checked");p.tracks.get(0).params[5]=1;
  p.tracks.get(2).params[2]=-25;reject(p::save,"Signed Prophet coarse bounds checked");p.tracks.get(2).params[2]=-24;
  reject(()->new Automation.Point(0,1,Dsp008Catalog.DRUM*256,0,-385),"Signed automation range checked");
  reject(()->new Automation.Point(0,1,Dsp008Catalog.DRUM*256,0,0,true),"No unaccredited DSP interpolation");
  ok(new MidiWire.Learn(0,33,1,0,Dsp008Catalog.DRUM*256).value(new MidiWire.Message(new byte[]{(byte)0xb0,33,0}))==-384,"MIDI CC local scaling maps exact signed range");
  ok(original.equals(old.save()),"Legacy project not mutated by candidate tests");
 }
 static void timeline()throws Exception{
  Plan p=four();var edges=p.playbackTimeline();
  ok(p.dspCount()==4&&Arrays.stream(p.parts).allMatch(i->i==-1),"Score/TIK allocates four distinct DSP lanes, no Felucca slot stolen");
  ok(edges.stream().filter(e->e.getOwner()>0&&e.getVelocity()>0).count()==4,"Four real Score note-ons, no extra clocks");
  ok(edges.stream().filter(e->e.getOwner()>0).allMatch(e->e.getFrame()%128==0),"Original block 128/TIK960 cadence");
  p.tracks.add(new Plan.Track("Felucca",0));p.tracks.get(4).notes.add(n(0,64));
  edges=p.playbackTimeline();ok(p.dspCount()==4&&p.parts[4]==0&&p.parts[0]<0,"Mixed project separates four candidate contexts and legacy part");
  for(int i=0;i<4;i++)p.tracks.get(i).mute=true;
  p.playbackTimeline();ok(p.dspCount()==0&&p.parts[4]==0,"Masked unavailable DSP cannot reroute or block audible legacy path");
  Plan overflow=four();var t=new Plan.Track("Extra DSP",Dsp008Catalog.BASS*256);t.notes.add(n(0,66));overflow.tracks.add(t);reject(overflow::playbackTimeline,"Fifth active candidate context rejected");
  Plan q=four();byte[] score=UniverseScore.write(q);Plan round=UniverseScore.read(score,legacy);
  ok(round.tracks.stream().map(x->x.id).toList().equals(q.tracks.stream().map(x->x.id).toList()),"Universe Score preserves exact external provider identity");
  String changed=new String(score,java.nio.charset.StandardCharsets.UTF_8).replace(Dsp008Catalog.ENGINES.get(0).sha(),"0".repeat(64));reject(()->UniverseScore.read(changed.getBytes(java.nio.charset.StandardCharsets.UTF_8),legacy),"Score rejects provider hash mismatch");
 }
 static void ownership(){
  Live live=new Live(i->i==4?NoteOwnership.Kind.NATIVE:NoteOwnership.Kind.DSP008);List<Sampler.Event> received=new ArrayList<>();Live.Sink sink=received::add;
  var a=new Sampler.Event(0,1,0,1,60,90,1);var b=new Sampler.Event(0,2,1,2,60,90,1);
  live.scoreBlock(List.of(a,b),sink);
  ok(received.size()==2&&live.routes()==2,"Same note on independent DSP tracks does not alias");
  int contact=live.press(0,List.of(60),96,50);live.pump(sink);
  ok(contact>0&&received.size()==2&&live.references(0,60)==2,"Score/contact share only same physical route");
  live.scoreBlock(List.of(new Sampler.Event(128,1,0,1,60,0,1)),sink);
  ok(received.size()==2&&live.references(0,60)==1,"Score off cannot cut remaining contact");
  live.flush(sink);
  ok(received.size()==3&&received.get(2).lane()==0&&live.references(1,60)==1,"Contact release leaves other lane alone");
  live.releaseAll(sink);ok(received.size()==4&&live.routes()==0,"Stop releases all owners exactly once");
 }
 static void bus()throws Exception{
  Fake backend=new Fake();Dsp008Bus bus=new Dsp008Bus(backend);Plan p=four();
  for(int i=0;i<4;i++)bus.prepare(i,p.tracks.get(i));
  ok(bus.count()==4&&backend.key.size()==4,"One handle per track");
  reject(()->bus.prepare(4,p.tracks.get(0)),"Context quota fail closed");
  bus.set(0,5,1);bus.event(0,60,90);bus.event(1,60,90);bus.event(0,60,0);
  ok(backend.log.get(1L).size()==3&&backend.log.get(2L).size()==1,"Control dispatched exclusively to owning track");
  bus.mix(0,100,-64,false);bus.mix(1,100,63,false);bus.mix(2,100,0,true);bus.mix(3,0,0,false);bus.block();
  ok(bus.stereo[0]==-.125f&&bus.stereo[1]==.125f&&backend.renderCalls==4,"Independent pan/mute/volume on common numeric stereo bus");
  ok(Output.combinedSample((short)100,.25f,.125f)==6244.0&&Output.combinedSample((short)100,.25f,0)==4196.0,"Actual common Output sum adds DSP once; legacy arithmetic unchanged");
  backend.failedValue=true;reject(bus::block,"Nonfinite block rejected");ok(bus.stereo[0]==0&&bus.stereo[1]==0,"Fault discards all staged output");
  bus.close();ok(backend.key.isEmpty(),"Fault cleanup closes all contexts");
  var dup=new Fake();try(var d=new Dsp008Bus(dup)){d.prepare(2,p.tracks.get(0));d.prepare(8,p.tracks.get(0));ok(dup.key.size()==2,"Two same-provider tracks get distinct handles");}
  ok(dup.key.isEmpty(),"Duplicate-provider lifecycle closed");
 }
 public static void main(String[] args)throws Exception{project();timeline();ownership();bus();System.out.println("PASS DSP-LAB-008 grouped real project/Score/ownership + neutral bus checks="+passed);}
}

