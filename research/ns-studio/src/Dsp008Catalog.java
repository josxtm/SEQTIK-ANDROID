// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Persistent project IDs disjoint from Felucca engine slots. No sample or
 * preset bank. Assignment is editable offline; runtime admission is via verified owner-bound permit. */
final class Dsp008Catalog {
    static final boolean AUDIO_ADMITTED=true;
    static final int BASS=20, DRUM=21, PROPHET=22, CZ=23;
    record Param(String name,int min,int max,int def) {
        boolean valid(int value){return value>=min&&value<=max;}
    }
    record Engine(int engine,int key,String name,String firmware,String sha,List<Param> params,int preset) {
        Engine(int engine,int key,String name,String firmware,String sha,List<Param> params){this(engine,key,name,firmware,sha,params,0);}
        int id(){return engine*256+preset;}
        int voices(){return switch(key){case 2->1;case 5->6;case 3->5;case 4->8;case 6->FmxPilot.GATES;case 7->8;default->throw new IllegalStateException();};} // exactly INIT, preset 0
    }
    private static Param p(String n,int lo,int hi,int def){return new Param(n,lo,hi,def);}
    static final List<Engine> ENGINES=List.of(
        new Engine(BASS,2,"BASS303","X0X 1.1.0 BASS303","c7cc31260000b1f2d22176bae0b61c01c22eff127c8d6e1a3cd9cab1b465d786",
            List.of(p("Cutoff",0,127,64),p("Reso",0,127,64),p("EnvMod",0,127,64),p("Decay",0,127,64),p("Accent",0,127,64),p("Wave",0,1,0),p("Tune",0,127,64),p("Volume",0,127,96),p("Drive",0,127,0),p("DrvTyp",0,2,1),p("Slide",0,127,21),p("AccDec",0,127,7))),
        new Engine(DRUM,5,"SLOOP DRUM SYNTH","SLOOP 2.8 DRUM SYNTH","aa156b52357a847ebae19ebe9844beaa96e907d1b4f64bb4216aacd9a2a341c0",
            List.of(p("Tune (1/16 semitono)",-384,384,0),p("Decay",0,7,4),p("Crush",0,255,0))),
        new Engine(PROPHET,3,"PROPHET INIT","MELODEE 1.4.5 PROPHET INIT","cbcce251ac25703b38307da4c698c5af2de9ae315064f5ef756bbfcdebd03cc5",
            List.of(p("Cutoff offset",-63,63,0),p("Resonance offset",-63,63,0),p("Coarse A",-24,24,0),p("Coarse B",-24,24,0),p("PWM A",-63,63,0),p("PWM B",-63,63,0),p("Level A",-63,63,0),p("Level B",-63,63,0))),
        new Engine(CZ,4,"CZ-1 INIT","MELODEE 1.4.5 CZ-1 INIT","4cb69532b48afcacfaef77e4c0ab30c9a69a4ae368af2854c6e361ab3f347248",List.of()));
    static final Engine[] DRUM_KITS=java.util.stream.IntStream.range(0,5).mapToObj(i->new Engine(FmxManifest.DRUM_ENGINE,FmxManifest.DRUM_KEY,"FM1 DRUM · "+FmxManifest.KITS[i],"FM1 DRUM LAB ABI1",FmxManifest.DRUM_FMX,FmxManifest.parameters(FmxManifest.DRUM_ID+i),i)).toArray(Engine[]::new);
    static Engine get(int id){if(id==FmxPilot.ID)return FmxPilot.DESCRIPTOR;if(FmxManifest.drum(id))return DRUM_KITS[id-FmxManifest.DRUM_ID];for(Engine e:ENGINES)if(e.id()==id)return e;return null;}
    static boolean candidate(int id){return get(id)!=null;}
    static boolean candidateEngine(int engine){return engine>=BASS&&engine<=CZ||engine==FmxPilot.ENGINE||engine==FmxManifest.DRUM_ENGINE;}
    static boolean drum(int id){return id>>8==10||id==DRUM*256||FmxManifest.drum(id);}
    static Set<Integer> ids(Set<Integer> legacy){var result=new HashSet<>(legacy);for(Engine e:ENGINES)result.add(e.id());result.add(FmxPilot.ID);for(int i=0;i<5;i++)result.add(FmxManifest.DRUM_ID+i);return Set.copyOf(result);}
    static Param param(int id,int k){Engine e=get(id);return e!=null&&k>=0&&k<e.params().size()?e.params().get(k):null;}
    static boolean valid(int id,int k,int value){Param p=param(id,k);return p!=null&&p.valid(value);}
    static int base(int id,int k){Param p=param(id,k);req(p!=null,"Parámetro DSP no disponible");return p.def();}
    static String label(int id,String fallback){Engine e=get(id);return e==null?fallback:e.name();}
    static void validateTrack(int id,String file,int[] values){
        if(!candidateEngine(id>>8))return;
        req(candidate(id)&&file.isEmpty(),"DSP requiere INIT sin muestras");
        if(FmxManifest.drum(id))req(values.length==35,"FMX DRUM E35 obligatorio");
        for(int i=0;i<values.length;i++)req(!FmxManifest.drum(id)&&values[i]==Plan.Track.DEFAULT||valid(id,i,values[i]),"Parámetro DSP fuera de rango");
    }
    static void requireAudio(boolean tablet){req(AUDIO_ADMITTED&&tablet,"DSP008 requiere tablet autorizada");}
}
