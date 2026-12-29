package org.mwave.seqtik.soundlab;
import java.io.*;import java.util.*;
public class TestPublishR3{
 static int n;static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static final byte[] data={1,2,3,4,5};
 static class Store implements VerifiedPublish.Store{
  Map<String,byte[]> file=new HashMap<>();String own;boolean failWrite,corruptStage,collision,uncertain,corruptFinal;int removals;
  public boolean exists(String name){return file.containsKey(name);}
  public String reserve(String name)throws IOException{if(file.containsKey(name))throw new IOException();own=name;file.put(name,new byte[0]);return name;}
  public OutputStream write(String id){return new ByteArrayOutputStream(){public void write(byte[] b,int off,int len){if(failWrite)throw new IllegalStateException("WRITE");super.write(b,off,len);}public void close(){file.put(id,toByteArray());}};}
  public InputStream read(String id){byte[] b=file.get(id);if(b==null)return null;if((id.equals(own)&&corruptStage)||(!id.equals(own)&&corruptFinal))return new ByteArrayInputStream(new byte[]{9});return new ByteArrayInputStream(b);}
  public String rename(String id,String name)throws IOException{if(collision){file.put(name,new byte[]{7});throw new IOException("COLLISION");}if(uncertain){file.put(name,file.remove(id));throw new IOException("UNKNOWN");}file.put(name,file.remove(id));return name;}
  public void removeStage(String id){if(id.equals(own)&&file.remove(id)!=null)removals++;}
 }
 static boolean reject(Store s,java.util.function.BooleanSupplier canceled){try{VerifiedPublish.write(s,"target.seq",()->new ByteArrayInputStream(data),data.length,"dummystage",canceled);return false;}catch(Exception ex){return true;}}
 public static void main(String[] args)throws Exception{
  var s=new Store();VerifiedPublish.write(s,"target.seq",()->new ByteArrayInputStream(data),data.length,"dummystage",()->false);ok(Arrays.equals(s.file.get("target.seq"),data)&&s.file.size()==1,"publish verified generic bytes");
  ok(reject(s,()->false)&&Arrays.equals(s.file.get("target.seq"),data),"existing target preserved");
  s=new Store();s.failWrite=true;ok(reject(s,()->false)&&s.file.isEmpty()&&s.removals==1,"failed write cleans owned staging");
  s=new Store();s.corruptStage=true;ok(reject(s,()->false)&&s.file.isEmpty(),"corruption before rename rejected");
  s=new Store();s.collision=true;ok(reject(s,()->false)&&s.file.size()==1&&s.file.get("target.seq")[0]==7,"race preserves competing target");
  s=new Store();s.uncertain=true;ok(reject(s,()->false)&&Arrays.equals(s.file.get("target.seq"),data),"unknown rename never delete final");
  s=new Store();s.corruptFinal=true;ok(reject(s,()->false)&&s.file.containsKey("target.seq"),"unverified final not deleted");
  s=new Store();ok(reject(s,()->true)&&s.file.isEmpty(),"cancel before reserve");
  s=new Store();int[] checks={0};ok(reject(s,()->++checks[0]>=3)&&s.file.isEmpty(),"cancel during writing leaves no stage");
 }
}
