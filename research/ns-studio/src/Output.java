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
    final Spectrum meter=new Spectrum();
    volatile long head;
    volatile long period;
    int position(){
        long frame=loop&&period>0?head%period:head;
        return (int)(frame*plan.bpm*960/(60*44100L));
    }
    final Plan plan;
    final ByteBuffer buffer=ByteBuffer.allocateDirect(1024).order(ByteOrder.nativeOrder());
    final FloatBuffer floats=buffer.asFloatBuffer();
    volatile boolean stop,pause,loop;
    volatile int tick,cuts,active;
    volatile double cpu,left,right,p99;
    final Sampler pcm=new Sampler(44100,.42f);
    final Sampler.Sample[] samples=new Sampler.Sample[16];
    boolean nativeOn;
    Output(Studio ui,Plan p){this.ui=ui;plan=p;}
    static void check(int rc){if(rc!=0)throw new IllegalStateException("Felucca · código "+rc);}
    void block(){buffer.clear();check(render(buffer,128));}
    void prepare(int part,Track t){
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
    }
    void inspect(Track t){
        try{
            prepare(0,t);
            String[] labels=new String[8];
            for(int i=0;i<8;i++)labels[i]=parameter(0,i);
            ui.runOnUiThread(()->ui.parameters(this,labels));
        }catch(Throwable e){finish(e.toString());}
        finally{if(nativeOn&&booted)release();}
    }
    void finish(String msg){ui.runOnUiThread(()->ui.done(this,msg));}
    void play(){
        String result="Fin";
        try{
            List<Edge7> edges=plan.timeline();
            for(int i=0;i<plan.tracks.size();i++)if(plan.parts[i]>=0)prepare(plan.parts[i],plan.tracks.get(i));
            ArrayList<Sampler.Event> events=new ArrayList<>();
            for(Edge7 e:edges)if(e.getOwner()>0){
                int i=e.getLane();Track t=plan.tracks.get(i);
                if(t.pcm()&&samples[i]==null){
                    File file=new File(ui.getFilesDir(),t.file);
                    req(file.length()+pcm.pcmBytes<=Sampler.PCM_LIMIT,"PCM supera 32 MiB");
                    byte[] b=read(new FileInputStream(file),8<<20);
                    wav(b);req(sha(b).equals(t.file),"Ha cambiado la muestra");
                    pcm.pcmBytes+=b.length;samples[i]=new Sampler.Sample(t.root,b);
                }
                events.add(new Sampler.Event(e.getFrame(),e.getOwner(),i,e.getChannel(),e.getNote(),e.getVelocity(),1));
            }
            stream(events);
        }catch(Throwable e){result=e.getMessage()==null?e.toString():e.getMessage();}
        finally{
            if(nativeOn&&booted)release();
            Arrays.fill(samples,null);pcm.panic();finish(stop?"Detenido":result);
        }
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
            long last=events.get(events.size()-1).frame();
            period=plan.period;
            long frame=0;int cursor=0,count=0;
            double l=0,r=0;
            track.play();req(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING,"Audio detenido");
            while(!stop){
                if(pause){
                    track.pause();while(pause&&!stop)Thread.sleep(20);
                    if(stop)return;
                    track.play();
                }
                long time=System.nanoTime();
                while(cursor<events.size()&&events.get(cursor).frame()==frame){
                    Sampler.Event e=events.get(cursor++);
                    int p=plan.parts[e.lane()];
                    if(p<0)pcm.event(e,samples[e.lane()]);
                    else check(e.velocity()==0?noteOff(p,e.pitch()):noteOn(p,e.pitch(),e.velocity()));
                }
                if(loop&&frame>=period){
                    frame=0;cursor=0;continue;
                }
                if(frame>=last+88200&&!loop)break;
                pcm.render(out,0,128);
                if(nativeOn)block();
                for(int i=0;i<256;i++){
                    double v=out[i]+(nativeOn?floats.get(i)*16384:0);
                    req(Double.isFinite(v),"Nivel inválido");
                    out[i]=(short)Sampler.limit(v);
                    if(i%2==0)l=Math.max(l,Math.abs(v));else r=Math.max(r,Math.abs(v));
                }
                meter.feed(out,count%32==31);
                times[count++%256]=System.nanoTime()-time;
                for(int i=0;i<256&&!stop;){
                    int n=track.write(out,i,256-i,AudioTrack.WRITE_BLOCKING);
                    req(n>0,"Fallo de salida");i+=n;
                }
                written+=128;frame+=128;
                if(count%4==0)head=Integer.toUnsignedLong(track.getPlaybackHeadPosition());
                if(count%32==0){
                    tick=position();
                    cuts=track.getUnderrunCount();active=nativeOn?voices():0;
                    left=l/32768;right=r/32768;l=r=0;
                    cpu=100.0*(Debug.threadCpuTimeNanos()-base)/(System.nanoTime()-start);
                    int n=Math.min(count,256);System.arraycopy(times,0,sorted,0,n);Arrays.sort(sorted,0,n);
                    p99=sorted[(99*n-1)/100]/1e6;
                    ui.screen.postInvalidate();
                }
            }
            long deadline=SystemClock.elapsedRealtime()+3000;
            while(!stop&&Integer.toUnsignedLong(track.getPlaybackHeadPosition())<written){
                req(SystemClock.elapsedRealtime()<deadline,"Salida incompleta");Thread.sleep(5);
            }
        }finally{try{if(stop){track.pause();track.flush();}}finally{track.release();}}
    }
}
