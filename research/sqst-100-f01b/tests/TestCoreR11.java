package org.mwave.seqtik.soundlab;
import java.util.*;

public class TestCoreR11 {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static Sampler.Event e(int owner,int lane,int note,int vel){return new Sampler.Event(0,owner,lane,lane+1,note,vel,1);}
 static class Sink implements Live.Sink{
  final List<Sampler.Event> bytes=new ArrayList<>();int panic,failAt=-1,ons;boolean failOff;
  public void send(Sampler.Event e){bytes.add(e);if(e.velocity()>0&&++ons==failAt)throw new IllegalStateException("Injected sink");if(e.velocity()==0&&failOff)throw new IllegalStateException("Injected off");}
  public void panic(){panic++;}
  long offs(){return bytes.stream().filter(e->e.velocity()==0).count();}
 }
 static void overlaps(){
  Live live=new Live();Sink s=new Sink();
  live.scoreBlock(List.of(e(100001,0,60,80),e(100002,0,64,80)),s);
  int a=live.press(0,List.of(60),96,1000);check(a>0,"contact");live.pump(s);
  check(live.references(0,60)==2&&s.ons==2,"shared route");
  live.scoreBlock(List.of(e(100001,1,60,0)),s);check(live.references(0,60)==2,"wrong route off");
  live.scoreBlock(List.of(e(100001,0,60,0),e(100002,0,64,0)),s);
  check(s.offs()==1&&live.references(0,60)==1,"source isolation");
  live.up(a);for(int i=0;i<38;i++)live.pump(s);
  check(s.offs()==2&&live.routes()==0,"final off");live.scoreBlock(List.of(e(100001,0,60,0)),s);check(s.offs()==2,"duplicate off");
  System.out.println("PASS score/contact refcount, wrong route, duplicates");
 }
 static void limits(){
  Plan p=Plan.initial();Arrays.fill(p.parts,-1);p.parts[0]=0;
  Output o=new Output(null,p);Sink s=new Sink();
  List<Sampler.Event> seven=new ArrayList<>();for(int i=1;i<=7;i++)seven.add(e(i,0,50+i,80));
  o.live.scoreBlock(seven,s);check(o.live.routes()==7,"native 7");
  int a=o.live.press(0,List.of(70,71),80,500);o.live.pump(s);
  check(s.ons==7&&!o.live.hasContact(a)&&o.live.routes()==7,"no partial native chord");
  try{o.live.scoreBlock(List.of(e(50,0,70,80),e(51,0,71,80)),s);throw new AssertionError("score accepted");}
  catch(IllegalStateException expected){}
  check(s.ons==7&&s.panic==1&&o.live.routes()==0&&o.live.faulted(),"fail latch native");
  Live pcm=new Live();Sink b=new Sink();List<Sampler.Event> many=new ArrayList<>();for(int i=0;i<23;i++)many.add(e(i+1,0,i+30,80));pcm.scoreBlock(many,b);
  int tok=pcm.press(0,List.of(90,91),80,500);pcm.pump(b);check(b.ons==23&&!pcm.hasContact(tok),"no partial PCM group");
  pcm.scoreBlock(List.of(e(80,0,90,80)),b);check(pcm.routes()==24,"PCM 24");pcm.releaseAll(b);check(b.offs()==24&&pcm.routes()==0,"release all PCM");
  System.out.println("PASS native 8 / PCM 24 cap, atomic contact and score rejection");
 }
 static void fail(){
  Live l=new Live();Sink s=new Sink();s.failAt=2;s.failOff=true;
  try{l.scoreBlock(List.of(e(1,0,60,80),e(2,0,64,80),e(3,0,67,80)),s);throw new AssertionError("expected");}catch(IllegalStateException expected){}
  check(s.ons==2&&s.offs()==2&&s.panic==1&&l.faulted()&&l.logicalOwners()==0,"partial backend cleanup");
  try{l.scoreBlock(List.of(e(4,0,70,80)),s);throw new AssertionError("fault resumed");}catch(IllegalStateException expected){}
  check(s.ons==2,"latched no on");
  System.out.println("PASS backend failure attempts every Off + Panic, fail latch");
 }
 static void clock(){
  Plan p=Plan.initial();Arrays.fill(p.parts,-1);
  Output o=new Output(null,p,CoreTransport.Mode.EXTERNAL_LOGICAL);o.samples[0]=new Sampler.Sample(60,new byte[0]);Sink s=new Sink();CoreTransport c=o.core;
  check(!c.externalBlock(List.of(CoreTransport.CLOCK),List.of(e(1,0,60,80)),0,s),"clock stopped");
  check(c.externalBlock(List.of(CoreTransport.START),List.of(e(1,0,60,80)),1,s),"FA");
  for(int i=1;i<=24;i++)check(c.midi(CoreTransport.CLOCK,i*10_000_000L,s)==CoreTransport.Result.APPLIED,"pulse");
  check(c.snapshot().tick()==960&&c.snapshot().pulses()==24,"24 pulses 960 TIK");
  long t=241_000_000L;
  check(!c.externalBlock(List.of(CoreTransport.CONTINUE,CoreTransport.START,CoreTransport.STOP),List.of(e(2,0,64,80)),t,s),"stop wins");
  check(c.snapshot().tick()==960&&s.offs()==1&&s.ons==1,"stop preserves position and no ons");
  check(c.externalBlock(List.of(CoreTransport.CONTINUE,CoreTransport.CLOCK),List.of(e(2,0,64,80)),t+1,s),"FB");
  check(c.snapshot().tick()==1000,"continue position");
  check(c.checkTimeout(t+1+CoreTransport.TIMEOUT_NS,s)==CoreTransport.Result.LOST&&s.offs()==2,"timeout release");
  check(!c.externalBlock(List.of(CoreTransport.CONTINUE,CoreTransport.CLOCK),List.of(e(3,0,67,80)),t+2+CoreTransport.TIMEOUT_NS,s),"FB blocked after loss");
  check(c.externalBlock(List.of(CoreTransport.START),List.of(e(3,0,67,80)),t+3+CoreTransport.TIMEOUT_NS,s)&&c.snapshot().tick()==0,"FA reset");
  c.midi(CoreTransport.STOP,t+4+CoreTransport.TIMEOUT_NS,s);check(o.live.routes()==0,"final release");
  CoreTransport internal=new CoreTransport(CoreTransport.Mode.INTERNAL,new Live());internal.internalStart();internal.internalPosition(960);check(internal.snapshot().pulses()==24,"internal pulse count");internal.internalPause(s);internal.internalPosition(1000);check(internal.snapshot().tick()==960,"pause");internal.internalContinue();internal.internalPosition(1000);check(internal.snapshot().tick()==1000,"continue");
  System.out.println("PASS actual Output logical adapter FA/FB/FC/F8, STOP priority, 40 TIK, timeout, internal clock");
 }
 static void cycle(){
  Live l=new Live();Sink s=new Sink();CoreTransport c=new CoreTransport(CoreTransport.Mode.INTERNAL,l);c.internalStart();
  var ev=List.of(e(1,0,60,80),new Sampler.Event(384,1,0,1,60,0,1));
  TransportCycle t=new TransportCycle(ev,512);
  t.beginGroup(true,false,g->l.scoreBlock(g,s),()->c.internalRestart(s));t.blockWritten();
  int tok=l.press(0,List.of(60),80,1000);l.pump(s);check(l.references(0,60)==2,"live + score");
  c.internalPause(s);check(l.references(0,60)==1&&!l.hasContact(tok)&&s.offs()==0,"pause preserves score");
  c.internalContinue();long before=t.written;t.beginGroup(true,true,g->l.scoreBlock(g,s),()->c.internalRestart(s));check(s.offs()==1&&s.ons==2&&l.routes()==1,"rewind off/on");
  check(t.position(before)==0,"head epoch");l.up(tok);l.pump(s);check(l.routes()==1,"late contact ignored");
  c.internalStop(s);check(l.routes()==0&&s.offs()==2,"stop");
  try{l.scoreBlock(List.of(e(2,0,64,80)),s);throw new AssertionError("finished resumed");}catch(IllegalStateException expected){}
  System.out.println("PASS real TransportCycle group rewind, pause resume, epoch, stop");
 }
 public static void main(String[] args){overlaps();limits();fail();clock();cycle();}
}
