package org.mwave.seqtik.soundlab;
import java.util.*;import java.io.*;
public class TestThemePublish{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static class Store implements VerifiedPublish.Store{
  Map<String,byte[]> files=new HashMap<>();boolean fail;
  public boolean exists(String n){return files.containsKey(n);}
  public String reserve(String n){files.put(n,new byte[0]);return n;}
  public OutputStream write(String n){return new ByteArrayOutputStream(){public void close()throws IOException{if(fail)throw new IOException("injected");files.put(n,toByteArray());}};}
  public InputStream read(String n){return new ByteArrayInputStream(files.get(n));}
  public String rename(String n,String target){files.put(target,files.remove(n));return target;}
  public void removeStage(String n){files.remove(n);}
 }
 public static void main(String[] args)throws Exception{
  var theme=SmartTheme.preset(false,"Lima");var b=theme.encode().getBytes(java.nio.charset.StandardCharsets.UTF_8);Store s=new Store();
  VerifiedPublish.write(s,"Tema.seqtheme",()->new ByteArrayInputStream(b),b.length,"stage",()->false);
  ok(s.files.size()==1&&Arrays.equals(b,s.files.get("Tema.seqtheme")),"exact theme publish and reread");
  ok(SmartTheme.decode(new String(s.files.get("Tema.seqtheme"),java.nio.charset.StandardCharsets.UTF_8)).equals(theme),"actual schema roundtrip");
  try{VerifiedPublish.write(s,"Tema.seqtheme",()->new ByteArrayInputStream(b),b.length,"stage",()->false);throw new AssertionError();}catch(IOException e){ok(Arrays.equals(s.files.get("Tema.seqtheme"),b)&&s.files.size()==1,"existing destination preserved");}
  s.fail=true;try{VerifiedPublish.write(s,"Nuevo.seqtheme",()->new ByteArrayInputStream(b),b.length,"stage",()->false);throw new AssertionError();}catch(IOException e){ok(!s.exists("stage")&&!s.exists("Nuevo.seqtheme"),"failure leaves no partial destination");}
  ok(BackupTransfer.safeFile("Mi tema.seqtheme"),"safe theme name");ok(!BackupTransfer.safeFile("../tema.seqtheme"),"reject traversal");
  ok(!BackupTransfer.safeFile("tema.seqtheme.exe"),"reject executable suffix");
  ok(AppearanceUi.unique(Map.of(theme.name(),theme),theme.name()).endsWith("(2)"),"collision gets unique name");
 }
}
