// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Async MidiManager ownership handoff. Callback can arrive after cancellation,
 * replacement, device removal or app pause. Close unclaimed handles; bound
 * callback only signals MidiLink.disconnect (never touches DSP on Binder). */
final class MidiOpenCoordinator<T extends AutoCloseable> implements AutoCloseable{
 private long generation;private int id=-1;private T ready;private boolean taken;private Runnable disconnect;
 private void closeResource(T r){if(r!=null)try{r.close();}catch(Exception e){throw new IllegalStateException("Dispositivo MIDI no cerrado",e);}}
 synchronized long request(int deviceId){req(deviceId>=0&&generation<Long.MAX_VALUE,"Solicitud MIDI inválida");retire();id=deviceId;return ++generation;}
 synchronized void deliver(long lease,T device){
  if(device==null)return;
  if(lease!=generation||id<0||ready!=null||taken){closeResource(device);return;}ready=device;
 }
 synchronized T take(long lease){if(lease!=generation||id<0||ready==null||taken)return null;T d=ready;ready=null;taken=true;return d;}
 synchronized void bound(long lease,Runnable disconnected){
  req(disconnected!=null,"Callback inválido");
  if(lease!=generation||id<0||!taken){disconnected.run();return;}
  req(disconnect==null,"Dispositivo ya vinculado");disconnect=disconnected;
 }
 synchronized void remove(int deviceId){if(deviceId==id)retire();}
 private void retire(){
  T r=ready;Runnable d=disconnect;ready=null;disconnect=null;taken=false;id=-1;
  try{closeResource(r);}finally{if(d!=null)d.run();}
 }
 @Override public synchronized void close(){retire();}
}
