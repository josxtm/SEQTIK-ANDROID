package org.mwave.seqtik.soundlab;

import java.util.Locale;
import static org.mwave.seqtik.soundlab.SoundContract.*;

// Private monitor only. No PCM or derived values leave the protected Activity.
final class Metrics {
    long frames, squares;
    int peak;
    void append(byte[] bytes,int offset){
        req(offset>=0 && offset<=bytes.length && (bytes.length-offset)%4==0,"DMA estéreo incompleto");
        long count=(bytes.length-offset)/4;
        req(frames+count<=MAX_FRAMES,"Límite DAC");
        for(int i=offset;i<bytes.length;i+=2){
            int x=(bytes[i]&255)|(bytes[i+1]<<8);
            squares+=(long)x*x;
            peak=Math.max(peak,Math.abs(x));
        }
        frames+=count;
    }
    String line(){
        return String.format(Locale.ROOT,"%d frames · %.3f s · RMS %.6f · pico %.5f · DAC L/R",
            frames,frames*17.0/750000,frames==0?0:Math.sqrt(squares/(2.0*frames))/32768,peak/32768.0);
    }
    static void quality(int rails,int held,int pre){
        req(rails==0,"Saturación DAC · toma en cuarentena");
        req(held>0,"Silencio durante la nota · revisa preset y canal 1");
        req(held>32,"Nivel de la nota insuficiente · cuarentena");
        req(held>pre*2,"Nota no distinguible del fondo · revisa el preset");
    }
}
