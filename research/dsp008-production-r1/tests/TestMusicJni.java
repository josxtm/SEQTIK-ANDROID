// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.lang.reflect.*;import java.nio.file.*;import java.util.*;import java.util.concurrent.atomic.*;
public class TestMusicJni{
 static void req(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception{
  System.load(Path.of(args[0]).toAbsolutePath().toString());
  var dir=Path.of(args[1]);
  var r=Dsp008Admission.inspectInstalled(dir,true,"arm64-v8a",4096,p->new int[]{-7,-7,-7,-7});
  Plan p=new Plan();for(var e:Dsp008Catalog.ENGINES){p.tracks.add(new Plan.Track(e.name(),e.id()));p.dspParts[p.tracks.size()-1]=true;}
  var ctor=Dsp008MusicPermit.class.getDeclaredConstructor(Dsp008Admission.Report.class,boolean.class,Plan.class);ctor.setAccessible(true);
  var permit=ctor.newInstance(r,true,p);
  var bare=Dsp008Bus.class.getDeclaredMethod("openNative",int.class);bare.setAccessible(true);
  var open=Dsp008Bus.class.getDeclaredMethod("openMusicNative",int.class,Dsp008MusicPermit.class);open.setAccessible(true);
  var cmd=Dsp008Bus.class.getDeclaredMethod("commandNative",long.class,int.class,int.class,int.class,int.class);cmd.setAccessible(true);
  req((long)bare.invoke(null,2)==-7,"bare native admission");
  req((long)open.invoke(null,2,null)==-7,"null permit");
  req((long)open.invoke(null,99,permit)==-7,"wrong key");
  AtomicLong thread=new AtomicLong();Thread t=new Thread(()->{try{thread.set((long)open.invoke(null,2,permit));}catch(Exception e){throw new RuntimeException(e);}});t.start();t.join();req(thread.get()==-7,"other thread");
  long[] handles=new long[4];int i=0;
  for(var e:Dsp008Catalog.ENGINES){
   long h=(long)open.invoke(null,e.key(),permit);req(h>0,"real native provider allocated "+e.key());handles[i++]=h;
   req((long)open.invoke(null,e.key(),permit)==-7,"replay");
   req((int)cmd.invoke(null,h,e.key(),2,48,127)==0,"note on");
  }
  i=0;for(var e:Dsp008Catalog.ENGINES){
   long h=handles[i++];req((int)cmd.invoke(null,h,e.key(),3,48,0)==0,"note off");req((int)cmd.invoke(null,h,e.key(),4,0,0)==0,"release");req((int)cmd.invoke(null,h,e.key(),5,0,0)==0,"close");req((int)cmd.invoke(null,h,e.key(),2,48,127)==-5,"stale handle");}
  permit.close();req((long)open.invoke(null,2,permit)==-7,"closed permit");req((long)bare.invoke(null,2)==-7,"bare gate stays sealed");
  System.out.println("PASS JVM actual RegisterNatives and permit JNI, 4 real guarded source providers; null/foreign/wrong/replay/stale, all releases; no render.");
 }
}
