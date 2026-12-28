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
    final Live live=new Live();
    final LiveParams changes=new LiveParams();
    int audition=-1,armed=-1;
    volatile boolean accepting=true,readyForKeys;
    final String[] fx={"Ataque","Decay","Sustain","Release","Drive","Chorus","Delay","Reverb"};
    void dispatch(Sampler.Event e){
        int p=plan.parts[e.lane()];
        if(p<0)pcm.event(e,samples[e.lane()]);
        else check(e.velocity()==0?noteOff(p,e.pitch()):noteOn(p,e.pitch(),e.velocity()));
    }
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
        for(int k=8;k<16;k++)if(t.params[k]!=Track.DEFAULT)
            req(control(part,k-8,t.params[k])>=0,"Parámetro rechazado · "+fx[k-8]);
    }
    void inspect(Track t){
        try{
            prepare(0,t);
            String[] labels=new String[16];
            for(int i=0;i<8;i++)labels[i]=parameter(0,i);
            for(int i=0;i<8;i++){
                int v=control(0,i,-1);
                if(v>=0)labels[8+i]=((v>>8)&255)+","+(v>>16)+","+(v&255)+","+fx[i];
            }
            ui.runOnUiThread(()->ui.parameters(this,labels));
        }catch(Throwable e){finish(e.toString());}
        finally{if(nativeOn&&booted)release();}
    }
    interface ParameterWriter { int write(int part,int param,int value); }
    void applyChanges(){applyChanges(org.mwave.seqtik.nativeprobe.NativeSynth::liveControl);}
    void applyChanges(ParameterWriter writer){
        changes.drain(c->{
            int lane=c.lane(),part=plan.parts[lane];
            Track t=plan.tracks.get(lane);
            if(stop||!nativeOn||part<0||t.pcm()||!LiveParams.supports(t.id>>8,c.param()))return false;
            if(writer.write(part,c.param(),c.value())!=c.value())return false;
            t.params[c.param()]=c.value();return true;
        },(c,ok)->ui.runOnUiThread(()->ui.parameterReceipt(this,c,ok)));
    }
    void finish(String msg){ui.runOnUiThread(()->ui.done(this,msg));}
    void loadSample(int i)throws Exception{
        Track t=plan.tracks.get(i);
        if(!t.pcm()||samples[i]!=null)return;
        File file=new File(ui.getFilesDir(),t.file);
        req(file.length()+pcm.pcmBytes<=Sampler.PCM_LIMIT,"PCM supera 32 MiB");
        byte[] b=read(new FileInputStream(file),8<<20);
        wav(b);req(sha(b).equals(t.file),"Ha cambiado la muestra");
        pcm.pcmBytes+=b.length;samples[i]=new Sampler.Sample(t.root,b);
    }
    void play(){
        String result="Fin";
        try{
            List<Edge7> edges;
            if(audition>=0){
                edges=List.of();Arrays.fill(plan.parts,-1);
                if(plan.tracks.get(audition).pcm())loadSample(audition);else plan.parts[audition]=0;
            }else edges=plan.timeline();
            if(armed>=0&&plan.parts[armed]<0){
                Track t=plan.tracks.get(armed);
                req(!t.mute&&(t.solo||plan.tracks.stream().noneMatch(a->a.solo)),"Pista REC silenciada");
                if(t.pcm())loadSample(armed);
                else{
                    int free=1+Arrays.stream(plan.parts).max().orElse(-1);
                    req(free<4,"REC necesita una parte nativa libre");plan.parts[armed]=free;
                }
            }
            for(int i=0;i<plan.tracks.size();i++)if(plan.parts[i]>=0)prepare(plan.parts[i],plan.tracks.get(i));
            ArrayList<Sampler.Event> events=new ArrayList<>();
            for(Edge7 e:edges)if(e.getOwner()>0){
                int i=e.getLane();Track t=plan.tracks.get(i);
                loadSample(i);
                events.add(new Sampler.Event(e.getFrame(),e.getOwner(),i,e.getChannel(),e.getNote(),e.getVelocity(),1));
            }
            // apply_preset_to raises panic_req even when the engine stays the same.
            if(nativeOn&&!stop)block();
            if(!stop){readyForKeys=true;stream(events);}
        }catch(Throwable e){result=e.getMessage()==null?e.toString():e.getMessage();}
        finally{
            if(nativeOn&&booted)release();
            changes.close();accepting=false;readyForKeys=false;Arrays.fill(samples,null);pcm.panic();finish(stop?"Detenido":result);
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
            Live.Sink sink=this::dispatch;
            long last=events.isEmpty()?0:events.get(events.size()-1).frame();
            period=plan.period;
            long frame=0;int cursor=0,count=0;
            double l=0,r=0;
            track.play();req(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING,"Audio detenido");
            while(!stop){
                if(pause){
                    live.flush(sink);track.pause();while(pause&&!stop)Thread.sleep(20);
                    if(stop)return;
                    track.play();
                }
                long time=System.nanoTime();
                applyChanges(); // before dispatch and next 128-frame render, same DSP owner
                while(cursor<events.size()&&events.get(cursor).frame()==frame){
                    Sampler.Event e=events.get(cursor++);
                    live.route(e,sink);
                }
                if(loop&&frame>=period){
                    frame=0;cursor=0;continue;
                }
                boolean pressed=live.pump(sink);
                if(audition>=0){
                    if(pressed)last=frame;
                    if(frame>=last+88200){
                        synchronized(this){
                            if(live.incoming.isEmpty()){accepting=false;break;}
                        }
                    }
                }else if(frame>=last+88200&&!loop)break;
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
