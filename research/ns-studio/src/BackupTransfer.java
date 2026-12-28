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
        return "content".equals(scheme)&&"com.android.externalstorage.documents".equals(authority)
            &&"primary:Documents/SEQTIK-PROJECTS".equals(treeId);
    }
    private static void guard()throws IOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");}
    static void copy(InputStream input,OutputStream output,int max)throws IOException{
        if(input==null||output==null){if(input!=null)input.close();if(output!=null)output.close();throw new IOException("Flujo no disponible");}
        try(input;output){byte[] b=new byte[16384];int total=0;for(int n;(n=input.read(b))!=-1;){guard();if(n>max-total)throw new IOException("Límite copia");output.write(b,0,n);total+=n;}output.flush();}
    }
    static void publish(Store store,Path local,String id)throws IOException{
        guard();byte[] receipt=ProjectBackup.receipt(local,id);
        String file=id+".zip",marker=id+".receipt";
        try(InputStream in=Files.newInputStream(local)){copy(in,store.createNew(file),ProjectBackup.ARCHIVE);}
        try(InputStream in=store.read(file);InputStream expected=Files.newInputStream(local)){
            if(!same(in,expected,ProjectBackup.ARCHIVE))throw new IOException("Relectura ZIP diferente");
        }
        guard();
        try(OutputStream out=store.createNew(marker)){out.write(receipt);out.flush();}
        if(!Arrays.equals(ProjectBackup.read(store.read(marker),1024),receipt))throw new IOException("Relectura recibo diferente");
    }
    static void recover(Store store,Path local,String id)throws IOException{
        guard();if(!ProjectBackup.id(id))throw new IOException("ID inválido");
        byte[] receipt=ProjectBackup.read(store.read(id+".receipt"),1024);
        try(OutputStream out=Files.newOutputStream(local,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){copy(store.read(id+".zip"),out,ProjectBackup.ARCHIVE);}
        ProjectBackup.verifyReceipt(local,id,receipt);guard();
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
