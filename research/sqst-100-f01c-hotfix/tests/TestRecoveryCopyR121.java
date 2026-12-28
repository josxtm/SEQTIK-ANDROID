package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class TestRecoveryCopyR121 {
 static final String HASH="09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469";
 static byte[] project(int bpm){
  return ("{\"version\":2,\"ppqn\":960,\"dsp\":\""+HASH+"\",\"bpm\":"+bpm+",\"master\":100,\"tracks\":[{\"name\":\"Control\",\"engine\":0,\"preset\":0,\"E\":[-999,-999,-999,-999,-999,-999,-999,-999],\"wav\":\"\",\"root\":60,\"mute\":false,\"solo\":false,\"notes\":[[0,960,90,[60]]]}]}").getBytes(StandardCharsets.UTF_8);
 }
 static void need(boolean b,String m){if(!b)throw new AssertionError(m);}
 interface Action {void run()throws Exception;}
 static void reject(Action a)throws Exception{try{a.run();}catch(IOException e){return;}throw new AssertionError("Expected IOException");}
 public static void main(String[] args)throws Exception{
  Path d=Files.createTempDirectory("repeat-draft-");
  var b=new ProjectBackup(Set.of(HASH),Set.of(0),wav->{throw new AssertionError("No audio");});
  byte[] a=project(120),other=project(145);
  Path f=d.resolve("Recuperado.seq");
  need(b.suggestDraftName(d,a,"Recuperado").equals("Recuperado"),"free name");
  need(!b.restoreDraftCopy(d,a,"Recuperado"),"new copy");
  var stamp=Files.getLastModifiedTime(f);
  need(b.restoreDraftCopy(d,a,"Recuperado"),"reuse copy");
  need(stamp.equals(Files.getLastModifiedTime(f))&&Arrays.equals(a,Files.readAllBytes(f)),"no rewrite");
  System.out.println("PASS first publish and exact repeated read without rewrite");
  reject(()->b.restoreDraftCopy(d,other,"Recuperado"));
  need(b.suggestDraftName(d,other,"Recuperado").equals("Recuperado 2"),"different bytes require new name");
  need(!b.restoreDraftCopy(d,other,"Recuperado 2"),"second independent copy");
  need(b.suggestDraftName(d,other,"Recuperado").equals("Recuperado 2"),"reuse numbered copy");
  need(Arrays.equals(a,Files.readAllBytes(f))&&Arrays.equals(other,Files.readAllBytes(d.resolve("Recuperado 2.seq"))),"both originals");
  System.out.println("PASS differing project protected; numbered copy and reuse");
  Files.writeString(d.resolve("Pendiente.seq.new"),"partial");
  need(b.suggestDraftName(d,a,"Pendiente").equals("Pendiente 2"),"sidecar excluded");
  reject(()->b.restoreDraftCopy(d,a,"Pendiente"));
  need(Files.readString(d.resolve("Pendiente.seq.new")).equals("partial")&&!Files.exists(d.resolve("Pendiente.seq")),"sidecar unchanged");
  Files.createSymbolicLink(d.resolve("Enlace.seq"),f);
  reject(()->b.restoreDraftCopy(d,a,"Enlace"));
  need(b.suggestDraftName(d,a,"Enlace").equals("Enlace 2"),"symlink excluded");
  System.out.println("PASS sidecar and symlink protection");
  reject(()->b.restoreDraftCopy(d,"bad".getBytes(),"Malo"));
  need(!Files.exists(d.resolve("Malo.seq")),"malformed data no publication");
  reject(()->b.restoreDraftCopy(d,a,"../escape"));
  need(Files.list(d).noneMatch(p->p.getFileName().toString().startsWith(".seqtik-stage-")),"no partial stage");
  System.out.println("PASS malformed/traversal and staging cleanup");
 }
}
