package org.mwave.seqtik.soundlab;
public class TestSampleEditR3{
 static int n;static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(IllegalArgumentException e){return true;}}
 public static void main(String[] args){
  var p=Plan.initial();var t=p.tracks.get(1);t.file="a".repeat(64);var rev="b".repeat(64);
  var e=SampleEdit.capture(p,1,rev,100);
  ok(e.apply(p,1,rev,t.file,100,new SampleRange(10,40)).equals(new SampleRange(10,40))&&t.trim==null,"validate range without mutation");
  ok(reject(()->e.apply(p,2,rev,t.file,100,new SampleRange(10,40))),"different selected lane even same revision");
  ok(reject(()->e.apply(p,1,rev,"c".repeat(64),100,null)),"changed source hash");
  ok(reject(()->e.apply(p,1,rev,t.file,99,null)),"changed source geometry");
  ok(reject(()->e.apply(p,1,"d".repeat(64),t.file,100,null)),"stale revision");
  ok(reject(()->e.apply(p,1,rev,t.file,100,new SampleRange(10,101))),"range exceeds source");
  ok(e.apply(p,1,rev,t.file,100,null)==null,"restore original range metadata only");
  p.tracks.set(1,new Plan.Track(t.name,t.id));p.tracks.get(1).file=t.file;ok(reject(()->e.apply(p,1,rev,t.file,100,null)),"replacement track identity denied");
 }
}
