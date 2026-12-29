// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.Plan.req;
/** A local file picker and root-note dialog can outlive the selected track. */
final class SampleImportTarget{
 private final Plan project;private final Plan.Track track;private final int lane;private final String revision;
 private SampleImportTarget(Plan p,int l,String r){project=p;track=p.tracks.get(l);lane=l;revision=r;}
 static SampleImportTarget capture(Plan p,int lane,String revision){req(p!=null&&lane>=0&&lane<p.tracks.size()&&revision!=null&&revision.matches("[a-f0-9]{64}"),"Destino de muestra inválido");return new SampleImportTarget(p,lane,revision);}
 Plan.Track check(Plan p,int selected,String rev){req(p==project&&selected==lane&&lane<p.tracks.size()&&p.tracks.get(lane)==track&&revision.equals(rev),"Proyecto, pista o revisión cambiados");return track;}
}
