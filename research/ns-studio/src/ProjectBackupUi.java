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

/** Minimal entry point from Settings. SAF grants only a user-selected primary
 * Documents/SEQTIK-PROJECTS tree for this operation. No network or SEND.
 * Private staging is deleted; orphan external ZIPs without receipts aren't listed. */
final class ProjectBackupUi {
    static final int EXPORT=71, RECOVER=72;
    static final String AUTH="com.android.externalstorage.documents", ROOT="primary:Documents/SEQTIK-PROJECTS";
    private final Studio s;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private Future<?> running;
    private Snapshot pending;
    private record Snapshot(byte[] bytes,String name){}
    ProjectBackupUi(Studio s){this.s=s;}
    private ProjectBackup backup(Set<Integer> ids){return new ProjectBackup(Set.of(Plan.DSP,Pin.R1,Plan.R2,Plan.NS006),ids,Plan::wav);}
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
        d.paragraph("Selecciona o crea la carpeta Documents/SEQTIK-PROJECTS del almacenamiento interno. Confirma que no está sincronizada ni respaldada en la nube. Si no puedes confirmarlo, cancela.");
        d.footer("Confirmar local",()->{
            pending=snapshot;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
            s.startActivityForResult(i,request);
        });d.showWindow();
    }
    boolean handle(int request,int result,Intent data){
        if(request!=EXPORT&&request!=RECOVER)return false;
        Snapshot snapshot=pending;pending=null;
        if(result!=Activity.RESULT_OK||data==null)return true;
        s.safe(()->{
            s.idle();Uri uri=data.getData();Saf store=new Saf(s.getContentResolver(),uri);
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
                String[] ids=store.receipts();Plan.req(ids.length>0,"Sin copias selladas");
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
        running=io.submit(()->{String result;try{result=operation.call();}catch(Exception e){result="Copia no confirmada · "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
            final String message=result;s.runOnUiThread(()->{if(!s.isFinishing()&&!s.isDestroyed())s.msg(message);});
        });
    }
    boolean busy(){return running!=null&&!running.isDone();}
    void close(){pending=null;if(running!=null)running.cancel(true);io.shutdownNow();}
    /** Strict provider and document IDs; do not treat EXTRA_LOCAL_ONLY alone
     * as proof of locality. No persistent grant; owner confirms no sync. */
    static final class Saf implements BackupTransfer.Store {
        final ContentResolver resolver;final Uri tree,root;
        Saf(ContentResolver r,Uri uri)throws IOException{
            if(uri==null||!DocumentsContract.isTreeUri(uri)||!BackupTransfer.localRoot(uri.getScheme(),uri.getAuthority(),DocumentsContract.getTreeDocumentId(uri)))throw new IOException("Selecciona almacenamiento interno/Documents/SEQTIK-PROJECTS");
            resolver=r;tree=uri;root=DocumentsContract.buildDocumentUriUsingTree(tree,ROOT);
        }
        private void name(String n)throws IOException{if(!n.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(zip|receipt)"))throw new IOException("Nombre de copia inválido");}
        private Uri child(String n)throws IOException{name(n);return DocumentsContract.buildDocumentUriUsingTree(tree,ROOT+"/"+n);}
        private Map<String,String> list()throws IOException{
            Map<String,String> result=new TreeMap<>();Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,ROOT);
            String[] fields={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
            try(Cursor c=resolver.query(children,fields,null,null,null)){
                if(c==null)throw new IOException("Carpeta no disponible");int count=0;
                while(c.moveToNext()){
                    if(++count>1024)throw new IOException("Carpeta de copias demasiado grande");
                    String id=c.getString(0),n=c.getString(1),mime=c.getString(2);
                    if(id!=null&&n!=null&&id.equals(ROOT+"/"+n)&&!DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){
                        if(result.put(n,id)!=null)throw new IOException("Entrada local ambigua");
                    }
                }
            }return result;
        }
        String[] receipts()throws IOException{
            Map<String,String> files=list();return files.keySet().stream().filter(n->n.endsWith(".receipt"))
                .map(n->n.substring(0,n.length()-8)).filter(ProjectBackup::id).filter(id->files.containsKey(id+".zip")).toArray(String[]::new);
        }
        public InputStream read(String name)throws IOException{
            name(name);if(!list().containsKey(name))throw new IOException("Archivo no encontrado");InputStream in=resolver.openInputStream(child(name));if(in==null)throw new IOException("Lectura local no disponible");return in;
        }
        public OutputStream createNew(String name)throws IOException{
            name(name);if(list().containsKey(name))throw new IOException("Copia existente; no sobrescribir");
            Uri created=DocumentsContract.createDocument(resolver,root,name.endsWith(".zip")?"application/zip":"application/octet-stream",name);
            if(created==null||!AUTH.equals(created.getAuthority())||!ROOT.concat("/").concat(name).equals(DocumentsContract.getDocumentId(created)))throw new IOException("Proveedor cambió el nombre; copia no sellada");
            OutputStream out=resolver.openOutputStream(created,"w");if(out==null)throw new IOException("Escritura local no disponible");return out;
        }
    }
}
