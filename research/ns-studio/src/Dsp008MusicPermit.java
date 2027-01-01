// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Single Output.owner, one grant per exact reserved track. Never persisted.
 * The only production factory verifies the installed library via the same
 * central diagnostic as QA. JNI consumes each grant before allocating. */
final class Dsp008MusicPermit {
    private final Thread owner=Thread.currentThread();
    private final Map<Integer,Integer> remaining=new HashMap<>();
    private boolean closed;
    private Dsp008MusicPermit(Dsp008Admission.Report r,boolean tablet,Plan plan){
        Dsp008Catalog.requireAudio(tablet);
        req(r!=null&&"SEALED_LOAD_VERIFIED".equals(r.status())&&r.codes().equals(List.of(-7,-7,-7,-7)),"Integridad DSP no verificada");
        req(plan.dspCount()>0&&plan.dspCount()<=Dsp008Bus.MAX,"Cuota DSP");
        for(int i=0;i<plan.tracks.size();i++)if(plan.dspReserved(i)){
            Plan.Track t=plan.tracks.get(i);
            Dsp008Catalog.validateTrack(t.id,t.file,t.params);
            var e=Dsp008Catalog.get(t.id);req(e!=null,"Ruta DSP inválida");
            if(!FmxManifest.fmx(e.id()))remaining.merge(e.key(),1,Integer::sum);
        }
    }
    static Dsp008MusicPermit installed(Studio ui,Plan plan){
        req(ui.tablet(),"DSP solo en tablet autorizada");
        return new Dsp008MusicPermit(Dsp008QaUi.diagnostic(ui),true,plan);
    }
    // Same process trust boundary as QA; this is called only by JNI.
    synchronized boolean consumeNative(int key){
        if(closed||owner!=Thread.currentThread()||remaining.getOrDefault(key,0)==0)return false;
        remaining.put(key,remaining.get(key)-1);return true;
    }
    synchronized void close(){closed=true;remaining.clear();}
}
