package org.mwave.seqtik.soundlab;

import java.nio.*;
import java.util.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class Proof {
    final Recipe recipe;
    final byte[] metadata;
    final CommitIndex.Marker marker;
    final Receipt receipt;
    static JSONObject obj(Object... fields)throws Exception{
        JSONObject o=new JSONObject();
        for(int i=0;i<fields.length;i+=2)o.put((String)fields[i],fields[i+1]);
        return o;
    }
    static void bounded(byte[] data,int cap){
        int depth=0;
        for(byte b:data){
            req(b>=32&&b<127,"JSON no canónico");
            if(b=='['||b=='{')req(++depth<=cap,"Profundidad");
            if(b==']'||b=='}')req(--depth>=0,"Profundidad");
        }
        req(depth==0,"Truncado");
    }
    static Recipe decode(byte[] meta)throws Exception{
        bounded(meta,2);
        JSONObject j=new JSONObject(new String(meta,UTF_8));
        return Policy.stored(Policy.recipe(j.getString("flashSha"),j.getString("presetWitnessSha"),j.getString("soundId"),
            j.getInt("note"),j.getInt("velocity"),j.getInt("gateMs"),j.getInt("leadMs"),j.getInt("tailMs")),j.getString("runtimeSha"));
    }
    Proof(Recipe r,String uuid,byte[] wav,byte[] stamps,boolean organized)throws Exception{
        recipe=r;
        long frames=(wav.length-44)/4;
        verifyHeader(Arrays.copyOf(wav,44),frames,wav.length);
        // Both R1 encodings have fixed depth, ASCII identifiers, no escaped keys.
        bounded(stamps,3);
        JSONArray s=new JSONArray(new String(stamps,UTF_8));
        req(s.length()==(Profiles.usb(r)?6:4)&&Arrays.equals(stamps,s.toString().getBytes(UTF_8)),"Estampas");
        byte[] lcd=android.util.Base64.decode(s.getString(2),android.util.Base64.NO_WRAP);
        req(lcd.length==115200&&Policy.digest(hash(lcd)+s.getString(3)).equals(r.presetWitnessSha()),"LCD");
        JSONArray t=s.getJSONArray(0), blocks=s.getJSONArray(1);
        long start=t.getLong(0),on=t.getLong(1),off=t.getLong(2),end=t.getLong(3);
        if(Profiles.usb(r)){
            req(start==s.getLong(5)&&s.getString(4).length()<45000,"Inicio USB o traza inválidos");
            Profiles.verify(r,android.util.Base64.decode(s.getString(4),android.util.Base64.NO_WRAP));
        }
        req(t.length()==6&&t.getLong(4)==frames&&blocks.length()>0,"Informe DMA");
        long count=0, halves=0, last=start, block=0;
        for(int i=0;i<blocks.length();i++){
            JSONArray b=blocks.getJSONArray(i);
            long n=b.getLong(1),lo=b.getLong(2),hi=b.getLong(3),h=b.getLong(4);
            req(b.length()==5&&b.getLong(0)==count&&n>0&&n<=8192&&h>0&&h<=n&&n%h==0
                &&lo>=last&&hi>lo&&hi<=end,"Secuencia DMA");
            if(i==0)block=n/h;
            req(n/h==block,"Geometría variable");
            count+=n; halves+=h; last=hi;
            Policy.cadence(start,hi,count,block);
        }
        req(count==frames&&halves==t.getLong(5),"Contador DMA");
        Policy.cadence(start,end,frames,block);
        byte[] pcm=Arrays.copyOfRange(wav,44,wav.length);
        ShortBuffer data=ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        long sum=0; int peak=0,pre=0,held=0,rails=0;
        for(int i=0;i<data.limit();i++){
            int x=data.get(i),abs=Math.abs(x);
            if(x==-32768||x==32767)rails++;
            peak=Math.max(peak,abs);sum+=(long)x*x;
            long time=(i/2)*5440L;
            if(time<on-start-block*5440)pre=Math.max(pre,abs);
            if(time>on-start+block*5440&&time<off-start)held=Math.max(held,abs);
        }
        Metrics.quality(rails,held,pre);
        String ps=hash(pcm),ws=hash(wav),ss=hash(stamps);
        long lo=blocks.getJSONArray(0).getLong(2),hi=blocks.getJSONArray(0).getLong(3);
        JSONObject json=obj("schema","fm1.sound.local-take/v1","scope","TABLET_LOCAL_ONLY","recipeKey",r.key(),
            "runtimeRevision",STOCK_REV,"runtimeSha",r.runtimeSha(),"firmwareSha",FIRMWARE_SHA,
            "resourcesSha",r.resourceManifestSha(),"flashSha",r.initialFlashSha(),"setupSha",r.setupRecipeSha(),
            "presetWitnessSha",r.presetWitnessSha(),"catalogSha",r.catalogRevisionSha(),"soundId",r.soundId(),
            "note",r.note(),"velocity",r.velocity(),"leadMs",r.leadMs(),"gateMs",r.gateMs(),"tailMs",r.tailMs(),
            "captureMode",r.mode(),"clockHz",240000000,"sourceRate",obj("num",DAC_NUM,"den",DAC_DEN),
            "wav",obj("filename",organized?TreeStore.wav(r,uuid):"take-"+uuid+".wav","rateHeader",WAV_HZ,"channels",2,"bits",16,
                "frames",frames,"size",wav.length,"sha256",ws,"pcmSha256",ps),
            "timeline",obj("startCycle",start,"commandOnCycle",on,"commandOffCycle",off,"endCycle",end,
                "firstDmaCycleLo",lo,"firstDmaCycleHi",hi,"halves",halves,"midiDroppedDelta",0,
                "starvedDelta",0,"resetsDelta",0,"stampsSha",ss),
            "quality",obj("status","PASS","peakAbs",peak/32768.0,"rms",Math.sqrt(sum/(frames*2.0))/32768,
                "railSamples",rails,"audibleStartFrame",JSONObject.NULL,"releaseEndFrame",JSONObject.NULL),
            "rights",obj("status","LOCAL_USE_VERIFIED","evidenceSha",Policy.digest("owner-local-only:"+r.key())),
            "loop",JSONObject.NULL);
        metadata=json.toString().getBytes(UTF_8);
        marker=new CommitIndex.Marker(r.key(),uuid,ws,hash(metadata),ss);
        receipt=new Receipt(r.key(),ps,ws,hash(metadata),frames,wav.length,start,on,off,end,lo,hi,halves,0,0,0,
            true,true,true,true,true);
        receipt.verify(r);
    }
}
