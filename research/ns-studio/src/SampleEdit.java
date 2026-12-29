// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.Plan.req;
/** Bound non-destructive edit. Revision alone does not identify selected lane.
 * Re-read authorized local original on commit, never write WAV. */
final class SampleEdit{
 private final Plan plan;private final Plan.Track track;private final int lane,frames;private final String revision,source;
 private SampleEdit(Plan p,int l,String r,int total){plan=p;lane=l;track=p.tracks.get(l);revision=r;source=track.file;frames=total;}
 static SampleEdit capture(Plan p,int lane,String revision,int frames){
  req(p!=null&&lane>=0&&lane<p.tracks.size()&&revision!=null&&revision.matches("[a-f0-9]{64}")&&frames>=2&&frames<=SampleRange.MAX,"Contexto de muestra inválido");
  req(p.tracks.get(lane).pcm()&&p.tracks.get(lane).file.matches("[a-f0-9]{64}"),"Fuente PCM inválida");
  return new SampleEdit(p,lane,revision,frames);
 }
 SampleRange apply(Plan current,int selected,String rev,String measuredHash,int measuredFrames,SampleRange next){
  req(current==plan&&selected==lane&&lane<current.tracks.size()&&track==current.tracks.get(lane)&&revision.equals(rev)&&source.equals(track.file)&&source.equals(measuredHash)&&frames==measuredFrames,"Proyecto, pista, revisión o fuente cambiados");
  req(next==null||next.within(frames),"Rango fuera de fuente");return next;
 }
}
