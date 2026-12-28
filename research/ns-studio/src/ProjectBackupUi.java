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
    static final int EXPORT=71, RECOVER=72;
    static final String AUTH="com.android.externalstorage.documents", LAST_FOLDER="backup.last.local.tree";
    private final Studio s;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private Future<?> running;
    private Snapshot pending;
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
    private static Uri localTree(String text){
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
        if(request!=EXPORT&&request!=RECOVER)return false;
        Snapshot snapshot=pending;pending=null;
        if(result!=Activity.RESULT_OK||data==null)return true;
        s.safe(()->{
            s.idle();Uri uri=data.getData();Saf store;
            try{store=new Saf(s.getContentResolver(),uri);rememberFolder(uri,data.getFlags());}
            catch(Exception e){android.util.Log.w("SeqtikBackup","Rejected local tree",e);s.msg("Elige una carpeta local de almacenamiento interno, SD o USB.");return;}
            Plan.req(running==null||running.isDone(),"Copia en curso");
            if(request==EXPORT){Plan.req(snapshot!=null,"Operación anterior cancelada");Set<Integer> ids=Set.copyOf(s.sounds.keySet());String app=s.getPackageName();
                start(()->{
                    Path dir=Files.createTempDirectory(s.getCacheDir().toPath(),"seqtik-export-");
                    Path zip=dir.resolve("backup.zip");
                    try{
                        ProjectBackup pb=backup(ids);pb.export(s.getFilesDir().toPath(),snapshot.bytes,snapshot.name,app,zip);
                        String id=pb.inspect(zip).id();BackupTransfer.publish(store,zip,id);return "Copia local verificada · "+id;
                    }finally{Files.deleteIfExists(zip);Files.deleteIfExists(dir);}
                });
            }else{
                String[] ids;try{ids=store.receipts();}catch(Exception e){android.util.Log.w("SeqtikBackup","Cannot list local tree",e);s.msg("No se pudo leer la carpeta. Elige otra carpeta local.");return;}
                Plan.req(ids.length>0,"Sin copias selladas en esta carpeta");
                s.choose("Recuperar copia local (archivo nuevo)",ids,i->s.safe(()->{
                    s.idle();String id=ids[i];Set<Integer> admitted=Set.copyOf(s.sounds.keySet());
                    start(()->{
                        Path dir=Files.createTempDirectory(s.getCacheDir().toPath(),"seqtik-import-"),zip=dir.resolve("backup.zip");
                        try{
                            BackupTransfer.recover(store,zip,id);ProjectBackup pb=backup(admitted);ProjectBackup.Verified v=pb.inspect(zip);
                            Plan.req(v.id().equals(id),"ID de recibo no corresponde");Plan.open(new String(v.project(),StandardCharsets.UTF_8),admitted);
                            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
                            Path saved=pb.restore(s.getFilesDir().toPath(),v,phase->{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");});
                            return "Recuperado sin sobrescribir · "+saved.getFileName()+" · abre desde Abrir";
                        }finally{Files.deleteIfExists(zip);Files.deleteIfExists(dir);}
                    });
                }));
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
        private void name(String n)throws IOException{if(!n.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(zip|receipt)"))throw new IOException("Nombre de copia inválido");}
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
                    if(n!=null&&n.matches("[0-9a-f-]{36}\\.(zip|receipt)")){
                        if(!BackupTransfer.directChild(rootId,n,id))throw new IOException("Entrada local fuera de la carpeta");
                        if(result.put(n,new Doc(id,!DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)))!=null)throw new IOException("Entrada local ambigua");
                    }
                }
            }return result;
        }
        String[] receipts()throws IOException{
            Map<String,Doc> files=list();return files.keySet().stream().filter(n->n.endsWith(".receipt")&&files.get(n).file)
                .map(n->n.substring(0,n.length()-8)).filter(ProjectBackup::id).filter(id->files.containsKey(id+".zip")&&files.get(id+".zip").file).toArray(String[]::new);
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
