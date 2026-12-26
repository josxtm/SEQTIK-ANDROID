package org.mwave.seqtik.soundlab;

import android.media.*;
import java.nio.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

// Single-voice preview. Phase is computed from absolute position, never from WAV rounding.
final class Preview {
    static void play(byte[] wav)throws Exception{
        int rate=AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        req(rate>=32000&&rate<=192000,"Frecuencia de salida");
        int channels=AudioFormat.CHANNEL_OUT_STEREO, enc=AudioFormat.ENCODING_PCM_16BIT;
        int buffer=AudioTrack.getMinBufferSize(rate,channels,enc);
        req(buffer>0,"Sin salida estéreo");
        ShortBuffer input=ByteBuffer.wrap(wav,44,wav.length-44).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        int frames=input.limit()/2;
        long den=17L*rate;
        int total=(int)((frames*den+749999)/750000);
        short[] output=new short[total*2];
        for(int i=0;i<total;i++){
            long phase=Policy.position(i),frac=phase%den;
            int k=(int)(phase/den),next=Math.min(frames-1,k+1);
            for(int c=0;c<2;c++)output[2*i+c]=(short)((input.get(k*2+c)*(den-frac)+input.get(next*2+c)*frac)/den);
        }
        AudioTrack track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
            .setAudioFormat(new AudioFormat.Builder().setEncoding(enc).setChannelMask(channels).setSampleRate(rate).build())
            .setBufferSizeInBytes(Math.max(buffer,16384)).setTransferMode(AudioTrack.MODE_STREAM).build();
        try{
            track.play();
            int pos=0;
            while(pos<output.length){
                int n=track.write(output,pos,output.length-pos,AudioTrack.WRITE_BLOCKING);
                req(n>0,"Salida interrumpida");pos+=n;
            }
            long deadline=android.os.SystemClock.elapsedRealtime()+3000;
            while(track.getPlaybackHeadPosition()<total){
                req(android.os.SystemClock.elapsedRealtime()<deadline,"Tiempo de salida agotado");
                Thread.sleep(10);
            }
            req(track.getUnderrunCount()==0,"Cortes durante escucha");
        }finally{track.release();}
    }
}
