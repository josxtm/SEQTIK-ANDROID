// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.media.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.nio.*;
import static org.mwave.seqtik.soundlab.Plan.*;
import static org.mwave.seqtik.nativeprobe.NativeSynth.*;

final class Output {
    static final ExecutorService owner=Executors.newSingleThreadExecutor();
    static boolean booted;
    final Studio ui;
    record OfflineRequest(ProjectBackupUi.Saf store,String name){}
    OfflineRequest offline;
    private OfflineWav wavStage;
    private OfflineWav.Sealed wavSealed;
    final Spectrum meter=new Spectrum();
    volatile long head;
    volatile long period;
    volatile long positionFrame=-1; // absolute-head epoch translated by owner
    int position(){
        long frame=positionFrame>=0?positionFrame:head;
        long tick=frame*plan.bpm*960/(60*44100L);
        if(positionFrame<0)return (int)tick; // before first block / QA cursor
        int limit=(audition<0&&liveBars>=0?liveBars:plan.usedBars())*3840;
        return frame>=period?limit:(int)Math.min(limit,tick);
    }
    private volatile boolean rewindRequested;
    synchronized boolean rewind(){
        if(!readyForKeys||stop||pause||audition>=0)return false;
        rewindRequested=true;return true;
    }
    private synchronized boolean takeRewind(){boolean v=rewindRequested;rewindRequested=false;return v;}
    record Mix(int lane,int volume,int pan,boolean mute,boolean solo){}
    final Mix[] pendingMix=new Mix[CoreLimits.TRACKS];
    private int pendingMaster=-1;
    volatile boolean mixInFlight;
    static float[] absentLevels(){float[] v=new float[CoreLimits.TRACKS];Arrays.fill(v,-1);return v;}
    volatile float[] levels=absentLevels();
    volatile boolean clipped;
    // Published atomically by the existing render owner. Never extrapolate
    // level from a note event or from a selected preset.
    volatile MeterTelemetry.Frame meterFrame;
    record ResourceFrame(long when,int reservedNative,int nativeMeasuredParts,int nativeSignalParts,int nativeVoices,
                         int pcmVoices,long pcmBytes,long pcmSteals,long pcmLimited,
                         double cpu,double p99,int underruns,long rejectedDispatch,long sharedScoreAttacks,long nativePressureAttacks){}
    volatile ResourceFrame resourceFrame;
    volatile long rejectedDispatch,nativePressureAttacks;
    MeterTelemetry.Frame meterNow(){
        MeterTelemetry.Frame f=meterFrame;
        return readyForKeys&&!pause&&!stop&&f!=null&&f.fresh(SystemClock.elapsedRealtime())?f:null;
    }
    private void resourcePublish(long now,float[] peaks){
        int reserved=0,valid=0,signal=0;
        for(int i=0;i<plan.tracks.size();i++)if(plan.parts[i]>=0){
            reserved++;if(peaks[i]>=0)valid++;if(peaks[i]>0)signal++;
        }
        resourceFrame=new ResourceFrame(now,reserved,valid,signal,active,pcm.voiceCount(),
            pcm.pcmBytes,pcm.steals,pcm.limited,cpu,p99,cuts,rejectedDispatch+live.rejectedCount(),live.sharedScoreAttacks(),nativePressureAttacks);
    }
    boolean mixAvailable(int lane){
        return lane>=0&&lane<plan.tracks.size()&&(plan.parts[lane]>=0||dspReady(lane)||samples[lane]!=null);
    }
    synchronized boolean mix(int lane,int volume,int pan,boolean mute,boolean solo){
        if(qa!=null||!readyForKeys||!accepting||stop||pause||!mixAvailable(lane)||!mixRange(volume,pan))return false;
        pendingMix[lane]=new Mix(lane,volume,pan,mute,solo);return true;
    }
    synchronized boolean master(int volume){
        if(qa!=null||!readyForKeys||!accepting||stop||pause||!mixRange(volume,0))return false;
        pendingMaster=volume;return true;
    }
    synchronized boolean mixPending(){
        if(mixInFlight||pendingMaster>=0)return true;
        for(Mix x:pendingMix)if(x!=null)return true;
        return false;
    }
    private boolean applyMix(){
        if(stop)return false;
        boolean changed=false;
        synchronized(this){
            for(int i=0;i<pendingMix.length;i++)if(pendingMix[i]!=null){
                Mix x=pendingMix[i];pendingMix[i]=null;
                Track t=plan.tracks.get(i);
                t.volume=x.volume;t.pan=x.pan;t.mute=x.mute;t.solo=x.solo;
                changed=true;
            }
            if(pendingMaster>=0){plan.master=pendingMaster;pendingMaster=-1;changed=true;}
            mixInFlight=changed;
        }
        try{if(changed)applyMixFields();}finally{mixInFlight=false;}
        return changed;
    }
    private void applyMixFields(){
        boolean soloed=plan.tracks.stream().anyMatch(t->t.solo);
        for(int i=0;i<plan.tracks.size();i++){
            Track t=plan.tracks.get(i);
            boolean mute=audition<0&&(t.mute||(soloed&&!t.solo));
            if(plan.parts[i]>=0){
                req(mixPart(plan.parts[i],t.volume,t.pan,mute)>=0,"Mezcla Felucca rechazada");
            }else if(dspReady(i))dsp.mix(i,t.volume,t.pan,mute);
            else if(samples[i]!=null)pcm.mix(i,t.volume,t.pan,mute);
        }
    }
    private Automation.Runner automationRunner(){
        return new Automation.Runner(plan.automation.stream().filter(p->mixAvailable(p.lane())).toList(),plan.bpm,k->{
            Track t=plan.tracks.get(k.lane());
            return k.param()==Automation.VOL?t.volume:k.param()==Automation.PAN?t.pan:
                !FmxManifest.drum(t.id)&&t.params[k.param()]==Track.DEFAULT?defaultParam(t,k.param()):t.params[k.param()];
        });
    }
    /** Owner only, after transport establishes current cycle frame. No UI
     * receipt because automation modifies only the playback snapshot. */
    final class AutomationDispatch implements Automation.Sink,java.util.function.LongConsumer {
        final Automation.Runner runner;boolean mixChanged;
        AutomationDispatch(Automation.Runner runner){this.runner=runner;}
        @Override public void set(Automation.Key k,int value){
            Track t=plan.tracks.get(k.lane());
            if(k.param()==Automation.VOL){if(t.volume!=value){t.volume=value;mixChanged=true;}}
            else if(k.param()==Automation.PAN){if(t.pan!=value){t.pan=value;mixChanged=true;}}
            else{
                int p=plan.parts[k.lane()];req((p>=0||dspReady(k.lane()))&&!t.pcm(),"Ruta automatizada no disponible");
                int current=!FmxManifest.drum(t.id)&&t.params[k.param()]==Track.DEFAULT?defaultParam(t,k.param()):t.params[k.param()];
                if(current!=value){req((dspReady(k.lane())?setDsp(k.lane(),k.param(),value):liveControl(p,k.param(),value))==value,"Automatización rechazada por motor");t.params[k.param()]=value;}
            }
        }
        @Override public void accept(long frame){
            if(frame>=period)return;
            mixChanged=false;runner.at(frame,this);if(mixChanged)applyMixFields();
        }
    }
    private void releaseGates(Live.Sink sink){cycleEpoch++;activePreview=null;core.internalRestart(sink);}
    Live.Sink ownerSink(){
        return new Live.Sink(){
            public void send(Sampler.Event e){dispatch(e);}
            public void panic(){
                // No JNI/audio call from UI thread. Release both backends
                // even if native release fails, then close playback.
                stop=true;
                try{if(nativeOn&&booted)check(release());}catch(LinkageError err){throw new IllegalStateException("Backend Felucca no disponible",err);}finally{try{if(dsp!=null)dsp.release();}finally{pcm.panic();}}
            }
        };
    }
    final Plan plan;
    final LiveScore liveScore=new LiveScore();
    final Set<Integer> padRoutes=new LinkedHashSet<>();
    boolean padAudition;
    final LiveScore.Builder revisions=new LiveScore.Builder();
    volatile int liveBars;
    volatile long liveRevision,cycleEpoch,heardEpoch,seekEpoch,positionVersion;
    record Stamp(long head,int tick,long epoch,long seek,int limit,long revision){}
    Stamp stamp(){
        // Read timing metadata only from UI; avoid a torn loop/head pair.
        for(int i=0;i<64;i++){long v=positionVersion;if((v&1)!=0)continue;
            Stamp s=new Stamp(head,position(),heardEpoch,seekEpoch,liveBars*3840,liveRevision);
            if(v==positionVersion)return s;
        }throw new IllegalArgumentException("Reloj en transición; repite el gesto");
    }
    record Preview(List<Sampler.Event> events){Preview{events=List.copyOf(events);}}
    final java.util.concurrent.atomic.AtomicReference<Preview> previewInbox=new java.util.concurrent.atomic.AtomicReference<>();
    Preview activePreview;int previewCursor;long previewStart;
    void stopPreview(){previewInbox.set(new Preview(List.of()));}
    void startPreview(Plan model){
        req(readyForKeys&&!pause&&!stop&&audition<0&&offline==null,"Escucha no disponible");
        ArrayList<Sampler.Event> list=new ArrayList<>();
        for(var e:model.playbackTimeline())if(e.getOwner()>0){req(mixAvailable(e.getLane()),"Pista sin ruta preparada");
            list.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));}
        previewInbox.set(new Preview(list));
    }
    void pumpPreview(long frame,Live.Sink sink){
        Preview p=previewInbox.getAndSet(null);
        if(p!=null){live.endPreview(sink);activePreview=p;previewCursor=0;previewStart=frame;}
        if(activePreview==null)return;
        var list=activePreview.events();int start=previewCursor;
        while(previewCursor<list.size()&&list.get(previewCursor).frame()<=frame-previewStart)previewCursor++;
        if(previewCursor>start&&!live.previewBlock(list.subList(start,previewCursor),sink)){activePreview=null;return;}
        if(previewCursor==list.size()){live.endPreview(sink);activePreview=null;}
    }
    // UI thread only after readyForKeys publication. No parsing or disk I/O
    // on the render thread; reject topology, tempo or automation changes.
    void publishScore(Plan changed){
        req(liveEditable(),"PLAY no editable ahora");
        req(changed.bpm==plan.bpm&&changed.tracks.size()==plan.tracks.size()&&changed.automation.equals(plan.automation)&&changed.arrangement==null&&plan.arrangement==null,"Cambio de estructura: detén PLAY");
        boolean soloed=changed.tracks.stream().anyMatch(t->t.solo),any=false;
        for(int i=0;i<changed.tracks.size();i++){
            Track a=plan.tracks.get(i),b=changed.tracks.get(i);
            req(a.id==b.id&&a.file.equals(b.file)&&a.root==b.root&&Objects.equals(a.trim,b.trim),"Instrumento no preparado; detén PLAY");
            boolean available=mixAvailable(i),audible=!b.mute&&(!soloed||b.solo);
            // Existing muted, unprepared content is not a new edit: keep it
            // in the project without scheduling silent pseudo events. Never
            // admit changed notes or audible content on such a route.
            req(available||(!audible||b.notes.isEmpty())&&a.notes.equals(b.notes),routeUnavailable(i)+" Edición no publicada.");
            any|=!b.notes.isEmpty()&&(available||audible);
        }
        List<Sampler.Event> list=new ArrayList<>();
        if(any){
            for(var e:changed.timeline(true,this::mixAvailable))if(e.getOwner()>0){
                int i=e.getLane();
                req(mixAvailable(i),routeUnavailable(i)+" Edición no publicada.");
                list.add(new Sampler.Event(e.getFrame(),e.getOwner(),i,e.getChannel(),e.getNote(),e.getVelocity(),1));
            }
        }
        long p=any?changed.period:Math.max(128,Math.round((Math.max(1,changed.usedBars())*3840L*60*44100.0/(960*changed.bpm))/128)*128L);
        LiveScore.Snapshot next=revisions.prepare(list,p,changed.usedBars());
        req(liveEditable(),"PLAY terminó antes de publicar; vuelve a editar");
        liveScore.inbox.set(next);
    }
    final ByteBuffer buffer=ByteBuffer.allocateDirect(1024).order(ByteOrder.nativeOrder());
    final FloatBuffer floats=buffer.asFloatBuffer();
    volatile boolean stop,pause,loop;
    // STOP requested means the old owner is already fenced; model operations
    // may proceed while the single executor drains it. Export publication is
    // different: keep the session attached until its receipt.
    boolean modelIdle(){return stop&&offline==null&&audition<0;}
    boolean liveEditable(){return readyForKeys&&accepting&&!stop&&!pause&&audition<0&&offline==null;}
    String routeUnavailable(int lane){
        if(lane<0||lane>=plan.tracks.size())return "Pista inválida";
        Track t=plan.tracks.get(lane);
        return "Pista "+(lane+1)+" · "+(t.pcm()?"WAV no preparado o límite PCM":Dsp008Catalog.candidate(t.id)?"sin contexto DSP disponible":"sin parte Felucca libre")+" en PLAY. STOP y vuelve a iniciar con esta pista seleccionada.";
    }
    void requirePreparedRoute(int lane){req(mixAvailable(lane),routeUnavailable(lane));}
    void reserveOptionalRoutes(boolean all,java.util.function.IntConsumer pcmLoader){
        req(!readyForKeys,"No se pueden reservar partes con PLAY activo");
        for(int i:plan.editorOrder(padRoutes,all)){
            if(plan.nativeReserved(i)||samples[i]!=null)continue;
            if(plan.tracks.get(i).pcm())pcmLoader.accept(i);
            else plan.reserveEditorRoute(i);
        }
    }
    volatile int tick,cuts,active;
    volatile double cpu,left,right,p99;
    final Sampler pcm=new Sampler(44100,.42f);
    final Sampler.Sample[] samples=new Sampler.Sample[CoreLimits.TRACKS];
    boolean nativeOn;
    private volatile Dsp008Bus dsp;
    private final Dsp008Budget dspBudget=new Dsp008Budget();
    private Dsp008Qa.Permit qa;
    private long qaSamples,qaBlocks;private int qaPeak,qaOn,qaOff,qaPreparedPeak;
    private float qaRawPeak,qaNormalizedPeak,qaBusPeak;
    String qaSummary(String status){
        return qa.engine.name()+" · "+status+" · Note On/Off "+qaOn+"/"+qaOff+
            " · frames aceptados por AudioTrack "+qaSamples/2+
            " · pico aceptado "+(qaSamples==0?"N/D":qaPeak+"/32768")+
            " · bloques medidos "+qaBlocks+" · raw "+(qaBlocks==0?"N/D":String.format(Locale.ROOT,"%.6f",qaRawPeak))+
            " · normalizado "+(qaBlocks==0?"N/D":String.format(Locale.ROOT,"%.6f",qaNormalizedPeak))+
            " · bus pista "+(qaBlocks==0?"N/D":String.format(Locale.ROOT,"%.6f",qaBusPeak))+
            " · PCM preparado "+(qaBlocks==0?"N/D":qaPreparedPeak+"/32768")+" · sin certificación acústica";
    }
    boolean isQa(){return qa!=null;}
    void cancelQa(){if(qa!=null)qa.cancel();}
    static Output individualQa(Studio ui,Dsp008Qa.Permit permit){
        Output o=new Output(ui,permit.plan());o.qa=permit;o.audition=0;
        req(o.live.press(0,List.of(permit.pitch()),Dsp008Qa.VELOCITY,Dsp008Qa.NOTE_BLOCKS)>0,"Nota QA no admitida");
        return o;
    }
    private boolean dspReady(int lane){Dsp008Bus b=dsp;return b!=null&&b.available(lane);}
    private void prepareDsp(int lane,Track t){if(dsp==null)dsp=qa!=null?Dsp008Bus.qa(qa):Dsp008Bus.production(ui,plan);if(FmxManifest.drum(t.id)){
        Track initial=new Track(t.name,t.id);initial.params=t.params.clone();initial.file=t.file;
        for(var point:plan.automation)if(point.lane()==lane&&point.tick()==0&&point.param()>=0)initial.params[point.param()]=point.value();
        dsp.prepare(lane,initial);
        }else dsp.prepare(lane,t);}
    private int setDsp(int lane,int param,int value){req(dspReady(lane),"Ruta DSP no admitida");dsp.set(lane,param,value);return value;}
    private int defaultParam(Track t,int param){return Dsp008Catalog.candidate(t.id)?Dsp008Catalog.base(t.id,param):Factory.values[t.id][param];}
    private void soundBlocks(){if(nativeOn)block();if(dsp!=null)dsp.block();}
    private float dspSample(int i){return dsp==null?0:dsp.stereo[i];}
    static double combinedSample(short pcm,float felucca,float candidate){return pcm+felucca*16384+candidate*16384.0;}
    // Uniform per-block headroom for the added bus only. Original Felucca/PCM
    // contributions and their legacy limiter are not changed. No auto-boost.
    static double candidateHeadroom(double base,double candidate,double limit,double prior){
        req(Double.isFinite(base)&&Double.isFinite(candidate)&&Double.isFinite(limit)&&limit>0,"Mezcla inválida");
        if(base>limit||base< -limit)return 0;
        if(candidate>0)return Math.max(0,Math.min(prior,(limit-base)/candidate));
        if(candidate<0)return Math.max(0,Math.min(prior,(-limit-base)/candidate));
        return prior;
    }
    volatile long dspLimitedBlocks;
    long fmxAcceptedSamples; int fmxUnderruns=-1; boolean fmxSession;
    volatile double dspHeadroom=1;
    private double blockDspHeadroom(short[] out,double master,boolean insert){
        if(dsp==null||master==0&&!insert)return 1;
        double limit=insert?32766:32766/Math.max(master,1e-12),gain=1;
        for(int i=0;i<256;i++){
            double base=combinedSample(out[i],nativeOn?floats.get(i):0,0);
            gain=candidateHeadroom(base,dspSample(i)*16384.0,limit,gain);
        }
        if(gain<1)dspLimitedBlocks++;
        dspHeadroom=gain;return gain;
    }
    private FxRack inserts;
    private final int[] effectScratch=new int[256];
    void prepareInsert(int kind,List<Integer> values){req(ui.tablet()&&FxRack.PRODUCTION_ADMITTED,"Efecto no admitido");if(inserts==null)inserts=FxRack.production(true);inserts.select(kind,values);}
    final Live live;
    final CoreTransport core;
    final LiveParams changes=new LiveParams();
    int audition=-1,armed=-1;
    volatile boolean accepting=true,readyForKeys;
    final String[] fx={"Ataque","Decay","Sustain","Release","Drive","Chorus","Delay","Reverb"};
    void dispatch(Sampler.Event e){
        try{
            int p=plan.parts[e.lane()];
            if(dspReady(e.lane())){dsp.event(e.lane(),e.pitch(),e.velocity());if(qa!=null){if(e.velocity()==0)qaOff++;else qaOn++;}}
            else if(p<0){req(samples[e.lane()]!=null,"Ruta PCM no preparada");pcm.event(e,samples[e.lane()]);}
            else {
                // Real global voice count, including tails and UNISON. This
                // is pressure telemetry, not a claim that a specific note was stolen.
                if(e.velocity()>0&&voices()>=8)nativePressureAttacks++;
                check(e.velocity()==0?noteOff(p,e.pitch()):noteOn(p,e.pitch(),e.velocity()));
            }
        }catch(RuntimeException refused){rejectedDispatch++;throw refused;}catch(LinkageError err){rejectedDispatch++;throw new IllegalStateException("Backend Felucca no disponible",err);}
    }
    Output(Studio ui,Plan p){this(ui,p,CoreTransport.Mode.INTERNAL);}
    Output(Studio ui,Plan p,CoreTransport.Mode mode){this.ui=ui;plan=p;
        live=new Live(lane->lane<0||lane>=plan.tracks.size()?NoteOwnership.Kind.UNAVAILABLE:
            plan.parts[lane]>=0?NoteOwnership.Kind.NATIVE:dspReady(lane)?NoteOwnership.Kind.DSP008:samples[lane]!=null?NoteOwnership.Kind.PCM:NoteOwnership.Kind.UNAVAILABLE,lane->qa!=null?1:Dsp008Catalog.get(plan.tracks.get(lane).id).voices(),lane->FmxManifest.drum(plan.tracks.get(lane).id));
        core=new CoreTransport(mode,live);
    }
    static void check(int rc){if(rc!=0)throw new IllegalStateException("Felucca · código "+rc);}
    void block(){buffer.clear();check(render(buffer,128));}
    void prepare(int part,Track t){
        req(!Dsp008Catalog.candidate(t.id),"No se puede sustituir DSP por Felucca");
        if(!booted){System.loadLibrary("ns");check(boot());booted=true;}
        if(!nativeOn){
            nativeOn=true;
            check(release());
            // Drain all four parts, including parts unused by the next project.
            for(int i=0;i<180||voices()!=0;i++){
                if(stop)throw new CancellationException();
                req(i<4096,"Persisten voces del proyecto previo");block();
            }
        }
        for(int i=0;;i++){
            if(stop)throw new CancellationException();
            int rc=select(part,t.id>>8,t.id&255);
            if(rc!=-3){check(rc);break;}
            req(i<4096,"Tiempo de liberación agotado");block();
        }
        for(int i=0;ready(part)!=0;i++){req(i<1024&&!stop,"Preset no disponible");block();}
        for(int k=0;k<8;k++)if(t.params[k]!=Track.DEFAULT)check(setE(part,k,t.params[k]));
        for(int k=8;k<16;k++)if(t.params[k]!=Track.DEFAULT)
            req(control(part,k-8,t.params[k])>=0,"Parámetro rechazado · "+fx[k-8]);
    }
    volatile String[][] liveParameterLabels;
    private String[] readParameters(int part){
        String[] labels=new String[16];
        for(int i=0;i<8;i++)labels[i]=parameter(part,i);
        for(int i=0;i<8;i++){int v=control(part,i,-1);if(v>=0)labels[8+i]=((v>>8)&255)+","+(v>>16)+","+(v&255)+","+fx[i];}
        return labels;
    }
    void inspect(Track t){
        String[] labels=new String[16];String failure=null;
        try{
            if(stop)return;
            prepare(0,t);labels=readParameters(0);
        }catch(Throwable e){failure=e.getMessage()==null?e.toString():e.getMessage();}
        finally{
            try{if(nativeOn&&booted)check(release());}
            catch(RuntimeException|LinkageError e){failure="Liberación de consulta Felucca no confirmada";}
            accepting=false;readyForKeys=false;
            String result=failure;String[] returned=labels;
            ui.runOnUiThread(()->ui.parameters(this,result==null?returned:null,result));
        }
    }
    interface ParameterWriter { int write(int part,int param,int value); }
    void applyChanges(){applyChanges(org.mwave.seqtik.nativeprobe.NativeSynth::liveControl);}
    void applyChanges(ParameterWriter writer){
        changes.drain(c->{
            int lane=c.lane(),part=plan.parts[lane];
            Track t=plan.tracks.get(lane);
            if(stop||t.pcm()||!LiveParams.supports(t.id>>8,c.param()))return false;
            if(dspReady(lane)){if(!Dsp008Catalog.valid(t.id,c.param(),c.value())||setDsp(lane,c.param(),c.value())!=c.value())return false;}
            else if(!nativeOn||part<0||writer.write(part,c.param(),c.value())!=c.value())return false;
            t.params[c.param()]=c.value();return true;
        },(c,ok)->ui.runOnUiThread(()->ui.parameterReceipt(this,c,ok)));
    }
    void finish(String msg){ui.runOnUiThread(()->ui.done(this,msg));}
    void loadSample(int i)throws Exception{
        Track t=plan.tracks.get(i);
        if(!t.pcm()||samples[i]!=null)return;
        File file=new File(ui.getFilesDir(),t.file);
        req(file.length()+pcm.pcmBytes<=Sampler.PCM_LIMIT,"PCM supera 32 MiB");
        req(t.file.matches("[a-f0-9]{64}")&&!java.nio.file.Files.isSymbolicLink(file.toPath()),"Referencia WAV inválida");
        byte[] b=read(java.nio.file.Files.newInputStream(file.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS),8<<20);
        wav(b);req(sha(b).equals(t.file),"Ha cambiado la muestra");
        Sampler.Sample decoded=new Sampler.Sample(t.root,b,t.trim);pcm.pcmBytes+=b.length;samples[i]=decoded;
    }
    void play(){
        String result="Fin";
        fmxSession=plan.tracks.stream().anyMatch(t->FmxManifest.fmx(t.id));
        try{
            if(fmxSession){FmxPilot.begin(ui);FmxPilot.transport(ui,"SESSION ENTERED; no measurement yet");}
            if(stop)return;
            req(core.mode()==CoreTransport.Mode.INTERNAL,"Reloj externo: solo control lógico en R11");
            if(qa!=null){
                if(stop)return;
                req(ui.tablet()&&offline==null&&armed<0&&audition==0&&!loop&&!pause,"Ámbito QA no admitido");
                qa.bindOwner(plan);accepting=false;
            }
            if(offline!=null)req(ui.tablet()&&audition<0&&armed<0,"Exportación exclusivamente tablet sin REC");
            List<Edge7> edges;
            if(audition>=0){
                if(Dsp008Catalog.candidate(plan.tracks.get(audition).id)&&qa==null)Dsp008Catalog.requireAudio(ui.tablet());
                edges=List.of();Arrays.fill(plan.parts,-1);Arrays.fill(plan.dspParts,false);
                if(plan.tracks.get(audition).pcm())loadSample(audition);else if(Dsp008Catalog.candidate(plan.tracks.get(audition).id))plan.dspParts[audition]=true;else plan.parts[audition]=0;
            }else{
                edges=plan.playbackTimeline();
                if(plan.dspCount()>0){Dsp008Catalog.requireAudio(ui.tablet());req(offline==null,"Exportación DSP no admitida");}
                // Reserving masked tracks must not consume the native part
                // needed by a historical REC project.
                if(armed>=0&&!plan.tracks.get(armed).pcm()&&!Dsp008Catalog.candidate(plan.tracks.get(armed).id)&&plan.parts[armed]<0&&
                    Arrays.stream(plan.parts).max().orElse(-1)==3)edges=plan.timeline();
                boolean maskedReserve=false,soloed=plan.tracks.stream().anyMatch(t->t.solo);
                for(Edge7 e:edges)if(e.getOwner()>0){
                    Track t=plan.tracks.get(e.getLane());
                    if(t.pcm()&&(t.mute||soloed&&!t.solo))maskedReserve=true;
                }
                try{for(Edge7 e:edges)if(e.getOwner()>0)loadSample(e.getLane());}
                catch(Exception unavailable){
                    if(!maskedReserve)throw unavailable;
                    // A masked sample may be unverifiable or exceed the
                    // aggregate memory limit. Keep the audible project, but
                    // the unprepared sample cannot be activated during PLAY.
                    Arrays.fill(samples,null);pcm.panic();edges=plan.timeline();
                    for(Edge7 e:edges)if(e.getOwner()>0)loadSample(e.getLane());
                }
            }
            if(armed>=0){
                if(Dsp008Catalog.candidate(plan.tracks.get(armed).id))Dsp008Catalog.requireAudio(ui.tablet());
                Track armedTrack=plan.tracks.get(armed);
                req(!armedTrack.mute&&(armedTrack.solo||plan.tracks.stream().noneMatch(a->a.solo)),"Pista REC silenciada");
            }
            if(armed>=0&&!plan.nativeReserved(armed)){
                Track t=plan.tracks.get(armed);
                if(t.pcm())loadSample(armed);
                else if(Dsp008Catalog.candidate(t.id)){req(plan.dspCount()<Dsp008Bus.MAX&&(!FmxManifest.fmx(t.id)||!plan.fmxReserved(t.id)),"Cuota DSP REC");plan.dspParts[armed]=true;}
                else{
                    int free=1+Arrays.stream(plan.parts).max().orElse(-1);
                    req(free<4,"REC necesita una parte nativa libre");plan.parts[armed]=free;
                }
            }
            int[] mandatoryNative=plan.parts.clone();boolean[] mandatoryDsp=plan.dspParts.clone();
            if((audition<0||padAudition)&&offline==null){
                // The selected lane is first in padRoutes, followed by pad
                // assignments. The remaining project lanes are prepared when
                // there is room, so switching to an empty track during LOOP
                // does not require a second, unsafe global select().
                reserveOptionalRoutes(audition<0,i->{try{loadSample(i);}catch(Exception unavailable){samples[i]=null;}});
            }
            if(plan.dspCount()>0){if(qa==null)Dsp008Catalog.requireAudio(ui.tablet());else req(qa.active()&&plan.dspCount()==1&&plan.dspReserved(0),"Ruta QA distinta");req(offline==null,"Exportación DSP no admitida");}
            // Prepare optional native parts first; keep the original score's
            // preparation order last (global effect/preset behavior).
            try{
                for(int i=0;i<plan.tracks.size();i++)if(plan.parts[i]>=0&&mandatoryNative[i]<0)prepare(plan.parts[i],plan.tracks.get(i));
            }catch(RuntimeException|LinkageError ex){
                if(stop)throw ex;
                // No notes dispatched yet. Reset the partial preparation
                // before trying ONLY the known required routes.
                if(nativeOn&&booted)check(release());
                nativeOn=false;System.arraycopy(mandatoryNative,0,plan.parts,0,mandatoryNative.length);
                android.util.Log.w("SeqtikRoute","Partes Felucca opcionales no preparadas",ex);
            }
            for(int i=0;i<plan.tracks.size();i++)if(mandatoryNative[i]>=0)prepare(plan.parts[i],plan.tracks.get(i));
            prepareDspRoutes(mandatoryDsp);
            ArrayList<Sampler.Event> events=new ArrayList<>();
            for(Edge7 e:edges)if(e.getOwner()>0){
                int i=e.getLane();Track t=plan.tracks.get(i);
                loadSample(i);
                events.add(new Sampler.Event(e.getFrame(),e.getOwner(),i,e.getChannel(),e.getNote(),e.getVelocity(),1));
            }
            // apply_preset_to raises panic_req even when the engine stays the same.
            if(nativeOn&&!stop)block();
            if(audition<0&&offline==null&&!stop){
                String[][] metadata=new String[plan.tracks.size()][];
                for(int i=0;i<plan.tracks.size();i++)if(plan.parts[i]>=0){
                    try{metadata[i]=readParameters(plan.parts[i]);}catch(RuntimeException|LinkageError unavailable){android.util.Log.w("SeqtikParameters","Metadatos no disponibles en pista "+i,unavailable);}
                }
                liveParameterLabels=metadata;
            }
            if(!stop){applyMixFields();if(offline!=null){accepting=false;readyForKeys=false;offlineStream(events);}else{stream(events);}}
        }catch(Throwable e){result=e.getMessage()==null?e.toString():e.getMessage();}
        finally{
            try{if(live.panic)live.checkPanic(ownerSink());else core.internalStop(ownerSink());}
            catch(RuntimeException cleanup){result=cleanup.getMessage()==null?"Error de cierre":cleanup.getMessage();}
            try{if(nativeOn&&booted)check(release());}catch(RuntimeException|LinkageError e){result="Liberación Felucca no confirmada";}
            if(dsp!=null){try{dsp.close();}catch(RuntimeException|LinkageError cleanup){result="Liberación DSP no confirmada";}finally{dsp=null;}}
            cancelQa();
            if(inserts!=null){inserts.close();inserts=null;}
            changes.close();accepting=false;readyForKeys=false;
            synchronized(this){Arrays.fill(pendingMix,null);pendingMaster=-1;mixInFlight=false;}
            Arrays.fill(samples,null);pcm.panic();left=right=0;levels=absentLevels();clipped=false;meterFrame=null;
            if(offline!=null){
                try{if("Fin".equals(result)&&wavSealed!=null&&!stop){offline.store.publishWav(offline.name,wavSealed,()->stop);result="WAV local verificado · "+offline.name;}else if("Fin".equals(result))result="Exportación cancelada";}
                catch(Exception e){result="WAV no confirmado: "+e.getMessage();}
                finally{if(wavStage!=null)try{wavStage.close();}catch(IOException e){android.util.Log.w("SeqtikWav","Caché temporal no retirada",e);}}
            }
            if(fmxSession)FmxPilot.transport(ui,"FMX PILOT 002\n"+"result="+result+"\naccepted_frames="+fmxAcceptedSamples/2+"\nunderruns="+(fmxUnderruns<0?"N/D":fmxUnderruns)+"\nFIFO_gaps=N/D (AudioTrack common direct output)\nlast_p99_common_ms="+p99+"\nheadroom_limited_blocks="+dspLimitedBlocks+"\nrejected_dispatch="+(rejectedDispatch+live.rejectedCount())+"\nstop="+stop+"\nFelucca_prepared="+nativeOn+"\nNo acoustic certification\n");
            finish(stop&&"Fin".equals(result)?"Detenido":result);
        }
    }
    // If an OPTIONAL DSP reservation fails before any output or gates,
    // discard optional contexts; retry only the mandatory pin-bound set.
    // Mandatory failures remain fatal. No hot replacement/permission bypass.
    void prepareDspRoutes(boolean[] required){
        boolean optional=false;
        for(int i=0;i<plan.tracks.size();i++)if(plan.dspReserved(i)&&!required[i])optional=true;
        boolean preparingOptional=false;
        try{
            for(int i=0;i<plan.tracks.size();i++)if(required[i])prepareDsp(i,plan.tracks.get(i));
            preparingOptional=true;
            for(int i=0;i<plan.tracks.size();i++)if(plan.dspReserved(i)&&!required[i])prepareDsp(i,plan.tracks.get(i));
        }catch(RuntimeException|LinkageError ex){
            // A failed admission with an entirely optional set, or a failure
            // opening an optional context, cannot spoil a valid core score.
            if(!optional||!preparingOptional||stop||qa!=null)throw ex;
            if(dsp!=null){dsp.close();dsp=null;} // cleanup failures fail closed
            System.arraycopy(required,0,plan.dspParts,0,required.length);
            for(int i=0;i<plan.tracks.size();i++)if(required[i])prepareDsp(i,plan.tracks.get(i));
            android.util.Log.w("SeqtikRoute","Contextos DSP opcionales no preparados",ex);
        }
    }
    private boolean mixMaster(short[] out){
        // QA is a separate one-note normalized-float route, not a legacy
        // four-part contribution. Preserve the Felucca/PCM mixer below.
        if(qa!=null){
            req(!nativeOn&&inserts==null&&dsp!=null&&dsp.isolatedQa()&&dsp.count()==1&&dsp.available(0)&&plan.master==Dsp008Qa.MASTER,"Mezcla QA aislada");
            final float busBound=4f*(Dsp008Qa.VOLUME/100f);
            for(int i=0;i<256;i++){
                float b=dspSample(i);
                req(out[i]==0&&Float.isFinite(b)&&Math.abs(b)<=busBound,"Dominio de mezcla QA inválido");
            }
            int peak=0;float busPeak=0;
            for(int i=0;i<256;i++){
                float b=dspSample(i);
                // With 40% lane and 20% master: |v| <= 10485.761 PCM16.
                out[i]=(short)Math.round(b*32768.0*(Dsp008Qa.MASTER/100.0));
                peak=Math.max(peak,Math.abs((int)out[i]));busPeak=Math.max(busPeak,Math.abs(b));
            }
            qaBlocks++;qaRawPeak=Math.max(qaRawPeak,dsp.rawPeak(0));qaNormalizedPeak=Math.max(qaNormalizedPeak,dsp.peak(0));qaBusPeak=Math.max(qaBusPeak,busPeak);qaPreparedPeak=Math.max(qaPreparedPeak,peak);
            return false;
        }
        boolean clip=false;double masterGain=plan.master/100.0;
        boolean useInsert=inserts!=null&&inserts.active();
        double candidateGain=blockDspHeadroom(out,masterGain,useInsert);
        if(useInsert){for(int i=0;i<256;i++){double sum=combinedSample(out[i],nativeOn?floats.get(i):0,(float)(dspSample(i)*candidateGain));req(Double.isFinite(sum)&&sum>=-32767&&sum<=32767,"Dominio de inserto excedido");effectScratch[i]=(int)Math.round(sum);}inserts.process(effectScratch,128);}
        for(int i=0;i<256;i++){
            double v=useInsert?effectScratch[i]*masterGain:(combinedSample(out[i],nativeOn?floats.get(i):0,(float)(dspSample(i)*candidateGain)))*masterGain;
            req(Double.isFinite(v),"Nivel inválido");
            if(v>32767||v<-32768)clip=true;
            out[i]=(short)Sampler.limit(v);
        }
        return clip;
    }
    void offlineStream(List<Sampler.Event> events)throws Exception{
        req(ui.tablet()&&offline!=null,"Exportación fuera de tablet");
        period=plan.period;OfflinePass pass=new OfflinePass(events,period);
        wavStage=new OfflineWav(ui.getCacheDir().toPath(),pass.frames(),ui.tablet());
        short[] out=new short[256];Live.Sink sink=ownerSink();
        AutomationDispatch automation=plan.automation.isEmpty()?null:new AutomationDispatch(automationRunner());
        core.internalStart();
        pass.run(()->stop,group->live.scoreBlock(group,sink),f->{if(automation!=null)automation.accept(f);},f->{
            live.checkPanic(sink);pcm.render(out,0,128);soundBlocks();mixMaster(out);wavStage.block(out);head=f+128;positionFrame=Math.min(head,period);if((f/128)%128==0)ui.screen.postInvalidate();
        });
        wavSealed=wavStage.seal();
    }
    void stream(List<Sampler.Event> events)throws Exception{
        int mask=AudioFormat.CHANNEL_OUT_STEREO,format=AudioFormat.ENCODING_PCM_16BIT;
        int min=AudioTrack.getMinBufferSize(44100,mask,format);
        req(min>0,"Sin salida estéreo");
        AudioTrack track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
            .setAudioFormat(new AudioFormat.Builder().setEncoding(format).setChannelMask(mask).setSampleRate(44100).build())
            .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(min,4096)).build();
        try{
            req(track.getState()==AudioTrack.STATE_INITIALIZED,"AudioTrack no disponible");
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            short[] out=new short[256];
            long[] times=new long[256],sorted=new long[256];
            long start=System.nanoTime(),base=Debug.threadCpuTimeNanos(),written=0;
            Live.Sink sink=ownerSink();
            long last=0,lastRejected=0,lastRejectAlert=0;
            period=plan.period;
            LiveScore.Snapshot initial=audition<0?revisions.prepare(events,period,plan.usedBars()):null;
            liveBars=plan.usedBars();
            TransportCycle cycle=initial==null?null:new TransportCycle(initial.events(),period);
            if(cycle!=null)cycle.adoptInitial(initial);
            AutomationDispatch automation=cycle!=null&&!plan.automation.isEmpty()?new AutomationDispatch(automationRunner()):null;
            java.util.function.LongConsumer automationBefore=automation!=null?automation:f->{};
            long frame=0,previousHead=0;int count=0;
            double l=0,r=0;boolean clip=false;
            float[] peaks=absentLevels();
            MeterTelemetry.Recorder measured=new MeterTelemetry.Recorder();
            track.play();req(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING,"Audio detenido");core.internalStart();readyForKeys=qa==null;
            while(!stop){
                if(qa!=null){req(qa.active(),"Tiempo QA agotado");if(frame>=Dsp008Qa.FRAME_LIMIT){releaseGates(sink);break;}}
                live.checkPanic(sink);
                if(pause){
                    live.endPreview(sink);activePreview=null;core.internalPause(sink);track.pause();
                    left=right=0;clipped=false;levels=absentLevels();meterFrame=null;
                    measured.clear();dspBudget.reset();Arrays.fill(peaks,-1);l=r=0;clip=false;
                    ui.screen.postInvalidate();while(pause&&!stop)Thread.sleep(20);
                    if(stop)return;
                    track.play();core.internalContinue();
                }
                long time=System.nanoTime();
                applyChanges(); // before dispatch and next 128-frame render, same DSP owner
                boolean mixUpdated=applyMix();
                if(automation!=null&&mixUpdated)automation.runner.refresh();
                if(cycle!=null){
                    var next=liveScore.inbox.getAndSet(null);
                    if(next!=null){cycle.replace(next,e->live.scoreBlock(e,sink));period=next.period();liveBars=next.bars();liveRevision++;}
                }
                boolean rewind=cycle!=null&&takeRewind();
                if(rewind)seekEpoch++;
                if(cycle!=null&&!cycle.beginGroup(loop&&liveBars>0,rewind,e->live.scoreBlock(e,sink),()->{if(rewind){releaseGates(sink);if(dsp!=null)dsp.resetDrum();}else {cycleEpoch++;live.restartScore(sink);}},automationBefore)){
                    accepting=false;readyForKeys=false;releaseGates(sink);break;
                }
                if(cycle!=null)pumpPreview(frame,sink);
                boolean pressed=live.pump(sink);
                if(audition>=0){
                    if(pressed)last=frame;
                    if(frame>=last+(padAudition?264600:88200)){
                        synchronized(this){
                            if(live.incoming.isEmpty()){accepting=false;break;}
                        }
                    }
                }
                pcm.render(out,0,128);
                soundBlocks();
                for(int i=0;i<plan.tracks.size();i++){
                    float v;
                    if(plan.parts[i]>=0){int pk=partPeak(plan.parts[i]);v=pk<0?-1:pk/32768f;}
                    else if(dspReady(i))v=dsp.peak(i);
                    else if(samples[i]!=null)v=pcm.lanePeak[i];
                    else v=-1;
                    peaks[i]=Math.max(peaks[i],v);
                }
                pcm.clearPeaks();
                clip|=mixMaster(out);
                for(int i=0;i<256;i++){double actual=Math.abs((int)out[i]);if(i%2==0)l=Math.max(l,actual);else r=Math.max(r,actual);}
                meter.feed(out,count%32==31);
                long blockNs=System.nanoTime()-time;
                if(dsp!=null&&qa==null)req(dspBudget.block(blockNs),"DSP008 · presupuesto de tiempo agotado; sesión detenida");
                times[count++%256]=blockNs;
                for(int i=0;i<256&&!stop;){
                    if(qa!=null)req(qa.active(),"Tiempo QA agotado");
                    int n=track.write(out,i,256-i,qa==null?AudioTrack.WRITE_BLOCKING:AudioTrack.WRITE_NON_BLOCKING);
                    if(qa!=null&&n==0){Thread.sleep(2);continue;}
                    req(n>0,"Fallo de salida");
                    if(qa!=null){qaSamples+=n;for(int j=i;j<i+n;j++)qaPeak=Math.max(qaPeak,Math.abs((int)out[j]));}
                    if(fmxSession)fmxAcceptedSamples+=n;
                    i+=n;
                }
                written+=128;frame+=128;if(cycle!=null)cycle.blockWritten();
                long raw=Integer.toUnsignedLong(track.getPlaybackHeadPosition());
                positionVersion++;head+=(raw-previousHead)&0xffffffffL;previousHead=raw;
                if(cycle!=null){positionFrame=cycle.position(head);heardEpoch=cycle.heardEpoch;core.internalPosition(position());}positionVersion++;
                if(count%32==0){
                    tick=position();
                    cuts=track.getUnderrunCount();active=nativeOn?voices():0;
                    left=l/32768;right=r/32768;l=r=0;
                    levels=peaks.clone();clipped=clip;
                    long now=SystemClock.elapsedRealtime();
                    meterFrame=measured.capture(now,peaks,left,right,clip);
                    clip=false;
                    long measuredCpu=Debug.threadCpuTimeNanos(),elapsed=System.nanoTime()-start;
                    cpu=base>=0&&measuredCpu>=base&&elapsed>0?100.0*(measuredCpu-base)/elapsed:Double.NaN;
                    int n=Math.min(count,256);System.arraycopy(times,0,sorted,0,n);Arrays.sort(sorted,0,n);
                    p99=sorted[(99*n-1)/100]/1e6;
                    resourcePublish(now,peaks);Arrays.fill(peaks,-1);
                    long rejected=live.rejectedCount()+rejectedDispatch;
                    if(rejected>lastRejected&&qa==null&&now-lastRejectAlert>=1000){lastRejected=rejected;lastRejectAlert=now;long total=rejected;ui.runOnUiThread(()->ui.msg("Límite/intentos rechazados · "+total+" · Recursos"));}
                    ui.screen.postInvalidate();
                }
            }
            long deadline=SystemClock.elapsedRealtime()+3000;
            while(!stop&&head<written){
                req(SystemClock.elapsedRealtime()<deadline,"Salida incompleta");Thread.sleep(5);
                long raw=Integer.toUnsignedLong(track.getPlaybackHeadPosition());
                positionVersion++;head+=(raw-previousHead)&0xffffffffL;previousHead=raw;
                if(cycle!=null){positionFrame=cycle.position(head);heardEpoch=cycle.heardEpoch;core.internalPosition(position());}positionVersion++;
            }
            if(cycle!=null){tick=position();ui.screen.postInvalidate();}
        }finally{try{if(fmxSession)fmxUnderruns=track.getUnderrunCount();if(stop||qa!=null){track.pause();track.flush();}}finally{track.release();}}
    }
}
