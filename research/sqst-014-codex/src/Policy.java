package org.mwave.seqtik.soundlab;

import static org.mwave.seqtik.soundlab.SoundContract.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Policy {
    static String digest(String s){return hash(s.getBytes(StandardCharsets.UTF_8));}
    static void owner(String product,boolean arm64,int page,boolean declared){
        req(declared,"Confirma primero la declaración del propietario, SELinux y ausencia de sincronización");
        req("T60_Pro_EEA".equalsIgnoreCase(product),"Producto "+product+" · se requiere T60_Pro_EEA");
        req(arm64,"Se requiere proceso ARM64");
        req(page==4096||page==16384,"Página no admitida: "+page+" bytes");
    }
    static final String DOWNLOADS="com.android.providers.downloads.documents";
    static final int SIZE=610286;
    static void file(String authority,String id){
        req(id!=null&&!id.contains("..")&&!id.contains("\\")&&!id.contains("//"),"Ruta de firmware no válida");
        if(DOWNLOADS.equals(authority)){
            req(id.matches("(msf:)?[0-9]+") ||
                id.matches("raw:/storage/emulated/[0-9]+/Download/.+"),
                "Descarga no localizable · abre Almacenamiento interno → Download");
            return;
        }
        req(LOCAL_AUTHORITY.equals(authority)&&id.startsWith("primary:")
            &&!id.startsWith("primary:/")&&id.length()>8,"Elige un archivo en la memoria interna, sin nube ni SD");
    }
    static void verifyFirmware(byte[] fw){
        req(fw.length==SIZE,fw.length+" bytes · tamaño inválido, se esperan "+SIZE+" · SHA-256 sin evaluar");
        req(FIRMWARE_SHA.equals(hash(fw)),SIZE+" bytes · SHA-256 incorrecto · selecciona Felucca 1.8.4 original");
    }
    static boolean needsTree(String action){
        return switch(action){
            case "import","analyze","discover" -> false;
            case "capture","scan","play" -> true;
            default -> throw new IllegalArgumentException("Operación desconocida");
        };
    }
    static String observedId(String witness){
        sha(witness);
        return "LCD1-"+witness.substring(0,16);
    }
    static Recipe recipe(String flash,String witness,String id,int n,int v,int gate){
        return recipe(flash,witness,id,n,v,gate,200,800);
    }
    static Recipe recipe(String flash,String witness,String id,int n,int v,int gate,int lead,int tail){
        int ch=Profiles.resolve(witness,id).channel();
        if(id.startsWith("USB-"))
            return new Recipe(STOCK_REV,DiscoveryPin.LIB,FIRMWARE_SHA,digest("embedded-only:"+FIRMWARE_SHA),
                flash,digest("clean:P25q80:run20000:720000000:usb:track0:ch1:"+id),witness,
                FirmwareDiscovery.PIN,id,n,v,lead,gate,tail,"STOCK_240MHz_INTERPRETER_DAC_PCM16");
        return new Recipe(STOCK_REV,ch>1?RoutePin.LIB:lead==200&&tail==800?Pin.LIB:TimedPin.LIB,FIRMWARE_SHA,digest("embedded-only:"+FIRMWARE_SHA),
            flash,digest("clean:P25q80:run20000:720000000:part"+ch+":ch"+ch+":no-panel"),witness,
            digest("local-lcd-v1:"+id),id,n,v,lead,gate,tail,"STOCK_240MHz_INTERPRETER_DAC_PCM16");
    }
    static void pilot(Recipe r,boolean accepted){
        req(accepted||r.note()==Profiles.part(r).pilotNote()&&r.velocity()==64&&r.gateMs()==1000&&r.leadMs()==200&&r.tailMs()==800,"Primero valida el piloto "+Profiles.part(r).pilotNote()+" / 64 / 1000");
    }
    static long position(long outputFrame){return Math.multiplyExact(outputFrame,750000L);}
    static void cadence(long start,long end,long count,long block){
        // One DMA boundary of uncertainty at each edge, no invented frames.
        req(block>0&&block<=8192&&end>start&&end-start<=3600000000L&&count>0&&count<=MAX_FRAMES
            &&Math.abs((end-start)-count*5440L)<=block*5440L+200000L,"Reloj DMA incoherente");
    }
    static void same(String a,String b){req(a.equals(b),"Las tomas difieren. Piloto bloqueado");}
}
