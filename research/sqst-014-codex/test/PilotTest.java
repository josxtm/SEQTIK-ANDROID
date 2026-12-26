package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.SoundContract.*;
import static org.mwave.seqtik.soundlab.Policy.*;
import java.util.*;

public final class PilotTest {
    static int checks;
    static void pass(String name,boolean ok){
        if(!ok)throw new AssertionError(name);
        checks++;System.out.println("PASS "+name);
    }
    static void reject(String name,Runnable f){
        try{f.run();}catch(IllegalArgumentException ex){pass(name,true);return;}
        throw new AssertionError(name);
    }
    public static void main(String[] args) {
        owner("T60_Pro_EEA",true,4096,true);
        owner("T60_Pro_EEA",true,16384,true);
        pass("dos tamaños de página",true);
        reject("otro producto",()->owner("other",true,4096,true));
        reject("sin declaración",()->owner("T60_Pro_EEA",true,4096,false));
        reject("proceso 32 bits",()->owner("T60_Pro_EEA",false,4096,true));
        reject("página no prevista",()->owner("T60_Pro_EEA",true,8192,true));
        file(LOCAL_AUTHORITY,"primary:Documents/local.fwsc");
        pass("documento interno",true);
        reject("otra autoridad",()->file("remote","primary:Documents/local.fwsc"));
        reject("SD",()->file(LOCAL_AUTHORITY,"card:Documents/a"));
        reject("alias",()->file(LOCAL_AUTHORITY,"primary:Documents/../x"));
        reject("absoluta",()->file(LOCAL_AUTHORITY,"primary:/x"));
        pass("importar sin árbol",!needsTree("import"));
        pass("analizar sin árbol",!needsTree("analyze"));
        pass("captura y biblioteca exigen árbol",needsTree("capture")&&needsTree("scan")&&needsTree("play"));
        reject("operación desconocida",()->needsTree("other"));
        file(DOWNLOADS,"123");file(DOWNLOADS,"msf:123");file(DOWNLOADS,"raw:/storage/emulated/0/Download/test.fwsc");
        pass("tres formas de Descargas",true);
        reject("Descargas SD",()->file(DOWNLOADS,"raw:/storage/abcd/Download/file.fwsc"));
        reject("Descargas alias",()->file(DOWNLOADS,"raw:/storage/emulated/0/Download/../f"));
        reject("fw truncado",()->verifyFirmware(new byte[SIZE-1]));
        reject("fw alterado",()->verifyFirmware(new byte[SIZE]));
        String w=digest("neutral witness"),f=digest("neutral flash"),id=observedId(w);
        Recipe p=recipe(f,w,id,60,64,1000);
        pilot(p,false);
        pass("P2 exacto",p.leadMs()==200&&p.tailMs()==800);
        reject("identidad manual",()->recipe(f,w,"PC0",60,64,1000));
        reject("testigo obsoleto",()->recipe(f,digest("other"),id,60,64,1000));
        reject("sin revisar nota",()->pilot(recipe(f,w,id,48,64,1000),false));
        reject("sin revisar velocity",()->pilot(recipe(f,w,id,60,100,1000),false));
        reject("sin revisar gate",()->pilot(recipe(f,w,id,60,64,1200),false));
        pilot(recipe(f,w,id,48,100,1000),true);
        pass("habilitación solo después de aprobar",true);
        cadence(720000000,1200000000,88256,64);
        pass("ventana de cuantización DMA",true);
        reject("hueco DMA",()->cadence(720000000,1200000000,87000,64));
        reject("exceso DMA",()->cadence(720000000,1200000000,89000,64));
        reject("bloque vacío",()->cadence(720000000,1200000000,88256,0));
        reject("orden de reloj",()->cadence(2,1,1,1));
        reject("divergencia entre repeticiones",()->same(w,f));
        for(long rate:new long[]{44100,48000,96000}){
            pass("fase a 17 s, "+rate,position(17*rate)/(17*rate)==750000L&&position(17*rate)%(17*rate)==0);
        }
        System.out.println("TOTAL "+checks+" · sin firmware ni audio");
    }
}
