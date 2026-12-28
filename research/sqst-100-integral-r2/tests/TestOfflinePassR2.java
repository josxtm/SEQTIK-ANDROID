package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.CancellationException;
public class TestOfflinePassR2{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(RuntimeException e){return true;}}
 public static void main(String[] args)throws Exception{
  var events=List.of(new Sampler.Event(0,1,1,2,60,90,1),new Sampler.Event(128,1,1,2,60,0,1));var order=new ArrayList<String>();long[] frames={0};
  var pass=new OfflinePass(events,256);
  long len=pass.run(()->false,g->order.add("notes:"+g.get(0).velocity()),f->order.add("auto:"+f),f->{if(f<256)order.add("block:"+f);frames[0]+=128;});
  ok(len==256+TransportCycle.TAIL&&frames[0]==len,"finite offline length, tail exact");
  ok(order.subList(0,6).equals(List.of("auto:0","notes:90","block:0","auto:128","notes:0","block:128")),"automation before note dispatch and render");
  int[] calls={0};ok(reject(()->{try{new OfflinePass(events,256).run(()->calls[0]>=2,g->{},f->{},f->calls[0]++);}catch(Exception e){throw new RuntimeException(e);}})&&calls[0]==2,"cancel stops neutral sink before more blocks");
  byte[] h=OfflineWav.header(len);var b=java.nio.ByteBuffer.wrap(h).order(java.nio.ByteOrder.LITTLE_ENDIAN);
  ok(h.length==44&&b.getInt(4)==36+4*len&&b.getInt(40)==4*len&&b.getInt(24)==44100&&b.getShort(22)==2,"header metadata only, PCM16 stereo");
  ok(reject(()->OfflineWav.header(Long.MAX_VALUE)),"bounded output");
 }
}
