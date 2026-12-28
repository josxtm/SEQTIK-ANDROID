package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestMidiConnect{
 static int pass;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++pass)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(IllegalArgumentException ex){return true;}}
 static byte[] b(int... a){byte[] b=new byte[a.length];for(int i=0;i<a.length;i++)b[i]=(byte)a[i];return b;}
 public static void main(String[] args){
  List<MidiWire.Message> messages=new ArrayList<>();MidiWire wire=new MidiWire(messages::add);
  wire.receive(b(0x90,60),0,2);wire.receive(b(0xf8,100,60,0),0,4);
  ok(messages.size()==3&&messages.get(0).status()==0xf8&&messages.get(1).status()==0x90&&messages.get(2).noteOff(),"fragment, real-time interleave, running status velocity0");
  wire.receive(b(0xf0,0x7d,0x42),0,3);wire.receive(b(0xfa,0x53,0x03,0xf7),0,4);
  ok(messages.get(3).status()==0xfa&&Arrays.equals(messages.get(4).bytes(),b(0xf0,0x7d,0x42,0x53,3,0xf7)),"SysEx and realtime separate");
  wire.reset();ok(reject(()->wire.receive(b(60,100),0,2)),"stale running status rejected");
  wire.receive(b(0xf0),0,1);ok(reject(()->wire.receive(new byte[260],0,260)),"bounded SysEx");wire.reset();
  var map=new MidiWire.Learn(2,74,0,14,0);ok(map.value(new MidiWire.Message(b(0xb2,74,127)))==127&&map.value(new MidiWire.Message(b(0xb3,74,127)))==null,"exact CC binding");
  var pan=new MidiWire.Learn(0,10,1,Automation.PAN,2);ok(pan.value(new MidiWire.Message(b(0xb0,10,0)))==-64&&pan.value(new MidiWire.Message(b(0xb0,10,127)))==63,"PAN exact range");
  ok(MidiWire.clockTick(24)==960&&MidiWire.clockTick(96)==3840,"24PPQN -> TIK960");
  BigScreenV2 v=new BigScreenV2();
  ok(v.accept(b(0xf0,0x7d,0x42,0x53,1,2,112,1,112,1,0,0xf7))==BigScreenV2.Result.INFO,"pinned INFO 240x240");
  // Full single-colour 240x240 control: 27 runs of 2080 and remainder.
  ArrayList<Integer> x=new ArrayList<>(List.of(0xf0,0x7d,0x42,0x53,2,0,0,0,0,112,1,112,1,0x73,0x70,0)); // red RGB565 f800
  int left=57600-1;while(left>32){int n=Math.min(left,2080),c=n-33;x.add(0x60|c>>7);x.add(c&127);left-=n;}if(left>0)x.add(0x40|left-1);x.add(0xf7);
  byte[] full=b(x.stream().mapToInt(Integer::intValue).toArray());ok(v.accept(full)==BigScreenV2.Result.RECT&&v.frame()==null,"not published before SYNC");
  ok(v.accept(b(0xf0,0x7d,0x42,0x53,3,0xf7))==BigScreenV2.Result.FRAME&&v.frame().length==57600&&(v.frame()[0]&65535)==0xf800&&(v.frame()[57599]&65535)==0xf800,"complete coverage then frame");
  var patch=b(0xf0,0x7d,0x42,0x53,2,0,0,0,0,1,0,1,0,0x00,0xf7);v.accept(patch);ok((v.frame()[0]&65535)==0xf800,"partial rect staged");
  v.accept(b(0xf0,0x7d,0x42,0x53,3,0xf7));ok(v.frame()[0]==0&&(v.frame()[1]&65535)==0xf800,"partial sync preserves rest");
  byte[] bad=patch.clone();bad[13]=0x41;ok(v.accept(bad)==BigScreenV2.Result.REJECTED&&v.frame()==null,"overrun invalidates frame");
  v.disconnect();ok(v.accept(patch)==BigScreenV2.Result.REJECTED,"require fresh geometry on reconnect");
 }
}
