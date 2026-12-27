package org.mwave.seqtik.soundlab;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class DiscoveryTest {
    interface Checked {void run()throws Exception;}
    static int rejected;
    static void reject(Checked check)throws Exception{
        try{check.run();}catch(IllegalArgumentException ex){rejected++;return;}
        throw new AssertionError("invalid input accepted");
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    // Protocol fixture only. No machine, transport or audio is executed.
    static class Trace extends ByteArrayOutputStream {
        void start(int cmd,int... args){
            write(240);write(125);write(70);write(76);write(cmd);
            for(int x:args)write(x);
        }
        void name(String s,int limit){
            for(byte b:s.substring(0,Math.min(limit,s.length())).getBytes(StandardCharsets.US_ASCII))write(b);
            write(0);
        }
        void end(){write(247);}
    }
    public static void main(String[] args)throws Exception{
        byte[] raw=Files.readAllBytes(Path.of(args[0]));
        byte[] fw=Files.readAllBytes(Path.of(args[1]));
        Policy.verifyFirmware(fw);
        FirmwareDiscovery f=new FirmwareDiscovery(raw,hash(fw));
        fw[0]^=1;reject(()->Policy.verifyFirmware(fw));
        reject(()->new FirmwareDiscovery(raw,hash(fw)));
        reject(()->new FirmwareDiscovery(Arrays.copyOf(raw,raw.length-1),FIRMWARE_SHA));
        check(!Policy.needsTree("discover")&&Policy.needsTree("capture"));
        check(f.rows.size()==71&&f.engines.size()==13&&Profiles.FACTORY.parts().size()==4);
        reject(f::plan);
        reject(()->f.group(1,true));
        reject(()->f.restore(new byte[]{4,1}));
        reject(()->f.restore(new byte[]{0,0,0,0}));
        for(var p:f.rows){
            f.group(null,false);f.toggle(p,true);
            check(Arrays.equals(f.plan(),new byte[]{(byte)p.engine(),(byte)p.id()}));
        }
        f.group(null,false);f.group(4,true);f.group(10,true);
        check(Arrays.equals(f.plan(),new byte[]{4,0,4,2,4,3,10,0,10,1,10,2,10,3}));
        f.group(4,false);check(f.count()==4);
        f.group(null,true);f.restore(f.plan());check(f.count()==71);
        JSONObject profile=new JSONObject(new String(raw,StandardCharsets.UTF_8));
        JSONArray all=profile.getJSONArray("engines");
        Trace t=new Trace();
        t.start(1);t.name("FELUCCA v1.8.4",24);
        for(int v:new int[]{14,114,27,64,106})t.write(v);
        for(int e=0;e<14;e++)t.name(f.engines.getOrDefault(e,"-"),8);
        t.write(4);t.write(85);t.write(1);t.write(3);t.end();
        for(int e=0;e<14;e++)for(int j=0;j<all.length();j++){
            JSONObject o=all.getJSONObject(j);
            if(o.getInt("engineId")!=e)continue;
            JSONArray ps=o.getJSONArray("presets");
            t.start(10,e,ps.length());
            for(int k=0;k<ps.length();k++){
                JSONObject p=ps.getJSONObject(k);
                t.name(p.getString("name"),12);
                if(e==4&&k==2)check(p.getJSONObject("selection").getInt("programChangeIfEngineActive")==1);
                if(e==10)check(p.getJSONObject("selection").isNull("programChangeIfEngineActive"));
            }
            for(int k=0;k<2;k++)t.name(o.getJSONArray("pages").getString(k),8);
            t.end();
        }
        t.start(27,0,4);for(int k=0;k<24;k++)t.write(0);t.end();
        int mark=t.size();
        Profiles.install(new FirmwareDiscovery(f));
        for(var p:f.rows){
            int offset=t.size();
            t.start(8,p.engine(),p.id());t.end();
            t.start(29,0,p.engine(),p.id());
            for(int i=0;i<114;i++){
                int v=8192+(i<106?0:p.values().getInt(i-106));
                t.write(v&127);t.write(v>>7);
            }
            t.end();
            Trace one=new Trace();
            byte[] allBytes=t.toByteArray();
            one.write(allBytes,0,mark);
            one.write(allBytes,offset,allBytes.length-offset);
            Recipe r=Policy.recipe(hash(raw),hash(raw),Profiles.id(f,p),p.engine()==10?36:60,64,1000);
            one.start(2,1,14,0,64);one.end();
            Profiles.verify(r,one.toByteArray());
            byte[] mismatch=one.toByteArray();mismatch[mark+6]^=1;
            reject(()->Profiles.verify(r,mismatch));
        }
        System.out.println("PASS 71 individual recipe-to-USB round trips, mismatched ACK rejected for every ID");
        byte[] trace=t.toByteArray();f.verify(trace);
        reject(()->f.verify(null));
        reject(()->f.verify(Arrays.copyOf(trace,trace.length-1)));
        reject(()->f.verify(Arrays.copyOf(trace,trace.length+1)));
        for(int i:new int[]{0,5,50,mark+5,mark+6,mark+14,mark+15,trace.length-2}){
            byte[] bad=trace.clone();bad[i]^=1;reject(()->f.verify(bad));
        }
        f.group(10,false);reject(()->f.verify(trace));
        System.out.println("PASS official FWSC pin, 13 engines, 71 single plans, SAMPLE + DRUM, all, clear, PC exceptions, R7 profile");
        System.out.println("PASS neutral SysEx fixture, 13 NAMES and 71 PRESET/DUMP pairs, "+rejected+" rejected cases. No firmware run.");
    }
}
