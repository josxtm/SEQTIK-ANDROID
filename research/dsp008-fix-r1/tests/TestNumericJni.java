package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
public final class TestNumericJni {
 public static void main(String[] args)throws Exception{
  if(!Arrays.equals(Dsp008Bus.probeSealed(Path.of(args[0])),new int[]{-7,-7,-7,-7}))throw new AssertionError("sealed");
  float[] raw={.25f,8192,12000,24000};int i=0;
  for(var e:Dsp008Catalog.ENGINES){
   var p=TestQaJni.confirm(e);p.bindOwner(p.plan());
   try(var b=Dsp008Bus.qa(p)){
    b.prepare(0,p.plan().tracks.get(0));b.mix(0,40,0,false);b.event(0,p.pitch(),64);b.block();
    if(b.rawPeak(0)!=raw[i++]||b.peak(0)!=.25f||b.stereo[0]!=.1f||b.stereo[1]!=.1f)throw new AssertionError("JNI geometry/scale "+e.name());
    b.event(0,p.pitch(),0);p.cancel();b.release();
    System.out.println("PASS "+e.name()+" real JNI 516-byte geometry, normalized and raw peak -> track .1 (numeric sentinel only)");
   }
  }
  if(Dsp008Catalog.AUDIO_ADMITTED)throw new AssertionError("gate");
 }
}
