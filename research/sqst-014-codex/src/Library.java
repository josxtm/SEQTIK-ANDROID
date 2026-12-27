package org.mwave.seqtik.soundlab;

import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.system.*;
import java.io.*;
import java.util.*;
import static android.provider.DocumentsContract.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class Library {
    final Context ctx;
    final ContentResolver resolver;
    final Uri tree,base;
    final String treeId,prefix;
    final LocalGrant grant;
    final boolean admitted;
    final Map<String,Uri> children=new HashMap<>();
    final CommitIndex index=new CommitIndex();
    final TreeMap<String,Recipe> entries=new TreeMap<>();
    int rejected;
    final SoundIndex catalog;
    static long free(){return new StatFs(Environment.getExternalStorageDirectory().getPath()).getAvailableBytes();}
    static void admit(Context c,boolean owner){
        Policy.owner(Build.PRODUCT,android.os.Process.is64Bit()&&Build.SUPPORTED_64_BIT_ABIS.length>0
                &&Build.SUPPORTED_64_BIT_ABIS[0].equals("arm64-v8a"),
            (int)Os.sysconf(OsConstants._SC_PAGESIZE),owner);
    }
    static void storage(Context c){
        PackageManager pm=c.getPackageManager();
        ProviderInfo pi=pm.resolveContentProvider(LOCAL_AUTHORITY,0);
        req(pi!=null&&pm.checkSignatures("android",pi.packageName)==PackageManager.SIGNATURE_MATCH,
            "Proveedor local no acreditado");
        req(Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())
            &&Environment.isExternalStorageEmulated()&&!Environment.isExternalStorageRemovable(),"Volumen no válido");
    }
    static String idOf(Uri u){
        req(u!=null&&"content".equals(u.getScheme())&&LOCAL_AUTHORITY.equals(u.getAuthority())
            &&isTreeUri(u),"Elige una carpeta del almacenamiento interno, sin nube ni SD");
        String id=getTreeDocumentId(u);
        req(internalTree(id)&&u.equals(buildTreeDocumentUri(LOCAL_AUTHORITY,id)),
            "Elige un árbol SAF válido de la memoria interna");
        return id;
    }
    static String path(Uri tree){
        return "Interna / "+idOf(tree).substring("primary:".length());
    }
    static void access(Context c,Uri tree){
        String id=idOf(tree);
        storage(c);
        ContentResolver cr=c.getContentResolver();
        boolean rw=false;
        for(UriPermission p:cr.getPersistedUriPermissions())
            if(tree.equals(p.getUri())&&p.isReadPermission()&&p.isWritePermission())rw=true;
        req(rw,"Permiso persistente de lectura y escritura ausente · vuelve a elegir la carpeta");
        String[] columns={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_MIME_TYPE,Document.COLUMN_FLAGS};
        try(Cursor row=cr.query(buildDocumentUriUsingTree(tree,id),columns,null,null,null)){
            req(row!=null&&row.moveToFirst(),"Carpeta no disponible · comprueba si se movió o eliminó");
            req(id.equals(row.getString(0))&&Document.MIME_TYPE_DIR.equals(row.getString(1)),
                "El destino no es la carpeta seleccionada");
            req((row.getInt(2)&Document.FLAG_DIR_SUPPORTS_CREATE)!=0,"Carpeta sin permiso para crear archivos");
        }
    }
    static byte[] read(ContentResolver cr,Uri u,int max)throws IOException{
        try(InputStream in=Objects.requireNonNull(cr.openInputStream(u))){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[32768];
            int n;
            while((n=in.read(buf))!=-1){
                req(n>0,"Lectura interrumpida");
                req(n<=max-data.size(),"Más de "+max+" bytes · tamaño rechazado");
                data.write(buf,0,n);
            }
            return data.toByteArray();
        }
    }
    static byte[] firmware(Context c,Uri uri)throws IOException{
        req(uri!=null&&"content".equals(uri.getScheme())&&isDocumentUri(c,uri),"Selecciona un documento SAF local");
        String id=getDocumentId(uri);
        Policy.file(uri.getAuthority(),id);
        req(uri.equals(buildDocumentUri(uri.getAuthority(),id)),"URI de documento no canónica");
        ProviderInfo pi=c.getPackageManager().resolveContentProvider(uri.getAuthority(),0);
        req(pi!=null&&(pi.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0,"Proveedor local del sistema no disponible");
        byte[] fw=read(c.getContentResolver(),uri,Policy.SIZE);
        Policy.verifyFirmware(fw);
        return fw;
    }
    Library(Context c,boolean owner,Uri selected){
        admitted=owner;ctx=c;resolver=c.getContentResolver();tree=selected;
        treeId=idOf(tree);
        prefix=treeId.equals("primary:")?treeId:treeId+"/";
        base=buildDocumentUriUsingTree(tree,treeId);
        grant=validate(owner);catalog=new SoundIndex(this);
    }
    LocalGrant validate(boolean owner){
        admit(ctx,owner);access(ctx,tree);
        LocalGrant l=new LocalGrant(tree.getAuthority(),treeId,true,true,true,owner,owner,true);
        l.verify();return l;
    }
    byte[] get(String name,int max)throws IOException{
        Uri u=children.get(name);
        req(u!=null,"Falta archivo");
        return read(resolver,u,max);
    }
    byte[] put(String name,byte[] bytes)throws Exception{
        return put(base,name,name,bytes);
    }
    byte[] put(Uri parent,String file,String name,byte[] bytes)throws Exception{
        req(!children.containsKey(name)&&name.matches("[A-Za-z0-9._-]{1,100}"),"Conflicto de nombre");
        Uri target=new TreeStore(this).child(parent,file);
        String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(name.lastIndexOf('.')+1));
        Uri made=createDocument(resolver,parent,mime==null?"application/octet-stream":mime,file);
        req(made!=null,"No se pudo crear el archivo · revisa la carpeta y el espacio");
        req(target.equals(made),"SAF cambió el destino");
        ParcelFileDescriptor fd=Objects.requireNonNull(resolver.openFileDescriptor(target,"rwt"));
        try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(fd)){
            out.write(bytes);out.flush();fd.getFileDescriptor().sync();
        }
        children.put(name,target);
        byte[] actual=get(name,bytes.length);
        req(Arrays.equals(bytes,actual),"Fallo de relectura");
        return actual;
    }
    Proof verify(CommitIndex.Marker m,byte[] wav)throws Exception{
        byte[] meta=get(m.sidecarName(),65536), stamps=get(m.stampsName(),2097152);
        req(hash(meta).equals(m.sidecarSha())&&hash(stamps).equals(m.stampsSha())
            &&hash(wav).equals(m.wavSha()),"Integridad");
        Proof p=new Proof(Proof.decode(meta),m.attempt(),wav,stamps,!getDocumentId(children.get(m.wavName())).equals(prefix+m.wavName()));
        req(hash(get("qa-"+m.attempt()+".wav",2647124)).equals(m.wavSha())
            &&hash(get("qa-"+m.attempt()+".stamps.json",2097152)).equals(m.stampsSha()),"QA alterada");
        req(p.marker.equals(m)&&Arrays.equals(meta,p.metadata),"Receta o evidencia alterada");
        return p;
    }
    void scan()throws Exception{
        new TreeStore(this).scan();
        for(String name:children.keySet()){
            if(!name.matches("ready-[a-f0-9-]{36}\\.commit"))continue;
            try{
                CommitIndex.Marker m=CommitIndex.Marker.parse(get(name,512));
                req(m.markerName().equals(name),"Marcador renombrado");
                Proof p=verify(m,get(m.wavName(),2647124));
                if(index.admit(m,p.recipe,p.receipt,m.stampsSha(),grant)==CommitIndex.Result.CONFLICT){
                    entries.remove(m.recipeKey());rejected++;
                }else entries.put(m.recipeKey(),p.recipe);
            }catch(IllegalArgumentException|org.json.JSONException|FileNotFoundException|IndexOutOfBoundsException e){rejected++;}
        }
        for(Recipe r:entries.values())catalog.add(r,index.select(r.key()));
        catalog.save();
    }
    String latest()throws IOException{
        req(!entries.isEmpty(),"No hay WAV válido · extrae dos tomas o verifica la carpeta");
        if(entries.size()==1)return entries.firstKey();
        long newest=0;String key=null;
        for(String k:entries.keySet()){
            Uri marker=children.get(index.select(k).markerName());
            try(Cursor c=resolver.query(marker,new String[]{Document.COLUMN_LAST_MODIFIED},null,null,null)){
                req(c!=null&&c.moveToFirst()&&c.getLong(0)>0,"Sin fecha fiable · elige en Biblioteca");
                long time=c.getLong(0);
                if(time==newest)key=null;
                if(time>newest){key=k;newest=time;}
            }
        }
        req(key!=null,"Fechas iguales · elige en Biblioteca");
        return key;
    }
    byte[] playback(String key)throws Exception{
        CommitIndex.Marker m=index.select(key);
        req(m!=null&&m.equals(CommitIndex.Marker.parse(get(m.markerName(),512))),"Toma no disponible");
        byte[] wav=get(m.wavName(),2647124);
        verify(m,wav);return wav;
    }
    void commit(Recipe r,Engine a,Engine b,Runnable seal,Runnable storing)throws Exception{
        String id=UUID.randomUUID().toString();
        byte[] first=a.pcm.toByteArray(),second=b.pcm.toByteArray();
        byte[] stamps=a.stamps(),other=b.stamps();
        req(stamps.length<=2097152&&other.length<=2097152,"Demasiadas estampas");
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        raw.write(header(first.length/4)); raw.write(first);
        Policy.same(hash(first),hash(second));Policy.same(hash(stamps),hash(other));
        byte[] wav=raw.toByteArray();
        Proof p=new Proof(r,id,wav,stamps,true);
        storing.run();
        TreeStore.Target target=new TreeStore(this).prepare(r,id);
        Uri dir=target.control();
        put(dir,"take-"+id+".stamps.json","take-"+id+".stamps.json",stamps);
        raw.reset();raw.write(header(second.length/4));raw.write(second);
        put(dir,"qa-"+id+".wav","qa-"+id+".wav",raw.toByteArray());
        put(dir,"qa-"+id+".stamps.json","qa-"+id+".stamps.json",other);
        CommitIndex.Marker m=p.marker;
        put(dir,TreeStore.RECORD,m.sidecarName(),p.metadata);
        // Defer the visible WAV until the non-cancellable seal. The marker is always last.
        validate(admitted);
        seal.run();
        put(target.preset(),target.file(),m.wavName(),wav);
        Proof check=verify(m,get(m.wavName(),2647124));
        req(index.admit(m,r,check.receipt,hash(stamps),validate(admitted))==CommitIndex.Result.INSERTED,"Conflicto");
        req(CommitIndex.Marker.parse(put(dir,m.markerName(),m.markerName(),m.encode())).equals(m),"Marcador inválido");
        catalog.add(r,m);catalog.save();
    }
}
