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

/** Fixed-pin two-instrument pilot. No HTML execution, network, WAV or
 * separate output stream. Original user files must be imported locally. */
final class FmxPilot {
 static final int ENGINE=24, ID=ENGINE*256, KEY=6, GATES=4;
 static final String FMX="b3be5876d7417a52ddba7a2691b94f1a7a0922fde2f205e704c1c975433671bb";
 static final String AOT="4134df0ffa347221c7d731f4956f21b0ea599791d8945b4889e4388e69e8505c";
 static final String LIB="6660d23c393d076ee5c15e179b841ac769023d6035a5e1aa5785785e8735e24b";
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
 static final int IMPORT_DRUM_FMX=6404,IMPORT_DRUM_AOT=6405;
 static final String SESSION="pilot-fmx-session.txt";
 record PinSpec(int key,String name,String stem,int fmxSize,String fmx,String wasm,int aotSize,String aot){}
 static final PinSpec SYNTH=new PinSpec(6,"SYNTH","pilot-fmx",629783,FMX,"5fb02aebb600edcc319d58e76e01e8c1115271831ea8e149a2e5ef081060be05",64276,AOT);
 static final PinSpec DRUM=new PinSpec(7,"DRUM","pilot-drum",827483,FmxManifest.DRUM_FMX,FmxManifest.DRUM_WASM,55288,FmxManifest.DRUM_AOT);
 static PinSpec spec(int key){req(key==6||key==7,"FMX motor no admitido");return key==6?SYNTH:DRUM;}
 final Studio ui;
 FmxPilot(Studio ui){this.ui=ui;}
 static native long openNative(int key,byte[] admittedAot);
 static native int commandNative(long h,int op,int a,int b);
 static native int renderNative(long h,ByteBuffer stereo);
 static native long metricNative(long h,int kind);
 static String receipt(PinSpec p){return p.stem()+"-last.txt";}
 static byte[] pinned(Path p,int size,String hash)throws Exception{
  req(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p)&&Files.size(p)==size,"FMX: archivo ausente o tamaño incorrecto");
  byte[] bytes=Plan.read(Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS),size);
  req(bytes.length==size&&Plan.sha(bytes).equals(hash),"FMX: PIN_BLOCKED");return bytes;
 }
 static void verifyOriginal(byte[] b,PinSpec p)throws Exception{
  req(b.length==p.fmxSize()&&Plan.sha(b).equals(p.fmx()),"FMX: original PIN_BLOCKED");
  var j=new org.json.JSONObject(new String(b,java.nio.charset.StandardCharsets.UTF_8));
  byte[] wasm=Plan.read(new GZIPInputStream(new ByteArrayInputStream(java.util.Base64.getDecoder().decode(j.getString("wasm")))),1<<20);
  req(Plan.sha(wasm).equals(p.wasm()),"FMX: WASM PIN_BLOCKED");
 }
 static void verifyAot(byte[] b,PinSpec p)throws Exception{req(b.length==p.aotSize()&&Plan.sha(b).equals(p.aot()),"FMX: AOT PIN_BLOCKED");}
 static byte[] admit(Studio s)throws Exception{return admit(s,6);}
 static byte[] admit(Studio s,int key)throws Exception{
  req(s.tablet(),"FMX solo T60 Pro ARM64 autorizada");PinSpec p=spec(key);Path root=s.getFilesDir().toPath();
  verifyOriginal(pinned(root.resolve(p.stem()+"-original.json"),p.fmxSize(),p.fmx()),p);
  var aot=pinned(root.resolve(p.stem()+"-arm64.aot"),p.aotSize(),p.aot());verifyAot(aot,p);
  var nativePath=Path.of(s.getApplicationInfo().nativeLibraryDir,"libseq_fmx.so");
  byte[] elf=Plan.read(Files.newInputStream(nativePath,LinkOption.NOFOLLOW_LINKS),16<<20);
  req(Plan.sha(elf).equals(LIB)&&Dsp008Admission.elf(elf),"FMX: biblioteca PIN_BLOCKED");return aot;
 }
 static byte[] utf(String text){return text.getBytes(java.nio.charset.StandardCharsets.UTF_8);}
 static void begin(Studio s)throws Exception{
  Path root=s.getFilesDir().toPath();String id=UUID.randomUUID().toString();
  atomic(root.resolve(SESSION),utf("session="+id+"\n"));
  for(PinSpec p:List.of(SYNTH,DRUM))atomic(root.resolve(receipt(p)),utf("session="+id+"\n"+p.name()+" NOT_PREPARED\n"));
 }
 static void transport(Studio s,String text){try{Path root=s.getFilesDir().toPath();atomic(root.resolve(TRANSPORT),utf(Files.readString(root.resolve(SESSION))+text));}catch(Exception e){android.util.Log.w("FMX","No se guardó transporte",e);}}
 static FmxPilot.Session start(Studio s,int key,int lane)throws Exception{
  byte[] aot=admit(s,key);System.loadLibrary("seq_fmx");long h=openNative(key,aot);req(h>0,"FMX: WAMR AOT no admitido");try{return new Session(s,spec(key),lane,h);}catch(Exception|Error e){commandNative(h,5,0,0);throw e;}
 }
 static final class Session{
  final Studio ui;final PinSpec pin;final int lane;final long handle;final String session;
  final Thread owner=Thread.currentThread();final ByteBuffer bytes=ByteBuffer.allocateDirect(1024).order(ByteOrder.nativeOrder());final FloatBuffer floats=bytes.asFloatBuffer();
  long on,off,parameters,blocks,nanos,maxNs,late,errors;float peak;boolean closed;
  final long[] histogram=new long[101];
  Session(Studio s,PinSpec pin,int lane,long h)throws Exception{ui=s;this.pin=pin;this.lane=lane;handle=h;session=Files.readString(s.getFilesDir().toPath().resolve(SESSION));}
  void command(int op,int a,int b){req(Thread.currentThread()==owner&&!closed,"FMX propietario");int rc=commandNative(handle,op,a,b);if(rc!=0){errors++;throw new IllegalStateException(pin.name()+" comando "+op+" · "+rc);}if(op==1)parameters++;if(op==2)on++;if(op==3)off++;}
  void block(){req(Thread.currentThread()==owner&&!closed,"FMX propietario");long t=System.nanoTime();int rc=renderNative(handle,bytes);long elapsed=System.nanoTime()-t;
   if(rc!=0){errors++;throw new IllegalStateException(pin.name()+" render · "+rc);}blocks++;nanos+=elapsed;maxNs=Math.max(maxNs,elapsed);if(elapsed>Dsp008Budget.DEADLINE_NS)late++;histogram[(int)Math.min(100,elapsed/100000)]++;
   for(int i=0;i<256;i++)peak=Math.max(peak,Math.abs(floats.get(i)));
  }
  void close(){req(Thread.currentThread()==owner,"FMX propietario");if(closed)return;closed=true;long fullscale=metricNative(handle,0),nativeFrames=metricNative(handle,1),preroll=metricNative(handle,2),pk=metricNative(handle,3);
   int result=commandNative(handle,5,0,0);if(result!=0)errors++;try{
   long sum=0,p99=0;for(int i=0;i<histogram.length;i++){sum+=histogram[i];if(sum*100>=blocks*99){p99=i;break;}}
   String report=session+"FMX PILOT 002 code20005\nengine="+pin.name()+"\nlane="+lane+"\nFMX_SHA256="+pin.fmx()+"\nWASM_SHA256="+pin.wasm()+"\nAOT_SHA256="+pin.aot()+"\nARM64_LIB_SHA256="+LIB+"\nblocks_44100_128="+blocks+"\nnative_frames="+nativeFrames+"\npreroll_frames="+preroll+"\nfull_scale_values_before_SRC="+fullscale+"\npeak_before_SRC="+(pk/1000000.0)+"\nnotes_on="+on+"\nnotes_off="+off+"\nparameters="+parameters+"\nmean_render_us="+(blocks==0?"N/D":Long.toString(nanos/blocks/1000))+"\np99_render_bucket_us="+(blocks==0?"N/D":Long.toString(p99*100))+"\nmax_render_us="+maxNs/1000+"\nlate_render_blocks="+late+"\npeak_before_mix="+peak+"\nerrors="+errors+"\nclose="+result+"\nnot_acoustic_certification=true\n";
   atomic(ui.getFilesDir().toPath().resolve(receipt(pin)),utf(report));
   }catch(Exception e){android.util.Log.w("FMX","No se guardó diagnóstico",e);}if(result!=0)throw new IllegalStateException("FMX cierre no confirmado");
  }
 }
 static void atomic(Path dest,byte[] b)throws Exception{
  Path temp=Files.createTempFile(dest.getParent(),".fmx-",".tmp");
  try{try(FileOutputStream o=new FileOutputStream(temp.toFile())){o.write(b);o.getFD().sync();}Files.move(temp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);req(Arrays.equals(Files.readAllBytes(dest),b),"FMX relectura distinta");}finally{Files.deleteIfExists(temp);}
 }
 static void local(Uri u){req(u!=null&&"content".equals(u.getScheme())&&"com.android.externalstorage.documents".equals(u.getAuthority()),"Solo almacenamiento local interno");String id=DocumentsContract.getDocumentId(u);req(id.startsWith("primary:")&&BackupTransfer.localTreeId(id),"Solo almacenamiento interno");}
 void pick(int code){ui.instrumentIdle();req(ui.tablet(),"Solo tablet autorizada");ui.startActivityForResult(new Intent(code==EXPORT?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).setType(code==EXPORT?"application/zip":"*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,"FMX-PILOT-002-"+System.currentTimeMillis()+".zip"),code);}
 String status(int key){try{admit(ui,key);return "PIN_VERIFIED";}catch(Exception e){return "BLOQUEADO · "+e.getMessage();}}
 void menu(){
  SeqDialog d=new SeqDialog(ui,"FMX · PILOT 002",true);d.floating("fmx");
  d.paragraph("SYNTH: "+status(6)+"\nDRUM: "+status(7)+"\nUn contexto de cada motor. Importa los dos pares originales por separado, sin WAV. STOP para cambiar.");
  d.grid(List.of(SeqDialog.card("SYNTH FMX","open",()->pick(IMPORT_FMX)),SeqDialog.card("SYNTH AOT","open",()->pick(IMPORT_AOT)),SeqDialog.card("DRUM FMX","open",()->pick(IMPORT_DRUM_FMX)),SeqDialog.card("DRUM AOT","open",()->pick(IMPORT_DRUM_AOT)),SeqDialog.card("Exportar diagnóstico ZIP","save",()->pick(EXPORT))),3);d.showWindow();
 }
 boolean handle(int code,int result,Intent data){
  if(code!=IMPORT_FMX&&code!=IMPORT_AOT&&code!=IMPORT_DRUM_FMX&&code!=IMPORT_DRUM_AOT&&code!=EXPORT)return false;if(result!=Activity.RESULT_OK||data==null)return true;
  ui.safe(()->{ui.instrumentIdle();req(ui.tablet(),"Solo tablet");Uri u=data.getData();local(u);Path root=ui.getFilesDir().toPath();
   if(code!=EXPORT){PinSpec p=code==IMPORT_DRUM_FMX||code==IMPORT_DRUM_AOT?DRUM:SYNTH;boolean original=code==IMPORT_FMX||code==IMPORT_DRUM_FMX;int n=original?p.fmxSize():p.aotSize();byte[] b=Plan.read(ui.getContentResolver().openInputStream(u),n);if(original)verifyOriginal(b,p);else verifyAot(b,p);atomic(root.resolve(p.stem()+(original?"-original.json":"-arm64.aot")),b);ui.msg(p.name()+": original verificado");menu();}
   else {req(Files.isRegularFile(root.resolve(SESSION)),"Ejecuta sesión FMX");Map<String,byte[]> files=new LinkedHashMap<>();
    files.put("synth.txt",Files.readAllBytes(root.resolve(receipt(SYNTH))));files.put("drum.txt",Files.readAllBytes(root.resolve(receipt(DRUM))));files.put("transporte.txt",Files.readAllBytes(root.resolve(TRANSPORT)));
    String session=Files.readString(root.resolve(SESSION));for(byte[] b:files.values())req(new String(b,java.nio.charset.StandardCharsets.UTF_8).startsWith(session),"Diagnóstico de otra sesión");
    ByteArrayOutputStream mem=new ByteArrayOutputStream();StringBuilder sums=new StringBuilder();try(ZipOutputStream zip=new ZipOutputStream(mem)){for(var entry:files.entrySet()){zip.putNextEntry(new ZipEntry(entry.getKey()));zip.write(entry.getValue());zip.closeEntry();sums.append(Plan.sha(entry.getValue())+"  "+entry.getKey()+"\n");}zip.putNextEntry(new ZipEntry("SHA256SUMS"));zip.write(utf(sums.toString()));zip.closeEntry();}
    byte[] sealed=mem.toByteArray();try(OutputStream out=ui.getContentResolver().openOutputStream(u,"w")){req(out!=null,"Sin salida");out.write(sealed);}
    req(Arrays.equals(Plan.read(ui.getContentResolver().openInputStream(u),1<<20),sealed),"ZIP no verificado");ui.msg("Diagnóstico ZIP exportado y releído; sin audio");}
  });return true;
 }
}
