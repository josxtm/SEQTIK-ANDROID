package org.mwave.seqtik.soundlab;

import android.media.*;
import android.content.Context;
import android.os.*;
import java.util.*;
import java.util.function.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class StudioOutput {
    record Trigger(Sampler.Event event,Sampler.Sample source){}
    static String play(Context c,Sampler mixer,Trigger[] events,BooleanSupplier stop,Consumer<String> report)throws Exception{
        int rate=mixer.rate,mask=AudioFormat.CHANNEL_OUT_STEREO,pcm=AudioFormat.ENCODING_PCM_16BIT;
        int buffer=AudioTrack.getMinBufferSize(rate,mask,pcm);
        req(buffer>0&&events.length>0,"Sin salida estéreo o eventos");
        AudioManager m=c.getSystemService(AudioManager.class);
        Preview.volume(m.getStreamVolume(AudioManager.STREAM_MUSIC),m.isStreamMute(AudioManager.STREAM_MUSIC));
        AudioTrack track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
            .setAudioFormat(new AudioFormat.Builder().setEncoding(pcm).setChannelMask(mask).setSampleRate(rate).build())
            .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(buffer,4096)).build();
        try{
            req(track.getState()==AudioTrack.STATE_INITIALIZED&&track.getSampleRate()==rate,"AudioTrack no disponible");
            short[] block=new short[Sampler.BLOCK*2];
            long total=events[events.length-1].event.frame()+mixer.tail+1;
            int cursor=0;long frame=0,latency=-1,last=0;
            long cpu=Debug.threadCpuTimeNanos(),start=SystemClock.elapsedRealtimeNanos();
            long deadline=SystemClock.elapsedRealtime()+3000;
            track.setStartThresholdInFrames((int)Math.min(total,Sampler.BLOCK));
            while(frame<total){
                if(stop.getAsBoolean())return "Detenido";
                int n=(int)Math.min(Sampler.BLOCK,total-frame),from=0;
                while(cursor<events.length&&events[cursor].event.frame()<frame+n){
                    Trigger t=events[cursor++];
                    int pos=(int)(t.event.frame()-frame);
                    mixer.render(block,from,pos);mixer.event(t.event,t.source);from=pos;
                }
                mixer.render(block,from,n);
                for(int pos=0;pos<2*n;){
                    if(stop.getAsBoolean())return "Detenido";
                    int count=track.write(block,pos,2*n-pos,AudioTrack.WRITE_NON_BLOCKING);
                    pos=Preview.advance(pos,count,2*n);
                    if(count==0){
                        req(SystemClock.elapsedRealtime()<deadline,"Sin avance de audio");
                        Thread.sleep(1);
                    }else deadline=SystemClock.elapsedRealtime()+3000;
                    if(latency<0&&track.getPlaybackHeadPosition()!=0)latency=SystemClock.elapsedRealtimeNanos()-start;
                }
                if(frame==0){track.play();req(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING,"Fallo de reproducción");}
                frame+=n;
                if(frame-last>=rate){last=frame;report.accept("Reproduciendo · "+frame/rate+" s / "+((total+rate-1)/rate)+" s");}
            }
            while(Integer.toUnsignedLong(track.getPlaybackHeadPosition())<total){
                if(stop.getAsBoolean())return "Detenido";
                req(SystemClock.elapsedRealtime()<deadline,"Salida incompleta");Thread.sleep(2);
            }
            req(track.getRoutedDevice()!=null,"Sin ruta de audio");
            return String.format(Locale.ROOT,"Fin · primer avance %s · CPU hilo %.1f %% · PCM %.2f MiB · cortes %d · robos %d · límite %d frames",
                latency<0?"s/d":latency/1000000+" ms",100.0*(Debug.threadCpuTimeNanos()-cpu)/(SystemClock.elapsedRealtimeNanos()-start),
                mixer.pcmBytes/1048576.0,track.getUnderrunCount(),mixer.steals,mixer.limited);
        }finally{track.release();mixer.panic();}
    }
}
