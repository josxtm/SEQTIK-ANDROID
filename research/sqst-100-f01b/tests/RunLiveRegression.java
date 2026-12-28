package org.mwave.seqtik.soundlab;
public class RunLiveRegression {
 public static void main(String[] args){
  org.junit.runner.Result r=new org.junit.runner.JUnitCore().run(org.junit.runner.Request.method(TestStudio.class,"liveOwnership"));
  for(var f:r.getFailures())System.out.println(f.getTrace());
  System.out.println("Historical liveOwnership: "+r.getRunCount()+" executed, "+r.getFailureCount()+" failures");
  if(!r.wasSuccessful()||r.getRunCount()!=1)System.exit(1);
 }
}
