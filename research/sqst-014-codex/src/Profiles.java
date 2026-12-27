package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class Profiles {
    record Part(int channel,int engine,int preset,String label){
        int pilotNote(){return channel==4?36:60;}
    }
    record Firmware(String version,String digest,List<Part> parts){
        Firmware {
            sha(digest);
            parts=List.copyOf(parts);
            Set<Integer> channels=new HashSet<>();
            for(Part p:parts)req(p.channel>=1&&p.channel<=16&&channels.add(p.channel),"Canal de perfil ambiguo");
        }
        Part resolve(String witness,String id){
            for(Part p:parts)if(identity(witness,p).equals(id))return p;
            throw new IllegalArgumentException("Estado o parte sin perfil");
        }
    }
    // Felucca v1.8.4 src/engines.c TRK_DEF. Internal indices, never Program Changes.
    static final Firmware FACTORY=new Firmware("Felucca 1.8.4",FIRMWARE_SHA,List.of(
        new Part(1,0,4,"ANALOG ACID"),new Part(2,12,4,"FM6 PAD"),
        new Part(3,3,0,"LOFI PULSE LD"),new Part(4,10,0,"DRUM KIT")));
    static String identity(String witness,Part p){
        return Policy.observedId(witness)+(p.channel==1?"":"-P"+p.channel);
    }
    static Part part(Recipe r){
        req(FACTORY.digest.equals(r.firmwareSha()),"Firmware sin perfil");
        return FACTORY.resolve(r.presetWitnessSha(),r.soundId());
    }
    static String label(Recipe r){
        Part p=part(r);return "P"+p.channel+" · "+p.label;
    }
}
