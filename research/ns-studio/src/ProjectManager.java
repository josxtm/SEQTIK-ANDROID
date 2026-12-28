// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Main-thread project lifecycle and private autosave writer. No audio owner
 * calls, no SAF writes from Autosave, no global service/WorkManager. */
final class ProjectManager {
    static final long DEFAULT_MS=30_000, DEBOUNCE_MS=2_000, POLL_MS=1_000;
    private static final String ENABLED="project.autosave.enabled",INTERVAL="project.autosave.ms",RECENT="project.recent.v1";
    private static final int RECENT_LIMIT=8;
    record Recent(String name,String location,String file,String tree,long at){}
    private final Studio s;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ThreadPoolExecutor io=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(4),r->{
        Thread t=new Thread(r,"SeqtikDraftIO");t.setDaemon(true);return t;
    });
    private DraftStore store;
    private SharedPreferences prefs;
    private String session=UUID.randomUUID().toString(),cleanHash="",draftHash="",observedHash="",queuedHash="";
    private boolean ready,foreground,closed,saved,dirty,enabled=true,error,switching,initialScan,manualPending,recoverRead;
    private long changedAt,dirtySince,retryAfter,interval=DEFAULT_MS;
    private int writes;
    private final ArrayList<Recent> recent=new ArrayList<>();
    private final Runnable timer=new Runnable(){public void run(){if(!ready||closed||!foreground)return;observeAt(SystemClock.elapsedRealtime(),false);main.postDelayed(this,POLL_MS);}};
    ProjectManager(Studio s){this.s=s;}
    void start()throws Exception{
        if(ready)return;prefs=s.getPreferences(Activity.MODE_PRIVATE);
        enabled=prefs.getBoolean(ENABLED,true);interval=prefs.getLong(INTERVAL,DEFAULT_MS);
        if(interval!=15_000&&interval!=30_000&&interval!=60_000)interval=DEFAULT_MS;
        Set<Integer> ids=Set.copyOf(s.sounds.keySet());
        ProjectBackup pb=new ProjectBackup(Set.of(Plan.DSP,Pin.R1,Plan.R2,Plan.NS006),ids,Plan::wav,ProjectBackupUi::syncAndroidDir);
        java.nio.file.Path root=s.getFilesDir().toPath();store=new DraftStore(root,bytes->pb.validateProject(root,bytes),ProjectBackupUi::syncAndroidDir);
        loadRecent();ready=true;newBaseline(s.autosaveSnapshot(),false);
    }
    void resume(){
        if(!ready||closed)return;foreground=true;main.removeCallbacks(timer);main.postDelayed(timer,POLL_MS);
        if(!initialScan){initialScan=true;if(java.nio.file.Files.exists(store.directory(),java.nio.file.LinkOption.NOFOLLOW_LINKS))scan(true);}
    }
    void pause(){
        if(!ready||closed)return;foreground=false;main.removeCallbacks(timer);observeAt(SystemClock.elapsedRealtime(),true);
    }
    void close(){closed=true;foreground=false;main.removeCallbacksAndMessages(null);io.shutdown();}
    boolean enabled(){return enabled;}long interval(){return interval;}
    void configure(boolean on,long ms){
        Plan.req(ms==15_000||ms==30_000||ms==60_000,"Intervalo no válido");
        enabled=on;interval=ms;prefs.edit().putBoolean(ENABLED,on).putLong(INTERVAL,ms).apply();
        dirtySince=SystemClock.elapsedRealtime();s.screen.invalidate();
    }
    boolean dirty(){return dirty;}
    String state(){
        if(!ready)return "Sin guardar";
        if(!dirty)return saved?"Guardado":"Nuevo · sin guardar";
        if(!enabled)return "Modificado · Autosave desactivado";
        if(error)return "Modificado · borrador no confirmado";
        if(writes>0)return "Modificado · guardando borrador";
        if(draftHash.equals(observedHash))return "Modificado · borrador guardado";
        return "Modificado · sin guardar";
    }
    String statusNow(){observeAt(SystemClock.elapsedRealtime(),false);return state();}
    private AutosavePort.Snapshot observe(long now)throws Exception{
        AutosavePort.Snapshot snap=s.autosaveSnapshot();String hash=snap.sha256();
        if(!hash.equals(observedHash)){
            changedAt=now;observedHash=hash;
            if(!dirty||draftHash.equals(cleanHash)||dirtySince<0)dirtySince=now;
        }
        boolean was=dirty;dirty=!hash.equals(cleanHash);
        if(dirty&&!was)dirtySince=now;
        if(!dirty){dirtySince=-1;error=false;}
        return snap;
    }
    /** UI thread, injected monotonic time only for tests. Reads current model
     * on UI; immutable bytes on worker. No render clock or audio callbacks. */
    void observeAt(long now,boolean force){
        if(!ready||closed)return;
        String old=state();
        try{
            AutosavePort.Snapshot snap=observe(now);
            if(enabled&&dirty&&!switching&&!manualPending&&!recoverRead&&!s.backupBusy()&&!snap.sha256().equals(draftHash)&&!snap.sha256().equals(queuedHash)&&
                (force||(writes==0&&now>=retryAfter&&now-dirtySince>=interval&&(now-changedAt>=DEBOUNCE_MS||now-dirtySince>=interval+DEBOUNCE_MS)))){
                if(writes<2)checkpoint(snap,session,null);
            }
        }catch(Exception e){dirty=true;error=true;}
        if(!old.equals(state())&&s.screen!=null)s.screen.invalidate();
    }
    private void post(Runnable r){main.post(()->{if(!closed&&!s.isDestroyed()&&!s.isFinishing())r.run();});}
    private void checkpoint(AutosavePort.Snapshot snap,String token,java.util.function.Consumer<Boolean> done){
        writes++;queuedHash=snap.sha256();
        try{io.execute(()->{
            boolean ok=false;try{store.write(token,snap,Math.max(1,System.currentTimeMillis()),DraftStore.NO_FAULT);ok=true;}
            catch(Exception e){android.util.Log.w("SeqtikDraft","Borrador no confirmado",e);}
            boolean result=ok;post(()->{
                writes--;if(queuedHash.equals(snap.sha256()))queuedHash="";
                if(token.equals(session)){if(result){draftHash=snap.sha256();error=false;retryAfter=0;dirtySince=SystemClock.elapsedRealtime();}else{error=true;retryAfter=SystemClock.elapsedRealtime()+interval;}}
                s.screen.invalidate();if(done!=null)done.accept(result);
            });
        });}catch(RejectedExecutionException e){writes--;queuedHash="";error=true;retryAfter=SystemClock.elapsedRealtime()+interval;if(done!=null)done.accept(false);}
    }
    private void newBaseline(AutosavePort.Snapshot snap,boolean exists){
        session=UUID.randomUUID().toString();cleanHash=observedHash=snap.sha256();draftHash="";queuedHash="";dirty=false;saved=exists;error=false;
        dirtySince=-1;retryAfter=0;changedAt=SystemClock.elapsedRealtime();s.screen.invalidate();
    }
    void opened(byte[] data,Recent item)throws Exception{
        if(!ready)return;newBaseline(s.autosaveSnapshot(),true);remember(item);
    }
    void newProject()throws Exception{if(ready)newBaseline(s.autosaveSnapshot(),false);}
    void manualSaved(byte[] data,Recent item)throws Exception{
        if(!ready)return;
        cleanHash=Plan.sha(data);saved=true;remember(item);
        AutosavePort.Snapshot snap=observe(SystemClock.elapsedRealtime());
        if(snap.sha256().equals(cleanHash)){
            String token=session;boolean retire=!draftHash.isEmpty()||writes>0;draftHash="";error=false;
            // FIFO after in-flight writes, before any future snapshots.
            try{if(retire)io.execute(()->{try{store.clear(token);}catch(IOException e){android.util.Log.w("SeqtikDraft","No se retiró borrador anterior",e);}});}
            catch(RejectedExecutionException ignored){}
        }
        s.screen.invalidate();
    }
    private void discardPrompt(Studio.Action action,String reason){
        SeqDialog d=new SeqDialog(s,"Cambios sin guardar");
        d.paragraph(reason+" Si continúas, se conservará el último borrador verificado, pero no los cambios posteriores.");
        d.footer("Continuar",()->{s.idle();action.run();});d.showWindow();
    }
    /** No project switch until dirty outgoing snapshot is sealed; if user
     * changes the project while IO is pending, leave the current one alone. */
    void beforeSwitch(Studio.Action action)throws Exception{
        s.idle();Plan.req(!s.backupBusy()&&!switching&&!manualPending&&!recoverRead,"Espera a que termine el almacenamiento");
        if(!ready){action.run();return;}
        AutosavePort.Snapshot snap=observe(SystemClock.elapsedRealtime());
        if(!dirty||snap.sha256().equals(draftHash)){action.run();return;}
        if(!enabled){discardPrompt(action,"Autosave está desactivado.");return;}
        switching=true;String token=session;
        checkpoint(snap,token,ok->s.safe(()->{
            switching=false;
            if(!token.equals(session)||!s.autosaveSnapshot().sha256().equals(snap.sha256())||s.output!=null){s.msg("El proyecto cambió; vuelve a elegir Abrir o Nuevo.");return;}
            if(ok)action.run();else discardPrompt(action,"No se pudo confirmar el borrador.");
        }));
    }
    /** Manual save wins after any queued draft write finishes. The user's
     * requested save still runs in UI, with R10 lock and explicit overwrite. */
    void whenStorageReady(Studio.Action action)throws Exception{
        Plan.req(!switching&&!manualPending&&!recoverRead,"Cambio o guardado en curso");
        if(writes==0&&io.getActiveCount()==0&&io.getQueue().isEmpty()){action.run();return;}
        String token=session;manualPending=true;
        try{io.execute(()->post(()->s.safe(()->{
            manualPending=false;
            Plan.req(token.equals(session)&&!switching,"Proyecto cambiado; vuelve a guardar");action.run();
        })));}catch(RejectedExecutionException e){manualPending=false;throw new IOException("Espera al borrador y vuelve a guardar",e);}
    }
    void menu(){
        String st=statusNow();SeqDialog d=new SeqDialog(s,"PROYECTOS · "+s.slot,true);
        d.paragraph(s.projectLocation+"\n"+st);
        d.grid(List.of(SeqDialog.card("Nuevo","new",s.screen::newProject),SeqDialog.card("Abrir","open",()->s.files(false)),
            SeqDialog.card("Guardar","save",()->s.files(true)),SeqDialog.card("Guardar como","save",s::saveAs),
            SeqDialog.card("Recientes","open",this::recentMenu),SeqDialog.card("Recuperar borrador","open",()->scan(false)),
            SeqDialog.card("Copias locales","save",s::projectBackups),SeqDialog.card("Autosave","settings",this::settings)),4);
        d.showWindow();
    }
    void settings(){
        SeqDialog d=new SeqDialog(s,"Autosave local");
        d.paragraph("Los borradores quedan solo en el almacenamiento privado de esta instalación. No se exportan ni sustituyen el guardado manual. Usa Copias locales para trasladarlos a otra versión.");
        d.add(d.toggleControl("Autosave",enabled,on->configure(on,interval)));
        d.label("Intervalo si hay cambios");
        d.grid(List.of(SeqDialog.caption("15 s","", "save",interval==15_000,()->configure(enabled,15_000)),
            SeqDialog.caption("30 s","", "save",interval==30_000,()->configure(enabled,30_000)),
            SeqDialog.caption("60 s","", "save",interval==60_000,()->configure(enabled,60_000))),3);
        d.paragraph("Hasta cuatro proyectos con dos revisiones cada uno; recupera un borrador como proyecto nuevo.");d.showWindow();
    }
    void scan(boolean startup){
        if(!ready||closed)return;
        try{io.execute(()->{
            try{DraftStore.Scan found=store.scan();post(()->{
                if(startup){
                    if(!found.drafts().isEmpty()&&foreground&&!dirty){SeqDialog d=new SeqDialog(s,"Hay borradores locales recuperables");
                        d.paragraph("Puedes recuperarlos como proyectos independientes. No se modifica ningún original.");
                        d.footer("Revisar",()->showDrafts(found));d.showWindow();}
                }else showDrafts(found);
            });}catch(Exception e){if(!startup)post(()->s.msg("No se pudieron leer los borradores; conserva tus proyectos."));}
        });}catch(RejectedExecutionException e){if(!startup)s.msg("Almacenamiento ocupado");}
    }
    private void showDrafts(DraftStore.Scan found){
        if(found.drafts().isEmpty()){s.notice("Recuperación",found.rejected()>0?"No hay borradores íntegros. Los proyectos originales permanecen intactos.":"No hay borradores locales.");return;}
        String[] labels=found.drafts().stream().map(d->d.snapshot().projectName()+" · "+java.time.Instant.ofEpochMilli(d.created()).toString().substring(0,16).replace('T',' ')+" UTC").toArray(String[]::new);
        s.choose("Recuperar borrador verificado",labels,i->s.safe(()->{
            DraftStore.Draft d=found.drafts().get(i);String n=d.snapshot().projectName().replaceAll("[^\\p{L}0-9 _-]","_").trim();
            if(n.isBlank())n="Proyecto";
            String base=n.substring(0,Math.min(27,n.length())).trim()+" recuperado "+d.session().substring(0,8);
            String suggestion=s.suggestDraftName(d.snapshot().project(),base);
            s.edit("Recuperar copia (sin sobrescribir)",suggestion,name->recover(d,name));
        }));
    }
    void recover(DraftStore.Draft draft,String name)throws Exception{
        s.idle();Plan.req(BackupTransfer.projectName(name),"Nombre de destino inválido");
        Plan.req(!switching&&!manualPending&&!recoverRead&&!s.backupBusy(),"Almacenamiento ocupado");
        // Verify selected record before checkpointing outgoing project: rotation
        // must not erase the selected oldest draft before we can recover it.
        String token=session;String initial=s.autosaveSnapshot().sha256();recoverRead=true;
        try{io.execute(()->{
            try{DraftStore.Draft verified=store.reread(draft.session(),draft.sequence());post(()->s.safe(()->{
                recoverRead=false;
                Plan.req(token.equals(session)&&initial.equals(s.autosaveSnapshot().sha256())&&s.output==null,"El proyecto cambió; vuelve a recuperar");
                beforeSwitch(()->s.restoreDraft(verified.snapshot().project(),name));
            }));}catch(Exception e){post(()->{recoverRead=false;s.msg("Borrador alterado, ausente o con WAV no disponibles.");});}
        });}catch(RejectedExecutionException e){recoverRead=false;s.msg("Almacenamiento ocupado");}
    }
    private static boolean valid(Recent r){
        return r.name()!=null&&r.name().length()<=128&&r.location()!=null&&r.location().length()<=2048&&r.file()!=null&&r.file().endsWith(".seq")&&BackupTransfer.projectName(r.file().substring(0,r.file().length()-4))&&r.at()>0&&
            (r.tree()==null||ProjectBackupUi.localTree(r.tree())!=null);
    }
    private void loadRecent(){
        try{JSONArray a=new JSONArray(prefs.getString(RECENT,"[]"));for(int i=0;i<Math.min(a.length(),RECENT_LIMIT);i++){
            JSONObject x=a.getJSONObject(i);Recent r=new Recent(x.getString("name"),x.getString("location"),x.getString("file"),x.isNull("tree")?null:x.getString("tree"),x.getLong("at"));
            if(valid(r))recent.add(r);
        }}catch(Exception e){recent.clear();}
    }
    private void remember(Recent item){
        if(item==null||!valid(item))return;
        recent.removeIf(x->x.file().equals(item.file())&&Objects.equals(x.tree(),item.tree()));recent.add(0,item);
        while(recent.size()>RECENT_LIMIT)recent.remove(recent.size()-1);
        try{JSONArray a=new JSONArray();for(Recent r:recent)a.put(new JSONObject().put("name",r.name()).put("location",r.location()).put("file",r.file()).put("tree",r.tree()==null?JSONObject.NULL:r.tree()).put("at",r.at()));prefs.edit().putString(RECENT,a.toString()).apply();}
        catch(JSONException e){android.util.Log.w("SeqtikDraft","No se guardaron recientes",e);}
    }
    List<Recent> recents(){return List.copyOf(recent);}
    void recentMenu(){
        List<Recent> list=recents();
        if(list.isEmpty()){s.notice("Recientes","Todavía no hay proyectos abiertos o guardados.");return;}
        String[] labels=list.stream().map(r->r.name()+" · "+r.location()).toArray(String[]::new);
        s.choose("Proyectos recientes",labels,i->s.safe(()->{
            Recent r=list.get(i);if(r.tree()==null)s.openInternalName(r.file());else s.openRecentExternal(r.tree(),r.file());
        }));
    }
}
