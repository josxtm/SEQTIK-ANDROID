package org.mwave.seqtik.soundlab;
public class TestSampleImportR3{
 static int n;static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(IllegalArgumentException e){return true;}}
 public static void main(String[] args){
  Plan p=Plan.initial();String rev="a".repeat(64);var target=SampleImportTarget.capture(p,1,rev);
  ok(target.check(p,1,rev)==p.tracks.get(1),"captured correct track");
  ok(reject(()->target.check(p,2,rev)),"different lane same revision");
  ok(reject(()->target.check(p,1,"b".repeat(64))),"changed revision");
  ok(reject(()->target.check(Plan.initial(),1,rev)),"different project object");
  p.tracks.set(1,new Plan.Track("Bass",2));ok(reject(()->target.check(p,1,rev)),"replacement track denied");
 }
}
