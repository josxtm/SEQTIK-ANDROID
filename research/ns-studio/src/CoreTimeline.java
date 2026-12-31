// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
/** Constant-tempo .seq route. Same absolute rational floor then 128 rounding
 * as ScoreInput. Skip empty windows; no iteration of every audio block. */
final class CoreTimeline {
 static long frame(int tick,int bpm){req(tick>=0&&tick<=CoreLimits.END&&bpm>=30&&bpm<=300,"Tiempo inválido");return ((long)tick*60*44100/(bpm*960L)+64)/128*128;}
 static List<Edge7> seal(List<Edge7> edges){
  edges.sort(Comparator.comparingLong(Edge7::getFrame).thenComparing(e->e.getOwner()>=0).thenComparing(e->e.getVelocity()>0).thenComparingInt(Edge7::getLane).thenComparingInt(Edge7::getOwner));
  long window=-1;int count=0;for(var e:edges){long w=e.getFrame()/128;if(w!=window){window=w;count=0;}req(++count<=512,"Ventana de audio supera 512 eventos");}return edges;
 }
}
