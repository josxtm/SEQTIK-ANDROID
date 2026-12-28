package org.mwave.seqtik.soundlab;
import org.junit.runner.*;
public final class CaptureR13{
 public static void main(String[] args){
  for(String n:new String[]{"actualXChordMenuGenerateAndInsertUndo","actualPlayMenuModesAndInsertLight"}){
   Result r=new JUnitCore().run(Request.method(TestCompositionAndroidR13.class,n));
   System.out.println(n+": "+r.getRunCount()+" executed, "+r.getFailureCount()+" failures");
   r.getFailures().forEach(System.out::println);if(!r.wasSuccessful())System.exit(1);
  }
 }
}
