// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.nativeprobe;
import android.media.*;
import android.os.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** One interpreter-free Felucca context. All native calls on one persistent owner. */
final class Bus implements Runnable {
    static final ExecutorService owner=Executors.newSingleThreadExecutor();
    static boolean loaded,terminal;
    static final int N=128, RATE=44100;
    record Command(int note,int value,long time){}
    final ArrayBlockingQueue<Command> queue=new ArrayBlockingQueue<>(128);
    final AtomicBoolean panic=new AtomicBoolean();
    final Pilot ui;
    final ByteBuffer buffer=ByteBuffer.allocateDirect(N*8).order(ByteOrder.nativeOrder());
    private final FloatBuffer floats=buffer.asFloatBuffer();
    volatile boolean stop,ready,validate,refresh;
    private int testFrame=-1,testNote,testVelocity;
    private float testPeak;
    private boolean sawVoice;
    private volatile long pss;
    private void validation(){
        if(validate){
            validate=false;ready=false;queue.clear();check(NativeSynth.release());
            testFrame=0;testPeak=0;sawVoice=false;
            testNote=(selected>>8)==10?36:60;testVelocity=ui.vel;
            message("Validación local · esperando reposo");
        }
        if(testFrame<0)return;
        if(testFrame==RATE/N/2){
            if(NativeSynth.voices()!=0){
                message("Quedan voces activas · vuelve a validar tras la cola");
                testFrame=-1;return;
            }
            check(NativeSynth.noteOn(0,testNote,testVelocity));
            message("Note On · N"+testNote+" V"+testVelocity);
        }
        if(testFrame==RATE/N){
            check(NativeSynth.noteOff(0,testNote));message("Note Off · comprobando liberación");
        }
        if(testFrame>=RATE/N+RATE/N/2&&(NativeSynth.voices()==0||testFrame>=RATE/N*8)){
            message("Prueba local · "+(sawVoice?"voz detectada":"sin voz detectada")+
                (testPeak>0.0001f?" · señal":" · sin señal")+(NativeSynth.voices()==0?" · liberada":" · cola activa"));
            testFrame=-1;return;
        }
        testFrame++;
    }
    private volatile int wanted;
    private int selected=-1,waiting=-1,waited;
    private long frames,lastTouch=-1,started,cpu,blocks,lastReport;
    private double delay=-1;
    private float peak;
    private final long[] times=new long[256],sorted=new long[256];
    private int failures;
    Bus(Pilot ui,int id){this.ui=ui;wanted=id;}
    void select(int id){validate=false;ready=false;wanted=id;refresh=true;silence();}
    void silence(){panic.set(true);}
    void send(int note,int value){
        if(!ready||stop||refresh)return;
        if(!queue.offer(new Command(note,value,System.nanoTime()))){
            silence();message("Cola llena · notas liberadas");
        }
    }
    void message(String s){ui.runOnUiThread(()->{if(ui.bus==this)ui.status.setText(s);});}
    static void check(int code){if(code!=0)throw new IllegalStateException("Felucca · código "+code);}
    void updateParams(int id){
        String[] params=new String[8];
        for(int i=0;i<8;i++)params[i]=NativeSynth.parameter(0,i);
        ui.runOnUiThread(()->{if(ui.bus==this&&wanted==id)ui.setParams(params);});
    }
    void commands(){
        if(panic.getAndSet(false)){queue.clear();testFrame=-1;check(NativeSynth.release());}
        // Count control blocks, never wall time, for the local note exercise.
        if(validate||testFrame>=0){validation();if(testFrame>=0)return;}
        if(refresh){refresh=false;selected=-1;waiting=-1;waited=0;}
        int id=wanted;
        if(id!=selected){
            ready=false;
            if(waiting!=id){
                int rc=NativeSynth.select(0,id>>8,id&255);
                if(rc==-3){
                    if(++waited>4096)throw new IllegalStateException("Tiempo agotado al liberar voces");
                    return;
                }
                check(rc);selected=-1;waiting=id;
            }
            if(NativeSynth.ready(0)!=0){
                if(++waited>4096)throw new IllegalStateException("El preset no quedó listo");
                return;
            }
            selected=id;waiting=-1;waited=0;
            updateParams(id);
            ready=wanted==id;message("Listo · pista 1 · 44 100 Hz · estéreo");
        }else ready=true;
        for(int i=0;i<32;i++){
            Command c=queue.poll();if(c==null)break;
            if(c.note<0){
                int result=NativeSynth.setE(0,-1-c.note,c.value);
                message(result==0?"Parámetro aplicado":"Cambio rechazado · espera el final de la voz o elige otro valor");
                updateParams(id);
            }else if(c.value==0){
                NativeSynth.noteOff(0,c.note);
            }else{
                int rc=NativeSynth.noteOn(0,c.note,c.value);
                if(rc==0)lastTouch=c.time;
                else {failures++;message("Nota rechazada · límite de voces o pitch repetido");}
            }
        }
    }
    void report(AudioTrack track,long now){
        int count=(int)Math.min(blocks,256);
        System.arraycopy(times,0,sorted,0,count);Arrays.sort(sorted,0,count);
        long p99=sorted[(count*99-1)/100];
        long rss=pss;
        String line=String.format(Locale.ROOT,
            "%d / 8 voces    ·    CPU hilo %.1f %%    ·    PSS %.1f MiB    ·    DSP p99 %.2f ms\n"+
            "Toque → cola %s    ·    Underruns %d    ·    Pico %.3f    ·    Rechazos %d",
            NativeSynth.voices(),100.0*(Debug.threadCpuTimeNanos()-cpu)/(now-started),rss/1024.0,p99/1e6,
            delay<0?"—":String.format(Locale.ROOT,"%.1f ms",delay),track.getUnderrunCount(),peak,failures);
        peak=0;lastReport=now;
        ui.runOnUiThread(()->{if(ui.bus==this){ui.metrics.setText(line);pss=Debug.getPss();}});
    }
    @Override public void run(){
        AudioTrack track=null;
        try{
            if(terminal)throw new IllegalStateException("Reinicia el proceso del piloto");
            if(stop)return;
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            if(!loaded){
                System.loadLibrary("ns");check(NativeSynth.boot());loaded=true;
            }
            int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_FLOAT);
            if(min<=0)throw new IllegalStateException("Formato F32 44100 no disponible");
            track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes(Math.max(min,N*8*4))
                .setTransferMode(AudioTrack.MODE_STREAM).build();
            if(track.getState()!=AudioTrack.STATE_INITIALIZED||track.setVolume(0.55f)!=AudioTrack.SUCCESS)
                throw new IllegalStateException("AudioTrack no disponible");
            check(NativeSynth.release());
            // Drain boot splash and any previous release without replaying stale output.
            for(int i=0;i<180&&!stop;i++){buffer.clear();check(NativeSynth.render(buffer,N));}
            if(stop)return;
            track.play();started=lastReport=System.nanoTime();cpu=Debug.threadCpuTimeNanos();
            while(!stop){
                commands();
                buffer.clear();
                long t=System.nanoTime();
                check(NativeSynth.render(buffer,N));
                times[(int)(blocks++%256)]=System.nanoTime()-t;
                for(int i=0;i<N*2;i++){
                    float a=Math.abs(floats.get(i));
                    if(!Float.isFinite(a)||a>1.001f)throw new IllegalStateException("Nivel inválido · salida detenida");
                    peak=Math.max(peak,a);
                    if(testFrame>RATE/N/2&&testFrame<=RATE/N)testPeak=Math.max(testPeak,a);
                }
                if(testFrame>RATE/N/2&&testFrame<=RATE/N&&NativeSynth.voices()>0)sawVoice=true;
                if(lastTouch>=0){
                    long pending=Math.max(0,frames-Integer.toUnsignedLong(track.getPlaybackHeadPosition()));
                    delay=(System.nanoTime()-lastTouch)/1e6+1000.0*pending/RATE;lastTouch=-1;
                }
                while(buffer.hasRemaining()&&!stop){
                    int n=track.write(buffer,buffer.remaining(),AudioTrack.WRITE_BLOCKING);
                    if(n<=0)throw new IllegalStateException("AudioTrack · escritura "+n);
                }
                frames+=N;
                long now=System.nanoTime();
                if(now-lastReport>=500000000L)report(track,now);
            }
        }catch(Throwable e){
            terminal=true;
            if(loaded)NativeSynth.close();
            message("Detenido · "+e.getMessage());
        }finally{
            ready=false;
            if(loaded&&!terminal)NativeSynth.release();
            if(track!=null)track.release();
            ui.runOnUiThread(()->{if(ui.bus==this)ui.stopped();});
        }
    }
}
