package org.mwave.seqtik.soundlab;
import java.nio.file.*;
public class TestProductionValidator {
 public static void main(String[] args)throws Exception{
  var neutral=new ProjectBackup(TestProjectBackup.PINS,TestProjectBackup.IDS,TestProjectBackup.TEST_ONLY);
  Path dir=Files.createTempDirectory("seqtik-validator-"),zip=dir.resolve("backup.zip");
  String hash=ProjectBackup.sha(TestProjectBackup.OPAQUE);
  Files.write(dir.resolve(hash),TestProjectBackup.OPAQUE);neutral.export(dir,TestProjectBackup.seq(hash,false),"Neutral","org.mwave.r7",zip);
  var real=new ProjectBackup(TestProjectBackup.PINS,TestProjectBackup.IDS,Plan::wav);
  try{real.inspect(zip);}catch(java.io.IOException expected){System.out.println("PASS actual R7 Plan.wav rejects opaque non-WAV; no real waveform/PCM rendered");return;}
  throw new AssertionError("Invalid sample accepted");
 }
}
