// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.DocumentsContract;
import android.widget.*;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.*;
import static org.mwave.seqtik.soundlab.Plan.*;

public class Studio extends Activity {
    Plan project=initial();
    private final ProjectBackupUi projectBackupUi=new ProjectBackupUi(this);
    final ProjectManager projects=new ProjectManager(this);
    final CompositionUi composition=new CompositionUi(this);
    final RhythmUi rhythm=new RhythmUi(this);
    final ArrangerUi arranger=new ArrangerUi(this);
    final AutomationUi automationUi=new AutomationUi(this);
    final CatalogUi catalogUi=new CatalogUi(this);
    final ProductionUi production=new ProductionUi(this);
    final ConnectUi connect=new ConnectUi(this);
    final UniverseUi universe=new UniverseUi(this);
    boolean backupBusy(){return projectBackupUi.busy();}
    void projectsMenu(){projects.menu();}
    void projectBackups(){projectBackupUi.menu();}
    @Override protected void onDestroy(){cancelInspection();if(audition!=null&&audition.isQa())quiet();connect.close();composition.close();if(dock!=null)dock.shutdown();projects.close();projectBackupUi.close();super.onDestroy();}
    final LinkedHashMap<Integer,String> engines=new LinkedHashMap<>(),sounds=new LinkedHashMap<>();
    final Deque<String> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    Desk screen;
    final AppearanceUi appearance=new AppearanceUi(this);
    final PerformancePad pads=new PerformancePad(this);
    PanelDock dock;
    Output output,last;
    // Parameter inspection is NOT the transport. It shares the serial native
    // owner, but carries a pinned model/track and can be superseded safely.
    Output inspection;
    Plan inspectionProject;Track inspectionTrack;int inspectionLane=-1,inspectionId,inspectionParam;
    void cancelInspection(){
        if(inspection!=null)inspection.stop=true;
        inspection=null;inspectionProject=null;inspectionTrack=null;inspectionLane=-1;
    }
    void settleStopped(){
        Output old=output;
        if(old!=null&&old.modelIdle()){
            output=null;last=old;pendingParams.clear();
            contactOutputs.values().removeIf(v->v==old);record=false;
        }
    }
    void instrumentIdle(){
        settleStopped();
        req(output==null,output!=null&&output.offline!=null?"Exportación en curso: espera su cierre":"Cambio de instrumento durante PLAY/PAUSA: STOP una vez. Felucca libera voces globalmente y los contextos DSP están fijados a la sesión.");
    }
    boolean targetCurrent(Plan snapshot,Track target,int index,int instrument){
        return project==snapshot&&lane==index&&index>=0&&index<project.tracks.size()
            &&project.tracks.get(index)==target&&target.id==instrument;
    }
    int lane,tool=1,step=960,zoom=8,bar,index=-1,first;
    boolean loop,grid=true,snap=true,light,record,follow=true;
    boolean panelExpanded=true;
    boolean fullscreen;
    boolean isFullscreen(){return fullscreen;}
    void toggleFullscreen(){
        fullscreen=!fullscreen;saveGuiPreferences();applyFullscreen();
    }
    void setLight(boolean value){appearance.setMode(value);}
    void setPreview(boolean value){
        screen.roll.listen=value;if(!value)quiet();saveGuiPreferences();screen.invalidate();
    }
    void setEntryVelocity(int value){
        req(value>=1&&value<=127,"Velocidad MIDI fuera de rango");
        screen.roll.vel=value;saveGuiPreferences();screen.invalidate();
    }
    Overlap.Mode overlap=Overlap.Mode.TRIM;
    void overlapMode(Overlap.Mode mode){overlap=mode;saveGuiPreferences();}
    List<Note> resolveNotes(int lane,List<Note> next){
        return Overlap.resolve(project.tracks.get(lane).notes,next,overlap);
    }
    void saveGuiPreferences(){
        if(screen==null)return;
        getPreferences(MODE_PRIVATE).edit().putBoolean("fullscreen",fullscreen)
            .putBoolean("light",light).putBoolean("preview",screen.roll.listen)
            .putInt("verticalSensitivity",screen.roll.verticalSensitivity).putInt("entryVelocity",screen.roll.vel).putString("overlap",overlap.name()).apply();
    }
    void restoreGuiPreferences(){
        SharedPreferences p=getPreferences(MODE_PRIVATE);
        fullscreen=p.getBoolean("fullscreen",true);
        light=p.getBoolean("light",false);
        screen.roll.listen=p.getBoolean("preview",true);
        screen.roll.vel=Edit.clamp(p.getInt("entryVelocity",96),1,127);screen.roll.verticalSensitivity=Edit.clamp(p.getInt("verticalSensitivity",60),20,150);
        try{overlap=Overlap.Mode.valueOf(p.getString("overlap","TRIM"));}catch(Exception invalid){overlap=Overlap.Mode.TRIM;}
    }
    void applyFullscreen(){
        android.view.WindowInsetsController c=getWindow().getInsetsController();
        if(c==null)return;
        c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if(fullscreen)c.hide(android.view.WindowInsets.Type.systemBars());
        else c.show(android.view.WindowInsets.Type.systemBars());
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)applyFullscreen();
        else {pads.cancel();if(audition!=null&&audition.isQa())quiet();}
    }
    @Override protected void onResume(){super.onResume();applyFullscreen();projects.resume();}
    final Map<Integer,LiveParams.Change> pendingParams=new HashMap<>();
    Output audition;
    String qaLast="Sin escucha QA ejecutada";
    String slot="Proyecto";
    Track track(){return project.tracks.get(lane);}
    String instrumentName(int id){return Dsp008Catalog.label(id,sounds.getOrDefault(id,"N/D"));}
    void chooseDsp(Dsp008Catalog.Engine e)throws Exception{
        instrumentIdle();Track t=track();if(t.id==e.id()&&!t.pcm())return;req(t.notes.stream().noneMatch(n->n.pitches().contains(0)),"MIDI 0 solo en PCM; modifica esas notas antes de cambiar instrumento");req(t.notes.stream().allMatch(n->n.pitches().stream().allMatch(k->FmxManifest.note(e.id(),k))),"DRUM: modifica notas ajenas antes de asignar");req(project.automation.stream().noneMatch(a->a.lane()==lane),"Elimina automatización antes de cambiar instrumento");remember();quiet();t.id=e.id();t.file="";t.trim=null;FmxManifest.loadTrack(t);screen.roll.e.clear();screen.roll.open(screen.roll.drum()?Roll.DRUMS:Roll.PIANO);msg(FmxManifest.fmx(e.id())?"FMX asignado · experimental":"Instrumento DSP008 asignado · experimental");if(screen.roll.listen&&tablet())preview(List.of(Dsp008Catalog.drum(e.id())?36:60),screen.roll.vel,false);
    }
    interface Action{void run()throws Exception;}
    void safe(Action a){try{a.run();}catch(Exception e){msg(e.getMessage()==null?e.toString():e.getMessage());}screen.invalidate();}
    android.widget.Toast currentToast;
    void msg(String text){SeqDialog.toast(this,text);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        screen=new Desk(this);
        restoreGuiPreferences();
        appearance.restore();composition.loadSettings();rhythm.loadSettings();dock=new PanelDock(this,screen);setContentView(dock.root);
        screen.post(this::applyFullscreen);
        safe(()->{
            JSONArray a=new JSONObject(new String(read(getAssets().open("catalog.json"),64000),"UTF-8")).getJSONArray("engines");
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);int id=o.getInt("engineId");
                engines.put(id,o.getString("name"));JSONArray p=o.getJSONArray("presets");
                for(int j=0;j<p.length();j++)sounds.put(id*256+p.getJSONObject(j).getInt("presetId"),p.getJSONObject(j).getString("name"));
            }
            req(engines.size()==10&&sounds.size()==62,"Catálogo incorrecto");projects.start();
        });
    }
    @Override public void onBackPressed(){if(dock!=null&&dock.back())return;super.onBackPressed();}
    boolean tablet(){return Build.PRODUCT.equalsIgnoreCase("T60_Pro_EEA")&&android.os.Process.is64Bit()&&Build.SUPPORTED_ABIS[0].equals("arm64-v8a");}
    void idle(){settleStopped();req(output==null,"Detén la reproducción antes de editar");}
    boolean canEdit(){return output==null||output.modelIdle()||output.liveEditable()&&project.arrangement==null;}
    void editReady(){settleStopped();req(canEdit(),"Edición no disponible: espera PLAY o materializa clips");}
    void boundHistory(Deque<String> stack){long chars=0;for(String x:stack)chars+=x.length();while(stack.size()>32||stack.size()>1&&chars>(32L<<20)){chars-=stack.removeLast().length();}}
    void pushUndo(String snapshot){undo.push(snapshot);boundHistory(undo);redo.clear();}
    // All note edits, including recorded groups, publish a complete revision
    // before replacing the UI model. A rejected edit leaves history intact.
    void editNotes(Map<Integer,List<Note>> replacements)throws Exception{
        editReady();String before=project.save();Plan candidate=open(before,sounds.keySet());
        Map<Integer,List<Note>> resolved=new LinkedHashMap<>();boolean changed=false,adjusted=false;
        for(var e:replacements.entrySet()){
            int lane=e.getKey();List<Note> next=resolveNotes(lane,e.getValue());
            adjusted|=!next.equals(e.getValue());changed|=!next.equals(project.tracks.get(lane).notes);
            candidate.replaceNotes(lane,next);resolved.put(lane,next);
        }
        if(!changed)return;
        if(output!=null)output.publishScore(candidate);
        pushUndo(before);
        for(var e:resolved.entrySet())project.tracks.get(e.getKey()).notes=new ArrayList<>(e.getValue());
        if(adjusted){screen.roll.e.clear();msg("Solapes: "+Overlap.LABELS[overlap.ordinal()]+" · puedes deshacer");}
    }
    void remember()throws Exception{
        idle();pushUndo(project.save());
    }
    void history(boolean back)throws Exception{
        editReady();Deque<String> from=back?undo:redo,to=back?redo:undo;
        if(from.isEmpty())return;
        Plan candidate=open(from.peek(),sounds.keySet());
        if(output!=null){
            req(candidate.tracks.size()==project.tracks.size()&&candidate.master==project.master&&candidate.bpm==project.bpm&&candidate.automation.equals(project.automation)&&candidate.arrangement==null,"Historial estructural: detén PLAY");
            for(int i=0;i<project.tracks.size();i++){Track a=project.tracks.get(i),b=candidate.tracks.get(i);req(a.id==b.id&&a.file.equals(b.file)&&a.root==b.root&&Objects.equals(a.trim,b.trim)&&a.name.equals(b.name)&&a.volume==b.volume&&a.pan==b.pan&&a.mute==b.mute&&a.solo==b.solo&&Arrays.equals(a.params,b.params),"Historial de instrumento/mezcla: detén PLAY");}
            output.publishScore(candidate);
        }
        to.push(project.save());boundHistory(to);from.pop();project=candidate;
        quiet();screen.roll.cancel();screen.roll.e.clear();
        lane=Math.min(lane,project.tracks.size()-1);first=lane/6*6;
        if(screen.roll.mode==Roll.DRUMS&&!screen.roll.drum())screen.roll.mode=Roll.PIANO;
    }
    void reset(Plan p){pads.cancel();if(dock!=null)dock.closeAll();screen.roll.open(0);screen.roll.resetViews();screen.roll.e.clear();screen.roll.cursor=0;project=p;index=-1;first=lane=bar=0;last=null;record=false;}
    android.content.Context dialogContext(){
        int id=getResources().getIdentifier(light?"SeqtikDialogLight":"SeqtikDialogDark","style",getPackageName());
        return new android.view.ContextThemeWrapper(this,id!=0?id:(light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert));
    }
    void choose(String title,String[] names,java.util.function.IntConsumer action){
        SeqDialog d=new SeqDialog(this,title,true);if(dock!=null&&dock.navigationParent!=null&&dock.navigationParent.matches("chords|arp|rhythm|swing|humanizer|generative|parameter.*"))d.floating("choice");d.selection(names,action);d.showWindow();
    }
    void notice(String title,String message){SeqDialog.message(this,title,message);}
    void pickTrack(java.util.function.IntConsumer action){pickTrack(action,lane/16);}
    void pickTrack(java.util.function.IntConsumer action,int page){
        Plan snapshot=project;int pages=(project.tracks.size()+15)/16;int current=Math.max(0,Math.min(pages-1,page));SeqDialog d=new SeqDialog(this,"Pistas · "+project.tracks.size(),true);d.floating("track-picker");
        ArrayList<SeqDialog.Card> cards=new ArrayList<>();
        for(int i=current*16;i<Math.min(project.tracks.size(),(current+1)*16);i++){
            int index=i;Track t=project.tracks.get(i);
            String sound=t.pcm()?"PCM · "+Edit.name(t.root):instrumentName(t.id);
            cards.add(new SeqDialog.Card(t.name,sound+(t.mute?" · M":"" )+(t.solo?" · S":""),"",t,i,i==lane,()->{req(project==snapshot&&index<project.tracks.size()&&project.tracks.get(index)==t,"Proyecto/pista cambiado");action.accept(index);d.dismiss();}));
        }
        d.label("Página "+(current+1)+" / "+pages);d.grid(cards,4);
        ArrayList<SeqDialog.Card> nav=new ArrayList<>();
        if(current>0)nav.add(SeqDialog.card("Anterior","tracks",()->{d.dismiss();pickTrack(action,current-1);}));
        if(current+1<pages)nav.add(SeqDialog.card("Siguiente","tracks",()->{d.dismiss();pickTrack(action,current+1);}));
        if(!nav.isEmpty())d.grid(nav,2);d.showWindow();
    }
    interface TextEdit{void apply(String text)throws Exception;}
    void edit(String title,String initial,TextEdit action){
        SeqDialog d=new SeqDialog(this,title);
        EditText text=d.input(initial);d.add(text);d.footer("Aceptar",()->action.apply(text.getText().toString().trim()));d.showWindow();
    }
    void renameTrack(int i){
        idle();req(i>=0&&i<project.tracks.size(),"Pista inválida");
        Plan snapshot=project;Track target=snapshot.tracks.get(i);
        edit("Renombrar pista",target.name,n->{
            idle();req(snapshot==project&&i<project.tracks.size()&&project.tracks.get(i)==target,"La pista ha cambiado");
            req(!n.isEmpty()&&n.length()<=18&&!n.codePoints().anyMatch(Character::isISOControl),"1–18 caracteres sin controles");
            if(n.equals(target.name))return;
            remember();target.name=n;
        });
    }
    String projectLocation="Sin guardar · proyecto nuevo";
    void files(boolean save){idle();if(save)projectBackupUi.saveMenu(false);else projectBackupUi.openMenu();}
    void saveAs(){idle();projectBackupUi.saveMenu(true);}
    void clearLocation(){projectBackupUi.forgetDestination();projectLocation="Sin guardar · proyecto nuevo";}
    void newProject()throws Exception{
        projects.beforeSwitch(()->{idle();quiet();reset(initial());undo.clear();redo.clear();slot="Proyecto";clearLocation();projects.newProject();});
    }
    void importMidiProject(Plan next)throws Exception{importSymbolicProject(next,"MIDI importado");}
    void importSymbolicProject(Plan next,String importedName)throws Exception{
        idle();validateCandidatePlan(next);
        projects.beforeSwitch(()->{idle();quiet();reset(initial());undo.clear();redo.clear();slot=importedName;clearLocation();projects.newProject();project=next;screen.invalidate();msg(importedName+" como proyecto nuevo sin guardar");});
    }
    void saveTemplate(Plan next,String name)throws Exception{
        idle();req(!backupBusy()&&BackupTransfer.projectName(name),"Nombre o almacenamiento no admitido");
        byte[] bytes=next.save().getBytes("UTF-8");projectBackupUi.validateProject(bytes);
        projectBackupUi.restoreDraftCopy(bytes,name);msg("Plantilla local verificada · "+name+".seq");
    }
    void openRecentExternal(String tree,String file)throws Exception{projectBackupUi.openRecent(tree,file);}
    ProjectManager.Recent recent(String file,android.net.Uri tree){return new ProjectManager.Recent(slot,projectLocation,file,tree==null?null:tree.toString(),Math.max(1,System.currentTimeMillis()));}
    void openInternalName(String file)throws Exception{
        idle();req(file!=null&&file.endsWith(".seq")&&BackupTransfer.projectName(file.substring(0,file.length()-4)),"Nombre de archivo inválido");
        File target=new File(getFilesDir(),file);req(!java.nio.file.Files.isSymbolicLink(target.toPath()),"Archivo local inválido");
        byte[] bytes=ProjectBackup.read(new AtomicFile(target).openRead(),ProjectBackup.PROJECT);
        projectBackupUi.validateProject(bytes);Plan p=open(new String(bytes,"UTF-8"),sounds.keySet());
        projects.beforeSwitch(()->{idle();quiet();reset(p);undo.clear();redo.clear();projectBackupUi.forgetDestination();slot=file.substring(0,file.length()-4);projectLocation="Aplicación / "+file;projects.opened(bytes,recent(file,null));msg("Abierto · "+slot);});
    }
    void internalFiles(boolean save){
        idle();
        if(save)edit("Guardar en la aplicación",slot,name->saveInternal(name,project.save().getBytes("UTF-8")));
        else {
            String[] files=getFilesDir().list((dir,n)->n.endsWith(".seq")&&new File(dir,n).isFile());
            req(files!=null&&files.length>0,"Sin proyectos guardados");Arrays.sort(files);
            choose("Abrir proyecto interno",files,i->safe(()->openInternalName(files[i])));
        }
    }
    void saveInternal(String name,byte[] data)throws Exception{
        req(BackupTransfer.projectName(name),"Nombre no válido (1–48 letras, números, espacios, guion)");
        projectBackupUi.validateProject(data);File target=new File(getFilesDir(),name+".seq");
        req(!projectBackupUi.busy(),"Espera a que termine la copia local");
        if(target.exists()||new File(target+".bak").exists()||new File(target+".new").exists()){
            SeqDialog confirm=new SeqDialog(this,"Proyecto existente");
            confirm.paragraph("¿Guardar sobre "+name+"? Cancela si quieres conservar ambos proyectos.");
            confirm.footer("Sobrescribir",()->projects.whenStorageReady(()->writeProject(target,name,data,true)));confirm.showWindow();
        }else projects.whenStorageReady(()->writeProject(target,name,data,false));
    }
    void openExternal(byte[] data,String name,String location,android.net.Uri tree)throws Exception{
        projectBackupUi.validateProject(data);Plan p=open(new String(data,"UTF-8"),sounds.keySet());
        projects.beforeSwitch(()->{idle();quiet();reset(p);undo.clear();redo.clear();slot=name;projectLocation=location;projectBackupUi.setDestination(tree);projects.opened(data,recent(name+".seq",tree));msg("Abierto · "+name);});
    }
    String suggestDraftName(byte[] data,String base)throws IOException{return projectBackupUi.suggestDraftName(data,base);}
    void restoreDraft(byte[] data,String name)throws Exception{
        idle();req(BackupTransfer.projectName(name),"Nombre de destino inválido");
        projectBackupUi.validateProject(data);Plan p=open(new String(data,"UTF-8"),sounds.keySet());
        req(!projectBackupUi.busy(),"Espera a que termine la copia local");
        // Reopening an identical recovered project is read-only. Do not route
        // recovery through manualSaved: that would retire the current draft.
        boolean existed=projectBackupUi.restoreDraftCopy(data,name);
        quiet();reset(p);undo.clear();redo.clear();projectBackupUi.forgetDestination();
        slot=name;projectLocation="Aplicación / "+name+".seq";
        projects.opened(data,recent(name+".seq",null));
        msg((existed?"Recuperación existente abierta · ":"Borrador recuperado y guardado · ")+name);
    }
    void writeProject(File target,String name,byte[] data,boolean overwriteAllowed)throws Exception{
        idle();req(!projectBackupUi.busy(),"Espera a que termine la copia local");
        ProjectBackup.locked(getFilesDir().toPath(),()->{
            req(!java.nio.file.Files.isSymbolicLink(target.toPath()),"Archivo local inválido");
            req(overwriteAllowed||(!target.exists()&&!new File(target+".bak").exists()&&!new File(target+".new").exists()),"Ya existe un proyecto; confirma la sobrescritura");
            AtomicFile f=new AtomicFile(target);
            FileOutputStream stream=f.startWrite();
            try{stream.write(data);f.finishWrite(stream);}catch(IOException|RuntimeException e){f.failWrite(stream);throw e;}
            req(java.util.Arrays.equals(ProjectBackup.read(f.openRead(),ProjectBackup.PROJECT),data),"Guardado no confirmado por relectura");
            return null;
        });
        projectBackupUi.forgetDestination();slot=name;projectLocation="Aplicación / "+name+".seq";projects.manualSaved(data,recent(name+".seq",null));msg("Guardado · "+slot);
    }
    private SampleImportTarget pendingSampleImport;
    void samplePicker()throws Exception{
        idle();req(!Dsp008Catalog.candidate(track().id),"DSP no admite muestras");req(tablet(),"Solo muestra propia local de tablet");pendingSampleImport=SampleImportTarget.capture(project,lane,autosaveSnapshot().sha256());
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),7);
    }
    void selectedTrackChanged(){
        cancelInspection();
        if(dock==null)return;
        boolean refresh=false;
        for(String key:List.of("presets","parameter","parameters","instrument")){
            var entry=dock.entries.get(key);
            if(entry!=null){if(!entry.minimized&&(key.equals("instrument")||key.equals("presets")))refresh=true;dock.close(entry.dialog);}
        }
        if(refresh)instrument();
    }
    void instrument(){
        settleStopped();quiet();if(currentToast!=null)currentToast.cancel();
        Plan snapshot=project;Track target=track();int index=lane,original=target.id;String originalFile=target.file;
        SeqDialog d=new SeqDialog(this,track().name+" · Instrumento",true);d.floating("instrument");
        d.label("FELUCCA · 10 / 62");if(output!=null)d.paragraph("PLAY/PAUSA: consulta del instrumento; STOP para cambiar motor o preset.");
        ArrayList<SeqDialog.Card> cards=new ArrayList<>();
        for(int id:engines.keySet()){
            String name=engines.get(id);long count=sounds.keySet().stream().filter(k->k>>8==id).count();
            cards.add(SeqDialog.caption(name,count+" presets",name,!track().pcm()&&track().id>>8==id,()->{instrumentIdle();req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado; abre Instrumento de nuevo");presets(id);}));
        }
        d.grid(cards,4);d.label("DSP008 · 4 INIT");
        ArrayList<SeqDialog.Card> candidates=new ArrayList<>();for(var e:Dsp008Catalog.ENGINES)candidates.add(SeqDialog.caption(e.name(),"INIT · "+e.voices()+" voces",e.engine()==20?"BASS303":e.engine()==21?"SLOOP":e.engine()==22?"PROPHET":"CZ-1",track().id==e.id()&&!track().pcm(),()->{instrumentIdle();req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado; abre Instrumento de nuevo");chooseDsp(e);}));d.grid(candidates,4);d.label("FMX · PILOTO INDEPENDIENTE");
        d.grid(List.of(SeqDialog.caption(FmxPilot.DESCRIPTOR.name(),"DEFAULT · 4 gates lógicas","params",track().id==FmxPilot.ID,()->{instrumentIdle();req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado");FmxPilot.admit(this,FmxManifest.SYNTH_KEY);chooseDsp(FmxPilot.DESCRIPTOR);}),SeqDialog.card("FM1 DRUM LAB · 5 kits","DRUM",()->{instrumentIdle();req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado");drumKits();}),SeqDialog.card("FMX · Diagnóstico / Importar","params",()->new FmxPilot(this).menu())),3);
        d.label("PCM / PISTA · 14 originales + SYNTH + DRUM FMX");
        d.grid(List.of(
            SeqDialog.optional("PCM · importar WAV local","pcm",tablet()&&!Dsp008Catalog.candidate(track().id),"Solo tablet autorizada; DSP sin muestras",()->{req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado");samplePicker();}),
            SeqDialog.card("Renombrar pista","edit",()->{req(targetCurrent(snapshot,target,index,original),"La pista ha cambiado");renameTrack(index);}),
            SeqDialog.card("Parámetros","params",()->{req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado");inspect(-1);}),
            SeqDialog.card("Biblioteca / DOCK","tracks",catalogUi::menu)
        ),4);d.showWindow();
    }
    void drumKits(){
        instrumentIdle();Plan snapshot=project;Track target=track();int index=lane,original=target.id;SeqDialog d=new SeqDialog(this,"FM1 DRUM LAB · KITS",true);d.floating("presets");d.paragraph("Cinco kits originales. Selección de prueba aplica Master −18 dB y precarga DSP de cuatro bloques; los presets originales no se modifican. Ajusta parámetros bajo tu responsabilidad.");var cards=new ArrayList<SeqDialog.Card>();for(int i=0;i<5;i++){int id=FmxManifest.DRUM_ID+i;cards.add(SeqDialog.caption(FmxManifest.KITS[i],"QA −18 dB · 35 parámetros","DRUM",original==id,()->{req(targetCurrent(snapshot,target,index,original),"La pista ha cambiado");FmxPilot.admit(this,FmxManifest.DRUM_KEY);chooseDsp(Dsp008Catalog.get(id));d.dismiss();}));}d.grid(cards,3);d.showWindow();
    }
    void presets(int id){
        instrumentIdle();cancelInspection();if(currentToast!=null)currentToast.cancel();
        Plan snapshot=project;Track target=track();int index=lane,original=target.id;String originalFile=target.file;
        String engine=engines.get(id);
        req(engine!=null,"Motor inválido");
        SeqDialog d=new SeqDialog(this,engine+" · PRESETS",true);d.floating("presets");
        d.label("Selecciona el preset de "+track().name);
        ArrayList<SeqDialog.Card> cards=new ArrayList<>();
        for(int k:sounds.keySet())if(k>>8==id){
            String name=sounds.get(k);cards.add(SeqDialog.caption(name,engine,engine,!track().pcm()&&track().id==k,()->{
                instrumentIdle();req(targetCurrent(snapshot,target,index,original)&&target.file.equals(originalFile),"La pista ha cambiado; abre Instrumento de nuevo");
                if(!target.pcm()&&target.id==k)return;
                req(target.notes.stream().noneMatch(n->n.pitches().contains(0)),"MIDI 0 solo en PCM; modifica esas notas antes de cambiar instrumento");
                req(project.automation.stream().noneMatch(a->a.lane()==lane),"Elimina automatización de instrumento antes de cambiar preset");remember();quiet();track().id=k;track().file="";track().trim=null;screen.roll.e.clear();FmxManifest.loadTrack(track());screen.roll.open(screen.roll.drum()?Roll.DRUMS:Roll.PIANO);
                if(screen.roll.listen&&tablet()) preview(List.of(screen.roll.drum()?36:60),screen.roll.vel,false);presets(id);
            }));
        }
        d.grid(cards,3);
        d.paragraph(!tablet()?"Preescucha: disponible únicamente en la tablet autorizada.":screen.roll.listen?"Preescucha activada al elegir preset.":"Preescucha desactivada en Ajustes.");
        d.showWindow();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(new FmxPilot(this).handle(request,result,data))return;
        if(appearance.handle(request,result,data)||pads.handle(request,result,data))return;
        if(projectBackupUi.handle(request,result,data))return;
        if(production.handle(request,result,data))return;
        if(universe.handle(request,result,data))return;
        if(request!=7)return;SampleImportTarget target=pendingSampleImport;pendingSampleImport=null;
        if(result==RESULT_OK&&data!=null)safe(()->{
            idle();req(tablet()&&target!=null,"Importación fuera de contexto autorizado");target.check(project,lane,autosaveSnapshot().sha256());
            req(!projectBackupUi.busy(),"Espera a que termine la copia local");
            req(project.automation.stream().noneMatch(a->a.lane()==lane),"Elimina automatización antes de cambiar instrumento");
            var uri=data.getData();
            req("content".equals(uri.getScheme())&&"com.android.externalstorage.documents".equals(uri.getAuthority())
                &&DocumentsContract.getDocumentId(uri).startsWith("primary:")&&BackupTransfer.localTreeId(DocumentsContract.getDocumentId(uri)),"Usa almacenamiento interno");
            byte[] b=read(getContentResolver().openInputStream(uri),8<<20);wav(b);String hash=sha(b);
            slider("Nota raíz",1,127,60,key->{
                idle();req(tablet()&&key>0&&key<128,"Nota inválida");Track selected=target.check(project,lane,autosaveSnapshot().sha256());
                req(!projectBackupUi.busy(),"Espera a que termine la copia local");
                File f=new File(getFilesDir(),hash);
                ProjectBackup.locked(getFilesDir().toPath(),()->{
                    var path=f.toPath();
                    if(!java.nio.file.Files.exists(path,java.nio.file.LinkOption.NOFOLLOW_LINKS)){
                        try(var sink=java.nio.file.Files.newOutputStream(path,java.nio.file.StandardOpenOption.CREATE_NEW,java.nio.file.StandardOpenOption.WRITE)){sink.write(b);}
                        catch(IOException e){if(!(e instanceof java.nio.file.FileAlreadyExistsException))java.nio.file.Files.deleteIfExists(path);throw e;}
                    }else{
                        req(!java.nio.file.Files.isSymbolicLink(path)&&java.nio.file.Files.isRegularFile(path)&&java.nio.file.Files.size(path)==b.length,"Conflicto de muestra");
                        req(java.util.Arrays.equals(java.nio.file.Files.readAllBytes(path),b),"Conflicto de muestra existente");
                    }
                    return null;
                });
                req(project.automation.stream().noneMatch(a->a.lane()==lane),"Elimina automatización antes de cambiar instrumento");remember();selected.file=hash;selected.trim=null;selected.root=key;screen.roll.open(Roll.PIANO);
            });
        });
    }
    int directValue(int lane,int param){
        LiveParams.Change c=pendingParams.get(lane*35+param);
        if(c!=null)return c.value();
        Track t=project.tracks.get(lane);
        return !FmxManifest.drum(t.id)&&t.params[param]==Track.DEFAULT?(Dsp008Catalog.candidate(t.id)?Dsp008Catalog.base(t.id,param):Factory.values[t.id][param]):t.params[param];
    }
    boolean canDirect(int lane){
        Output o=output;
        return o==null||o.readyForKeys&&!o.pause&&!o.stop&&o.plan.nativeReserved(lane)
            &&o.plan.tracks.get(lane).id==project.tracks.get(lane).id;
    }
    void direct(int lane,int param,int value,boolean snapshot)throws Exception{
        Track t=project.tracks.get(lane);
        req(!t.pcm()&&LiveParams.supports(t.id>>8,param)&&(Dsp008Catalog.candidate(t.id)?Dsp008Catalog.valid(t.id,param,value):value>=0&&value<=127),"Parámetro no disponible");
        if(directValue(lane,param)==value)return;
        if(output==null){
            quiet();if(snapshot)remember();t.params[param]=value;return;
        }
        Output o=output;
        req(!Automation.owns(project.automation,lane,param),"Parámetro automatizado; detén PLAY para editar");
        req(canDirect(lane),
            "Pista no activa o transporte en preparación/pausa");
        LiveParams.Change c=o.changes.offer(lane,param,value,t.id);
        req(c!=null,"Transporte finalizado");
        pendingParams.put(lane*35+param,c);
    }
    void parameterReceipt(Output o,LiveParams.Change c,boolean ok){
        if(output!=o)return;
        int key=c.lane()*35+c.param();
        LiveParams.Change current=pendingParams.get(key);
        if(ok)project.tracks.get(c.lane()).params[c.param()]=c.value();
        if(current!=null&&current.serial()==c.serial()){
            pendingParams.remove(key);if(!ok)msg("Parámetro rechazado por el motor");
        }
        screen.invalidate();
    }
    void followHead(){follow=screen.roll.manualNavigation||!follow;screen.roll.manualNavigation=false;if(follow&&output!=null)screen.roll.follow(output.position());}
    void home(){
        screen.roll.setStart(0);screen.roll.manualNavigation=false;screen.roll.cursor=0;
        if(output!=null&&!output.stop&&!output.rewind())msg("El transporte se está preparando");
    }
    void mixTrack(int i,int volume,int pan,boolean mute,boolean solo,boolean snapshot)throws Exception{
        Track t=project.tracks.get(i);
        req(volume>=0&&volume<=100&&pan>=-64&&pan<=63,"Mezcla fuera de rango");
        if(output==null){if(snapshot)remember();}
        else {
            req((volume==t.volume||!Automation.owns(project.automation,i,Automation.VOL))&&(pan==t.pan||!Automation.owns(project.automation,i,Automation.PAN)),"Mezcla automatizada; detén PLAY para editar");
            req(output.mix(i,volume,pan,mute,solo),"Mezcla no disponible en esta reproducción");
        }
        t.volume=volume;t.pan=pan;t.mute=mute;t.solo=solo;
    }
    void master(int value,boolean snapshot)throws Exception{
        req(value>=0&&value<=100,"Nivel maestro fuera de rango");
        if(output==null){if(snapshot)remember();}
        else req(output.master(value),"Transporte no disponible");
        project.master=value;
    }
    void toggleMix(int i,boolean mute)throws Exception{
        Track t=project.tracks.get(i);
        mixTrack(i,t.volume,t.pan,mute?!t.mute:t.mute,mute?t.solo:!t.solo,true);
    }
    void addDrumKit()throws Exception{
        idle();req(project.arrangement==null,"Elimina o materializa los clips antes de cambiar pistas");req(project.tracks.size()<CoreLimits.TRACKS,"Máximo 128 pistas");remember();
        project.tracks.add(new Track("DRUMS",2560));screen.roll.lane(project.tracks.size()-1);
        screen.roll.open(Roll.DRUMS);
    }
    private final Map<Integer,Output> contactOutputs=new HashMap<>();
    private int contact(Output o,int route,List<Integer> keys,int v,boolean held){
        req(!keys.contains(0)||o.plan.tracks.get(route).pcm(),"MIDI 0 disponible solo en PCM; ruta nativa no acreditada");req(keys.stream().allMatch(k->FmxManifest.note(o.plan.tracks.get(route).id,k)),"DRUM: MIDI no admitido");
        // Only a held contact has a future UI Note Off.
        contactOutputs.entrySet().removeIf(e->!e.getValue().live.hasContact(e.getKey()));
        int token=o.live.press(route,keys,v,held?5200:90);
        if(token==0){msg("Límite de pulsaciones");return 0;}
        if(held)contactOutputs.put(token,o);return token;
    }
    void quiet(){cancelInspection();if(audition!=null){Output old=audition;old.cancelQa();old.stop=true;audition=null;contactOutputs.values().removeIf(o->o==old);}}
    void panic(){pads.cancel();screen.roll.cancel();cancelInspection();if(audition!=null){audition.cancelQa();audition.live.requestPanic();audition.stop=true;audition=null;}if(output!=null){output.live.requestPanic();output.stop=true;}contactOutputs.clear();record=false;settleStopped();msg("Panic · liberando todas las notas");}
    AutosavePort.Snapshot autosaveSnapshot()throws Exception{
        req(Looper.myLooper()==Looper.getMainLooper(),"Snapshot solo en interfaz");byte[] bytes=project.save().getBytes("UTF-8");req(bytes.length<=ProjectBackup.PROJECT,"Proyecto demasiado grande");
        return new AutosavePort.Snapshot(slot,projectLocation,sha(bytes),bytes);
    }
    void validateCandidatePlan(Plan candidate)throws Exception{
        projectBackupUi.validateProject(candidate.save().getBytes("UTF-8"));
        boolean soloed=candidate.tracks.stream().anyMatch(t->t.solo);
        var effective=candidate.effectiveNotes();if(java.util.stream.IntStream.range(0,candidate.tracks.size()).anyMatch(i->!effective.get(i).isEmpty()&&!candidate.tracks.get(i).mute&&(!soloed||candidate.tracks.get(i).solo)))candidate.playbackTimeline();
    }
    CompositionPort.Context compositionContext(int start,int end,int seed)throws Exception{
        editReady();req(!screen.roll.drum(),"Selecciona una pista melódica");
        return new CompositionPort.Context(autosaveSnapshot().sha256(),lane,start,end,seed);
    }
    void checkComposition(CompositionPort.Context c)throws Exception{
        editReady();req(c.lane()==lane&&!screen.roll.drum()&&c.projectRevision().equals(autosaveSnapshot().sha256()),"Proyecto o pista cambiados; genera de nuevo");
    }
    Plan compositionPreviewPlan(CompositionPort.Proposal p)throws Exception{
        checkComposition(p.context());req(!p.notes().isEmpty(),"Propuesta vacía");
        Plan model=open(project.save(),sounds.keySet());
        model.automation=List.of();model.arrangement=null;
        for(Track t:model.tracks){t.notes.clear();t.mute=false;t.solo=false;}
        Track target=model.tracks.get(lane);int offset=p.context().startTick();
        for(Note n:p.notes())target.notes.add(new Note(n.start()-offset,n.length(),n.velocity(),n.pitches()));
        Edit.validate(target.notes);projectBackupUi.validateProject(model.save().getBytes("UTF-8"));
        model.playbackTimeline();return model;
    }
    Output previewComposition(CompositionPort.Proposal p)throws Exception{
        req(tablet()&&screen.roll.listen,"Escucha previa solo en tablet autorizada");
        Plan model=compositionPreviewPlan(p);
        if(output!=null){output.startPreview(model);return output;}
        quiet();
        Output o=new Output(this,model);audition=o;Output.owner.execute(o::play);return o;
    }
    void insertComposition(CompositionPort.Proposal p)throws Exception{
        checkComposition(p.context());compositionPreviewPlan(p); // exact tick/route admission, no audio
        ArrayList<Note> notes=new ArrayList<>(track().notes);int first=notes.size();
        notes.addAll(p.notes());notes=new ArrayList<>(resolveNotes(lane,notes));
        Plan candidate=open(project.save(),sounds.keySet());candidate.tracks.get(lane).notes=notes;
        projectBackupUi.validateProject(candidate.save().getBytes("UTF-8"));
        boolean soloed=candidate.tracks.stream().anyMatch(t->t.solo);
        var effective=candidate.effectiveNotes();if(java.util.stream.IntStream.range(0,candidate.tracks.size()).anyMatch(i->!effective.get(i).isEmpty()&&!candidate.tracks.get(i).mute&&(!soloed||candidate.tracks.get(i).solo)))candidate.playbackTimeline();
        quiet();screen.roll.e.commit(notes);screen.roll.open(Roll.PIANO);
        screen.roll.cursor=p.context().startTick();screen.roll.setStart((p.context().startTick()/3840)*3840);
        // Reveal inserted pitches instead of leaving a valid bass/chord proposal
        // outside the old octave viewport. Keep horizontal user zoom intact.
        int min=127,max=1;for(Note n:p.notes())for(int k:n.pitches()){min=Math.min(min,k);max=Math.max(max,k);}
        screen.roll.rows=Math.min(24,Math.max(screen.roll.rows,max-min+1));screen.roll.setLow(min);
        ArrayList<Integer> selected=new ArrayList<>();for(int i=0;i<notes.size();i++)if(p.notes().contains(notes.get(i)))selected.add(i);
        screen.roll.e.restore(selected);screen.invalidate();msg("Insertados "+p.notes().size()+" eventos editables");
    }
    int preview(List<Integer> keys,int v,boolean held)throws Exception{
        settleStopped();
        if(!tablet())return 0;
        req(keys.stream().allMatch(k->FmxManifest.note(track().id,k)),"DRUM: MIDI no admitido");
        if(Dsp008Catalog.candidate(track().id)&&!Dsp008Catalog.AUDIO_ADMITTED){msg("DSP pendiente de admisión · sin preescucha");return 0;}
        if(output!=null){
            req(output.liveEditable(),"Preescucha no disponible: espera PLAY o continúa la pausa");
            output.requirePreparedRoute(lane);
            return contact(output,lane,keys,v,held);
        }
        if(audition!=null&&audition.audition==lane){
            synchronized(audition){
                if(audition.accepting&&!audition.stop)return contact(audition,lane,keys,v,held);
            }
        }
        quiet();
        Output o=new Output(this,open(project.save(),sounds.keySet()));
        o.audition=lane;audition=o;
        int token=contact(o,lane,keys,v,held);
        Output.owner.execute(o::play);return token;
    }
    int padToken(Output o,int route,List<Integer> keys,int v,boolean held){
        req(!keys.contains(0)||o.plan.tracks.get(route).pcm(),"MIDI 0 disponible solo en PCM");req(keys.stream().allMatch(k->FmxManifest.note(o.plan.tracks.get(route).id,k)),"DRUM: MIDI no admitido");
        contactOutputs.entrySet().removeIf(e->!e.getValue().live.hasContact(e.getKey()));
        int token=held?contact(o,route,keys,v,true):o.live.hit(route,keys.get(0),v);
        if(token>0)contactOutputs.put(token,o);return token;
    }
    boolean contactActive(int token){Output o=contactOutputs.get(token);return o!=null&&!o.stop&&o.live.hasContact(token);}
    void cancelContact(int token){Output o=contactOutputs.remove(token);if(o!=null)o.live.cancel(token);}
    int previewPadAssignment(int route,int pitch,int velocity)throws Exception{
        settleStopped();req(tablet(),"Escucha solo en tablet autorizada");
        if(output==null&&audition!=null&&(!audition.padAudition||!audition.padRoutes.contains(route)))quiet();
        return padContact(route,List.of(pitch),velocity,false);
    }
    int padContact(int route,List<Integer> keys,int v,boolean held)throws Exception{
        settleStopped();
        req(route>=0&&route<project.tracks.size(),"Pista no disponible");req(keys.stream().allMatch(k->FmxManifest.note(project.tracks.get(route).id,k)),"DRUM: MIDI no admitido");
        if(output!=null){req(output.readyForKeys&&!output.pause&&!output.stop&&output.mixAvailable(route),"Pista sin ruta activa");return padToken(output,route,keys,v,held);}
        req(tablet(),"Escucha solo en tablet autorizada");
        Output running=audition;
        if(running!=null&&running.padAudition){
            synchronized(running){if(!running.stop&&running.accepting){
                req(running.readyForKeys?running.mixAvailable(route):running.padRoutes.contains(route),"Pista sin ruta preparada");
                return padToken(running,route,keys,v,held);
            }}
        }
        Output o=newPadAudition(route);
        int token=padToken(o,route,keys,v,held);Output.owner.execute(o::play);return token;
    }
    private Output newPadAudition(int route)throws Exception{
        quiet();Output o=new Output(this,open(project.save(),sounds.keySet()));o.audition=route;o.padAudition=true;
        // Bound requested routes to the genuine capacities; first pad takes priority.
        int nativeCount=0,dspCount=0;ArrayList<Integer> desired=new ArrayList<>();desired.add(route);for(int i:pads.routes(project))if(i!=route)desired.add(i);
        for(int i:desired){Track t=project.tracks.get(i);if(t.pcm()||Dsp008Catalog.candidate(t.id)&&dspCount++<4||!t.pcm()&&!Dsp008Catalog.candidate(t.id)&&nativeCount++<4)o.padRoutes.add(i);}
        audition=o;return o;
    }
    void warmPad()throws Exception{
        settleStopped();
        if(!tablet()||output!=null||audition!=null||pads.grid==null)return;
        // Warm only single-route banks before the first tap. Multi-route
        // sessions retain existing first-touch priority and capacity guards.
        Set<Integer> routes=pads.routes(project);if(routes.size()!=1)return;
        int route=routes.iterator().next();Output o=newPadAudition(route);Output.owner.execute(o::play);
    }
    void stopPadAudition(){if(audition!=null&&audition.padAudition)quiet();}
    void up(int token){
        Output o=contactOutputs.remove(token);
        if(o!=null&&token>0)o.live.up(token);
    }
    void exportWav(ProjectBackupUi.Saf destination,String name)throws Exception{
        idle();req(tablet(),"Solo tablet autorizada");req(!destination.contains(name),"Destino existente");Plan model=open(project.save(),sounds.keySet());validateCandidatePlan(model);quiet();record=false;
        Output o=new Output(this,model);o.offline=new Output.OfflineRequest(destination,name);output=o;msg("Exportando mezcla WAV local · STOP cancela");Output.owner.execute(o::play);
    }
    void play()throws Exception{
        screen.roll.cancel();quiet();settleStopped();
        if(output!=null){if(output.offline!=null){msg("Exportación en curso · STOP cancela");return;}output.pause=!output.pause;return;}
        req(tablet(),"Solo tablet T60 Pro ARM64");
        Output o=new Output(this,open(project.save(),sounds.keySet()));
        o.padRoutes.add(lane);o.padRoutes.addAll(pads.routes(project));
        if(record&&screen.roll.mode==Roll.KEYS)o.armed=lane;
        o.loop=loop;screen.roll.manualNavigation=false;output=o;Output.owner.execute(o::play);
    }
    void stop(){pads.cancel();screen.roll.cancel();quiet();if(output!=null)output.stop=true;contactOutputs.clear();record=false;settleStopped();screen.invalidate();}
    @Override protected void onPause(){if(currentToast!=null)currentToast.cancel();connect.close();composition.cancelSearch();saveGuiPreferences();stop();projects.pause();super.onPause();}
    void startDspQa(Dsp008Qa.Permit permit){
        req(tablet()&&output==null&&audition==null&&inspection==null&&!record&&!isFinishing()&&!isDestroyed(),"QA solo en tablet, transporte detenido");
        Output o=Output.individualQa(this,permit);audition=o;qaLast="QA en curso · "+permit.engine.name();
        msg(qaLast+" · STOP/Panic para cancelar");Output.owner.execute(o::play);
    }
    void done(Output o,String text){
        if(o.isQa()){qaLast="QA · "+o.qaSummary(text);if(o==audition)msg(qaLast);}

        contactOutputs.values().removeIf(v->v==o);
        if(o==audition){audition=null;if(!o.stop&&!"Fin".equals(text))msg(text);return;}
        if(output!=o){
            if(last==o&&output==null&&text!=null&&!text.equals("Detenido")&&!text.equals("Fin"))msg(text);
            return;
        }
        pads.cancel();screen.roll.cancel();pendingParams.clear();output=null;last=o;record=false;screen.invalidate();if(text!=null)msg(text);
    }
    void inspect(int k){
        settleStopped();
        req(!track().pcm(),"PCM · nota raíz "+track().root);
        if(Dsp008Catalog.candidate(track().id)){inspectDsp(k);return;}
        if(output!=null){
            req(canDirect(lane),"Pista sin ruta activa");int index=lane;Plan snapshot=project;Track target=track();int id=target.id;Output session=output;
            String[][] meta=session.liveParameterLabels;
            req(meta!=null&&index<meta.length&&meta[index]!=null,"Metadatos no disponibles durante PLAY");
            var params=ParameterPanel.nativeLabels(meta[index],true,id>>8,i->directValue(index,i));
            ParameterPanel.menu(this,target.name,params,k,(p,v)->{req(output==session&&targetCurrent(snapshot,target,index,id)&&!target.pcm(),"Contexto PLAY cambiado");direct(index,p.index(),v,true);});return;
        }
        idle();
        req(tablet(),"Consulta en la T60 Pro");quiet();
        Track target=track();Track snapshot=new Track(target.name,target.id);
        snapshot.params=target.params.clone();
        Plan context=new Plan();context.tracks.add(snapshot);
        Output o=new Output(this,context);inspection=o;inspectionProject=project;inspectionTrack=target;
        inspectionLane=lane;inspectionId=target.id;inspectionParam=k;
        Output.owner.execute(()->o.inspect(snapshot));
    }
    void inspectDsp(int k){
        Plan snapshot=project;Track target=track();int index=lane,id=target.id;
        var engine=Dsp008Catalog.get(id);req(engine!=null,"DSP inválido");int[] values=new int[engine.params().size()];for(int i=0;i<engine.params().size();i++)values[i]=directValue(index,i);
        var params=ParameterPanel.dsp(id,values);
        ParameterPanel.menu(this,target.name+" · "+engine.name(),params,k,(p,v)->{
            req(targetCurrent(snapshot,target,index,id)&&!target.pcm(),"La pista ha cambiado");direct(index,p.index(),v,true);
        });
    }
    void parameters(Output o,String[] labels,String failure){
        if(inspection!=o)return;
        Plan snapshot=inspectionProject;Track target=inspectionTrack;int index=inspectionLane,id=inspectionId,requested=inspectionParam;
        cancelInspection();screen.invalidate();
        if(isFinishing()||isDestroyed()||!targetCurrent(snapshot,target,index,id)||target.pcm()||output!=null)return;
        if(failure!=null){msg(failure);return;}
        var params=ParameterPanel.nativeLabels(labels,false,id>>8,i->0);
        ParameterPanel.menu(this,target.name+" · "+instrumentName(id),params,requested,(p,v)->{
            idle();req(targetCurrent(snapshot,target,index,id)&&!target.pcm(),"La pista ha cambiado; abre Parámetros de nuevo");
            if(p.index()==0&&Dsp008Catalog.drum(id)&&v>=1&&v<=3)throw new IllegalArgumentException("Kit retirado · elige 0 o 4–11");
            quiet();if(target.params[p.index()]!=v){remember();target.params[p.index()]=v;}screen.invalidate();
        });
    }
    interface SetValue{void set(int value)throws Exception;}
    void slider(String label,int min,int max,int value,SetValue action){slider(label,min,max,value,action,false);}
    void parameterSlider(String label,int min,int max,int value,SetValue action){slider(label,min,max,value,action,true);}
    void slider(String label,int min,int max,int value,SetValue action,boolean floating){
        java.util.function.IntFunction<String> show=n->label+"   ·   "+(label.equals("Nota raíz")?Edit.name(n):n);
        SeqDialog d=new SeqDialog(this,show.apply(value));if(floating)d.floating("parameter");
        SeekBar seek=d.seek(min,max,value);d.add(seek);
        d.footer("Aplicar",()->action.set(min+seek.getProgress()));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user){d.heading.setText(show.apply(min+v));}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });d.showWindow();
    }
    void metrics(){ResourcePanel.show(this);}
    void arm()throws Exception{
        if(record){record=false;return;}
        editReady();req(project.arrangement==null||!project.arrangement.enabled,"Desactiva clips antes de grabar sobre notas base");record=true;
        msg(screen.roll.mode==Roll.KEYS?"REC · toca el teclado por pasos o pulsa Play sobre una base":"REC · toca filas en Pistas o usa el teclado.");
    }
    void capture(int i)throws Exception{
        Track t=project.tracks.get(i);
        int tick=0;
        if(output==null){
            for(Note n:t.notes)tick=Math.max(tick,n.start()+n.length());
        }else{
            req(!output.pause&&output.head>0,"Espera al transporte");
            tick=output.position();
            if(snap)tick=tick/step*step;
        }
        req(tick+step<=CoreLimits.END,"Fin del proyecto");
        for(Note n:t.notes)req(n.start()+n.length()<=tick||n.start()>=tick+step,"Paso ocupado");
        int pitch=t.pcm()?t.root:Dsp008Catalog.drum(t.id)?(t.name.equalsIgnoreCase("Snare")?38:36):60;
        ArrayList<Note> next=new ArrayList<>(t.notes);next.add(new Note(tick,step,96,List.of(pitch)));editNotes(Map.of(i,next));
        lane=i;screen.roll.e.select(t.notes.size()-1,false);
    }
}
