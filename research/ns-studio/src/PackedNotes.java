// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
/** .seq v3 note rows: big-endian int start,length; unsigned velocity,count;
 * count unsigned pitch bytes. Every chunk contains whole records, <=3072 bytes
 * (base64 <=4096, strict parser cap retained). No compression or music samples. */
final class PackedNotes {
 static final int CHUNK=3072;
 interface Visitor{void accept(int start,int length,int velocity,int[] pitches,int count);}
 static List<String> pack(List<Plan.Note> list,boolean pcm){
  var out=new ArrayList<String>();ByteBuffer buf=ByteBuffer.allocate(CHUNK);int total=0;int[] keys=new int[16];
  for(var n:list){int count=n.pitches().size();req(count>=1&&count<=16,"Acorde inválido");for(int k=0;k<count;k++)keys[k]=n.pitches().get(k);
   check(n.start(),n.length(),n.velocity(),keys,count,pcm);total+=count;req(total<=CoreLimits.PITCHES,"Límite notas");
   if(buf.remaining()<10+count){flush(buf,out);}
   buf.putInt(n.start()).putInt(n.length()).put((byte)n.velocity()).put((byte)count);for(int k=0;k<count;k++)buf.put((byte)keys[k]);
  }flush(buf,out);return List.copyOf(out);
 }
 static void flush(ByteBuffer b,List<String> out){if(b.position()==0)return;out.add(Base64.getEncoder().encodeToString(Arrays.copyOf(b.array(),b.position())));b.clear();}
 static void check(int start,int length,int vel,int[] keys,int count,boolean pcm){
  req(start>=0&&length>0&&(long)start+length<=CoreLimits.END&&vel>=1&&vel<=127&&count>=1&&count<=16,"Nota fuera de rango");
  long lo=0,hi=0;for(int i=0;i<count;i++){int p=keys[i];req(p>=(pcm?0:1)&&p<=127,"MIDI inválido");long bit=1L<<(p&63);if(p<64){req((lo&bit)==0,"Pitch duplicado");lo|=bit;}else{req((hi&bit)==0,"Pitch duplicado");hi|=bit;}}
 }
 static int scan(List<?> chunks,boolean pcm,Visitor v){
  req(chunks.size()<=CoreLimits.PITCHES/100+1,"Demasiados bloques de notas");int total=0;int[] keys=new int[16];for(Object raw:chunks){
    req(raw instanceof String,"Bloque de notas inválido");String s=(String)raw;req(!s.isEmpty()&&s.length()<=4096,"Bloque demasiado grande");
    byte[] data=Base64.getDecoder().decode(s);req(data.length>0&&data.length<=CHUNK&&Base64.getEncoder().encodeToString(data).equals(s),"Base64 no canónico");
    ByteBuffer b=ByteBuffer.wrap(data);
    while(b.hasRemaining()){req(b.remaining()>=11,"Nota truncada");int at=b.getInt(),len=b.getInt(),vel=b.get()&255,n=b.get()&255;req(n>=1&&n<=16&&b.remaining()>=n,"Acorde truncado");for(int j=0;j<n;j++)keys[j]=b.get()&255;check(at,len,vel,keys,n,pcm);total+=n;req(total<=CoreLimits.PITCHES,"Límite notas");if(v!=null)v.accept(at,len,vel,keys,n);}
  }return total;
 }
 static List<Plan.Note> unpack(List<?> chunks,boolean pcm,int remaining){
  List<Plan.Note> out=new ArrayList<>();int[] total={0};scan(chunks,pcm,(at,len,vel,k,n)->{total[0]+=n;req(total[0]<=remaining,"Presupuesto global de notas");List<Integer> pitches;if(n==1)pitches=List.of(k[0]);else{var a=new ArrayList<Integer>(n);for(int j=0;j<n;j++)a.add(k[j]);pitches=List.copyOf(a);}out.add(new Plan.Note(at,len,vel,pitches));});return out;
 }
}
