package org.mwave.seqtik.soundlab;
public class TestFinalStagedLibraries{
 public static void main(String[] args){
  if(args.length!=1)throw new IllegalArgumentException("lib dir");
  var r=Dsp008Admission.inspect(java.nio.file.Path.of(args[0]),true,"arm64-v8a",16384,Dsp008Admission.ORIGINAL,Dsp008Admission.SEALED,path->new int[]{-7,-7,-7,-7});
  if(!r.status().equals("SEALED_LOAD_VERIFIED")||r.audioAuthorized())throw new AssertionError(r.describe());
  System.out.println("PASS actual staged binaries SHA and ELF geometry; loader=FAKE, Android ART NOT_EXECUTED.");
 }
}
