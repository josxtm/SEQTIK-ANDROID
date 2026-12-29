// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Local SAF folder chosen and confirmed by the owner; no network or SEND.
 * Private staging is deleted; orphan external ZIPs without receipts aren't listed. */
final class ProjectBackupUi {
    static final int EXPORT=71, RECOVER=72, SAVE=73, OPEN=74;
    static final String AUTH="com.android.externalstorage.documents", LAST_FOLDER="backup.last.local.tree";
    private final Studio s;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private Future<?> running;
    private Snapshot pending;
    private Uri activeTree;
    void forgetDestination(){activeTree=null;}
    void setDestination(Uri tree){activeTree=tree;}
    private record Snapshot(byte[] bytes,String name){}
    ProjectBackupUi(Studio s){this.s=s;}
    private ProjectBackup backup(Set<Integer> ids){return new ProjectBackup(Set.of(Plan.DSP,Pin.R1,Plan.R2,Plan.NS006),ids,Plan::wav,ProjectBackupUi::syncAndroidDir);}
    // FileChannel.open(directory) is not reliably supported by Android/libcore.
    // Use the platform directory FD and fsync, fail closed before private publish
    // if directory sync is unavailable; no promise about physical power loss.
    static void syncAndroidDir(Path p)throws IOException{
        IOException primary;
        java.io.FileDescriptor fd=null;
        try{
            try{
                fd=android.system.Os.open(p.toString(),android.system.OsConstants.O_RDONLY|android.system.OsConstants.O_NOFOLLOW|android.system.OsConstants.O_CLOEXEC,0);
                if(!android.system.OsConstants.S_ISDIR(android.system.Os.fstat(fd).st_mode))throw new IOException("Directorio local inválido");
                android.system.Os.fsync(fd);
            }finally{if(fd!=null)android.system.Os.close(fd);}
            return;
        }catch(android.system.ErrnoException|IOException e){primary=new IOException("Sin confirmación mediante FD de directorio",e);}
        // Equivalent real fsync, not an ignored failure. Some providers/framework
        // implementations reject Os.open(directory). Both failures abort restore.
        try{
            if(!Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(p))throw new IOException("Directorio local inválido");
            try(java.nio.channels.FileChannel ch=java.nio.channels.FileChannel.open(p,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){ch.force(true);}
            android.util.Log.i("SeqtikBackup","Directory sync via verified FileChannel.force");
        }catch(IOException|RuntimeException e){primary.addSuppressed(e);throw primary;}
    }
    static Uri localTree(String text){
        if(text==null||text.isEmpty())return null;
        try{Uri u=Uri.parse(text);return DocumentsContract.isTreeUri(u)&&BackupTransfer.localRoot(u.getScheme(),u.getAuthority(),DocumentsContract.getTreeDocumentId(u))?u:null;}catch(RuntimeException e){return null;}
    }
    static Uri initialFolder(SharedPreferences prefs){return localTree(prefs.getString(LAST_FOLDER,""));}
    void rememberFolder(Uri uri,int flags){
        SharedPreferences prefs=s.getPreferences(Activity.MODE_PRIVATE);
        Uri old=initialFolder(prefs);
        int rw=flags&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try{if(rw!=0)s.getContentResolver().takePersistableUriPermission(uri,rw);}
        catch(SecurityException|IllegalArgumentException e){android.util.Log.i("SeqtikBackup","No persistent local folder permission",e);}
        // Never accumulate grants, including a previous grant when a new one
        // is transient only. Picker must confirm again on every operation.
        try{
            if(old!=null&&!old.equals(uri))for(UriPermission u:s.getContentResolver().getPersistedUriPermissions())if(old.equals(u.getUri())){
                int mode=(u.isReadPermission()?Intent.FLAG_GRANT_READ_URI_PERMISSION:0)|(u.isWritePermission()?Intent.FLAG_GRANT_WRITE_URI_PERMISSION:0);
                if(mode!=0)s.getContentResolver().releasePersistableUriPermission(old,mode);
            }
        }catch(SecurityException|IllegalArgumentException e){android.util.Log.i("SeqtikBackup","Previous local folder grant unavailable",e);}
        prefs.edit().putString(LAST_FOLDER,uri.toString()).apply();
    }
    void validateProject(byte[] bytes)throws IOException{backup(Set.copyOf(s.sounds.keySet())).validateProject(s.getFilesDir().toPath(),bytes);}
    String suggestDraftName(byte[] bytes,String base)throws IOException{
        return backup(Set.copyOf(s.sounds.keySet())).suggestDraftName(s.getFilesDir().toPath(),bytes,base);
    }
    boolean restoreDraftCopy(byte[] bytes,String name)throws IOException{
        return backup(Set.copyOf(s.sounds.keySet())).restoreDraftCopy(s.getFilesDir().toPath(),bytes,name);
    }
    void saveMenu(boolean as){
        s.idle();Plan.req(!busy(),"Copia en curso");
        SeqDialog d=new SeqDialog(s,as?"Guardar como":"Guardar proyecto");
        d.paragraph(s.projectLocation);
        d.paragraph("El archivo .seq contiene notas y parámetros, no las muestras WAV. Usa Copias locales para trasladar el proyecto completo. Nunca elijas una carpeta sincronizada.");
        ArrayList<SeqDialog.Card> cards=new ArrayList<>();
        if(!as&&activeTree!=null)cards.add(SeqDialog.card("Guardar en última carpeta","save",()->{
            try{saveTo(new Saf(s.getContentResolver(),activeTree));}catch(Exception e){chooseTree(SAVE,null);}
        }));
        cards.add(SeqDialog.card("Elegir carpeta y nombre","save",()->chooseTree(SAVE,null)));
        cards.add(SeqDialog.card("Guardar en aplicación","save",()->s.internalFiles(true)));d.grid(cards,3);
        d.showWindow();
    }
    void openMenu(){
        s.idle();Plan.req(!busy(),"Copia en curso");SeqDialog d=new SeqDialog(s,"Abrir proyecto");
        d.grid(List.of(SeqDialog.card("Carpeta local","open",()->chooseTree(OPEN,null)),SeqDialog.card("Proyectos internos","open",()->s.internalFiles(false)),SeqDialog.card("Recuperar copia completa","open",()->chooseTree(RECOVER,null))),3);d.showWindow();
    }
    private void saveTo(Saf store)throws Exception{
        byte[] bytes=s.project.save().getBytes(StandardCharsets.UTF_8);validateProject(bytes);
        String suggested=s.slot;
        if(!BackupTransfer.projectName(suggested))suggested="Proyecto";
        if(store.contains(suggested+".seq")){
            suggested=suggested.substring(0,Math.min(32,suggested.length())).trim()+" "+java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("MMdd-HHmmss"));
        }
        s.edit("Nombre del proyecto · "+store.location(),suggested,name->s.projects.whenStorageReady(()->{
            Plan.req(BackupTransfer.projectName(name),"Nombre no válido (1–48 letras, números, espacios, guion)");
            Plan.req(!store.contains(name+".seq"),"Ya existe ese archivo. Elige otro nombre para conservarlo.");
            // The private copy is always committed first. A local SAF export cannot
            // guarantee atomic replacement; never truncate an existing document.
            String internal=name;File f=new File(s.getFilesDir(),internal+".seq");
            if(f.exists()||new File(f+".bak").exists()||new File(f+".new").exists()){
                String prefix=name.substring(0,Math.min(32,name.length())).trim();
                internal=prefix+" "+UUID.randomUUID().toString().substring(0,8);f=new File(s.getFilesDir(),internal+".seq");
            }
            s.writeProject(f,internal,bytes,false);
            try{store.publishSeq(name+".seq",bytes);}
            catch(Exception e){android.util.Log.w("SeqtikBackup","External save failed; internal preserved",e);s.msg("Copia interna guardada. No se confirmó el archivo externo.");return;}
            activeTree=store.tree;s.slot=name;s.projectLocation=store.location()+" / "+name+".seq";s.projects.manualSaved(bytes,s.recent(name+".seq",store.tree));s.msg("Guardado y releído · "+name+".seq");
        }));
    }
    private void openFrom(Saf store)throws Exception{
        String[] files=store.projects();Plan.req(files.length>0,"Sin archivos .seq en esta carpeta");
        s.choose("Abrir · "+store.location(),files,i->s.safe(()->{
            byte[] data=ProjectBackup.read(store.read(files[i]),ProjectBackup.PROJECT);
            // Reject missing/mismatched samples, never silently substitute.
            try{s.openExternal(data,files[i].substring(0,files[i].length()-4),store.location()+" / "+files[i],store.tree);}
            catch(Exception e){s.notice("No se pudo abrir","Proyecto incompatible o faltan muestras WAV. Recupera la copia completa desde Copias locales.");}
        }));
    }
    void openRecent(String tree,String file)throws Exception{
        s.idle();Plan.req(BackupTransfer.safeFile(file)&&file.endsWith(".seq"),"Proyecto reciente inválido");
        Saf store;
        try{store=new Saf(s.getContentResolver(),localTree(tree));}
        catch(Exception e){s.notice("Carpeta no disponible","Vuelve a elegir la carpeta local desde Abrir. No se ampliarán permisos.");return;}
        byte[] data=ProjectBackup.read(store.read(file),ProjectBackup.PROJECT);
        s.openExternal(data,file.substring(0,file.length()-4),store.location()+" / "+file,store.tree);
    }
    void menu(){
        s.idle();Plan.req(running==null||running.isDone(),"Copia en curso");
        SeqDialog d=new SeqDialog(s,"Protección de proyectos",true);
        d.paragraph("Exporta o recupera una copia local. No desinstales ninguna versión. Los WAV propios permanecen en la tablet; no uses carpetas sincronizadas.");
        d.grid(List.of(SeqDialog.card("Exportar proyecto actual","save",()->{s.idle();beginExport(new Snapshot(s.project.save().getBytes(StandardCharsets.UTF_8),s.slot));}),
                SeqDialog.card("Exportar archivo .seq guardado","open",this::saved),
                SeqDialog.card("Recuperar copia verificada","open",()->chooseTree(RECOVER,null))),3);
        d.showWindow();
    }
    private void saved(){
        s.idle();String[] files=s.getFilesDir().list((dir,n)->n.endsWith(".seq")&&new File(dir,n).isFile());
        Plan.req(files!=null&&files.length>0,"Sin proyectos guardados");Arrays.sort(files);
        s.choose("Exportar original guardado",files,i->s.safe(()->{
            s.idle();File file=new File(s.getFilesDir(),files[i]);Plan.req(!Files.isSymbolicLink(file.toPath()),"Archivo local inválido");
            byte[] b=ProjectBackup.read(new AtomicFile(file).openRead(),ProjectBackup.PROJECT);
            beginExport(new Snapshot(b,files[i].substring(0,files[i].length()-4)));
        }));
    }
    private void beginExport(Snapshot p)throws Exception{
        Plan.open(new String(p.bytes,StandardCharsets.UTF_8),s.sounds.keySet());chooseTree(EXPORT,p);
    }
    private void chooseTree(int request,Snapshot snapshot){
        s.idle();Plan.req(running==null||running.isDone(),"Copia en curso");
        SeqDialog d=new SeqDialog(s,"Almacenamiento local");
        d.paragraph("Elige cualquier carpeta local que permita Android (almacenamiento interno, SD o USB). Confirma que no está sincronizada ni respaldada en la nube. Si no puedes confirmarlo, cancela.");
        d.footer("Confirmar local",()->{
            pending=snapshot;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
            Uri last=initialFolder(s.getPreferences(Activity.MODE_PRIVATE));
            if(last!=null)i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,last);
            s.startActivityForResult(i,request);
        });d.showWindow();
    }
    boolean handle(int request,int result,Intent data){
        if(request!=EXPORT&&request!=RECOVER&&request!=SAVE&&request!=OPEN)return false;
        Snapshot snapshot=pending;pending=null;
        if(result!=Activity.RESULT_OK||data==null)return true;
        s.safe(()->{
            s.idle();Uri uri=data.getData();Saf store;
            try{store=new Saf(s.getContentResolver(),uri);rememberFolder(uri,data.getFlags());}
            catch(Exception e){android.util.Log.w("SeqtikBackup","Rejected local tree",e);s.msg("Elige una carpeta local de almacenamiento interno, SD o USB.");return;}
            Plan.req(running==null||running.isDone(),"Copia en curso");
            if(request==SAVE){saveTo(store);return;}if(request==OPEN){openFrom(store);return;}
            if(request==EXPORT){Plan.req(snapshot!=null,"Operación anterior cancelada");Set<Integer> ids=Set.copyOf(s.sounds.keySet());String app=s.getPackageName();
                start(()->{
                    Path dir=Files.createTempDirectory(s.getCacheDir().toPath(),"seqtik-export-");
                    Path zip=dir.resolve("backup.zip");
                    try{
                        ProjectBackup pb=backup(ids);pb.export(s.getFilesDir().toPath(),snapshot.bytes,snapshot.name,app,zip);
                        ProjectBackup.Verified v=pb.inspect(zip);String stem=BackupTransfer.namedStem(v.name(),v.created(),v.id());BackupTransfer.publish(store,zip,v.id(),stem);return "Copia local verificada · "+stem;
                    }finally{Files.deleteIfExists(zip);Files.deleteIfExists(dir);}
                });
            }else{
                String[] ids;try{ids=store.receipts();}catch(Exception e){android.util.Log.w("SeqtikBackup","Cannot list local tree",e);s.msg("No se pudo leer la carpeta. Elige otra carpeta local.");return;}
                Plan.req(ids.length>0,"Sin copias selladas en esta carpeta");
                // Resolve original UUID-only backups using the authenticated
                // manifest in a background scan; corrupted pairs are not offered.
                Set<Integer> admitted=Set.copyOf(s.sounds.keySet());
                running=io.submit(()->{
                    ArrayList<String> names=new ArrayList<>(),stems=new ArrayList<>(),defaults=new ArrayList<>();
                    for(String stem:ids){if(Thread.currentThread().isInterrupted())return;
                        Path dir=null,zip=null;
                        try{dir=Files.createTempDirectory(s.getCacheDir().toPath(),"seqtik-scan-");zip=dir.resolve("backup.zip");String id=BackupTransfer.recoverNamed(store,zip,stem);
                            ProjectBackup.Verified v=backup(admitted).inspect(zip);Plan.req(v.id().equals(id),"ID incompatible");
                            names.add(v.name()+" · "+v.created().substring(0,16).replace('T',' ')+" UTC");stems.add(stem);
                            String n=v.name().replaceAll("[^\\p{L}0-9 _-]","_").trim();if(n.isEmpty())n="Proyecto";
                            defaults.add(n.substring(0,Math.min(30,n.length())).trim()+" recuperado "+id.substring(0,8));
                        }catch(Exception e){android.util.Log.w("SeqtikBackup","Invalid backup omitted",e);}
                        finally{try{if(zip!=null)Files.deleteIfExists(zip);if(dir!=null)Files.deleteIfExists(dir);}catch(IOException ignored){}}
                    }
                    s.runOnUiThread(()->{
                        if(s.isDestroyed()||s.isFinishing())return;
                        if(names.isEmpty()){s.msg("No hay copias válidas en esta carpeta.");return;}
                        s.choose("Recuperar copia verificada",names.toArray(new String[0]),i->s.safe(()->s.edit("Nombre del proyecto recuperado",defaults.get(i),name->{
                            Plan.req(BackupTransfer.projectName(name),"Nombre de destino inválido");
                            s.projects.whenStorageReady(()->start(()->{
                                Path dir=Files.createTempDirectory(s.getCacheDir().toPath(),"seqtik-import-"),zip=dir.resolve("backup.zip");
                                try{
                                    String id=BackupTransfer.recoverNamed(store,zip,stems.get(i));ProjectBackup pb=backup(admitted);ProjectBackup.Verified v=pb.inspect(zip);
                                    Plan.req(v.id().equals(id),"ID de recibo no corresponde");Plan.open(new String(v.project(),StandardCharsets.UTF_8),admitted);
                                    Path saved=pb.restore(s.getFilesDir().toPath(),v,name,phase->{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");});
                                    return "Recuperado sin sobrescribir · "+saved.getFileName()+" · abre desde Abrir → Proyectos internos";
                                }finally{Files.deleteIfExists(zip);Files.deleteIfExists(dir);}
                            }));
                        })));
                    });
                });

            }
        });return true;
    }
    private void start(Callable<String> operation){
        Plan.req(running==null||running.isDone(),"Copia en curso");
        s.msg("Verificando copia local…");
        running=io.submit(()->{String result;try{result=operation.call();}catch(Exception e){android.util.Log.w("SeqtikBackup","Copy operation not confirmed",e);result="Copia no confirmada. Comprueba el espacio y el acceso a la carpeta; vuelve a intentarlo.";}
            final String message=result;s.runOnUiThread(()->{if(!s.isFinishing()&&!s.isDestroyed())s.msg(message);});
        });
    }
    boolean busy(){return running!=null&&!running.isDone();}
    void close(){pending=null;if(running!=null)running.cancel(true);io.shutdownNow();}
    /** Only the OS local external storage provider; returned child IDs are
     * used, not invented; verify exact display name and confined canonical ID. */
    static final class Saf implements BackupTransfer.Store {
        final ContentResolver resolver;final Uri tree,root;final String rootId;
        Saf(ContentResolver r,Uri uri)throws IOException{
            Uri local=localTree(uri==null?null:uri.toString());
            if(local==null)throw new IOException("Carpeta local no admitida");
            resolver=r;tree=local;rootId=DocumentsContract.getTreeDocumentId(tree);
            root=DocumentsContract.buildDocumentUriUsingTree(tree,rootId);
            // Confirm provider exposes a real directory, when picker returned it.
            try(Cursor c=resolver.query(root,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
                if(c==null||!c.moveToFirst()||!BackupTransfer.canonicalDocId(rootId).equals(BackupTransfer.canonicalDocId(c.getString(0)))||!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(1)))throw new IOException("Carpeta local no disponible");
            }
        }
        String location(){String id=BackupTransfer.canonicalDocId(rootId);return id.startsWith("primary:")?"Interno / "+id.substring(8):id.replace(":"," / ");}
        private void name(String n)throws IOException{if(!BackupTransfer.safeFile(n))throw new IOException("Nombre de archivo inválido");}
        boolean contains(String n)throws IOException{return list().containsKey(n);}
        String[] projects()throws IOException{return list().entrySet().stream().filter(e->e.getKey().endsWith(".seq")&&e.getValue().file).map(Map.Entry::getKey).toArray(String[]::new);}
        void publishSeq(String name,byte[] data)throws IOException{
            if(!name.endsWith(".seq"))throw new IOException("Formato incorrecto");
            publishLocal(name,data,ProjectBackup.PROJECT);
        }
        void publishPad(String name,byte[] data)throws IOException{
            if(!name.endsWith(".seqpad"))throw new IOException("Formato incorrecto");
            publishLocal(name,data,PadConfig.LIMIT);
        }
        void publishTheme(String name,byte[] data)throws IOException{
            if(!name.endsWith(".seqtheme"))throw new IOException("Formato incorrecto");
            publishLocal(name,data,SmartTheme.LIMIT);
        }
        void publishMidi(String name,byte[] data)throws IOException{
            if(!name.endsWith(".mid"))throw new IOException("Formato incorrecto");
            publishLocal(name,data,MidiScore.LIMIT);
        }
        void publishScore(String name,byte[] data)throws IOException{
            if(!name.endsWith(".score.json"))throw new IOException("Formato incorrecto");
            publishLocal(name,data,UniverseScore.LIMIT);
        }
        private VerifiedPublish.Store transaction(){
            return new VerifiedPublish.Store(){
                private Uri stageUri;private String stageName;
                public boolean exists(String n)throws IOException{return contains(n);}
                public String reserve(String n)throws IOException{
                    name(n);if(contains(n))throw new IOException("Stage existente");
                    Uri created=DocumentsContract.createDocument(resolver,root,"application/octet-stream",n);
                    if(created==null||!AUTH.equals(created.getAuthority())||!BackupTransfer.directChild(rootId,n,DocumentsContract.getDocumentId(created)))throw new IOException("Stage no confirmado");
                    stageUri=created;stageName=n;return n;
                }
                private void owned(String n)throws IOException{if(stageUri==null||!n.equals(stageName))throw new IOException("Stage ajeno");}
                public OutputStream write(String id)throws IOException{owned(id);OutputStream out=resolver.openOutputStream(stageUri,"w");if(out==null)throw new IOException("Escritura local no disponible");return out;}
                public InputStream read(String id)throws IOException{return Saf.this.read(id);}
                public String rename(String id,String target)throws IOException{
                    owned(id);name(target);if(contains(target))throw new IOException("Destino existente");
                    Uri renamed=DocumentsContract.renameDocument(resolver,stageUri,target);
                    if(renamed==null||!AUTH.equals(renamed.getAuthority())||!BackupTransfer.directChild(rootId,target,DocumentsContract.getDocumentId(renamed)))throw new IOException("Publicación no confirmada");
                    stageUri=null;return target;
                }
                public void removeStage(String id)throws IOException{
                    if(stageUri==null||!id.equals(stageName))return;
                    Doc d=list().get(id);
                    if(d!=null&&d.file&&BackupTransfer.canonicalDocId(d.id).equals(BackupTransfer.canonicalDocId(DocumentsContract.getDocumentId(stageUri)))){
                        if(!DocumentsContract.deleteDocument(resolver,stageUri))throw new IOException("Stage no retirado");
                    }
                    stageUri=null;
                }
            };
        }
        private void publishLocal(String name,byte[] data,int limit)throws IOException{
            if(!BackupTransfer.safeFile(name)||data==null||data.length>limit)throw new IOException("Destino inválido");
            byte[] frozen=data.clone();
            VerifiedPublish.write(transaction(),name,()->new ByteArrayInputStream(frozen),frozen.length,".seqtik-"+UUID.randomUUID()+".tmp",()->false);
        }
        void publishWav(String name,OfflineWav.Sealed sealed,java.util.function.BooleanSupplier canceled)throws Exception{
            if(!name.endsWith(".wav")||!BackupTransfer.safeFile(name)||sealed.bytes()>OfflineWav.MAX_BYTES)throw new IOException("WAV destino o integridad inválidos");
            sealed.verify();
            VerifiedPublish.write(transaction(),name,()->Files.newInputStream(sealed.path(),LinkOption.NOFOLLOW_LINKS),(int)sealed.bytes(),".seqtik-"+UUID.randomUUID()+".tmp",canceled);
            sealed.verify();
        }
        private record Doc(String id,boolean file){}
        private Uri child(Doc d){return DocumentsContract.buildDocumentUriUsingTree(tree,d.id);}
        private Map<String,Doc> list()throws IOException{
            Map<String,Doc> result=new TreeMap<>();Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,rootId);
            String[] fields={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
            try(Cursor c=resolver.query(children,fields,null,null,null)){
                if(c==null)throw new IOException("Carpeta no disponible");int count=0;
                while(c.moveToNext()){
                    if(++count>10000)throw new IOException("Carpeta demasiado grande; elige una subcarpeta");
                    String id=c.getString(0),n=c.getString(1),mime=c.getString(2);
                    if(BackupTransfer.safeFile(n)){
                        if(!BackupTransfer.directChild(rootId,n,id))throw new IOException("Entrada local fuera de la carpeta");
                        if(result.put(n,new Doc(id,!DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)))!=null)throw new IOException("Entrada local ambigua");
                    }
                }
            }return result;
        }
        String[] receipts()throws IOException{
            Map<String,Doc> files=list();return files.keySet().stream().filter(n->n.endsWith(".receipt")&&files.get(n).file)
                .map(n->n.substring(0,n.length()-8)).filter(BackupTransfer::backupStem).filter(id->files.containsKey(id+".zip")&&files.get(id+".zip").file).toArray(String[]::new);
        }
        public InputStream read(String name)throws IOException{
            name(name);Doc d=list().get(name);if(d==null||!d.file)throw new IOException("Archivo no encontrado");
            InputStream in=resolver.openInputStream(child(d));if(in==null)throw new IOException("Lectura local no disponible");return in;
        }
        public OutputStream createNew(String name)throws IOException{
            name(name);if(list().containsKey(name))throw new IOException("Copia existente; no sobrescribir");
            Uri created=DocumentsContract.createDocument(resolver,root,name.endsWith(".zip")?"application/zip":"application/octet-stream",name);
            if(created==null||!AUTH.equals(created.getAuthority())||!BackupTransfer.directChild(rootId,name,DocumentsContract.getDocumentId(created)))throw new IOException("Proveedor cambió el nombre; copia no sellada");
            Doc d=list().get(name);if(d==null||!d.file||!BackupTransfer.canonicalDocId(d.id).equals(BackupTransfer.canonicalDocId(DocumentsContract.getDocumentId(created))))throw new IOException("No se confirmó el archivo creado");
            OutputStream out=resolver.openOutputStream(created,"w");if(out==null)throw new IOException("Escritura local no disponible");return out;
        }
    }
}
