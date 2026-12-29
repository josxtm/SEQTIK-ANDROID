package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
import java.lang.reflect.*;
public final class TestQaMixFix {
 static void ok(boolean b,String why){if(!b)throw new AssertionError(why);System.out.println("PASS "+why);}
 static class Fake implements Dsp008Bus.Backend {
  public long open(int k){return 1;}
  public int command(long h,int k,int o,int a,int b){return 0;}
  public int renderMono(long h,int k,ByteBuffer b,int f){throw new AssertionError("Numerical test never calls render");}
 }
 static Dsp008Bus qaBus(Dsp008Bus.Backend b)throws Exception{
  try{return Dsp008Bus.class.getDeclaredConstructor(Dsp008Bus.Backend.class,boolean.class).newInstance(b,true);}
  catch(NoSuchMethodException old){return new Dsp008Bus(b);}
 }
 public static void main(String[] args)throws Exception{
  var e=Dsp008Catalog.ENGINES.get(0);
  var report=new Dsp008Admission.Report("SEALED_LOAD_VERIFIED","neutral fake",List.of(-7,-7,-7,-7));
  int[] a=new int[16];Arrays.fill(a,Plan.Track.DEFAULT);
  var p=new Dsp008Qa.Receipt(report,System::nanoTime).confirm(e.id(),a,true,true,true);
  var o=Output.individualQa(null,p);
  var bus=qaBus(new Fake());bus.prepare(0,o.plan.tracks.get(0));bus.mix(0,40,0,false);
  Field f=Output.class.getDeclaredField("dsp");f.setAccessible(true);f.set(o,bus);
  Method mix=Output.class.getDeclaredMethod("mixMaster",short[].class);mix.setAccessible(true);
  bus.stereo[0]=.1f;bus.stereo[1]=-.1f;short[] out=new short[256];
  mix.invoke(o,(Object)out);
  System.out.println("Normalized .25 x track40% x master20%: "+out[0]+"/"+out[1]+" expected 655/-655");
  ok(out[0]==655&&out[1]==-655,"QA PCM16 full-scale conversion");
  bus.stereo[0]=1.6f;bus.stereo[1]=-1.6f;Arrays.fill(out,(short)0);
  mix.invoke(o,(Object)out);ok(out[0]==10486&&out[1]==-10486,"fixed worst case below clipping");
  for(float bad:new float[]{Float.NaN,Float.POSITIVE_INFINITY,1.61f}){
   bus.stereo[0]=bad;Arrays.fill(out,(short)0);
   try{mix.invoke(o,(Object)out);throw new AssertionError("bad input admitted");}
   catch(InvocationTargetException x){ok(x.getCause() instanceof IllegalArgumentException,"reject nonfinite/overscale");}
   for(short v:out)if(v!=0)throw new AssertionError("partial output");
  }
  bus.stereo[0]=0;Arrays.fill(out,(short)0);out[5]=12;
  try{mix.invoke(o,(Object)out);throw new AssertionError("PCM leakage");}catch(InvocationTargetException x){ok(x.getCause() instanceof IllegalArgumentException,"reject unrelated PCM in QA");}
  ok(Output.combinedSample((short)12,.5f,.125f)==12+8192+2048,"unchanged common Felucca/PCM arithmetic");
  bus.close();p.cancel();
 }
}
