package org.mwave.seqtik.soundlab;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

public final class Worker extends Service implements Engine.Updates {
    private int failure;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Messenger port=new Messenger(new Handler(Looper.getMainLooper(),this::receive));
    private Messenger reply;
    private boolean running,sealing;
    private final Runnable kill=()->android.os.Process.killProcess(android.os.Process.myPid());
    private synchronized void stop(){
        if(running&&!sealing)kill.run();
    }
    private synchronized void seal(){
        sealing=true;
        update("Sellando WAV y marcador · ya no se puede cancelar");
    }
    private void send(int what,Bundle data){
        Message msg=Message.obtain(null,what);msg.setData(data);
        try{reply.send(msg);}catch(RemoteException e){stop();}
    }
    private void milestone(int completed){
        Bundle b=new Bundle();b.putInt("completed",completed);send(2,b);
    }
    public void metrics(String line){Bundle b=new Bundle();b.putString("meter",line);send(2,b);}
    public void update(String text){Bundle b=new Bundle();b.putString("text",text);send(2,b);}
    private synchronized boolean receive(Message msg){
        if(msg.what==0){stop();return true;}
        if(msg.replyTo==null)return true;
        if(running){
            Message error=Message.obtain(null,3);
            error.getData().putString("text","Servicio ocupado · vuelve a intentarlo");
            try{msg.replyTo.send(error);}catch(RemoteException ignored){}
            return true;
        }
        running=true;sealing=false;
        reply=msg.replyTo;
        Bundle job=msg.getData();
        failure=13;main.postDelayed(kill,180000);
        new Thread(null,()->work(job),"StockOffline",8*1024*1024).start();
        return true;
    }
    private void work(Bundle job){
        Bundle answer;
        try(FileOutputStream file=new FileOutputStream(new File(getNoBackupFilesDir(),"lease"),true);
            java.nio.channels.FileLock lease=file.getChannel().tryLock()){
            req(lease!=null,"Ocupado");
            answer=perform(job);
        }catch(Throwable e){
            answer=new Bundle();
            String reason=Lab.reason(e);
            if(reason.startsWith("Silencio")||reason.startsWith("Nivel de"))failure=16;
            answer.putInt("code",failure);
            answer.putString("text",Diagnostics.label(failure)+" · "+reason);
        }
        synchronized(this){
            main.removeCallbacks(kill);running=false;
            send(3,answer);
        }
    }
    private void loadDiscovery()throws Exception{
            File probe=new File(getApplicationInfo().nativeLibraryDir,"libdiscovery.so");
            req(probe.isFile()&&probe.length()<16777216&&
                DiscoveryPin.LIB.equals(hash(java.nio.file.Files.readAllBytes(probe.toPath()))),"Adaptador de catálogo alterado");
            System.load(probe.getAbsolutePath());
    }
    private Bundle perform(Bundle j)throws Exception{
        boolean owner=j.getBoolean("owner");
        String action=j.getString("action");
        boolean auto=j.getBoolean("auto");
        if(auto||j.getBoolean("sequence")||j.containsKey("lead")||j.containsKey("tail"))Batch.authorize();
        Bundle result=new Bundle();
        if("import".equals(action)){
            failure=10;result.putInt("code",1);
            update("Importación · leyendo FWSC y comprobando SHA-256…");
            Library.firmware(this,Uri.parse(j.getString("fw")));
            result.putBoolean("verified",true);
            result.putString("text","Firmware válido · iniciando análisis…");
            return result;
        }
        Library.admit(this,owner);
        Library lab=Policy.needsTree(action)?new Library(this,owner,Uri.parse(j.getString("tree",""))):null;
        if("scan".equals(action)||"play".equals(action)){
            update("Releyendo biblioteca…");
            lab.scan();
            if("play".equals(action)){
                String key=j.getString("key","");
                if(j.getBoolean("latest")&&key.isEmpty())key=lab.latest();
                byte[] wav=lab.playback(key);
                result.putString("played",key);
                Metrics m=new Metrics();m.append(wav,44);metrics(m.line());
                failure=14;
                int cuts=Preview.play(this,wav,this);
                result.putInt("code",cuts==0?4:6);
                result.putString("text",cuts==0?"Salida completada · confirma la escucha antes de validar":"Salida con cortes · repite la escucha");
                result.putBoolean("heard",cuts==0);
            }else{
                result.putInt("code",5);
                ArrayList<String> labels=new ArrayList<>(),keys=new ArrayList<>();
                result.putInt("files",lab.children.size());result.putInt("rejected",lab.rejected);
                List<Recipe> ordered=new ArrayList<>(lab.entries.values());
                ordered.sort(Comparator.comparing(Recipe::firmwareSha).thenComparing(Recipe::soundId)
                    .thenComparingInt(Recipe::note).thenComparingInt(Recipe::velocity));
                for(Recipe r:ordered){
                    if(keys.size()==128){
                        Bundle page=new Bundle();page.putStringArrayList("page",keys);page.putStringArrayList("titles",labels);
                        send(2,page);keys=new ArrayList<>();labels=new ArrayList<>();
                    }
                    keys.add(r.key());
                    labels.add("1.8.4 / "+Profiles.label(r)+" / "+r.soundId()+" / N"+r.note()+" V"+r.velocity()+" · "+
                        r.leadMs()+"/"+r.gateMs()+"/"+r.tailMs()+" ms");
                }
                result.putStringArrayList("keys",keys);result.putStringArrayList("labels",labels);
                result.putString("text",lab.entries.size()+" verificadas  ·  "+lab.rejected+" marcadores rechazados");
            }
            return result;
        }
        ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(mem);
        req(!mem.lowMemory&&mem.availMem>268435456L&&Library.free()>33554432L,"RAM o almacenamiento insuficiente");
        failure=11;
        update("Verificando de nuevo FWSC y motor JNI…");
        byte[] fw=Library.firmware(this,Uri.parse(j.getString("fw")));
        if("discover".equals(action)){
            FirmwareDiscovery profile=FirmwareDiscovery.open(this,hash(fw));
            profile.restore(j.getByteArray("ids"));
            loadDiscovery();
            update("Editor USB emulado · comprobando "+profile.count()+" presets sin extracción…");
            profile.checkDevice(fw);
            result.putInt("code",2);
            result.putString("text","Editor · "+profile.count()+" presets comprobados en sesión temporal · sin extracción");
            return result;
        }
        File lib=new File(getApplicationInfo().nativeLibraryDir,"liblab.so");
        req(lib.isFile(),"Falta liblab.so ARM64 en la instalación");
        req(lib.length()<16777216&&Pin.LIB.equals(hash(java.nio.file.Files.readAllBytes(lib.toPath()))),"Motor alterado");
        System.load(lib.getAbsolutePath());
        if("analyze".equals(action)){
            update("Felucca 1.8.4 verificada · arrancando en frío…");
            Engine e=new Engine(null,0,this);e.execute(fw);
            e.result.putInt("code",2);e.result.putString("text","LCD y DMA presentes · análisis sin sonido. Confirma la ruta CH1-4 de fábrica, luego extrae");
            return e.result;
        }
        req("capture".equals(action),"Operación inválida");
        Recipe r=Policy.recipe(j.getString("flash"),j.getString("witness"),j.getString("id"),
            j.getInt("note"),j.getInt("velocity"),j.getInt("gate"),j.getInt("lead",200),j.getInt("tail",800));
        failure=13;lab.scan();
        Recipe pilot=Policy.recipe(r.initialFlashSha(),r.presetWitnessSha(),r.soundId(),Profiles.part(r).pilotNote(),64,1000);
        boolean accepted=lab.entries.containsKey(pilot.key())&&pilot.key().equals(j.getString("approved"));
        req(!auto||accepted,"Piloto local pendiente");
        if(j.getBoolean("sequence")){
            req(Profiles.usb(r),"Plan sin preset USB");
            Policy.pilot(r,false);
        }
        Policy.pilot(r,accepted);

        if(Profiles.usb(r)){
            loadDiscovery();
            req(Profiles.part(r).channel()==1,"Solo pista 1 para USB");
        }
        if(r.runtimeSha().equals(RoutePin.LIB)){
            File route=new File(getApplicationInfo().nativeLibraryDir,"librouted.so");
            req(route.isFile()&&route.length()<16777216&&RoutePin.LIB.equals(hash(java.nio.file.Files.readAllBytes(route.toPath()))),"Adaptador de partes alterado");
            System.load(route.getAbsolutePath());
        }
        if(r.runtimeSha().equals(TimedPin.LIB)){
            File timed=new File(getApplicationInfo().nativeLibraryDir,"libtimed.so");
            req(timed.isFile()&&timed.length()<16777216&&TimedPin.LIB.equals(hash(java.nio.file.Files.readAllBytes(timed.toPath()))),"Adaptador alterado");
            System.load(timed.getAbsolutePath());
        }
        req(!Policy.exists(r,lab.entries.keySet())&&lab.index.select(r.key())==null,"Ya existe esta toma · verifica la biblioteca y escúchala");
        req(lab.rejected==0,"Biblioteca en conflicto · verifica los marcadores");
        milestone(1);failure=12;
        Engine a=new Engine(r,1,this),b=new Engine(r,2,this);
        update("1/2 · restaurando estado inicial");
        a.execute(fw);milestone(2);
        main.removeCallbacks(kill);main.postDelayed(kill,180000);
        update("2/2 · nuevo arranque limpio");
        b.execute(fw);milestone(3);
        update("Comparando PCM, ciclos y relectura SAF…");
        lab.commit(r,a,b,this::seal,()->{failure=13;update("WAV · guardando y releyendo en la carpeta local…");});
        result.putString("last",r.key());result.putInt("code",3);
        result.putString("text","WAV verificado · pulsa Escuchar última toma válida");
        result.putBoolean("committed",true);
        return result;
    }
    @Override public IBinder onBind(Intent intent){return port.getBinder();}
    @Override public boolean onUnbind(Intent intent){stop();return false;}
}
