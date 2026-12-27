package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class Profiles {
    record Part(int channel,int engine,int preset,String label){
        int pilotNote(){return engine==10?36:60;}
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
    private static FirmwareDiscovery verifier;
    private static final Map<String,Part> usb=new LinkedHashMap<>();
    static String id(FirmwareDiscovery f,FirmwareDiscovery.Preset p){
        return "USB-"+p.engine()+"-"+f.engines.get(p.engine())+"-P"+p.id()+"-"+p.name().replace(' ','_');
    }
    static void install(FirmwareDiscovery f){
        for(var p:f.rows){
            String key=id(f,p);
            req(usb.put(key,new Part(1,p.engine(),p.id(),f.engines.get(p.engine())+" · "+p.name()))==null,"ID repetido");
        }
        verifier=f;
    }
    static FirmwareDiscovery catalog(){return new FirmwareDiscovery(verifier);}
    static boolean usb(Recipe r){return r!=null&&usb.containsKey(r.soundId());}
    static Part resolve(String witness,String id){
        if(usb.containsKey(id))return usb.get(id);
        return FACTORY.resolve(witness,id);
    }
    static int address(Recipe r){
        req(usb(r),"Falta preset USB");
        Part p=part(r);
        return p.engine()*256+p.preset();
    }
    static synchronized void verify(Recipe r,byte[] trace)throws Exception{
        int a=address(r);
        verifier.restore(new byte[]{(byte)(a>>8),(byte)a});
        verifier.verify(trace,!Policy.USB8.equals(r.runtimeSha()));
    }
    static Part part(Recipe r){
        req(FACTORY.digest.equals(r.firmwareSha()),"Firmware sin perfil");
        return resolve(r.presetWitnessSha(),r.soundId());
    }
    static String label(Recipe r){
        Part p=part(r);if(usb(r))return p.label;
        return "P"+p.channel+" · "+p.label;
    }
}
