package org.mwave.seqtik.soundlab;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

// Each supported digest needs its own audited format and transport.
final class FirmwareDiscovery {
    static final String ASSET="felucca-1.8.4.json";
    static final String PIN="42a6b7578556f2f8b79007613d7d1d219db63cbf34a9cd37e9d6f440ed579fe8";
    record Preset(int engine,int id,String name,String category,JSONArray values){}
    final Map<Integer,String> engines=new LinkedHashMap<>();
    final List<Preset> rows=new ArrayList<>();
    private final Map<Integer,JSONObject> tables=new HashMap<>();
    private final Set<Preset> selected=new LinkedHashSet<>();

    static FirmwareDiscovery open(Context ctx,String digest)throws Exception{
        try(InputStream in=ctx.getAssets().open(ASSET)){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];
            for(int n;(n=in.read(buf))!=-1;){
                req(data.size()+n<=65536,"Perfil demasiado grande");
                data.write(buf,0,n);
            }
            return new FirmwareDiscovery(data.toByteArray(),digest);
        }
    }
    FirmwareDiscovery(FirmwareDiscovery source){
        engines.putAll(source.engines);rows.addAll(source.rows);tables.putAll(source.tables);
    }
    FirmwareDiscovery(byte[] data,String digest)throws Exception{
        req(PIN.equals(hash(data)),"Catálogo alterado");
        JSONObject profile=new JSONObject(new String(data,StandardCharsets.UTF_8));
        req(FIRMWARE_SHA.equals(digest)&&digest.equals(profile.getString("fwscSha256")),"FWSC sin perfil");
        JSONArray all=profile.getJSONArray("engines");
        for(int i=0;i<all.length();i++){
            JSONObject e=all.getJSONObject(i);
            int engine=e.getInt("engineId");
            tables.put(engine,e);
            engines.put(engine,e.getString("name"));
            JSONArray presets=e.getJSONArray("presets");
            for(int k=0;k<presets.length();k++){
                JSONObject p=presets.getJSONObject(k);
                if(!p.isNull("aliasOf"))continue;
                rows.add(new Preset(engine,p.getInt("presetId"),p.getString("name"),
                    p.getString("category"),p.getJSONArray("engineValues")));
            }
        }
        req(rows.size()==profile.getInt("selectablePresets"),"Perfil incompleto");
    }
    void toggle(Preset p,boolean yes){
        req(rows.contains(p),"Preset desconocido");
        if(yes)selected.add(p);else selected.remove(p);
    }
    void group(Integer engine,boolean yes){
        req(engine==null||engines.containsKey(engine),"Motor desconocido");
        for(Preset p:rows)if(engine==null||engine==p.engine())toggle(p,yes);
    }
    int count(){return selected.size();}
    boolean has(Preset p){return selected.contains(p);}
    byte[] plan(){
        req(!selected.isEmpty(),"Elige presets");
        byte[] ids=new byte[2*count()];int i=0;
        for(Preset p:rows)if(has(p)){ids[i++]=(byte)p.engine();ids[i++]=(byte)p.id();}
        return ids;
    }
    void restore(byte[] ids){
        req(ids!=null&&ids.length>0&&ids.length<=rows.size()*2&&ids.length%2==0,"Plan inválido");
        selected.clear();
        for(int i=0;i<ids.length;i+=2)
            for(Preset p:rows)if(p.engine()==ids[i]&&p.id()==ids[i+1])selected.add(p);
        req(Arrays.equals(plan(),ids),"Plan con alias, repetido o inválido");
    }
    private static native byte[] probe(byte[] image,byte[] ids);
    void checkDevice(byte[] image)throws Exception{
        Policy.verifyFirmware(image);
        verify(probe(image,plan()));
    }
    private static class Reply {
        final byte[] b;
        int pos;
        Reply(byte[] data){b=data;}
        int next(){
            req(pos<b.length,"Respuesta incompleta");
            return b[pos++]&255;
        }
        void expect(int n){req(next()==n,"Respuesta del editor distinta en byte "+(pos-1));}
        void start(int cmd){expect(240);expect(125);expect(70);expect(76);expect(cmd);}
        int value(){int v=next();req(v<128,"Dato SysEx inválido");return v;}
        void name(String s,int max){
            for(int i=0;i<Math.min(s.length(),max);i++)expect(s.charAt(i));
            expect(0);
        }
        void end(){expect(247);}
    }
    void verify(byte[] data)throws Exception{verify(data,false);}
    void verify(byte[] data,boolean captureRoute)throws Exception{
        req(count()>0&&data!=null&&data.length<=32768,"Sin respuesta USB válida del emulador");
        Reply r=new Reply(data);
        r.start(1);r.name("FELUCCA v1.8.4",24);
        r.expect(14);r.expect(114);r.expect(27);r.expect(64);r.expect(106);
        for(int e=0;e<14;e++)r.name(engines.getOrDefault(e,"-"),8);
        r.expect(4);
        while(r.pos<data.length&&data[r.pos]>=0)r.value(); // remaining capability tags
        r.end();
        for(int e=0;e<14;e++)if(tables.containsKey(e)){
            JSONObject table=tables.get(e);
            JSONArray raw=table.getJSONArray("presets");
            r.start(10);r.expect(e);r.expect(raw.length());
            for(int k=0;k<raw.length();k++)r.name(raw.getJSONObject(k).getString("name"),12);
            for(int k=0;k<2;k++)r.name(table.getJSONArray("pages").getString(k),8);
            r.end();
        }
        r.start(27);r.expect(0);r.expect(4);
        for(int i=0;i<24;i++){
            int field=r.value();
            if(i==4)req(field==0,"Pista 1 silenciada");
        }
        r.end();
        for(Preset p:rows)if(has(p)){
            r.start(8);r.expect(p.engine());r.expect(p.id());r.end();
            r.start(29);r.expect(0);r.expect(p.engine());r.expect(p.id());
            for(int i=0;i<114;i++){
                int v=(r.value()|(r.value()<<7))-8192;
                if(i>=106)req(v==p.values().getInt(i-106),p.name()+" · E"+(i-106)+" distinto");
            }
            r.end();
        }
        if(captureRoute){
            req(data.length-r.pos==10,"Falta lectura ROUT del editor");
            r.start(2);r.expect(1);r.expect(14);
            int route=(r.value()|(r.value()<<7))-8192;
            r.end();
            req(route==0,"ROUT "+route+" incompatible · se requiere CH1-4 para la pista 1");
        }
        req(r.pos==data.length,"Respuesta sobrante");
    }
}
