package org.mwave.seqtik.soundlab;
public class TestSampleRangeR2{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(RuntimeException e){return true;}}
 public static void main(String[] args){
  var cut=new SampleRange(10,100);
  ok(cut.length()==90&&cut.within(100),"non-destructive frame bounds");
  ok(!cut.within(99)&&reject(()->new SampleRange(10,11))&&reject(()->new SampleRange(-1,20)),"truncation and invalid range rejected");
  ok(SampleRange.framesFromBytes(444)==100&&reject(()->SampleRange.framesFromBytes(45)),"header geometry arithmetic only");
 }
}
