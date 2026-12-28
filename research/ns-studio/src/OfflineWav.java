// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** The writer is only created on the authorized tablet/output owner.
 * Tests exercise header arithmetic and neutral OfflinePass, never write PCM. */
final class OfflineWav implements AutoCloseable{
 static final int MAX_BYTES=64<<20;
 static byte[] header(long frames){
  req(frames>0&&frames<=(MAX_BYTES-44)/4,"WAV supera límite local");
  int bytes=(int)(frames*4);return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
   .putInt(0x46464952).putInt(36+bytes).putInt(0x45564157).putInt(0x20746d66).putInt(16)
   .putShort((short)1).putShort((short)2).putInt(44100).putInt(176400).putShort((short)4).putShort((short)16)
   .putInt(0x61746164).putInt(bytes).array();
 }
 static final class Sealed{
  private final Path path;private final long bytes;private final String sha;
  private Sealed(Path p,long n,String h){path=p;bytes=n;sha=h;}
  Path path(){return path;}long bytes(){return bytes;}String sha(){return sha;}
  void verify()throws Exception{
   req((bytes-44)%4==0&&Arrays.equals(header((bytes-44)/4),readHeader(path)),"Cabecera WAV temporal alterada");
   req(digest(path,bytes).equals(sha),"WAV temporal alterado");
  }
 }
 private static byte[] readHeader(Path p)throws IOException{
  try(InputStream in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){byte[] b=new byte[44];int n=0;while(n<b.length){int m=in.read(b,n,b.length-n);if(m<0)throw new EOFException("Cabecera truncada");n+=m;}return b;}
 }
 private final Path path;private final FileOutputStream out;private final long frames;private long written;private boolean finished;
 private final ByteBuffer buffer=ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN);
 OfflineWav(Path root,long frames,boolean tablet)throws IOException{
  req(tablet,"WAV solo en tablet autorizada");byte[] h=header(frames);
  req(Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS)&&!Files.isSymbolicLink(root),"Caché local inválida");
  this.frames=frames;path=Files.createTempFile(root,".seqtik-wav-",".part");
  FileOutputStream f=null;try{f=new FileOutputStream(path.toFile());f.write(h);out=f;}catch(IOException e){if(f!=null)f.close();Files.deleteIfExists(path);throw e;}
 }
 void block(short[] pcm)throws IOException{
  req(!finished&&pcm!=null&&pcm.length==256&&written+128<=frames,"Bloque WAV inválido");
  buffer.clear();for(short v:pcm)buffer.putShort(v);out.write(buffer.array());written+=128;
 }
 Sealed seal()throws Exception{
  req(!finished&&written==frames,"WAV incompleto");out.flush();out.getFD().sync();out.close();
  long bytes=44+frames*4;req(Files.size(path)==bytes,"WAV tamaño incorrecto");
  String hash=digest(path,bytes);finished=true;return new Sealed(path,bytes,hash);
 }
 static String digest(Path path,long expected)throws Exception{
  req(expected>=44&&expected<=MAX_BYTES&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&!Files.isSymbolicLink(path),"WAV temporal inválido");
  MessageDigest d=MessageDigest.getInstance("SHA-256");long n=0;try(InputStream in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){byte[] b=new byte[16384];for(int m;(m=in.read(b))!=-1;){n+=m;req(n<=expected,"WAV creció");d.update(b,0,m);}}
  req(n==expected,"WAV truncado");StringBuilder hex=new StringBuilder();for(byte v:d.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));return hex.toString();
 }
 @Override public void close()throws IOException{try{out.close();}finally{Files.deleteIfExists(path);}}
}
