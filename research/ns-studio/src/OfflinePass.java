// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.CancellationException;

/** Reuses the real TransportCycle without AudioTrack or playback wall clock.
 * The test sink receives only frame indices and note events, not PCM. */
final class OfflinePass {
 interface Block {void write(long frame)throws Exception;}
 final TransportCycle cycle;
 OfflinePass(List<Sampler.Event> events,long period){cycle=new TransportCycle(events,period);}
 long frames(){return Math.addExact(cycle.period,TransportCycle.TAIL);}
 long run(BooleanSupplier canceled,Consumer<List<Sampler.Event>> dispatch,LongConsumer before,Block sink)throws Exception{
  while(true){
   if(canceled.getAsBoolean())throw new CancellationException("Exportación cancelada");
   if(!cycle.beginGroup(false,false,dispatch,()->{},before))break;
   sink.write(cycle.frame);cycle.blockWritten();
  }
  if(canceled.getAsBoolean())throw new CancellationException("Exportación cancelada");
  Plan.req(cycle.written==frames(),"Número de frames inesperado");
  return cycle.written;
 }
}
