package org.mwave.seqtik.soundlab;
import java.nio.file.*;
final class RedQa2Pins {
 public static void main(String[] args) {
  int[] calls={0};
  var r=Dsp008Admission.inspect(Path.of(args[0]),true,"arm64-v8a",16384,args[1],args[2],p->{calls[0]++;throw new AssertionError("Loader must not run when SHA mismatches");});
  System.out.println("QA2 diagnostics with literal pins extracted from the real DEX: "+r.status()+", loader calls="+calls[0]+", "+r.detail());
  if(!r.status().equals("PIN_BLOCKED")||calls[0]!=0||r.audioAuthorized())throw new AssertionError("expected reproduction");
 }
}
