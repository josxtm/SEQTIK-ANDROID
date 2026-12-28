package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestFxRackR2{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean rejects(Runnable x){try{x.run();return false;}catch(RuntimeException e){return true;}}
 static class Fake implements FxRack.Backend{
  int opens,sets,calls,closes;long counter;boolean fail;
  public long open(int k){opens++;return ++counter;}
  public boolean set(long h,int k,int v){sets++;return !fail;}
  public boolean process(long h,int[] pair,int frames){calls++;return !fail;}
  public void close(long h){closes++;}
 }
 public static void main(String[] args)throws Exception{
  Fake f=new Fake();var disabled=new FxRack(false,f);ok(rejects(()->disabled.select(0,List.of(8,4,50)))&&f.opens==0,"gate denies before native load");
  var a=new FxRack(true,f);var b=new FxRack(true,f);a.select(0,List.of(8,4,50));b.select(3,List.of(20,60,55,50));ok(f.opens==2&&a.active()&&b.active(),"independent backend handles");
  ok(rejects(()->b.set(2,91)),"flanger feedback bound");
  a.bypass(true);a.process(new int[256],128);ok(f.calls==0&&!a.active(),"bypass skips backend");
  a.bypass(false);a.process(new int[256],128);ok(f.calls==1&&a.active(),"owner admitted block via fake");
  var bad=new int[256];bad[0]=Integer.MAX_VALUE;ok(rejects(()->a.process(bad,128))&&f.calls==1,"domain refused without backend");
  final boolean[] refused={false};Thread t=new Thread(()->refused[0]=rejects(()->a.set(0,9)));t.start();t.join();ok(refused[0],"cross-thread control refused");
  f.fail=true;ok(rejects(()->a.set(0,9))&&!a.active(),"failed parameter closes handle");
  b.close();b.close();ok(f.closes==2,"idempotent close; no leaked handles");
 }
}
