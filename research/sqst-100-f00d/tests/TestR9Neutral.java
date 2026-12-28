package org.mwave.seqtik.soundlab;
import java.nio.file.*;import java.io.*;import java.util.*;
public class TestR9Neutral {
 static final String A="com.android.externalstorage.documents";
 static void need(boolean x){if(!x)throw new AssertionError();}
 static void reject(Run r)throws Exception{try{r.go();}catch(IOException e){return;}throw new AssertionError("expected rejection");}
 interface Run{void go()throws Exception;}
 public static void main(String[] args)throws Exception{
  Path d=Files.createTempDirectory("seqtik-r9"), src=Files.createDirectory(d.resolve("src")), dst=Files.createDirectory(d.resolve("dst"));
  var b=new ProjectBackup(TestProjectBackup.PINS,TestProjectBackup.IDS,TestProjectBackup.TEST_ONLY);
  byte[] project=TestProjectBackup.seq("",false);Path z=d.resolve("a.zip");
  b.export(src,project,"Test","org.mwave.r8",z);var v=b.inspect(z);b.restore(dst,v,ProjectBackup.NO_FAULT);need(Arrays.equals(project,Files.readAllBytes(dst.resolve(v.destination()))));System.out.println("PASS no-link export and restore");
  reject(()->b.export(src,project,"Test","org.mwave.r8",z));reject(()->b.restore(dst,v,ProjectBackup.NO_FAULT));need(Arrays.equals(project,Files.readAllBytes(dst.resolve(v.destination()))));System.out.println("PASS no overwrite");
  for(String id:List.of("primary:Music","primary:Documents/Proyecto X","1234-ABCD:Copias","home:Copias","home:","AB12-CD34:"))need(BackupTransfer.localRoot("content",A,id));
  for(String id:List.of("primary:","primary:Android/data/app","primary:Android/obb","primary:Documents/../Otro","primary:Documents//Otra","primary:Documents/.", "foreign:Documents","primary:Documents\\Otro"))need(!BackupTransfer.localRoot("content",A,id));
  need(!BackupTransfer.localRoot("content","com.google.android.apps.docs.storage","primary:Music"));System.out.println("PASS local volumes, arbitrary folders and cloud/traversal rejection");
  System.out.println("TOTAL 3/3");
 }
}
