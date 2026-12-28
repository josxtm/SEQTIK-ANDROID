package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.nio.channels.FileChannel;
import static java.nio.file.StandardOpenOption.*;
public class TestDraftStore {
 static final String DSP="09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469";
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static byte[] project(int bpm,String wav){return ("{\"version\":2,\"ppqn\":960,\"dsp\":\""+DSP+"\",\"bpm\":"+bpm+",\"master\":100,\"tracks\":[{\"name\":\"Lead\",\"engine\":0,\"preset\":0,\"E\":[-999,-999,-999,-999,-999,-999,-999,-999],\"wav\":\""+wav+"\",\"root\":60,\"mute\":false,\"solo\":false,\"notes\":[[0,240,64,[60]]]}]}").getBytes(java.nio.charset.StandardCharsets.UTF_8);}
 static AutosavePort.Snapshot snap(int bpm,String wav)throws Exception{byte[] b=project(bpm,wav);return new AutosavePort.Snapshot("Prueba","Interno / Prueba.seq",ProjectBackup.sha(b),b);}
 static DraftStore store(Path root){ProjectBackup pb=new ProjectBackup(Set.of(DSP),Set.of(0),b->{throw new IOException("No WAV fixture");});
  return new DraftStore(root,b->pb.validateProject(root,b),p->{try(FileChannel ch=FileChannel.open(p,READ)){ch.force(true);}});}
 static void fail(DraftStore store,String id,AutosavePort.Snapshot s,long time,DraftStore.Fault f)throws Exception{try{store.write(id,s,time,f);throw new AssertionError("accepted");}catch(IOException expected){}}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("seqtik-draft-test");DraftStore d=store(root);String id=UUID.randomUUID().toString();
  var one=d.write(id,snap(120,""),1000,DraftStore.NO_FAULT);var two=d.write(id,snap(121,""),2000,DraftStore.NO_FAULT);
  check(two.sequence()==2&&one.sequence()==1,"sequence");
  check(d.write(id,snap(121,""),2100,DraftStore.NO_FAULT).sequence()==2,"duplicate wrote");
  fail(d,id,snap(122,""),3000,phase->{if(phase.equals("before-publish"))throw new IOException("ENOSPC simulated");});
  check(Arrays.equals(d.scan().drafts().get(0).snapshot().project(),project(121,"")),"prior lost after failure");
  Path original=root.resolve("Prueba.seq");Files.write(original,project(90,""));
  Files.write(d.directory().resolve(id+".0.draft"),new byte[]{1,2,3},TRUNCATE_EXISTING);
  var scan=d.scan();check(scan.rejected()==1&&Arrays.equals(scan.drafts().get(0).snapshot().project(),project(120,"")),"fallback");
  check(Arrays.equals(Files.readAllBytes(original),project(90,"")),"original touched");
  fail(d,id,snap(124,"a".repeat(64)),4000,DraftStore.NO_FAULT);
  try{d.write("../escape",snap(120,""),4000,DraftStore.NO_FAULT);throw new AssertionError("traversal");}catch(IOException expected){}
  System.out.println("PASS two-slot integrity, dedup, injected disk-full, fallback, missing WAV, original preserved");
  for(int i=0;i<6;i++)d.write(UUID.randomUUID().toString(),snap(125+i,""),5000+i,DraftStore.NO_FAULT);
  check(d.scan().drafts().size()<=DraftStore.MAX_SESSIONS,"rotation");try(var f=Files.list(d.directory())){check(f.count()<=DraftStore.MAX_SESSIONS*2,"bounded files");}
  String newest=d.scan().drafts().get(0).session();d.clear(newest);check(d.scan().drafts().stream().noneMatch(x->x.session().equals(newest)),"clear generated only");
  check(Arrays.equals(Files.readAllBytes(original),project(90,"")),"original touched by rotation");
  System.out.println("PASS bounded rotation and session retirement");
  String other=UUID.randomUUID().toString();var stable=d.write(other,snap(130,""),9000,DraftStore.NO_FAULT);
  java.util.concurrent.CountDownLatch held=new java.util.concurrent.CountDownLatch(1),release=new java.util.concurrent.CountDownLatch(1);
  var pool=java.util.concurrent.Executors.newSingleThreadExecutor();
  var task=pool.submit(()->{try{return ProjectBackup.locked(root,()->{held.countDown();try{release.await();}catch(InterruptedException e){throw new IOException(e);}return true;});}catch(IOException e){throw new RuntimeException(e);}});
  held.await();try{fail(d,other,snap(131,""),10000,DraftStore.NO_FAULT);}finally{release.countDown();task.get();pool.shutdown();}
  check(d.scan().drafts().stream().anyMatch(x->x.session().equals(other)&&x.sequence()==stable.sequence()),"lock collision altered draft");
  System.out.println("PASS concurrent project lock rejects without altering prior");
 }
}
