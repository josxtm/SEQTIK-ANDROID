package org.mwave.seqtik.soundlab;
import java.nio.file.*;import java.util.*;import java.io.*;
public class TestCrashRecovery {
 static ProjectBackup pb(){return new ProjectBackup(TestProjectBackup.PINS,TestProjectBackup.IDS,TestProjectBackup.TEST_ONLY);}
 static void need(boolean b){if(!b)throw new AssertionError();}
 static Process spawn(String mode,Path archive,Path dest)throws IOException{return new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-cp",System.getProperty("java.class.path"),TestCrashRecovery.class.getName(),mode,archive.toString(),dest.toString()).redirectErrorStream(true).start();}
 public static void main(String[] args)throws Exception{
  if(args.length!=0){
    var p=pb();var v=p.inspect(Path.of(args[1]));
    try{p.restore(Path.of(args[2]),v,phase->{if(args[0].equals("crash")&&phase.equals("before-project"))Runtime.getRuntime().halt(77);});}
    catch(IOException e){System.err.println(e.getMessage());System.exit(3);}return;
  }
  Path d=Files.createTempDirectory("seqtik-crash-"),src=Files.createDirectory(d.resolve("src")),dst=Files.createDirectory(d.resolve("dst")),race=Files.createDirectory(d.resolve("race")),zip=d.resolve("archive.zip");
  String hash=ProjectBackup.sha(TestProjectBackup.OPAQUE);Files.write(src.resolve(hash),TestProjectBackup.OPAQUE);
  byte[] project=TestProjectBackup.seq(hash,false);var p=pb();p.export(src,project,"Fixture","org.mwave.r7",zip);var v=p.inspect(zip);
  Files.writeString(dst.resolve("Original.seq"),"original neutral marker");
  Process child=spawn("crash",zip,dst);need(child.waitFor()==77);need(!Files.exists(dst.resolve(v.destination())));need(Files.readString(dst.resolve("Original.seq")).equals("original neutral marker"));
  try(var stream=Files.list(dst)){need(stream.anyMatch(x->x.getFileName().toString().startsWith(".seqtik-stage-")));}
  p.restore(dst,v,ProjectBackup.NO_FAULT);need(Arrays.equals(project,Files.readAllBytes(dst.resolve(v.destination()))));need(Arrays.equals(TestProjectBackup.OPAQUE,Files.readAllBytes(dst.resolve(hash))));
  try(var stream=Files.list(dst)){need(stream.noneMatch(x->x.getFileName().toString().startsWith(".seqtik-stage-")));}
  System.out.println("PASS abrupt process halt 77 after blob publication; prior .seq unchanged, no new project, re-run recovers and cleans staging");
  Process a=spawn("restore",zip,race),b=spawn("restore",zip,race);int x=a.waitFor(),y=b.waitFor();need((x==0&&y==3)||(x==3&&y==0));need(Arrays.equals(project,Files.readAllBytes(race.resolve(v.destination()))));
  try(var stream=Files.list(race)){need(stream.filter(z->z.getFileName().toString().endsWith(".seq")).count()==1);}
  System.out.println("PASS two processes locked; exactly one success, one no-overwrite rejection; bytes exact");
  System.out.println("TOTAL 2/2 neutral process controls; no power-loss or Android SAF claim");
 }
}
