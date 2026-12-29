// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Candidate isolation and restoration contract. No rendering, no sample
 * import, no producer can claim native isolation from a meter or solo.
 * The current shared Felucca buses, shared PCM limiter/voice pool and master
 * cannot be decomposed into additive stems. Real publication gate is closed. */
final class StemFreeze{
 static final boolean PRODUCTION_ADMITTED=false;
 enum Topology{EMPTY,SINGLE_PCM_DRY,NATIVE_SHARED,SHARED_MIX}
 static Topology assess(Plan p,int lane){
  req(p!=null&&lane>=0&&lane<p.tracks.size(),"Pista inválida");var notes=p.effectiveNotes();if(notes.get(lane).isEmpty())return Topology.EMPTY;
  if(!p.tracks.get(lane).pcm())return Topology.NATIVE_SHARED;
  // Include masked/solo tracks: R2 reserves their routes and supports live
  // unmute. The shared limiter and 24-voice allocator can couple all of them.
  int populated=0;for(var ns:notes)if(!ns.isEmpty())populated++;
  if(populated!=1)return Topology.SHARED_MIX;
  for(var pt:p.automation)if(pt.lane()!=lane||pt.param()>=0)return Topology.SHARED_MIX;
  return Topology.SINGLE_PCM_DRY;
 }
 /** Sink receives only coverage receipts. It is not audio and cannot certify
  * hardware, numeric or acoustic equivalence. */
 interface Sink{void block(int lane,long frame,int count);void seal();void rollback();}
 static final class Capture{
  final Thread owner=Thread.currentThread();final int lane;final long frames;final Sink sink;long next;boolean done;
  Capture(boolean admitted,int lane,long frames,Sink sink){req(admitted&&lane>=0&&lane<16&&frames>0&&frames%128==0&&frames<=(OfflineWav.MAX_BYTES-44)/4,"Aislamiento no admitido o tamaño inválido");this.lane=lane;this.frames=frames;this.sink=Objects.requireNonNull(sink);}
  void accept(int source,long frame,int count){owner();try{req(!done&&source==lane&&frame==next&&count==128&&next<=frames-count,"Cobertura ajena, duplicada o incompleta");sink.block(lane,frame,count);next+=count;}catch(RuntimeException e){abort(e);throw e;}}
  void finish(){owner();try{req(!done&&next==frames,"Captura incompleta");sink.seal();done=true;}catch(RuntimeException e){abort(e);throw e;}}
  void cancel(){owner();if(!done){done=true;sink.rollback();}}
  private void owner(){req(Thread.currentThread()==owner,"Owner incorrecto");}
  private void abort(RuntimeException e){try{cancel();}catch(RuntimeException x){if(x!=e)e.addSuppressed(x);}}
 }
 static final class Receipt{
  private final byte[] original;private final String originalHash,frozenHash,asset;final int lane;final long frames;
  private Receipt(byte[] before,byte[] after,int lane,String asset,long frames){
   req(before!=null&&after!=null&&before.length>0&&after.length>0&&before.length<=ProjectBackup.PROJECT&&after.length<=ProjectBackup.PROJECT&&lane>=0&&lane<16&&asset!=null&&asset.matches("[a-f0-9]{64}")&&frames>0&&frames%128==0,"Recibo inválido");
   original=before.clone();originalHash=hash(original);frozenHash=hash(after);this.lane=lane;this.asset=asset;this.frames=frames;
  }
  static Receipt seal(byte[] before,byte[] after,int lane,String asset,long frames){return new Receipt(before,after,lane,asset,frames);}
  byte[] restore(byte[] current,String measuredAsset){
   req(current!=null&&hash(current).equals(frozenHash)&&asset.equals(measuredAsset)&&hash(original).equals(originalHash),"Proyecto/activo modificados: no restaurar ni perder ediciones");return original.clone();
  }
  private static String hash(byte[] bytes){try{return Plan.sha(bytes);}catch(Exception e){throw new IllegalStateException(e);}}
 }
}
