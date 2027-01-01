// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** One context per DAW track, one Output.owner, 128 frames, no separate
 * AudioTrack. Backend is injectable ONLY for control/numeric tests. */
final class Dsp008Bus implements AutoCloseable {
    interface Backend {
        long open(int key); int command(long h,int key,int op,int a,int b);
        int renderMono(long h,int key,ByteBuffer target,int frames);
        default void closeSession(){}
    }
    static final int SET=1,ON=2,OFF=3,RELEASE=4,CLOSE=5,FRAMES=128,MAX=4;
    final Thread owner=Thread.currentThread();
    private final Backend backend;
    private final boolean qaMode;
    private Studio pilotUi;
    private static final class Lane {
        long handle; FmxPilot.Session fmx; final Dsp008Catalog.Engine engine;
        final ByteBuffer bytes;
        final FloatBuffer mono;
        int volume=100,pan;boolean mute;
        float peak,rawPeak,normalizedPeak;
        Lane(Dsp008Catalog.Engine engine,boolean qa){this.engine=engine;bytes=ByteBuffer.allocateDirect((FRAMES+1)*4).order(ByteOrder.nativeOrder());mono=bytes.asFloatBuffer();}
    }
    private final Lane[] lanes=new Lane[CoreLimits.TRACKS];
    final float[] stereo=new float[FRAMES*2]; // one scratch bus, not audio output
    private boolean closed,fault;
    Dsp008Bus(Backend backend){this(backend,false);}
    Dsp008Bus(Backend backend,boolean qaMode){this.backend=Objects.requireNonNull(backend);this.qaMode=qaMode;}
    boolean isolatedQa(){return qaMode;}
    static float musicScale(int voices){req(voices>=1&&voices<=8,"Cuota DSP");return (float)(1.0/Math.sqrt(voices));}
    private static float rawScale(int key){return switch(key){case 2->1;case 5->32768;case 3->48000;case 4->96000;default->throw new IllegalArgumentException("Clave DSP QA");};}
    static Dsp008Bus production(Studio ui,Plan plan){
        Dsp008MusicPermit permit=Dsp008MusicPermit.installed(ui,plan);
        Dsp008Bus bus=new Dsp008Bus(new Backend(){
            public long open(int key){return openMusicNative(key,permit);}
            public void closeSession(){permit.close();}
            public int command(long h,int k,int op,int a,int b){return commandNative(h,k,op,a,b);}
            public int renderMono(long h,int k,ByteBuffer t,int f){return renderNative(h,k,t,f);}
        });bus.pilotUi=ui;return bus;
    }
    /** QA path: only one owner-consumed permit, already loaded by exact SHA
     * diagnostic. Music uses a separate owner-bound permit. */
    static Dsp008Bus qa(Dsp008Qa.Permit permit){
        req(permit!=null&&permit.active(),"Permiso QA no activo");
        return new Dsp008Bus(new Backend(){
            public long open(int key){return openQaNative(key,permit);}
            public int command(long h,int key,int op,int a,int b){
                if(op!=OFF&&op!=RELEASE&&op!=CLOSE&&(!permit.active()||permit.engine.key()!=key))return -7;
                return commandNative(h,key,op,a,b);
            }
            public int renderMono(long h,int key,ByteBuffer t,int f){
                if(!permit.active()||permit.engine.key()!=key)return -7;
                return renderNative(h,key,t,f);
            }
        },true);
    }
    /** Diagnostic entry is only used after byte verification by Dsp008Admission.
     * Uncredentialed JNI returns SEALED for all providers; never render or grant a permit. */
    static int[] probeSealed(java.nio.file.Path exactLibrary){
        // Uncredentialed open remains sealed even in the musical build.
        System.load(exactLibrary.toString());
        int[] codes=new int[Dsp008Catalog.ENGINES.size()];
        for(int i=0;i<codes.length;i++){
            int key=Dsp008Catalog.ENGINES.get(i).key();
            long h=openNative(key);
            if(h>0){
                try{commandNative(h,key,RELEASE,0,0);}finally{commandNative(h,key,CLOSE,0,0);}
                throw new IllegalStateException("Gate abierto inesperadamente; contexto cerrado");
            }
            codes[i]=(int)h;
        }
        return codes;
    }
    private static native long openNative(int key);
    private static native long openMusicNative(int key,Dsp008MusicPermit permit);
    private static native long openQaNative(int key,Dsp008Qa.Permit permit);
    private static native int commandNative(long h,int key,int op,int a,int b);
    private static native int renderNative(long h,int key,ByteBuffer dest,int frames);
    private void owned(){req(Thread.currentThread()==owner,"Owner DSP incorrecto");}
    boolean available(int lane){return lane>=0&&lane<lanes.length&&lanes[lane]!=null&&!closed&&!fault;}
    int count(){int n=0;for(Lane l:lanes)if(l!=null)n++;return n;}
    private Lane lane(int i){owned();req(available(i),"Ruta DSP no preparada");return lanes[i];}
    void prepare(int lane,Plan.Track t){
        owned();req(!closed&&!fault&&lane>=0&&lane<lanes.length&&lanes[lane]==null&&count()<(qaMode?1:MAX)&&(!qaMode||lane==0),"Cuota/contexto DSP");
        Dsp008Catalog.validateTrack(t.id,t.file,t.params);var e=Dsp008Catalog.get(t.id);req(e!=null,"ID DSP desconocido");
        Lane l=new Lane(e,qaMode); // allocate all buffers before native resource acquisition
        long h;if(FmxManifest.fmx(e.id())){req(!qaMode&&pilotUi!=null,"FMX: contexto no admitido");for(Lane prior:lanes)req(prior==null||!FmxManifest.sameMotor(prior.engine.id(),e.id()),"FMX: solo un contexto por motor");try{l.fmx=FmxPilot.start(pilotUi,e.key(),lane);}catch(Exception ex){throw new IllegalStateException(ex.getMessage(),ex);}h=l.fmx.handle;}else h=backend.open(e.key());req(h>0,"DSP no admitido o no iniciado");l.handle=h;lanes[lane]=l;
        try{for(int p=0;p<t.params.length;p++)if(FmxManifest.drum(t.id)||t.params[p]!=Plan.Track.DEFAULT)set(lane,p,t.params[p]);if(FmxManifest.drum(t.id))command(l,6,0,0);}
        catch(RuntimeException failure){fault=true;try{close();}catch(RuntimeException cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    private void command(Lane l,int op,int a,int b){
        try{if(FmxManifest.fmx(l.engine.id())){req(l.fmx!=null,"FMX no preparado");if(op==CLOSE){try{l.fmx.close();}finally{l.fmx=null;}}else l.fmx.command(op,a,b);return;}if(backend.command(l.handle,l.engine.key(),op,a,b)!=0){fault=true;throw new IllegalStateException("Control DSP rechazado");}}
        catch(LinkageError e){fault=true;throw new IllegalStateException("Enlace DSP perdido",e);}
    }
    void set(int i,int p,int v){Lane l=lane(i);req(Dsp008Catalog.valid(l.engine.id(),p,v),"Parámetro DSP no válido");command(l,SET,p,v);}
    void event(int i,int pitch,int velocity){Lane l=lane(i);req(pitch>=1&&pitch<=127&&velocity>=0&&velocity<=127&&FmxManifest.note(l.engine.id(),pitch),"Nota DSP inválida");command(l,velocity==0?OFF:ON,pitch,velocity);}
    void mix(int i,int volume,int pan,boolean mute){Lane l=lane(i);req(Plan.mixRange(volume,pan)&&(!qaMode||(volume==Dsp008Qa.VOLUME&&pan==0&&!mute)),"Mezcla DSP inválida");l.volume=volume;l.pan=pan;l.mute=mute;}
    float peak(int i){return available(i)?lanes[i].peak:-1;}
    float rawPeak(int i){req(qaMode&&available(i),"Sin medición QA");return lanes[i].rawPeak;}
    void block(){
        owned();req(!closed&&!fault,"Bus DSP cerrado");Arrays.fill(stereo,0);
        try{
            for(Lane l:lanes)if(l!=null){
                l.bytes.clear();l.peak=0;l.rawPeak=0;l.normalizedPeak=0;
                if(FmxManifest.fmx(l.engine.id())){
                    req(l.fmx!=null,"FMX ausente");l.fmx.block();
                    float gain=l.mute?0:l.volume/100f;
                    float left=gain*(l.pan>0?1-l.pan/63f:1),right=gain*(l.pan<0?1+l.pan/64f:1);
                    for(int f=0;f<FRAMES;f++){
                        float a=l.fmx.floats.get(2*f),b=l.fmx.floats.get(2*f+1);
                        req(Float.isFinite(a)&&Float.isFinite(b)&&Math.abs(a)<=8&&Math.abs(b)<=8,"FMX dominio inválido");
                        stereo[2*f]+=a*left;stereo[2*f+1]+=b*right;
                        l.peak=Math.max(l.peak,0.5f*Math.max(Math.abs(a*left),Math.abs(b*right)));
                    }continue;
                }
                if(qaMode)req(l.volume==Dsp008Qa.VOLUME&&l.pan==0&&!l.mute,"Ganancia QA distinta");l.mono.put(FRAMES,Float.NaN);
                req(backend.renderMono(l.handle,l.engine.key(),l.bytes,FRAMES)==0,"Render DSP rechazado");
                float g=l.mute?0:l.volume/100f;
                if(!qaMode)g*=musicScale(l.engine.voices());
                float left=g*(l.pan>0?1-l.pan/63f:1),right=g*(l.pan<0?1+l.pan/64f:1);
                for(int f=0;f<FRAMES;f++){
                    float v=l.mono.get(f);req(Float.isFinite(v)&&Math.abs(v)<=(qaMode?4f:4f*l.engine.voices()),"Dominio DSP inválido");
                    l.normalizedPeak=Math.max(l.normalizedPeak,Math.abs(v));
                    l.peak=Math.max(l.peak,Math.abs(v)*(qaMode?1f:0.5f*musicScale(l.engine.voices())));
                    stereo[2*f]+=v*left;stereo[2*f+1]+=v*right;
                }
                {
                    l.rawPeak=l.mono.get(FRAMES);
                    float normalized=l.rawPeak/rawScale(l.engine.key());
                    req(Float.isFinite(l.rawPeak)&&l.rawPeak>=0&&normalized<=(qaMode?4f:4f*l.engine.voices())&&Math.abs(normalized-l.normalizedPeak)<=1e-5f,"Telemetría DSP QA incoherente");
                }
            }
        }catch(LinkageError e){Arrays.fill(stereo,0);fault=true;throw new IllegalStateException("Enlace DSP perdido",e);}
        catch(RuntimeException e){Arrays.fill(stereo,0);fault=true;throw e;}
    }
    void resetDrum(){owned();for(Lane l:lanes)if(l!=null&&FmxManifest.drum(l.engine.id()))command(l,RELEASE,0,0);}
    void release(){
        owned();RuntimeException error=null;
        for(Lane l:lanes)if(l!=null)try{command(l,RELEASE,0,0);}catch(RuntimeException e){if(error==null)error=e;else error.addSuppressed(e);}
        if(error!=null)throw error;
    }
    @Override public void close(){
        owned();if(closed)return;closed=true;Arrays.fill(stereo,0);RuntimeException error=null;
        for(int i=0;i<lanes.length;i++){Lane l=lanes[i];lanes[i]=null;if(l==null)continue;
            for(int op:new int[]{RELEASE,CLOSE})try{command(l,op,0,0);}catch(RuntimeException e){if(error==null)error=e;else error.addSuppressed(e);}
        }backend.closeSession();if(error!=null)throw error;
    }
}
