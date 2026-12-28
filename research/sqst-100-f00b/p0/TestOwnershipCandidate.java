package org.mwave.seqtik.qa;
import java.util.*;
import static org.mwave.seqtik.qa.OwnershipCandidate.*;
public class TestOwnershipCandidate {
 static class Sink implements OwnershipCandidate.Sink {
  List<String> events=new ArrayList<>();int failOn=-1,onCount;boolean failPanic;
  public void on(Route r,long token,int v)throws Exception{events.add("on:"+r.pitch()+":"+token);if(++onCount==failOn)throw new Exception("injected ON failure");}
  public void off(Route r,long token){events.add("off:"+r.pitch()+":"+token);}
  public void panic()throws Exception{events.add("panic");if(failPanic)throw new Exception("panic unconfirmed");}
 }
 static void eq(boolean b){if(!b)throw new AssertionError();}
 static Event event(long gen,String source,long id,int pitch){return new Event(new NoteId(gen,source,id,pitch),new Route("pcm",0,1,pitch),80);}
 interface Test{void run()throws Exception;}
 static int pass;
 static void ok(String n,Test t)throws Exception{t.run();pass++;System.out.println("PASS "+n);}
 public static void main(String[] args)throws Exception{
  ok("P0-01 chord shared pitch released only on last owner",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);var a=event(1,"touch",1,60);var b=event(1,"touch",1,64);var c=event(1,"score",7,64);eq(m.onGroup(List.of(a,b))==Status.OK);eq(m.onGroup(List.of(c))==Status.OK);eq(s.events.size()==2);eq(m.off(a.id())==Status.OK);eq(m.off(b.id())==Status.OK);eq(s.events.size()==3&&s.events.get(2).startsWith("off:60:"));eq(m.off(c.id())==Status.OK&&s.events.get(3).startsWith("off:64:"));eq(m.ownerCount()==0);eq(!s.events.get(0).split(":")[2].equals(s.events.get(1).split(":")[2]));});
  ok("P0-02 generation and source scopes",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);var old=event(1,"touch",1,60);m.onGroup(List.of(old));eq(m.advance(2));var next=event(2,"touch",1,60);m.onGroup(List.of(next));eq(m.off(old.id())==Status.STALE&&m.ownerCount()==1);eq(m.off(next.id())==Status.OK);});
  ok("distinct routes same pitch isolation",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);var a=event(1,"touch",1,60);var b=new Event(new NoteId(1,"touch",2,60),new Route("pcm",1,2,60),80);eq(m.onGroup(List.of(a,b))==Status.OK&&m.routeCount()==2);m.off(a.id());eq(m.routeCount()==1);});
  ok("P0-03 capacity preflight rejects whole group",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);var list=new ArrayList<Event>();for(int i=0;i<33;i++)list.add(event(1,"touch",i,60));eq(m.onGroup(list)==Status.FULL&&s.events.isEmpty()&&m.ownerCount()==0);});
  ok("route voice limit rejects group atomically",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,1,s);eq(m.onGroup(List.of(event(1,"a",1,60),event(1,"a",1,64)))==Status.FULL&&s.events.isEmpty());});
  ok("P0-04 unknown duplicate off idempotent",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);var a=event(1,"touch",1,60);eq(m.off(a.id())==Status.UNKNOWN);eq(m.onGroup(List.of(a))==Status.OK);eq(m.off(a.id())==Status.OK&&m.off(a.id())==Status.UNKNOWN&&s.events.size()==2);});
  ok("duplicate on group rejected no dispatch",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);var a=event(1,"touch",1,60);eq(m.onGroup(List.of(a,a))==Status.REJECTED&&s.events.isEmpty());});
  ok("partial downstream failure forces panic and fail latch",()->{Sink s=new Sink();s.failOn=2;var m=new OwnershipCandidate(1,32,24,s);eq(m.onGroup(List.of(event(1,"a",1,60),event(1,"a",1,64)))==Status.FAULT);eq(s.events.contains("panic")&&s.events.stream().filter(x->x.startsWith("off:")).count()==2&&m.ownerCount()==0);eq(m.onGroup(List.of(event(1,"a",2,65)))==Status.FAULT);});
  ok("panic failure cannot claim re-admission",()->{Sink s=new Sink();s.failPanic=true;var m=new OwnershipCandidate(1,32,24,s);m.onGroup(List.of(event(1,"a",1,60)));eq(!m.advance(2)&&m.onGroup(List.of(event(2,"a",1,64)))==Status.FAULT);});
  ok("release one source leaves shared key retained",()->{Sink s=new Sink();var m=new OwnershipCandidate(1,32,24,s);m.onGroup(List.of(event(1,"touch",1,60),event(1,"score",1,60)));m.releaseSource("touch");eq(m.ownerCount()==1&&s.events.size()==1);m.releaseSource("score");eq(m.ownerCount()==0&&s.events.size()==2);});
  ok("Clock FA 24 F8, STOP F8 CONTINUE",()->{Clock c=new Clock();c.midi(0xfa);for(int i=0;i<24;i++)c.midi(0xf8);eq(c.tick()==960);c.midi(0xfc);c.midi(0xf8);eq(c.tick()==960);c.midi(0xfb);c.midi(0xf8);eq(c.tick()==1000);});
  ok("Clock loss fails closed until explicit START",()->{Clock c=new Clock();c.midi(0xfa);c.midi(0xf8);c.loss();c.midi(0xf8);c.midi(0xfb);c.midi(0xf8);eq(c.tick()==40&&!c.running());c.midi(0xfa);c.midi(0xf8);eq(c.running()&&c.tick()==40);});
  System.out.println("TOTAL "+pass+"/12 isolated control candidate, NOT integrated R7");
 }
}
