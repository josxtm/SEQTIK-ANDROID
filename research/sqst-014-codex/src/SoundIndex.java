package org.mwave.seqtik.soundlab;

import android.net.Uri;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static android.provider.DocumentsContract.*;
import org.json.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** Rebuildable private snapshot. Never authorizes a WAV without checking the live seal. */
final class SoundIndex {
    record Row(Recipe recipe,String attempt,boolean organized){
        String bank(){
            Recipe r=recipe;
            return Policy.digest(r.firmwareSha()+r.initialFlashSha()+r.presetWitnessSha()+r.setupRecipeSha()
                +r.runtimeSha()+r.soundId()+"/"+r.leadMs()+"/"+r.gateMs()+"/"+r.tailMs());
        }
        String label(){
            return Profiles.label(recipe)+" · "+recipe.gateMs()+" ms · "+bank().substring(0,8);
        }
    }
    private final Library lib;
    private final AtomicFile file;
    final Map<String,Row> rows=new TreeMap<>();
    SoundIndex(Library lib){
        this.lib=lib;
        file=new AtomicFile(new File(lib.ctx.getNoBackupFilesDir(),"index7-"+Policy.digest(lib.tree.toString())));
    }
    void add(Recipe r,CommitIndex.Marker m){
        boolean organized=!getDocumentId(lib.children.get(m.wavName())).equals(lib.prefix+m.wavName());
        rows.put(r.key(),new Row(r,m.attempt(),organized));
    }
    void save()throws Exception{
        FileOutputStream out=file.startWrite();
        try{
            for(Row item:rows.values()){
                Recipe r=item.recipe;
                byte[] line=(new JSONArray().put(r.key()).put(item.attempt).put(item.organized)
                    .put(r.initialFlashSha()).put(r.presetWitnessSha()).put(r.soundId())
                    .put(r.note()).put(r.velocity()).put(r.gateMs()).put(r.leadMs()).put(r.tailMs()).put(r.runtimeSha())+"\n").getBytes(UTF_8);
                out.write(line);
            }
            file.finishWrite(out);
        }catch(Exception e){file.failWrite(out);throw e;}
    }
    void load()throws Exception{
        rows.clear();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(file.openRead(),UTF_8))){
            String line;
            while((line=in.readLine())!=null){
                req(line.length()<1024,"Índice dañado");
                JSONArray j=new JSONArray(line);
                Recipe r=Policy.recipe(j.getString(3),j.getString(4),j.getString(5),j.getInt(6),
                    j.getInt(7),j.getInt(8),j.getInt(9),j.getInt(10));
                if(j.length()==12)r=Policy.stored(r,j.getString(11));
                String id=j.getString(1);
                req(id.matches(TreeStore.UUID_RE)&&r.key().equals(j.getString(0))
                    &&rows.put(r.key(),new Row(r,id,j.getBoolean(2)))==null,"Índice incoherente");
            }
        }
    }
    byte[] verified(Row item)throws Exception{
        TreeStore store=new TreeStore(lib);
        Recipe r=item.recipe;
        String id=item.attempt;
        Uri dir=lib.base,preset=lib.base;
        if(item.organized){
            preset=store.location(r,false);
            dir=store.child(store.child(preset,TreeStore.CONTROL),id);
        }
        String name="ready-"+id+".commit";
        CommitIndex.Marker m=CommitIndex.Marker.parse(Library.read(lib.resolver,store.child(dir,name),512));
        req(name.equals(m.markerName())&&m.recipeKey().equals(r.key()),"Índice obsoleto · verifica la biblioteca");
        lib.children.clear();
        store.bind(m.wavName(),store.child(preset,item.organized?TreeStore.wav(r,id):m.wavName()));
        store.bind(m.sidecarName(),store.child(dir,item.organized?TreeStore.RECORD:m.sidecarName()));
        for(String n:List.of(m.stampsName(),"qa-"+id+".wav","qa-"+id+".stamps.json"))store.bind(n,store.child(dir,n));
        byte[] wav=lib.get(m.wavName(),2647124);
        Proof p=lib.verify(m,wav);
        req(r.equals(p.recipe),"Receta alterada");
        return wav;
    }
}
