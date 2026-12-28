// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Candidate insert, sole render owner. Production gate deliberately false.
 * No native load or audio method is reached in virtual tests. */
final class FxRack implements AutoCloseable{
 static final boolean PRODUCTION_ADMITTED=false;
 interface Backend{long open(int kind);boolean set(long handle,int key,int value);boolean process(long handle,int[] lr,int frames);void close(long handle);}
 static final int[][][] RANGES={{{2,16},{1,40},{0,100}},{{0,100},{0,100},{0,100},{0,100}},{{1,100},{0,100}},{{0,100},{0,100},{0,90},{0,100}}};
 final boolean admitted;final Backend backend;final Thread owner;private long handle;private int kind=-1;private boolean bypass;
 FxRack(boolean admitted,Backend backend){this.admitted=admitted;this.backend=Objects.requireNonNull(backend);owner=Thread.currentThread();}
 static FxRack production(boolean tablet){return new FxRack(PRODUCTION_ADMITTED&&tablet,new NativeDockFx());}
 private void owner(){req(Thread.currentThread()==owner,"FX: propietario incorrecto");}
 static void validate(int kind,int key,int value){req(kind>=0&&kind<RANGES.length&&key>=0&&key<RANGES[kind].length&&value>=RANGES[kind][key][0]&&value<=RANGES[kind][key][1],"Parámetro FX fuera de rango");}
 boolean active(){return admitted&&handle!=0&&!bypass;}
 void select(int type,List<Integer> values){
  owner();req(admitted,"FX no admitido acústicamente");req(type>=0&&type<RANGES.length&&values.size()==RANGES[type].length,"Tipo/valores FX");for(int k=0;k<values.size();k++)validate(type,k,values.get(k));
  long next=backend.open(type);req(next>0,"No se pudo abrir FX");
  try{for(int k=0;k<values.size();k++)req(backend.set(next,k,values.get(k)),"Parámetro rechazado");}catch(RuntimeException e){backend.close(next);throw e;}
  close();handle=next;kind=type;bypass=false;
 }
 void set(int key,int value){owner();req(handle!=0,"FX cerrado");validate(kind,key,value);if(!backend.set(handle,key,value)){close();throw new IllegalStateException("FX rechazado");}}
 void bypass(boolean value){owner();bypass=value;}
 void process(int[] lr,int frames){
  owner();req(lr!=null&&frames>0&&frames<=128&&lr.length>=2*frames,"Bloque FX inválido");if(!active())return;
  for(int i=0;i<frames*2;i++)req(lr[i]>=-32767&&lr[i]<=32767,"Dominio FX excedido");
  if(!backend.process(handle,lr,frames)){close();throw new IllegalStateException("FX rechazado");}
 }
 @Override public void close(){owner();if(handle!=0){long h=handle;handle=0;kind=-1;bypass=true;backend.close(h);}}
}
