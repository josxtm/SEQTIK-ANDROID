package org.mwave.seqtik.soundlab;
import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.io.*;import java.util.zip.*;
public class TestProjectBackup {
 static final String DSP="09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469";
 static final Set<String> PINS=Set.of(DSP);
 static final Set<Integer> IDS=Set.of(0,2560);
 static final byte[] OPAQUE="neutral fixture, NOT WAV, NO AUDIO".getBytes(StandardCharsets.UTF_8);
 static final ProjectBackup.SampleCheck TEST_ONLY=b->{if(!Arrays.equals(b,OPAQUE))throw new IOException("fixture mismatch");};
 static final ProjectBackup.SampleCheck REJECT_WAV=b->{throw new IOException("not WAV");};
 static int pass;
 static byte[] seq(String wav,boolean legacy) {return ("{\"version\":2,\"ppqn\":960,\"dsp\":\""+DSP+"\",\"bpm\":120,"+(legacy?"":"\"master\":86,")+"\"tracks\":[{\"name\":\"Lead\",\"engine\":0,\"preset\":0,\"E\":["+(legacy?"-999,-999,-999,-999,-999,-999,-999,-999":"-999,-999,-999,-999,-999,-999,-999,-999,-999,-999,-999,-999,-999,-999,-999,-999")+"],\"wav\":\""+wav+"\",\"root\":60,\"mute\":false,\"solo\":false,"+(legacy?"":"\"volume\":90,\"pan\":-10,")+"\"notes\":[[0,240,64,[60]],[960,480,80,[64,67]]]}]}").getBytes(StandardCharsets.UTF_8);}
 static byte[] replace(byte[] b,String a,String c){return new String(b,StandardCharsets.UTF_8).replace(a,c).getBytes(StandardCharsets.UTF_8);}
 interface Run{void run()throws Exception;}
 static void ok(String n,Run r)throws Exception{r.run();pass++;System.out.println("PASS "+n);}
 static void reject(Run r)throws Exception{try{r.run();}catch(IOException|IllegalArgumentException ex){return;}throw new AssertionError("Expected rejection");}
 static void eq(boolean b){if(!b)throw new AssertionError();}
 static Path zipChange(Path original,Path out,String extra,boolean corrupt)throws Exception{
  try(ZipFile z=new ZipFile(original.toFile());ZipOutputStream w=new ZipOutputStream(Files.newOutputStream(out,StandardOpenOption.CREATE_NEW))){
   Enumeration<? extends ZipEntry> e=z.entries();while(e.hasMoreElements()){ZipEntry item=e.nextElement();byte[] b=z.getInputStream(item).readAllBytes();if(corrupt&&item.getName().equals("project.seq"))b[0]^=1;w.putNextEntry(new ZipEntry(item.getName()));w.write(b);w.closeEntry();}
   if(extra!=null){w.putNextEntry(new ZipEntry(extra));w.write(1);w.closeEntry();}
  }return out;
 }
 public static void main(String[] args)throws Exception{
  Path temp=Files.createTempDirectory("seqtik-backup-test-"),src=Files.createDirectory(temp.resolve("src")),dst=Files.createDirectory(temp.resolve("dst"));String hash=ProjectBackup.sha(OPAQUE);
  byte[] current=seq("",false),legacy=seq("",true),withSample=seq(hash,false);
  ProjectBackup pb=new ProjectBackup(PINS,IDS,TEST_ONLY);
  Path zip=temp.resolve("a.zip"),old=temp.resolve("old.zip"),sampleZip=temp.resolve("sample.zip");
  ok("native project exact export/import",()->{pb.export(src,current,"Demo","org.mwave.seqtik.nativestudio.r7",zip);var v=pb.inspect(zip);eq(Arrays.equals(v.project(),current));Path p=pb.restore(dst,v,ProjectBackup.NO_FAULT);eq(Arrays.equals(Files.readAllBytes(p),current));});
  ok("legacy E8/default fields original bytes",()->{pb.export(src,legacy,"Legacy","org.mwave.seqtik.nativestudio.r7",old);eq(Arrays.equals(pb.inspect(old).project(),legacy));});
  ok("sample reference and exact opaque byte transport (test-only validator)",()->{Files.write(src.resolve(hash),OPAQUE);pb.export(src,withSample,"Sample","org.mwave.seqtik.nativestudio.r7",sampleZip);var v=pb.inspect(sampleZip);Path p=pb.restore(dst,v,ProjectBackup.NO_FAULT);eq(Arrays.equals(Files.readAllBytes(dst.resolve(hash)),OPAQUE));eq(Arrays.equals(Files.readAllBytes(p),withSample));});
  ok("reject malformed WAV in production validator seam",()->reject(()->new ProjectBackup(PINS,IDS,REJECT_WAV).inspect(sampleZip)));
  ok("reject missing sample",()->reject(()->pb.export(src,seq("a".repeat(64),false),"Missing","org.mwave.r7",temp.resolve("bad.zip"))));
  ok("reject duplicate JSON keys",()->reject(()->pb.export(src,replace(current,"\"version\":2","\"version\":2,\"version\":2"),"Bad","org.mwave.r7",temp.resolve("bad2.zip"))));
  ok("reject unknown format/version",()->reject(()->pb.export(src,replace(current,"\"version\":2","\"version\":3"),"Bad","org.mwave.r7",temp.resolve("bad3.zip"))));
  ok("reject wrong DSP",()->reject(()->pb.export(src,replace(current,DSP,"c".repeat(64)),"Bad","org.mwave.r7",temp.resolve("bad4.zip"))));
  ok("reject unknown preset",()->reject(()->pb.export(src,replace(current,"\"preset\":0","\"preset\":99"),"Bad","org.mwave.r7",temp.resolve("bad5.zip"))));
  ok("reject range/time/velocity/duplicate pitch",()->{for(String[] p:new String[][]{{"0,240,64,[60]","122879,240,64,[60]"},{"0,240,64,[60]","0,240,128,[60]"},{"0,240,64,[60]","0,240,64,[0]"},{"[64,67]","[64,64]"}})reject(()->pb.export(src,replace(current,p[0],p[1]),"Bad","org.mwave.r7",temp.resolve("range.zip")));});
  ok("ZIP extra and traversal reject",()->{reject(()->pb.inspect(zipChange(zip,temp.resolve("extra.zip"),"extra",false)));reject(()->pb.inspect(zipChange(zip,temp.resolve("path.zip"),"../escape",false)));});
  ok("manifest mismatch",()->reject(()->pb.inspect(zipChange(zip,temp.resolve("corrupt.zip"),null,true))));
  ok("truncated ZIP",()->{byte[] b=Files.readAllBytes(zip);Path z=temp.resolve("truncated.zip");Files.write(z,Arrays.copyOf(b,b.length-30));reject(()->pb.inspect(z));});
  ok("duplicate archive restore rejected without overwrite",()->{var v=pb.inspect(zip);reject(()->pb.restore(dst,v,ProjectBackup.NO_FAULT));eq(Arrays.equals(Files.readAllBytes(dst.resolve(v.destination())),current));});
  ok("existing archive name not overwritten",()->{byte[] a=Files.readAllBytes(zip);reject(()->pb.export(src,current,"Again","org.mwave.r7",zip));eq(Arrays.equals(a,Files.readAllBytes(zip)));});
  ok("sample hash collision rejected preserves original",()->{Path d=Files.createDirectory(temp.resolve("conflict"));Files.writeString(d.resolve(hash),"corrupt existing");var v=pb.inspect(sampleZip);reject(()->pb.restore(d,v,ProjectBackup.NO_FAULT));eq(!Files.exists(d.resolve(v.destination())));eq(Files.readString(d.resolve(hash)).equals("corrupt existing"));});
  ok("interruption before publication leaves prior project",()->{Path d=Files.createDirectory(temp.resolve("interrupt"));Files.writeString(d.resolve("Prior.seq"),"prior");var v=pb.inspect(sampleZip);reject(()->pb.restore(d,v,phase->{if(phase.equals("before-project"))throw new IOException("injected interrupt");}));eq(!Files.exists(d.resolve(v.destination())));eq(Files.readString(d.resolve("Prior.seq")).equals("prior"));pb.restore(d,v,ProjectBackup.NO_FAULT);eq(Arrays.equals(Files.readAllBytes(d.resolve(v.destination())),withSample));});
  ok("legacy external receipt requires hash and exact filename",()->{var v=pb.inspect(zip);byte[] marker=ProjectBackup.receipt(zip,v.id());ProjectBackup.verifyReceipt(zip,v.id(),marker);reject(()->ProjectBackup.verifyReceipt(zip,v.id(),replace(marker,ProjectBackup.sha(Files.readAllBytes(zip)),"0".repeat(64))));});
  ok("sample source symlink rejected",()->{Path d=Files.createDirectory(temp.resolve("symlink"));Files.createSymbolicLink(d.resolve(hash),src.resolve(hash));reject(()->pb.export(d,withSample,"Bad","org.mwave.r7",temp.resolve("link.zip")));});
  ok("ZIP symlink metadata rejected",()->{byte[] b=Files.readAllBytes(zip);for(int i=0;i<b.length-46;i++)if(b[i]==0x50&&b[i+1]==0x4b&&b[i+2]==1&&b[i+3]==2){b[i+40]=0;b[i+41]=(byte)0xa0;break;}Path z=temp.resolve("symlink.zip");Files.write(z,b);reject(()->pb.inspect(z));});
  ok("ZIP trailing data rejected",()->{byte[] b=Files.readAllBytes(zip);Path z=temp.resolve("trailing.zip");Files.write(z,Arrays.copyOf(b,b.length+1));reject(()->pb.inspect(z));});
  ok("project source immutable",()->eq(Arrays.equals(pb.inspect(old).project(),legacy)));
  System.out.println("TOTAL "+pass+"/22 no audio; one positive sample transport uses opaque test-only payload");
 }
}
