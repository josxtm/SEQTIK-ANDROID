// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Two-file sealing protocol for a local SAF folder. A ZIP without the exact
 * independently re-read receipt is not a recoverable public backup. */
final class BackupTransfer {
    interface Store {
        InputStream read(String name)throws IOException;
        OutputStream createNew(String name)throws IOException;
    }
    static boolean localRoot(String scheme,String authority,String treeId){
        return "content".equals(scheme)&&"com.android.externalstorage.documents".equals(authority)&&localTreeId(treeId);
    }
    // ExternalStorageProvider uses volume:path. Admit local primary, Documents
    // alias and UUID mounted volumes, but no foreign/cloud provider or traversal.
    static boolean localTreeId(String id){
        if(id==null||id.length()>1024||id.codePoints().anyMatch(Character::isISOControl)||id.indexOf('\\')>=0)return false;
        int split=id.indexOf(':');if(split<1)return false;
        String volume=id.substring(0,split),path=id.substring(split+1);
        if(!volume.equals("primary")&&!volume.equals("home")&&!volume.matches("(?i)[0-9a-f]{4}-[0-9a-f]{4}|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}|[0-9a-f]{16}"))return false;
        if(path.isEmpty())return !volume.equals("primary");
        for(String c:path.split("/",-1))if(c.isEmpty()||c.equals(".")||c.equals(".."))return false;
        String lower=path.toLowerCase(Locale.ROOT);
        if(!volume.equals("home")&&(lower.equals("android/data")||lower.startsWith("android/data/")||lower.equals("android/obb")||lower.startsWith("android/obb/")||lower.equals("android/sandbox")||lower.startsWith("android/sandbox/")))return false;
        return true;
    }
    static String canonicalDocId(String id){
        if(id!=null&&id.startsWith("home:")){String p=id.substring(5);return "primary:Documents"+(p.isEmpty()?"":"/"+p);}
        return id;
    }
    static boolean directChild(String root,String name,String doc){
        if(!localTreeId(root)||name==null||doc==null||name.indexOf('/')>=0||name.indexOf('\\')>=0)return false;
        String canonical=canonicalDocId(root);String child=canonical+(canonical.endsWith(":")?"":"/")+name;
        return child.equals(canonicalDocId(doc));
    }
    private static void guard()throws IOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");}
    static void copy(InputStream input,OutputStream output,int max)throws IOException{
        if(input==null||output==null){if(input!=null)input.close();if(output!=null)output.close();throw new IOException("Flujo no disponible");}
        try(input;output){byte[] b=new byte[16384];int total=0;for(int n;(n=input.read(b))!=-1;){guard();if(n>max-total)throw new IOException("Límite copia");output.write(b,0,n);total+=n;}output.flush();}
    }
    static boolean projectName(String n){return n!=null&&n.matches("[\\p{L}0-9 _-]{1,48}")&&!n.trim().isEmpty();}
    static boolean backupStem(String n){return ProjectBackup.id(n)||(n!=null&&n.matches("[\\p{L}0-9 _-]{1,48} - [0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]{2}-[0-9]{2}-[0-9]{2} - [a-f0-9]{8}"));}
    static String namedStem(String name,String created,String id){
        if(!ProjectBackup.id(id))throw new IllegalArgumentException("ID inválido");
        String safe=name.replaceAll("[^\\p{L}0-9 _-]","_").trim();
        if(safe.isEmpty())safe="Proyecto";if(safe.length()>48)safe=safe.substring(0,48).trim();
        String time=java.time.Instant.parse(created).toString().substring(0,19).replace('T','_').replace(':','-');
        return safe+" - "+time+" - "+id.substring(0,8);
    }
    static String receiptId(byte[] receipt)throws IOException{
        String raw=new String(receipt,java.nio.charset.StandardCharsets.UTF_8);
        if(!raw.matches("[a-f0-9]{64}  [a-f0-9-]{36}\\.zip\\n[0-9]+\\n"))throw new IOException("Recibo inválido");
        String id=raw.substring(66,102);if(!ProjectBackup.id(id))throw new IOException("ID inválido");return id;
    }
    static boolean safeFile(String n){if(n==null)return false;if(n.endsWith(".zip"))return backupStem(n.substring(0,n.length()-4));if(n.endsWith(".receipt"))return backupStem(n.substring(0,n.length()-8));if(n.endsWith(".seqpad"))return projectName(n.substring(0,n.length()-7));if(n.endsWith(".seqtheme"))return projectName(n.substring(0,n.length()-9));if(n.endsWith(".score.json"))return projectName(n.substring(0,n.length()-11));if(n.endsWith(".seq")||n.endsWith(".mid")||n.endsWith(".wav"))return projectName(n.substring(0,n.length()-4));return n.matches("\\.seqtik-[a-f0-9-]{36}\\.tmp");}
    static void publish(Store store,Path local,String id)throws IOException{publish(store,local,id,id);}
    static void publish(Store store,Path local,String id,String stem)throws IOException{
        if(!backupStem(stem))throw new IOException("Nombre de copia inválido");
        guard();byte[] receipt=ProjectBackup.receipt(local,id);
        String file=stem+".zip",marker=stem+".receipt";
        try(InputStream in=Files.newInputStream(local)){copy(in,store.createNew(file),ProjectBackup.ARCHIVE);}
        try(InputStream in=store.read(file);InputStream expected=Files.newInputStream(local)){
            if(!same(in,expected,ProjectBackup.ARCHIVE))throw new IOException("Relectura ZIP diferente");
        }
        guard();
        try(OutputStream out=store.createNew(marker)){out.write(receipt);out.flush();}
        if(!Arrays.equals(ProjectBackup.read(store.read(marker),1024),receipt))throw new IOException("Relectura recibo diferente");
    }
    static void recover(Store store,Path local,String stem)throws IOException{
        recoverNamed(store,local,stem);
    }
    static String recoverNamed(Store store,Path local,String stem)throws IOException{
        guard();if(!backupStem(stem))throw new IOException("Nombre inválido");
        byte[] receipt=ProjectBackup.read(store.read(stem+".receipt"),1024);
        String id=receiptId(receipt);
        if(ProjectBackup.id(stem)&&!id.equals(stem))throw new IOException("Identidad de copia no corresponde");
        try(OutputStream out=Files.newOutputStream(local,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){copy(store.read(stem+".zip"),out,ProjectBackup.ARCHIVE);}
        ProjectBackup.verifyReceipt(local,id,receipt);guard();return id;
    }
    // readNBytes is available at API 33, so use a bounded filling loop instead.
    private static int fill(InputStream in,byte[] buf)throws IOException{
        int got=0;while(got<buf.length){int n=in.read(buf,got,buf.length-got);if(n<0)break;if(n==0){int v=in.read();if(v<0)break;buf[got++]=(byte)v;}else got+=n;}return got;
    }
    static boolean same(InputStream a,InputStream b,int max)throws IOException{
        if(a==null||b==null)return false;
        int total=0;byte[] x=new byte[16384],y=new byte[16384];for(;;){guard();int n=fill(a,x),m=fill(b,y);if(n!=m||n>max-total)return false;for(int i=0;i<n;i++)if(x[i]!=y[i])return false;total+=n;if(n<x.length)return true;}
    }
}
