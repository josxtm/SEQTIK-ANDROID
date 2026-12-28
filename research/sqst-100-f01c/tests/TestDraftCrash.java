package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public class TestDraftCrash {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  if(args.length>0){
   var d=TestDraftStore.store(Path.of(args[0]));String stage=args[2];
   d.write(args[1],TestDraftStore.snap(140,""),2000,phase->{if(phase.equals(stage))Runtime.getRuntime().halt(stage.equals("before-publish")?77:78);});
   throw new AssertionError("child did not halt");
  }
  Path root=Files.createTempDirectory("seqtik-real-kill");var d=TestDraftStore.store(root);String id=UUID.randomUUID().toString();
  d.write(id,TestDraftStore.snap(120,""),1000,DraftStore.NO_FAULT);
  String java=Path.of(System.getProperty("java.home"),"bin","java").toString(),cp=System.getProperty("java.class.path");
  for(String phase:List.of("before-publish","after-publish")){
   Process child=new ProcessBuilder(java,"-cp",cp,TestDraftCrash.class.getName(),root.toString(),id,phase).inheritIO().start();
   check(child.waitFor()==(phase.equals("before-publish")?77:78),"child exit");
   byte[] expected=TestDraftStore.project(phase.equals("before-publish")?120:140,"");
   check(Arrays.equals(d.scan().drafts().get(0).snapshot().project(),expected),"restart wrong slot");
  }
  d.write(id,TestDraftStore.snap(142,""),3000,DraftStore.NO_FAULT);
  try(var f=Files.list(d.directory())){check(f.noneMatch(p->p.getFileName().toString().startsWith(".stage-")),"orphan staging");}
  System.out.println("PASS two real child halts before/after atomic publication; restart recovers correct generation, staging cleanup");
 }
}
