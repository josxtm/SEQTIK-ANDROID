package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestMidiSessionR2 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(RuntimeException e){return true;}}
 static byte[] b(int... xs){byte[] a=new byte[xs.length];for(int i=0;i<xs.length;i++)a[i]=(byte)xs[i];return a;}
 static class Port implements MidiSession.Port{
  final List<byte[]> sent=new ArrayList<>();int closes;
  public void send(byte[] m){sent.add(m.clone());}
  public void close(){closes++;}
 }
 public static void main(String[] args){
  var route=new MidiSession.Route(0,1,2);var map=new MidiWire.Learn(0,74,1,Automation.VOL,2);
  var port=new Port();var events=new ArrayList<Sampler.Event>();var controls=new ArrayList<Integer>();
  ok(reject(()->new MidiSession(false,port,List.of(route),List.of(map),new Live(),events::add,(x,v)->controls.add(v)))&&port.sent.isEmpty(),"hardware gate denies");
  var s=new MidiSession(true,port,List.of(route),List.of(map),new Live(),events::add,(x,v)->controls.add(v));
  s.receive(b(0xfa,0x90,60,90),0);ok(events.size()==1&&events.get(0).velocity()==90,"START plus real logical note");
  s.receive(b(0xb0,74,127,0xf8),1);ok(controls.equals(List.of(100))&&s.snapshot().tick()==40&&port.sent.isEmpty(),"CC learn active and clock, no echo");
  s.receive(b(0x90,60,90),2);ok(events.size()==1,"duplicate input note idempotent");
  s.receive(b(0x80,60,0),3);ok(events.size()==2&&events.get(1).velocity()==0,"exact note off");
  s.receive(b(0xfa,0x90,62,90,0xfc),4);ok(events.size()==2&&s.snapshot().state()==CoreTransport.State.STOPPED,"STOP dominates mixed block");
  s.receive(b(0xfa,0x90,65,90,0x80,65,0),5);ok(events.size()==4&&events.get(2).velocity()==90&&events.get(3).velocity()==0,"same-packet tap sends on then off");
  s.receive(b(0x90,67,90,0xfa,0x90,64,90),5);ok(events.size()==5&&events.get(4).pitch()==64,"discard obsolete pre-START notes");s.poll(CoreTransport.TIMEOUT_NS+6);ok(events.get(events.size()-1).velocity()==0&&s.snapshot().state()==CoreTransport.State.LOST,"clock loss releases");
  long t=CoreTransport.TIMEOUT_NS+7;s.mirrorStart(t);ok(Arrays.equals(port.sent.get(0),b(0xf0,0x7d,0x42,0x53,0,2,1,0xf7)),"BIG SCREEN hello full request exact");
  s.receive(b(0xf0,0x7d,0x42,0x53,1,2,112,1,112,1,0,0xf7),t+1);ok(s.mirrorState()==MidiSession.MirrorState.WAIT_FRAME,"INFO accepted without fake image");
  s.receive(b(0xf0,0x7d,0x42,0x53,3,0xf7),t+2);ok(s.frame()==null,"incomplete SYNC does not publish");
  for(int y=0;y<240;y+=8)s.receive(b(0xf0,0x7d,0x42,0x53,2,0,0,y%128,y/128,112,1,8,0,110,95,0xf7),t+2);
  s.receive(b(0xf0,0x7d,0x42,0x53,3,0xf7),t+3);ok(s.frame()!=null&&s.frame().length==57600&&s.mirrorState()==MidiSession.MirrorState.FRAME,"full synthetic 240x240 publication after complete coverage");
  s.receive(b(0xf0,0x7d,0x42,0x53,2,0,0,0,0,1,0,1,0,115,127,127,0xf7),t+4);
  ok(s.frame()[0]==0,"partial staging not published before SYNC");
  s.receive(b(0xf0,0x7d,0x42,0x53,3,0xf7),t+5);ok((s.frame()[0]&65535)==65535&&s.frame()[1]==0,"partial refresh publishes only after SYNC");
  s.poll(t+1_000_000_000L);ok(Arrays.equals(port.sent.get(1),b(0xf0,0x7d,0x42,0x53,0,2,0,0xf7)),"heartbeat flag0");
  s.poll(t+3_100_000_000L);ok(s.mirrorState()==MidiSession.MirrorState.OFF&&s.frame()==null,"timeout invalidates framebuffer");
  s.close();s.close();ok(port.closes==1&&reject(()->s.receive(b(0xf8),t+4_000_000_000L)),"close idempotent, stale RX denied");
  var out=new Port();var clock=new MidiSession.ClockOut(true,out);clock.start();clock.advance(960);clock.stop();ok(out.sent.size()==26&&Arrays.equals(out.sent.get(0),b(0xfa))&&Arrays.equals(out.sent.get(25),b(0xfc)),"24 F8 per quarter and explicit start/stop");
  ok(reject(()->new MidiSession.ClockOut(false,out)),"clock TX gate closed");
 }
}
