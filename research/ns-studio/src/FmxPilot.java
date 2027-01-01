// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.app.Activity;
import android.content.Intent;
import android.provider.DocumentsContract;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Fixed-pin single-instrument pilot. No HTML execution, network, WAV or
 * separate output stream. Original user files must be imported locally. */
final class FmxPilot {
 static final int ENGINE=24, ID=ENGINE*256, KEY=6, GATES=4;
 static final String FMX="b3be5876d7417a52ddba7a2691b94f1a7a0922fde2f205e704c1c975433671bb";
 static final String AOT="4134df0ffa347221c7d731f4956f21b0ea599791d8945b4889e4388e69e8505c";
 static final String LIB="80296a4c22fcaaa7a34e8f06c46022949edfaff47a8e32d2706670622bb34c05";
 static final int IMPORT_FMX=6401, IMPORT_AOT=6402, EXPORT=6403;
 static final int[] MAP={0,1,2,3,4,5,6,7,8,9,10,11,12,13,16,27};
 static final int[] SCALE={10,1,10,1,1,10,10,10,10,2,10,100,1,1,1,10};
 static final Dsp008Catalog.Engine DESCRIPTOR=new Dsp008Catalog.Engine(ENGINE,KEY,"FM1 SYNTH LAB · FMX","FM1 SYNTH LAB ABI1",FMX,List.of(
 new Dsp008Catalog.Param("MasterGain ×10 dB",-600,60,-60),
 new Dsp008Catalog.Param("Osc1 Wave",0,3,2),
 new Dsp008Catalog.Param("Osc1 Level ×10",0,1000,800),
 new Dsp008Catalog.Param("Osc2 Wave",0,3,3),
 new Dsp008Catalog.Param("Osc2 Semi",-24,24,0),
 new Dsp008Catalog.Param("Osc2 Detune ×10",-500,500,70),
 new Dsp008Catalog.Param("Osc2 Level ×10",0,1000,600),
 new Dsp008Catalog.Param("Sub Level ×10",0,1000,350),
 new Dsp008Catalog.Param("Noise Level ×10",0,1000,50),
 new Dsp008Catalog.Param("Glide ×2 ms",0,1000,30),
 new Dsp008Catalog.Param("Cutoff ×10 Hz",400,180000,32000),
 new Dsp008Catalog.Param("Resonance ×100",50,1200,180),
 new Dsp008Catalog.Param("Filter Env",-100,100,45),
 new Dsp008Catalog.Param("Amp Attack ms",1,2000,8),
 new Dsp008Catalog.Param("Amp Release ms",1,5000,280),
 new Dsp008Catalog.Param("Delay Mix ×10",0,1000,180)));
 static final String TRANSPORT="pilot-fmx-transport.txt";
 private static final String INPUT="pilot-fmx-original.json", NATIVE="pilot-fmx-arm64.aot", REPORT="pilot-fmx-last.txt";
 final Studio ui;
 FmxPilot(Studio ui){this.ui=ui;}
 static native boolean openNative(byte[] admittedAot);
 static native int commandNative(int op,int a,int b);
 static native int renderNative(ByteBuffer stereo);
 static byte[] pinned(Path p,int size,String hash)throws Exception{
  req(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p)&&Files.size(p)==size,"FMX: archivo ausente o tamaño incorrecto");
  byte[] bytes=Plan.read(Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS),size);
  req(bytes.length==size&&Plan.sha(bytes).equals(hash),"FMX: PIN_BLOCKED");return bytes;
 }
 static byte[] admit(Studio s)throws Exception{
  req(s.tablet(),"FMX solo T60 Pro ARM64 autorizada");
  pinned(s.getFilesDir().toPath().resolve(INPUT),629783,FMX);
  var aot=pinned(s.getFilesDir().toPath().resolve(NATIVE),64276,AOT);
  var nativePath=Path.of(s.getApplicationInfo().nativeLibraryDir,"libseq_fmx.so");
  byte[] elf=Plan.read(Files.newInputStream(nativePath,LinkOption.NOFOLLOW_LINKS),16<<20);
  req(Plan.sha(elf).equals(LIB)&&Dsp008Admission.elf(elf),"FMX: biblioteca PIN_BLOCKED");
  return aot;
 }
 static void begin(Studio s)throws Exception{atomic(s.getFilesDir().toPath().resolve(REPORT),"FMX session started; no render receipt yet\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 static void transport(Studio s,String text){try{atomic(s.getFilesDir().toPath().resolve(TRANSPORT),text.getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(Exception e){android.util.Log.w("FMX","No se guardó transporte",e);}}
 static FmxPilot.Session start(Studio s)throws Exception{
  byte[] aot=admit(s);System.loadLibrary("seq_fmx");req(openNative(aot),"FMX: WAMR AOT no admitido");return new Session(s);
 }
 static final class Session{
  final Studio ui;final Thread owner=Thread.currentThread();final ByteBuffer bytes=ByteBuffer.allocateDirect(1024).order(ByteOrder.nativeOrder());final FloatBuffer floats=bytes.asFloatBuffer();
  long on,off,parameters,blocks,nanos,maxNs,late,errors;float peak;boolean closed;
  final long[] histogram=new long[101]; // <=0.1ms bins, saturated at 10ms
  Session(Studio s){ui=s;}
  void command(int op,int a,int b){req(Thread.currentThread()==owner&&!closed,"FMX propietario");int rc=commandNative(op,a,b);if(rc!=0){errors++;throw new IllegalStateException("FMX comando "+op+" · "+rc);}if(op==1)parameters++;if(op==2)on++;if(op==3)off++;}
  void block(){req(Thread.currentThread()==owner&&!closed,"FMX propietario");long t=System.nanoTime();int rc=renderNative(bytes);long elapsed=System.nanoTime()-t;
   if(rc!=0){errors++;throw new IllegalStateException("FMX render · "+rc);}blocks++;nanos+=elapsed;maxNs=Math.max(maxNs,elapsed);if(elapsed>Dsp008Budget.DEADLINE_NS)late++;histogram[(int)Math.min(100,elapsed/100000)]++;
   for(int i=0;i<256;i++)peak=Math.max(peak,Math.abs(floats.get(i)));
  }
  void close(){if(closed)return;closed=true;int result=commandNative(5,0,0);if(result!=0)errors++;try{
   long sum=0,p99=0;for(int i=0;i<histogram.length;i++){sum+=histogram[i];if(sum*100>=blocks*99){p99=i;break;}}
   String report="FMX PILOT 001\nFMX_SHA256="+FMX+"\nAOT_SHA256="+AOT+"\nARM64_LIB_SHA256="+LIB+"\nblocks_44100_128="+blocks+"\nnotes_on="+on+"\nnotes_off="+off+"\nparameters="+parameters+"\nmean_render_us="+(blocks==0?"N/D":Long.toString(nanos/blocks/1000))+"\np99_render_bucket_us="+(blocks==0?"N/D":Long.toString(p99*100))+"\nmax_render_us="+maxNs/1000+"\nlate_render_blocks="+late+"\npeak_before_mix="+peak+"\nerrors="+errors+"\nclose="+result+"\nnot_acoustic_certification=true\n";
   atomic(ui.getFilesDir().toPath().resolve(REPORT),report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   }catch(Exception e){android.util.Log.w("FMX","No se guardó diagnóstico",e);}if(result!=0)throw new IllegalStateException("FMX cierre no confirmado");
  }
 }
 static void atomic(Path dest,byte[] b)throws Exception{
  Path temp=Files.createTempFile(dest.getParent(),".fmx-",".tmp");
  try{try(FileOutputStream o=new FileOutputStream(temp.toFile())){o.write(b);o.getFD().sync();}Files.move(temp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);req(Arrays.equals(Files.readAllBytes(dest),b),"FMX relectura distinta");}finally{Files.deleteIfExists(temp);}
 }
 static void local(Uri u){req(u!=null&&"content".equals(u.getScheme())&&"com.android.externalstorage.documents".equals(u.getAuthority()),"Solo almacenamiento local interno");String id=DocumentsContract.getDocumentId(u);req(id.startsWith("primary:")&&BackupTransfer.localTreeId(id),"Solo almacenamiento interno");}
 void pick(int code){ui.instrumentIdle();req(ui.tablet(),"Solo tablet autorizada");ui.startActivityForResult(new Intent(code==EXPORT?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).setType(code==EXPORT?"application/zip":"*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,"FMX-PILOT-001-"+System.currentTimeMillis()+".zip"),code);}
 void menu(){
  SeqDialog d=new SeqDialog(ui,"FMX · PILOT 001",true);d.floating("fmx");
  String admission;try{admit(ui);admission="PIN_VERIFIED · listo para prueba";}catch(Exception e){admission="BLOQUEADO · "+e.getMessage();}
  d.paragraph(admission+"\nUn instrumento original, 4 gates lógicas, 16 controles de 30. Importa los dos originales de FLOW LAB. No WAV. STOP para cambiar.");
  d.grid(List.of(SeqDialog.card("Importar FMX","open",()->pick(IMPORT_FMX)),SeqDialog.card("Importar AOT ARM64","open",()->pick(IMPORT_AOT)),SeqDialog.card("Exportar diagnóstico ZIP","save",()->pick(EXPORT))),3);d.showWindow();
 }
 boolean handle(int code,int result,Intent data){
  if(code!=IMPORT_FMX&&code!=IMPORT_AOT&&code!=EXPORT)return false;if(result!=Activity.RESULT_OK||data==null)return true;
  ui.safe(()->{ui.instrumentIdle();req(ui.tablet(),"Solo tablet");Uri u=data.getData();local(u);
   if(code!=EXPORT){int n=code==IMPORT_FMX?629783:64276;String pin=code==IMPORT_FMX?FMX:AOT;byte[] b=Plan.read(ui.getContentResolver().openInputStream(u),n);req(b.length==n&&Plan.sha(b).equals(pin),"PIN_BLOCKED · original incorrecto");atomic(ui.getFilesDir().toPath().resolve(code==IMPORT_FMX?INPUT:NATIVE),b);ui.msg("FMX: original verificado");menu();}
   else {Path p=ui.getFilesDir().toPath().resolve(REPORT);req(Files.isRegularFile(p),"Ejecuta una sesión FMX primero");byte[] report=Files.readAllBytes(p);
    Path tr=ui.getFilesDir().toPath().resolve(TRANSPORT);byte[] transport=Files.isRegularFile(tr)?Files.readAllBytes(tr):"TRANSPORT NOT MEASURED\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    ByteArrayOutputStream mem=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(mem)){for(var entry:Map.of("diagnostico.txt",report,"transporte.txt",transport).entrySet()){zip.putNextEntry(new ZipEntry(entry.getKey()));zip.write(entry.getValue());zip.closeEntry();}zip.putNextEntry(new ZipEntry("SHA256SUMS"));zip.write((Plan.sha(report)+"  diagnostico.txt\n"+Plan.sha(transport)+"  transporte.txt\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}
    byte[] sealed=mem.toByteArray();try(OutputStream out=ui.getContentResolver().openOutputStream(u,"w")){req(out!=null,"Sin salida");out.write(sealed);}
    req(Arrays.equals(Plan.read(ui.getContentResolver().openInputStream(u),1<<20),sealed),"ZIP no verificado");
    ui.msg("Diagnóstico ZIP exportado y releído; sin audio");}
  });return true;
 }
}
