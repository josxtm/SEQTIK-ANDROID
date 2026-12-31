package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** A bounded, single-render-thread sampler. All disk and hash work precedes playback. */
final class Sampler {
    static final int POLYPHONY=24, BLOCK=128;
    static final long PCM_LIMIT=32L<<20;
    static final int ATTACK=5, RELEASE=65;
    record Event(long frame,int owner,int lane,int channel,int pitch,int velocity,float gain){
        // Negative owner is lane gain automation. Zero velocity is Note Off.
        Event {
            req(frame>=0&&lane>=0&&lane<CoreLimits.TRACKS&&channel>=1&&channel<=CoreLimits.TRACKS&&pitch>=0&&pitch<128
                &&velocity>=0&&velocity<128&&gain>=0&&gain<=1,"Evento MIDI fuera de rango");
        }
    }
    // One user-recorded stereo PCM16 44100 WAV per lane, velocity reference 127.
    record Sample(int root,byte[] wav,SampleRange trim){
        Sample(int root,byte[] wav){this(root,wav,null);}
        Sample{if(trim!=null)req(trim.within(SampleRange.framesFromBytes(wav.length)),"Trim excede WAV");}
    }
    static double step(int pitch,int root,int rate){
        return (44100.0/rate)*Math.pow(2,(pitch-root)/12.0);
    }
    static int limit(double sample){return (int)Math.max(-32768,Math.min(32767,Math.round(sample)));}
    static final class Voice {
        int owner,lane,pitch,age,release,endFrame;
        double phase,increment,level;
        byte[] wav;
        void start(Event event,int root,byte[] bytes,int rate,SampleRange trim){
            owner=event.owner;lane=event.lane;pitch=event.pitch;age=0;release=-1;wav=bytes;
            phase=trim==null?0:trim.start();endFrame=trim==null?Math.max(0,(bytes.length-44)/4):trim.end();
            increment=step(event.pitch,root,rate);
            level=Math.min(1.5,event.velocity/(double)127);
        }
        void off(){if(release<0)release=0;}
        double envelope(int attack,int tail){
            return Math.min(1.0,age/(double)attack)*(release<0?1:Math.max(0,1.0-release/(double)tail));
        }
    }
    private final Voice[] voices=new Voice[POLYPHONY];
    private final float[] lanes=new float[CoreLimits.TRACKS];
    private final float[] balancesLeft=new float[CoreLimits.TRACKS],balancesRight=new float[CoreLimits.TRACKS];
    private final double[] laneMixL=new double[CoreLimits.TRACKS],laneMixR=new double[CoreLimits.TRACKS];
    final float[] lanePeak=new float[CoreLimits.TRACKS];
    private final int[] touched=new int[POLYPHONY];private final boolean[] touchedFlags=new boolean[CoreLimits.TRACKS];
    final int rate,attack,tail;
    final float master;
    long steals,limited,pcmBytes;
    final Map<String,Sample> loaded=new HashMap<>();
    Sampler(int rate,float master){
        req(rate>=32000&&rate<=192000&&master>=0&&master<=1,"Formato de salida o ganancia");
        this.rate=rate;this.master=master;attack=rate*ATTACK/1000;tail=rate*RELEASE/1000;
        Arrays.fill(lanes,1);Arrays.fill(balancesLeft,1);Arrays.fill(balancesRight,1);
        for(int i=0;i<voices.length;i++)voices[i]=new Voice();
    }
    Voice allocate(){
        Voice oldest=voices[0];
        for(Voice v:voices){
            if(v.wav==null)return v;
            if(v.release>oldest.release||v.release==oldest.release&&v.age>oldest.age)oldest=v;
        }
        steals++;return oldest;
    }
    void event(Event e,Sample s){
        if(e.owner<0){lanes[e.lane]=e.gain;return;}
        if(e.velocity==0){
            for(Voice v:voices)if(v.wav!=null&&v.owner==e.owner&&v.lane==e.lane&&v.pitch==e.pitch)v.off();
        }else allocate().start(e,s.root,s.wav,rate,s.trim);
    }
    static float leftBalance(int pan){return 1f-Math.max(0,pan)/63f;}
    static float rightBalance(int pan){return 1f+Math.min(0,pan)/64f;}
    void mix(int lane,int volume,int pan,boolean mute){
        req(lane>=0&&lane<CoreLimits.TRACKS&&Plan.mixRange(volume,pan),"Mezcla fuera de rango");
        lanes[lane]=mute?0:volume/100f;
        balancesLeft[lane]=leftBalance(pan);balancesRight[lane]=rightBalance(pan);
    }
    static int read(byte[] b,int at){return (b[at]&255)|(b[at+1]<<8);}
    void render(short[] out,int begin,int end){
        for(int i=begin;i<end;i++){
            double l=0,r=0;
            int touchedCount=0;
            for(Voice v:voices){
                byte[] b=v.wav;if(b==null)continue;
                int k=(int)v.phase,at=44+4*k;
                if(k+1>=v.endFrame||at+7>=b.length||v.release>=tail){v.wav=null;continue;}
                double f=v.phase-k;
                double g=v.level*lanes[v.lane]*v.envelope(attack,tail);
                double vl=g*balancesLeft[v.lane]*((1-f)*read(b,at)+f*read(b,at+4));
                double vr=g*balancesRight[v.lane]*((1-f)*read(b,at+2)+f*read(b,at+6));
                if(!touchedFlags[v.lane]){touchedFlags[v.lane]=true;touched[touchedCount++]=v.lane;laneMixL[v.lane]=0;laneMixR[v.lane]=0;}
                laneMixL[v.lane]+=vl;laneMixR[v.lane]+=vr;
                l+=vl;r+=vr;
                v.phase+=v.increment;v.age++;if(v.release>=0)v.release++;
            }
            double peak=Math.max(Math.abs(l),Math.abs(r))*master;
            double scale=master;
            if(peak>32760){scale*=32760/peak;limited++;}
            for(int j=0;j<touchedCount;j++){int lane=touched[j];lanePeak[lane]=Math.max(lanePeak[lane],(float)(Math.max(Math.abs(laneMixL[lane]),Math.abs(laneMixR[lane]))*scale/32768));touchedFlags[lane]=false;}
            out[2*i]=(short)limit(l*scale);out[2*i+1]=(short)limit(r*scale);
        }
    }
    int voiceCount(){
        int n=0;
        for(Voice v:voices)if(v.wav!=null)n++;
        return n;
    }
    void clearPeaks(){Arrays.fill(lanePeak,0);}
    void panic(){for(Voice v:voices)v.wav=null;loaded.clear();pcmBytes=0;}
}
