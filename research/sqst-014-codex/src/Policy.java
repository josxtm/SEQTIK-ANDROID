package org.mwave.seqtik.soundlab;

import static org.mwave.seqtik.soundlab.SoundContract.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Policy {
    static String digest(String s){return hash(s.getBytes(StandardCharsets.UTF_8));}
    static void owner(String product,boolean arm64,int page,boolean declared){
        req("T60_Pro_EEA".equalsIgnoreCase(product)&&arm64&&(page==4096||page==16384)
            &&declared,"Solo T60 Pro del propietario, local y sin sincronización");
    }
    static void file(String authority,String id){
        req(LOCAL_AUTHORITY.equals(authority)&&id.startsWith("primary:")
            &&!id.contains("..")&&!id.contains("\\")&&!id.contains("//")
            &&!id.startsWith("primary:/")&&id.length()>8,"Origen interno obligatorio");
    }
    static String observedId(String witness){
        sha(witness);
        return "LCD1-"+witness.substring(0,16);
    }
    static Recipe recipe(String flash,String witness,String id,int n,int v,int gate){
        req(observedId(witness).equals(id),"Identidad distinta del LCD");
        return new Recipe(STOCK_REV,Pin.LIB,FIRMWARE_SHA,digest("embedded-only:"+FIRMWARE_SHA),
            flash,digest("clean:P25q80:run20000:720000000:part1:ch1:no-panel"),witness,
            digest("local-lcd-v1:"+id),id,n,v,200,gate,800,"STOCK_240MHz_INTERPRETER_DAC_PCM16");
    }
    static void pilot(Recipe r,boolean accepted){
        req(accepted||r.note()==60&&r.velocity()==64&&r.gateMs()==1000,"Primero valida el piloto 60 / 64 / 1000");
    }
    static long position(long outputFrame){return Math.multiplyExact(outputFrame,750000L);}
    static void cadence(long start,long end,long count,long block){
        // One DMA boundary of uncertainty at each edge, no invented frames.
        req(block>0&&block<=8192&&end>start&&end-start<=3600000000L&&count>0&&count<=MAX_FRAMES
            &&Math.abs((end-start)-count*5440L)<=block*5440L+200000L,"Reloj DMA incoherente");
    }
    static void same(String a,String b){req(a.equals(b),"Las tomas difieren. Piloto bloqueado");}
}
