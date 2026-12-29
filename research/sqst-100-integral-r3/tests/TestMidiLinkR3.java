package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestMidiLinkR3 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static byte[] b(int... a){byte[] d=new byte[a.length];for(int i=0;i<a.length;i++)d[i]=(byte)a[i];return d;}
 static class Port implements MidiLink.Port{final List<byte[]> sent=new ArrayList<>();int close;public void send(byte[] b){sent.add(b.clone());}public void close(){close++;}}
 public static void main(String[] args)throws Exception{
  var events=new ArrayList<Sampler.Event>();var live=new Live();Live.Sink sink=events::add;
  var port=new Port();var link=new MidiLink(true,port,live,sink,List.of(new MidiLink.Route(0,1)));long lease=link.lease();
  live.scoreBlock(List.of(new Sampler.Event(0,1,1,2,60,90,1)),sink);
  byte[] buf=b(0x90,60,80);ok(link.offer(lease,buf,0,3),"RX admitted");buf[1]=65;link.drain();
  ok(events.size()==1&&live.references(1,60)==2,"MIDI without clock and SCORE same token/pitch share physical gate");
  link.offer(lease,b(0x80,60,0),0,3);link.drain();ok(events.size()==1&&live.references(1,60)==1,"MIDI off does not release score");
  link.offer(lease,b(0x90,62,70,0x80,62,0),0,6);link.drain();ok(events.size()==3&&events.get(1).velocity()==70&&events.get(2).velocity()==0,"wire order same chunk");
  link.tx(1,2,64,100);link.tx(2,2,64,90);ok(port.sent.size()==1,"explicit TX reference count, no RX echo");
  link.tx(1,2,64,0);ok(port.sent.size()==1,"TX off preserves second owner");
  link.offer(lease,b(0x90,66),0,2);link.offer(lease,b(90),0,1);link.drain();ok(live.references(1,66)==1,"fragmented running-status input");
  link.disconnect(lease);link.drain();ok(port.close==1&&live.references(1,60)==1&&live.references(1,66)==0&&port.sent.size()==2&&port.sent.get(1)[0]==(byte)0x82,"disconnect releases MIDI only and explicit TX notes");
  ok(!link.offer(lease,b(0x90,66,90),0,3),"late callback retired");
  var p2=new Port();var l2=new MidiLink(true,p2,live,sink,List.of(new MidiLink.Route(0,1)));long second=l2.lease();ok(second!=lease&&!l2.offer(lease,b(0x90,67,90),0,3),"new link invalidates old generation");
  for(int i=0;i<64;i++)okNoPrint(l2.offer(second,b(0x90,67,90),0,3));
  ok(!l2.offer(second,b(0x90,68,90),0,3),"bounded RX overflow fails closed");l2.drain();ok(p2.close==1&&live.references(1,67)==0&&live.references(1,60)==1,"overflow discards batch, preserves unrelated score");
  live.scoreBlock(List.of(new Sampler.Event(0,1,1,2,60,0,1)),sink);ok(live.logicalOwners()==0,"score releases remaining owner");
  try{new MidiLink(false,new Port(),new Live(),sink,List.of());throw new AssertionError("gate");}catch(IllegalArgumentException expected){ok(true,"production admission required");}
 }
 static void okNoPrint(boolean b){if(!b)throw new AssertionError("unexpected overflow");}
}
