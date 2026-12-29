package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
public final class TestQaBusFix {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static void reject(Runnable r,String m){try{r.run();throw new AssertionError(m);}catch(IllegalArgumentException|IllegalStateException expected){ok(true,m);}}
 static class MathOnly implements Dsp008Bus.Backend {
  float normalized=.25f,raw;int calls,closed;
  public long open(int k){return k;}
  public int command(long h,int k,int o,int a,int b){if(o==Dsp008Bus.CLOSE)closed++;return 0;}
  public int renderMono(long h,int k,ByteBuffer b,int f){
   ++calls;if(b.capacity()!=516||f!=128)throw new AssertionError("float32 plus raw peak geometry");
   for(int i=0;i<f;i++)b.putFloat(i*4,i==0?normalized:0f);b.putFloat(f*4,raw);return 0;
  }
 }
 public static void main(String[] args){
  float[] references={1,32768,48000,96000};
  for(int k=0;k<4;k++){
   var e=Dsp008Catalog.ENGINES.get(k);var t=new Plan.Track(e.name(),e.id());
   var b=new MathOnly();b.raw=references[k]/4;
   try(var bus=new Dsp008Bus(b,true)){
    reject(()->bus.prepare(1,t),"QA lane zero only "+e.name());
    bus.prepare(0,t);reject(()->bus.prepare(0,t),"one context "+e.name());
    reject(()->bus.mix(0,100,0,false),"gain override "+e.name());
    reject(()->bus.mix(0,40,1,false),"pan override "+e.name());
    reject(()->bus.mix(0,40,0,true),"mute override "+e.name());
    reject(bus::block,"no output before fixed gain applied");
    ok(b.calls==0,"no numerical provider call without gain");
   }
   var c=new MathOnly();c.raw=references[k]/4;
   try(var bus=new Dsp008Bus(c,true)){
    bus.prepare(0,t);bus.mix(0,40,0,false);bus.block();
    ok(bus.stereo[0]==.1f&&bus.stereo[1]==.1f&&bus.rawPeak(0)==c.raw&&bus.peak(0)==.25f,"actual bus normalized and raw peak "+e.name());
    c.raw=Float.NaN;reject(bus::block,"missing/nonfinite raw peak "+e.name());
    for(float v:bus.stereo)if(v!=0)throw new AssertionError("partial bus output");
   }
   ok(c.closed==1,"close after fault "+e.name());
   var d=new MathOnly();d.raw=references[k]*4;d.normalized=-4;
   try(var bus=new Dsp008Bus(d,true)){
     bus.prepare(0,t);bus.mix(0,40,0,false);bus.block();
     ok(bus.stereo[0]==-1.6f,"signed maximum at bus "+e.name());
     d.raw=0;reject(bus::block,"mismatched telemetry "+e.name());
   }
  }
  ok(!Dsp008Catalog.AUDIO_ADMITTED,"production sealed");
 }
}
