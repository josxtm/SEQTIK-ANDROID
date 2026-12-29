// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.*;import java.util.*;import java.util.function.BooleanSupplier;
import java.util.concurrent.CancellationException;

/** Non-overwriting local publication protocol. Provider must reserve a unique
 * stage and return its identity; rename is checked and read back. If commit
 * status is unknown, never delete an existing destination. No audio here. */
final class VerifiedPublish{
 interface Store{
  boolean exists(String name)throws IOException;
  String reserve(String stage)throws IOException;
  OutputStream write(String ownedId)throws IOException;
  InputStream read(String nameOrId)throws IOException;
  String rename(String ownedId,String target)throws IOException;
  void removeStage(String ownedId)throws IOException;
 }
 interface Source{InputStream open()throws IOException;}
 private static void guard(BooleanSupplier canceled){if(Thread.currentThread().isInterrupted()||canceled.getAsBoolean())throw new CancellationException("Publicación cancelada");}
 private static InputStream require(InputStream in)throws IOException{if(in==null)throw new IOException("Flujo no disponible");return in;}
 static void write(Store s,String target,Source source,int size,String stage,BooleanSupplier canceled)throws IOException{
  if(target==null||stage==null||target.equals(stage)||size<=0||size>64<<20)throw new IOException("Publicación fuera de límites");
  guard(canceled);if(s.exists(target)||s.exists(stage))throw new IOException("Destino existente");
  String id=s.reserve(stage);if(id==null||!id.equals(stage))throw new IOException("Reserva no confirmada");
  boolean commit=false;Throwable problem=null;
  try{
   guard(canceled);try(InputStream in=require(source.open());OutputStream out=s.write(id)){
    if(out==null)throw new IOException("Escritura no disponible");byte[] b=new byte[16384];int total=0;
    for(int count;(count=in.read(b))!=-1;){guard(canceled);if(count==0)throw new IOException("Flujo sin progreso");if(count>size-total)throw new IOException("Fuente excedida");out.write(b,0,count);total+=count;}
    if(total!=size)throw new IOException("Fuente truncada");out.flush();
   }
   try(InputStream a=require(s.read(id));InputStream b=require(source.open())){if(!same(a,b,size,canceled))throw new IOException("Stage diferente");}
   guard(canceled);if(s.exists(target))throw new IOException("Destino existente");
   // Provider may return a different name or fail after commit; re-read only
   // exact target, and never attempt a destructive rollback of that target.
   String published=s.rename(id,target);if(!target.equals(published))throw new IOException("Nombre de publicación no confirmado");
   commit=true;
   // Cancellation after commit has no rollback; complete verification instead.
   try(InputStream a=require(s.read(target));InputStream b=require(source.open())){if(!same(a,b,size,()->false))throw new IOException("Publicación final no confirmada");}
  }catch(IOException|RuntimeException e){problem=e;throw e;}finally{if(!commit)try{s.removeStage(id);}catch(IOException|RuntimeException cleanup){if(problem!=null){if(cleanup!=problem)problem.addSuppressed(cleanup);}else throw cleanup;}}
 }
 private static int fill(InputStream in,byte[] buf)throws IOException{int got=0;while(got<buf.length){int n=in.read(buf,got,buf.length-got);if(n<0)break;if(n==0)throw new IOException("Flujo sin progreso");got+=n;}return got;}
 private static boolean same(InputStream a,InputStream b,int exact,BooleanSupplier canceled)throws IOException{
  byte[] x=new byte[16384],y=new byte[16384];int total=0;
  for(;;){guard(canceled);int m=fill(a,x),n=fill(b,y);if(m!=n||m>exact-total)return false;for(int j=0;j<m;j++)if(x[j]!=y[j])return false;total+=m;if(m<x.length)return total==exact;}
 }
}
