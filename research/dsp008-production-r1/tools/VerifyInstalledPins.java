package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
/** Run the actual installed diagnostic on final APK libraries; host does
 * not load ARM64 Android JNI. The sealed loader result is injected ONLY here. */
public final class VerifyInstalledPins {
 private static int calls,passes;
 private static final int[] SEALED={-7,-7,-7,-7};
 private static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++passes)+" "+m);}
 private static Dsp008Admission.Report inspect(Path dir,long page){
  return Dsp008Admission.inspectInstalled(dir,true,"arm64-v8a",page,p->{
   calls++;if(!p.equals(dir.resolve("libsq_dsp008.so").toAbsolutePath()))throw new AssertionError("unexpected path");
   return SEALED.clone();
  });
 }
 public static void main(String[] args)throws Exception{
  Path d=Path.of(args[0]);int before;
  for(long page:new long[]{4096,16384}){
   before=calls;var r=inspect(d,page);
   check(r.status().equals("SEALED_LOAD_VERIFIED")&&calls==before+1&&r.codes().equals(List.of(-7,-7,-7,-7))&&!r.audioAuthorized(),"actual installed diagnostic on final APK bytes / page "+page+" (host loader stub)");
  }
  for(String name:List.of("libns.so","libsq_dsp008.so")){
   Path f=d.resolve(name);byte[] plain=Files.readAllBytes(f);byte[] bad=plain.clone();bad[bad.length-1]^=1;before=calls;
   try{Files.write(f,bad);var r=inspect(d,16384);check(r.status().equals("PIN_BLOCKED")&&calls==before&&!r.audioAuthorized(),"one-byte corrupt "+name+" blocked before JNI");}
   finally{Files.write(f,plain);}
  }
  before=calls;
  check(Dsp008Admission.inspectInstalled(d,false,"arm64-v8a",16384,p->{throw new AssertionError("loader");}).status().equals("ABI_BLOCKED"),"wrong process blocked");
  check(inspect(d,8192).status().equals("PAGE_BLOCKED")&&calls==before,"wrong page blocked");
  check(Dsp008Admission.inspectInstalled(d,true,"arm64-v8a",16384,p->new int[]{-7,-7,0,-7}).status().equals("GATE_BLOCKED"),"unexpected open gate rejected");
  check(Dsp008Admission.inspectInstalled(d,true,"arm64-v8a",16384,p->{throw new UnsatisfiedLinkError("injected");}).status().equals("ART_BLOCKED"),"JNI link failure closed");
  check(inspect(d,16384).status().equals("SEALED_LOAD_VERIFIED"),"recovery with original bytes");
  var plan=new Plan();for(var e:Dsp008Catalog.ENGINES){plan.tracks.add(new Plan.Track(e.name(),e.id()));plan.dspParts[plan.tracks.size()-1]=true;}
  var constructor=Dsp008MusicPermit.class.getDeclaredConstructor(Dsp008Admission.Report.class,boolean.class,Plan.class);constructor.setAccessible(true);
  var music=constructor.newInstance(inspect(d,16384),true,plan);
  for(var e:Dsp008Catalog.ENGINES){check(music.consumeNative(e.key())&&!music.consumeNative(e.key()),"real permit only once for reserved key "+e.key());}
  music.close();check(!music.consumeNative(2),"closed music permit");
  try{constructor.newInstance(new Dsp008Admission.Report("PIN_BLOCKED","",List.of()),true,plan);throw new AssertionError("corrupt admission granted");}
  catch(java.lang.reflect.InvocationTargetException x){check(x.getCause() instanceof IllegalArgumentException,"music permit rejects failed diagnostic");}
  System.out.println("No audio, no native render; ARM64 ART loading NOT_EXECUTED on host.");
 }
}
