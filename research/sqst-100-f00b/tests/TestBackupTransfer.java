package org.mwave.seqtik.soundlab;
import java.nio.file.*;import java.io.*;import java.util.*;
public class TestBackupTransfer {
 static class Store implements BackupTransfer.Store {
  Path root; boolean failMarker, corruptRead;
  Store(Path p){root=p;}
  public InputStream read(String n)throws IOException{byte[] b=Files.readAllBytes(root.resolve(n));if(corruptRead&&n.endsWith(".zip"))b[0]^=1;return new ByteArrayInputStream(b);}
  public OutputStream createNew(String n)throws IOException{if(failMarker&&n.endsWith(".receipt"))throw new IOException("injected marker failure");return Files.newOutputStream(root.resolve(n),StandardOpenOption.CREATE_NEW);}
 }
 interface Run{void run()throws Exception;}
 static void reject(Run r)throws Exception{try{r.run();}catch(IOException e){return;}throw new AssertionError();}
 static void eq(boolean b){if(!b)throw new AssertionError();}
 static final String ID="12345678-1234-1234-1234-123456789abc";
 public static void main(String[] args)throws Exception{
  Path d=Files.createTempDirectory("seqtik-local-store"),local=d.resolve("local");Files.writeString(local,"No audio, seal protocol bytes only");
  Store s=new Store(Files.createDirectory(d.resolve("store")));BackupTransfer.publish(s,local,ID);Path out=d.resolve("out");BackupTransfer.recover(s,out,ID);eq(Files.mismatch(local,out)==-1);System.out.println("PASS seal and independent recovery");
  reject(()->BackupTransfer.publish(s,local,ID));eq(Files.mismatch(local,s.root.resolve(ID+".zip"))==-1);System.out.println("PASS duplicate no overwrite");
  Store cut=new Store(Files.createDirectory(d.resolve("cut")));cut.failMarker=true;reject(()->BackupTransfer.publish(cut,local,ID));eq(Files.exists(cut.root.resolve(ID+".zip"))&&!Files.exists(cut.root.resolve(ID+".receipt")));reject(()->BackupTransfer.recover(cut,d.resolve("cutout"),ID));System.out.println("PASS interrupted seal not recoverable");
  Store tamper=new Store(Files.createDirectory(d.resolve("tamper")));tamper.corruptRead=true;reject(()->BackupTransfer.publish(tamper,local,ID));eq(!Files.exists(tamper.root.resolve(ID+".receipt")));System.out.println("PASS remote re-read mismatch no receipt");
  s.corruptRead=true;reject(()->BackupTransfer.recover(s,d.resolve("corrupt"),ID));System.out.println("PASS corrupt sealed read rejected");
  reject(()->BackupTransfer.recover(s,d.resolve("traversal"),"../escape"));System.out.println("PASS invalid id rejected");
  eq(BackupTransfer.localRoot("content","com.android.externalstorage.documents","primary:Documents/SEQTIK-PROJECTS"));
  for(String[] r:new String[][]{{"https","com.android.externalstorage.documents","primary:Documents/SEQTIK-PROJECTS"},{"content","com.google.android.apps.docs.storage","primary:Documents/SEQTIK-PROJECTS"},{"content","com.android.externalstorage.documents","primary:Download"},{"content","com.android.externalstorage.documents","1234:Documents/SEQTIK-PROJECTS"},{"content","com.android.externalstorage.documents","primary:Documents/SEQTIK-PROJECTS/../Other"}})eq(!BackupTransfer.localRoot(r[0],r[1],r[2]));System.out.println("PASS primary local-root allowlist and 5 negative variants");
  System.out.println("TOTAL 7/7 neutral store, no SAF/provider or Android execution");
 }
}
