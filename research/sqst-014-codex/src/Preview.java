package org.mwave.seqtik.soundlab;

import android.media.*;
import android.content.Context;
import android.os.SystemClock;
import java.util.Arrays;
import java.nio.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

// Single-voice preview. Phase is computed from absolute position, never from WAV rounding.
final class Preview {
    static int frameCount(int frames,int rate){
        req(rate>=32000&&rate<=192000&&frames>0&&frames<=MAX_FRAMES,"Formato de salida inválido");
        return (int)((frames*17L*rate+749999)/750000);
    }
    static int advance(int pos,int n,int total){
        req(n>=0 && n%2==0 && n<=total-pos,"AudioTrack.write rechazado · "+n);
        return pos+n;
    }
    static void volume(int level,boolean muted){
        req(level>0&&!muted,"Multimedia silenciado · ajusta el volumen y repite la escucha");
    }
    static int play(Context context,byte[] wav,Engine.Updates monitor)throws Exception{
        AudioManager manager=context.getSystemService(AudioManager.class);
        volume(manager.getStreamVolume(AudioManager.STREAM_MUSIC),manager.isStreamMute(AudioManager.STREAM_MUSIC));
        verifyHeader(Arrays.copyOf(wav,44),(wav.length-44)/4,wav.length);
        int rate=AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        req(rate>=32000&&rate<=192000,"Frecuencia de salida");
        int channels=AudioFormat.CHANNEL_OUT_STEREO, enc=AudioFormat.ENCODING_PCM_16BIT;
        int buffer=AudioTrack.getMinBufferSize(rate,channels,enc);
        req(buffer>0,"Sin salida estéreo");
        ShortBuffer input=ByteBuffer.wrap(wav,44,wav.length-44).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        int frames=input.limit()/2;
        long den=17L*rate;
        int total=frameCount(frames,rate);
        short[] output=new short[total*2];
        for(int i=0;i<total;i++){
            long phase=Policy.position(i),frac=phase%den;
            int k=(int)(phase/den),next=Math.min(frames-1,k+1);
            for(int c=0;c<2;c++)output[2*i+c]=(short)((input.get(k*2+c)*(den-frac)+input.get(next*2+c)*frac)/den);
        }
        AudioTrack track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
            .setAudioFormat(new AudioFormat.Builder().setEncoding(enc).setChannelMask(channels).setSampleRate(rate).build())
            .setBufferSizeInBytes(Math.max(buffer,16384)).setTransferMode(AudioTrack.MODE_STREAM).build();
        try{
            req(track.getState()==AudioTrack.STATE_INITIALIZED && track.getSampleRate()==rate
                && track.getChannelCount()==2 && track.getAudioFormat()==enc,"AudioTrack sin inicializar o formato incorrecto");
            req(track.setVolume(1f)==AudioTrack.SUCCESS,"Ganancia de salida rechazada");
            int pos=0;
            long deadline=SystemClock.elapsedRealtime()+3000;
            boolean started=false;
            while(pos<output.length){
                int n=track.write(output,pos,output.length-pos,AudioTrack.WRITE_NON_BLOCKING);
                pos=advance(pos,n,output.length);
                if(n==0){
                    req(SystemClock.elapsedRealtime()<deadline,"AudioTrack sin avance");
                    Thread.sleep(5);
                    continue;
                }
                deadline=SystemClock.elapsedRealtime()+3000;
                if(!started){
                    // Prime before play. A short file must not wait for a full hardware buffer.
                    int threshold=track.setStartThresholdInFrames(Math.min(total,pos/2));
                    req(threshold>0&&threshold<=total,"Umbral de salida no admitido");
                    track.play();
                    req(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING,"AudioTrack detenido");
                    started=true;
                    monitor.update("Reproduciendo WAV verificado · "+rate+" Hz · estéreo");
                }
            }
            deadline=SystemClock.elapsedRealtime()+3000+1000L*total/rate;
            int route=-1;
            while(true){
                AudioDeviceInfo device=track.getRoutedDevice();
                if(device!=null&&route!=device.getType()){
                    route=device.getType();
                    monitor.update("Reproduciendo · "+rate+" Hz · ruta Android "+route);
                }
                if(Integer.toUnsignedLong(track.getPlaybackHeadPosition())>=total)break;
                req(track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING && SystemClock.elapsedRealtime()<deadline,
                    "No se completó el cursor de salida · revisa la ruta multimedia");
                Thread.sleep(10);
            }
            req(route>=0,"Sin ruta de audio confirmada");
            volume(manager.getStreamVolume(AudioManager.STREAM_MUSIC),manager.isStreamMute(AudioManager.STREAM_MUSIC));
            return track.getUnderrunCount();
        }finally{track.release();}
    }
}
