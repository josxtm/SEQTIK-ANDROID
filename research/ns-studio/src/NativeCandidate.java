// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Candidate-only native control boundary. Not an Output provider yet. All
 * production create/load paths remain blocked; never convert synths to WAV. */
final class NativeCandidate implements AutoCloseable{
 enum Kind{KEYS,CS1,SCINTILLA}
 static final boolean PRODUCTION_ADMITTED=false;
 interface Backend{long create(int type,int preset);boolean note(long h,int p,int v);boolean release(long h);boolean close(long h);}
 private final Thread owner=Thread.currentThread();private final Kind kind;private final Backend backend;private long handle;
 NativeCandidate(Kind kind,int preset,Backend backend,boolean admitted){
  req(admitted&&kind!=null&&backend!=null&&kind!=Kind.SCINTILLA,"Motor/recursos no admitidos");
  req(preset>=0&&(kind==Kind.KEYS?preset<10:preset==0),"Preset no admitido");this.kind=kind;this.backend=backend;
  handle=backend.create(kind.ordinal(),preset);req(handle>0,"Candidato no creado");
 }
 static NativeCandidate production(Kind kind,int preset,boolean tablet){
  req(tablet&&PRODUCTION_ADMITTED,"Candidato sin admisión en tablet");
  System.loadLibrary("native_candidates_r3");return new NativeCandidate(kind,preset,new Backend(){
   public long create(int t,int p){return createNative(t,p);}
   public boolean note(long h,int p,int v){return noteNative(h,p,v)==0;}
   public boolean release(long h){return releaseNative(h)==0;}
   public boolean close(long h){return closeNative(h)==0;}
  },true);
 }
 int blockFrames(){return kind==Kind.CS1?256:128;}
 private void owner(){req(Thread.currentThread()==owner,"Owner incorrecto");}
 void note(int pitch,int velocity){owner();req(handle>0&&pitch>=1&&pitch<=127&&velocity>=0&&velocity<=127,"Nota/handle inválidos");if(!backend.note(handle,pitch,velocity)){close();throw new IllegalStateException("Nota rechazada");}}
 @Override public void close(){owner();if(handle==0)return;long h=handle;handle=0;boolean released=false;try{released=backend.release(h);}finally{req(backend.close(h),"Cierre candidato no confirmado");}req(released,"Liberación candidato no confirmada");}
 private static native long createNative(int kind,int preset);
 private static native int noteNative(long handle,int pitch,int velocity);
 private static native int releaseNative(long handle);
 private static native int closeNative(long handle);
}
