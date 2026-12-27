package org.mwave.seqtik.soundlab;

import android.database.Cursor;
import android.net.Uri;
import java.io.*;
import java.util.*;
import static android.provider.DocumentsContract.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** Local ExternalStorageProvider only. Paths never come from persisted JSON. */
final class TreeStore {
    static final String VERSION="Felucca 1.8.4";
    static final String CONTROL="_CONTROL";
    static final String RECORD="catalogo.json";
    static final String UUID_RE="[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}";
    static String wav(Recipe r,String id){
        req(id.matches(UUID_RE),"Identidad de toma inválida");
        return String.format(Locale.ROOT,"N%03d_V%03d_%s.wav",r.note(),r.velocity(),id);
    }
    final Library lib;
    TreeStore(Library lib){this.lib=lib;}
    Uri child(Uri parent,String name){
        req(name.matches("[A-Za-z0-9._ -]{1,120}")&&!name.equals(".")&&!name.equals(".."),"Nombre no válido");
        String id=getDocumentId(parent);
        req(id.equals(lib.treeId)||id.startsWith(lib.prefix),"Fuera del destino");
        return buildDocumentUriUsingTree(lib.tree,id+(id.equals("primary:")?"":"/")+name);
    }
    interface Visit {void accept(String name,Uri child)throws Exception;}
    void each(Uri parent,String pattern,Visit visit)throws Exception{
        String id=getDocumentId(parent),prefix=id+(id.equals("primary:")?"":"/");
        var re=java.util.regex.Pattern.compile(pattern);
        try(Cursor c=lib.resolver.query(buildChildDocumentsUriUsingTree(lib.tree,id),
                new String[]{Document.COLUMN_DOCUMENT_ID},null,null,null)){
            req(c!=null&&!c.getExtras().getBoolean(EXTRA_LOADING),"Listado incompleto · vuelve a intentar");
            while(c.moveToNext()){
                String full=c.getString(0);
                req(full!=null&&full.startsWith(prefix),"Fuera de carpeta");
                String name=full.substring(prefix.length());
                req(!name.contains("/")&&!name.equals(".")&&!name.equals(".."),"Documento fuera del destino");
                if(re.matcher(name).matches())visit.accept(name,child(parent,name));
            }
        }
    }
    Uri directory(Uri parent,String name)throws Exception{
        Uri expected=child(parent,name);
        final boolean[] found={false};
        each(parent,java.util.regex.Pattern.quote(name),(n,u)->found[0]=true);
        if(!found[0])req(expected.equals(createDocument(lib.resolver,parent,Document.MIME_TYPE_DIR,name)),
            "No se pudo crear la carpeta exacta");
        try(Cursor c=lib.resolver.query(expected,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_MIME_TYPE,Document.COLUMN_FLAGS},null,null,null)){
            req(c!=null&&c.moveToFirst()&&getDocumentId(expected).equals(c.getString(0))
                &&Document.MIME_TYPE_DIR.equals(c.getString(1))&&(c.getInt(2)&Document.FLAG_DIR_SUPPORTS_CREATE)!=0,
                "Carpeta ocupada o no escribible");
        }
        return expected;
    }
    record Target(Uri preset,Uri control,String file){}
    static String engine(Recipe r){
        req(Profiles.usb(r),"Ruta USB no acreditada");
        return r.soundId().substring(0,r.soundId().lastIndexOf("-P"));
    }
    Uri location(Recipe r,boolean create)throws Exception{
        Uri parent=create?directory(lib.base,VERSION):child(lib.base,VERSION);
        if(Profiles.usb(r))parent=create?directory(parent,engine(r)):child(parent,engine(r));
        return create?directory(parent,r.soundId()):child(parent,r.soundId());
    }
    Target prepare(Recipe r,String id)throws Exception{
        String file=wav(r,id);
        Uri preset=location(r,true);
        // The small immutable catalog describes the append-only records. Never truncate a prior index.
        byte[] manifest=Proof.obj("schema","fm1.sound.directory/v1","firmware",VERSION,
            "firmwareSha",r.firmwareSha(),"state",r.soundId(),"witness",r.presetWitnessSha(),
            "records","_CONTROL/{uuid}/catalogo.json","seal","_CONTROL/{uuid}/ready-{uuid}.commit")
            .toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        boolean[] exists={false};
        each(preset,java.util.regex.Pattern.quote(RECORD),(n,u)->{
            req(Arrays.equals(manifest,Library.read(lib.resolver,u,4096)),"Conflicto de catálogo existente");
            exists[0]=true;
        });
        if(!exists[0])lib.put(preset,RECORD,r.soundId()+".json",manifest);
        Uri root=directory(preset,CONTROL);
        each(root,id,(n,u)->{throw new IllegalArgumentException("La toma ya existe");});
        return new Target(preset,directory(root,id),file);
    }
    void bind(String name,Uri u){
        Runtime rt=Runtime.getRuntime();
        req(rt.maxMemory()-rt.totalMemory()+rt.freeMemory()>24L*1048576,"Memoria insuficiente para el índice");
        req(lib.children.putIfAbsent(name,u)==null,"Identidad duplicada");
    }
    void scan()throws Exception{
        each(lib.base,"(ready|take|qa)-[A-Za-z0-9._-]{1,94}",this::bind);
        each(lib.base,java.util.regex.Pattern.quote(VERSION),(version,fw)->{
            each(fw,"LCD1-[0-9a-f]{16}(-P[234])?",this::scanPreset);
            each(fw,"USB-[0-9]{1,2}-[A-Z0-9]+",(engine,dir)->
                each(dir,engine+"-P[0-9]{1,2}-[A-Z0-9_]+",this::scanPreset));
        });
    }
    void scanPreset(String sound,Uri preset)throws Exception{
                each(preset,CONTROL,(control,root)->
                    each(root,UUID_RE,(id,dir)->{
                        String marker="ready-"+id+".commit";
                        each(dir,java.util.regex.Pattern.quote(marker),(name,u)->{
                            try{
                                Recipe r=Proof.decode(Library.read(lib.resolver,child(dir,RECORD),65536));
                                req(r.soundId().equals(sound),"Preset desplazado");
                                bind(marker,u);
                                bind("take-"+id+".json",child(dir,RECORD));
                                bind("take-"+id+".wav",child(preset,wav(r,id)));
                                for(String n:List.of("take-"+id+".stamps.json","qa-"+id+".wav","qa-"+id+".stamps.json"))
                                    bind(n,child(dir,n));
                            }catch(org.json.JSONException|FileNotFoundException e){lib.rejected++;}
                        });
                    }));
    }
}
