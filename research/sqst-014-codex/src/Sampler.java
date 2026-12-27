package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** A bounded, single-render-thread sampler. All disk and hash work precedes playback. */
final class Sampler {
    static final int POLYPHONY=24, BLOCK=256;
    static final long PCM_LIMIT=32L<<20;
    static final int ATTACK=5, RELEASE=65;
    record Event(long frame,int owner,int lane,int channel,int pitch,int velocity,float gain){
        // Negative owner is lane gain automation. Zero velocity is Note Off.
        Event {
            req(frame>=0&&lane>=0&&lane<16&&channel>=1&&channel<=16&&pitch>=0&&pitch<128
                &&velocity>=0&&velocity<128&&gain>=0&&gain<=1,"Evento MIDI fuera de rango");
        }
    }
    record Sample(SoundIndex.Row row,byte[] wav){}
    static SoundIndex.Row nearest(List<SoundIndex.Row> bank,int pitch,int velocity){
        SoundIndex.Row best=null;int cost=Integer.MAX_VALUE;
        boolean drums=!bank.isEmpty()&&Profiles.part(bank.get(0).recipe()).engine()==10;
        for(var item:bank){
            Recipe r=item.recipe();
            int score=Math.abs(r.note()-pitch)*128+Math.abs(r.velocity()-velocity);
            if(drums&&r.note()!=pitch)continue;
            if(score<cost){best=item;cost=score;}
        }
        req(best!=null,"Falta una muestra de esta nota · no se transpone la batería");
        return best;
    }
    static double step(int pitch,int root,int rate){
        return (750000.0/17/rate)*Math.pow(2,(pitch-root)/12.0);
    }
    static int limit(double sample){return (int)Math.max(-32768,Math.min(32767,Math.round(sample)));}
    static final class Voice {
        int owner,lane,age,release;
        double phase,increment,level;
        byte[] wav;
        void start(Event event,Recipe recipe,byte[] bytes,int rate){
            owner=event.owner;lane=event.lane;age=0;release=-1;wav=bytes;
            phase=recipe.leadMs()*750.0/17;
            increment=step(event.pitch,recipe.note(),rate);
            level=Math.min(1.5,event.velocity/(double)recipe.velocity());
        }
        void off(){if(release<0)release=0;}
        double envelope(int attack,int tail){
            return Math.min(1.0,age/(double)attack)*(release<0?1:Math.max(0,1.0-release/(double)tail));
        }
    }
    private final Voice[] voices=new Voice[POLYPHONY];
    private final float[] lanes=new float[16];
    final int rate,attack,tail;
    final float master;
    long steals,limited,pcmBytes;
    final Map<String,Sample> loaded=new HashMap<>();
    Sampler(int rate,float master){
        req(rate>=32000&&rate<=192000&&master>=0&&master<=1,"Formato de salida o ganancia");
        this.rate=rate;this.master=master;attack=rate*ATTACK/1000;tail=rate*RELEASE/1000;
        Arrays.fill(lanes,1);
        for(int i=0;i<voices.length;i++)voices[i]=new Voice();
    }
    Sample load(SoundIndex index,SoundIndex.Row row)throws Exception{
        String key=row.recipe().key();
        Sample hit=loaded.get(key);if(hit!=null)return hit;
        Runtime rt=Runtime.getRuntime();
        req(rt.maxMemory()-rt.totalMemory()+rt.freeMemory()>40L*1048576,"Memoria insuficiente para verificar el banco");
        byte[] bytes=index.verified(row);
        req(pcmBytes+bytes.length<=PCM_LIMIT,"Banco superior a 32 MiB · reduce las pistas o notas");
        pcmBytes+=bytes.length;
        Sample sample=new Sample(row,bytes);loaded.put(key,sample);return sample;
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
            for(Voice v:voices)if(v.wav!=null&&v.owner==e.owner&&v.lane==e.lane)v.off();
        }else allocate().start(e,s.row.recipe(),s.wav,rate);
    }
    static int read(byte[] b,int at){return (b[at]&255)|(b[at+1]<<8);}
    void render(short[] out,int begin,int end){
        for(int i=begin;i<end;i++){
            double l=0,r=0;
            for(Voice v:voices){
                byte[] b=v.wav;if(b==null)continue;
                int k=(int)v.phase,at=44+4*k;
                if(at+7>=b.length||v.release>=tail){v.wav=null;continue;}
                double f=v.phase-k;
                double g=v.level*lanes[v.lane]*v.envelope(attack,tail);
                l+=g*((1-f)*read(b,at)+f*read(b,at+4));
                r+=g*((1-f)*read(b,at+2)+f*read(b,at+6));
                v.phase+=v.increment;v.age++;if(v.release>=0)v.release++;
            }
            double peak=Math.max(Math.abs(l),Math.abs(r))*master;
            double scale=master;
            if(peak>32760){scale*=32760/peak;limited++;}
            out[2*i]=(short)limit(l*scale);out[2*i+1]=(short)limit(r*scale);
        }
    }
    void panic(){for(Voice v:voices)v.wav=null;loaded.clear();pcmBytes=0;}
}
