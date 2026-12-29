// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.function.LongSupplier;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Ephemeral QA permission only; never saved in a project or a preference.
 * Diagnostic evidence and explicit local confirmation are distinct. A receipt
 * admits one bounded preview, not production. Same-process trust boundary. */
final class Dsp008Qa {
    static final int MASTER=20, VOLUME=40, VELOCITY=64, NOTE_BLOCKS=90;
    static final long RECEIPT_NS=120_000_000_000L, QUEUE_NS=15_000_000_000L, RUN_NS=8_000_000_000L;
    static final int FRAME_LIMIT=3*44100;
    static final class Receipt {
        private final LongSupplier clock;
        private final long created;
        private final boolean verified;
        private boolean used;
        Receipt(Dsp008Admission.Report r,LongSupplier clock){
            this.clock=Objects.requireNonNull(clock);created=clock.getAsLong();
            verified=r!=null&&"SEALED_LOAD_VERIFIED".equals(r.status())&&r.codes().equals(List.of(-7,-7,-7,-7));
        }
        synchronized Permit confirm(int id,int[] params,boolean tablet,boolean localConsent,boolean idle){
            long age=clock.getAsLong()-created;
            req(verified&&!used&&age>=0&&age<RECEIPT_NS&&tablet&&localConsent&&idle,"Diagnóstico/consentimiento QA no válido");
            var e=Dsp008Catalog.get(id);req(e!=null&&params!=null&&params.length==16,"Motor/controles QA inválidos");
            int[] p=params.clone();Dsp008Catalog.validateTrack(id,"",p);
            Permit out=new Permit(e,p,clock);
            used=true;return out;
        }
    }
    static final class Permit {
        final Dsp008Catalog.Engine engine;
        private final int[] params;
        private final LongSupplier clock;
        private final long issued;
        private Thread owner;
        private long started;
        private boolean consumed,cancelled;
        private Permit(Dsp008Catalog.Engine e,int[] p,LongSupplier clock){
            engine=e;params=p;this.clock=clock;issued=clock.getAsLong();
        }
        int pitch(){return engine.engine()==Dsp008Catalog.DRUM?36:engine.engine()==Dsp008Catalog.BASS?48:60;}
        Plan plan(){
            Plan m=new Plan();m.master=MASTER;Plan.Track t=new Plan.Track("QA "+engine.name(),engine.id());
            t.params=params.clone();t.volume=VOLUME;m.tracks.add(t);return m;
        }
        void validate(Plan m){
            req(m!=null&&m.master==MASTER&&m.bpm==120&&m.tracks.size()==1&&m.arrangement==null&&m.automation.isEmpty(),"Ámbito QA alterado");
            Plan.Track t=m.tracks.get(0);
            req(t.id==engine.id()&&!t.pcm()&&t.trim==null&&t.notes.isEmpty()&&t.volume==VOLUME&&t.pan==0&&!t.mute&&!t.solo&&Arrays.equals(t.params,params),"Pista de QA no coincide");
        }
        synchronized void bindOwner(Plan m){
            validate(m);long age=clock.getAsLong()-issued;
            req(!cancelled&&!consumed&&owner==null&&age>=0&&age<QUEUE_NS,"Permiso QA caducado o reutilizado");
            owner=Thread.currentThread();started=clock.getAsLong();
        }
        synchronized boolean active(){
            long elapsed=clock.getAsLong()-started;
            return !cancelled&&owner!=null&&elapsed>=0&&elapsed<RUN_NS;
        }
        // Called only by JNI after matching its declared Permit class.
        synchronized boolean consumeNative(int key){
            if(!active()||consumed||owner!=Thread.currentThread()||engine.key()!=key)return false;
            consumed=true;return true;
        }
        synchronized void cancel(){cancelled=true;}
    }
}
