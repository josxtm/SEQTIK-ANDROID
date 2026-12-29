// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
final class ProductionUi{
 static final int MIDI_IMPORT=81,MIDI_EXPORT=82,WAV_EXPORT=85;
 final Studio s;private byte[] exportBytes;private String exportRevision;
 ProductionUi(Studio s){this.s=s;}
 void menu(){
  s.idle();SeqDialog d=new SeqDialog(s,"PRODUCTION STUDIO · Local",true);d.floating("production");d.paragraph(SmartHelp.example("production"));
  d.paragraph("MIDI: notas, duración, velocidad, canal y tempo fijo exactos. No lleva sonidos, mezcla, FX ni automatización. Rechazo de CC, cambios de programa, SysEx, pitch bend, tempo variable y tiempos no representables. Solo almacenamiento local; no elijas carpetas sincronizadas.");
  d.grid(List.of(SeqDialog.card("Importar MIDI","open",this::importPicker),SeqDialog.card("Exportar MIDI","save",this::exportPicker),
   SeqDialog.card("Guardar plantilla","save",()->template(false)),SeqDialog.card("Guardar instrumento","params",()->template(true)),SeqDialog.optional("Exportar WAV local","save",s.tablet(),"Solo tablet autorizada",this::wavPicker),SeqDialog.optional("Editar rango de muestra","edit",s.tablet()&&s.track().pcm(),"Solo WAV propio en tablet",this::trimMenu)),2);
  d.paragraph("WAV: render offline de mezcla unificada, 44100 PCM16 estéreo, solo tablet y carpeta local, STOP cancela. Stems/Freeze todavía bloqueados por buses compartidos.");d.showWindow();
 }
 void importPicker(){
  s.idle();s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),MIDI_IMPORT);
 }
 void exportPicker()throws Exception{
  s.idle();exportBytes=MidiScore.write(MidiScore.fromPlan(s.project.materialized(s.sounds.keySet())));exportRevision=s.autosaveSnapshot().sha256();
  s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),MIDI_EXPORT);
 }
 byte[] localSample(Plan.Track track)throws Exception{
  java.io.File file=new java.io.File(s.getFilesDir(),track.file);req(track.file.matches("[a-f0-9]{64}")&&!java.nio.file.Files.isSymbolicLink(file.toPath()),"WAV inválido");
  byte[] bytes=Plan.read(java.nio.file.Files.newInputStream(file.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS),8<<20);
  Plan.wav(bytes);req(Plan.sha(bytes).equals(track.file),"WAV fuente cambiado");return bytes;
 }
 void commitRange(SampleEdit edit,Plan.Track original,SampleRange range)throws Exception{
  s.idle();req(s.tablet(),"Solo tablet autorizada");byte[] bytes=localSample(original);
  SampleRange next=edit.apply(s.project,s.lane,s.autosaveSnapshot().sha256(),Plan.sha(bytes),SampleRange.framesFromBytes(bytes.length),range);
  s.remember();original.trim=next;s.screen.invalidate();trimMenu();
 }
 void trimMenu()throws Exception{
  s.idle();req(s.tablet()&&s.track().pcm(),"Solo muestra propia local de tablet");Plan.Track track=s.track();String rev=s.autosaveSnapshot().sha256();
  byte[] bytes=localSample(track);int total=SampleRange.framesFromBytes(bytes.length);SampleEdit edit=SampleEdit.capture(s.project,s.lane,rev,total);
  SeqDialog d=new SeqDialog(s,"SAMPLE EDITOR · Rango no destructivo",true);
  int from=track.trim==null?0:track.trim.start(),to=track.trim==null?total:track.trim.end();
  d.paragraph("Fuente original intacta · "+total+" frames a 44100 Hz. Vista actual "+from+"–"+to+" (fin exclusivo). No exporta audio ni modifica WAV.");
  d.grid(List.of(SeqDialog.card("Editar inicio y fin","edit",()->s.edit("Inicio,fin (frames)",from+","+to,v->{String[] fields=v.split(",",-1);req(fields.length==2,"Formato inicio,fin");commitRange(edit,track,new SampleRange(Integer.parseInt(fields[0].trim()),Integer.parseInt(fields[1].trim())));})),
   SeqDialog.optional("Restaurar original","new",track.trim!=null,"Rango completo",()->commitRange(edit,track,null))),2);d.showWindow();
 }
 void wavPicker()throws Exception{
  s.idle();req(s.tablet(),"Solo tablet autorizada");exportRevision=s.autosaveSnapshot().sha256();
  s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),WAV_EXPORT);
 }
 static boolean localMidi(Uri uri){
  try{return uri!=null&&"content".equals(uri.getScheme())&&ProjectBackupUi.AUTH.equals(uri.getAuthority())&&BackupTransfer.localTreeId(DocumentsContract.getDocumentId(uri))&&DocumentsContract.getDocumentId(uri).toLowerCase(Locale.ROOT).endsWith(".mid");}catch(RuntimeException e){return false;}
 }
 boolean handle(int request,int result,Intent data){
  if(request!=MIDI_IMPORT&&request!=MIDI_EXPORT&&request!=WAV_EXPORT)return false;
  byte[] bytes=exportBytes;String revision=exportRevision;exportBytes=null;exportRevision=null;
  if(result!=android.app.Activity.RESULT_OK||data==null||data.getData()==null)return true;
  Uri uri=data.getData();
  s.safe(()->{s.idle();
   if(request==MIDI_IMPORT){
    req(localMidi(uri),"Solo archivo .mid local");
    reviewImport(MidiScore.read(Plan.read(s.getContentResolver().openInputStream(uri),MidiScore.LIMIT)));
   }else if(request==WAV_EXPORT){
    req(s.tablet()&&revision!=null&&revision.equals(s.autosaveSnapshot().sha256()),"Proyecto cambiado o dispositivo no autorizado");var store=new ProjectBackupUi.Saf(s.getContentResolver(),uri);
    s.edit("Nombre WAV · "+store.location(),BackupTransfer.projectName(s.slot)?s.slot:"Proyecto",v->{req(BackupTransfer.projectName(v)&&revision.equals(s.autosaveSnapshot().sha256()),"Nombre o revisión inválida");s.exportWav(store,v+".wav");});
   }else{
    req(bytes!=null&&revision!=null&&revision.equals(s.autosaveSnapshot().sha256()),"Proyecto cambiado; vuelve a exportar");
    var store=new ProjectBackupUi.Saf(s.getContentResolver(),uri);
    String name=BackupTransfer.projectName(s.slot)?s.slot:"Proyecto";
    s.edit("Nombre de MIDI · "+store.location(),name,v->{req(BackupTransfer.projectName(v),"Nombre inválido");req(revision.equals(s.autosaveSnapshot().sha256()),"Proyecto cambiado; vuelve a exportar");store.publishMidi(v+".mid",bytes);s.msg("MIDI local releído · "+v+".mid");});
   }
  });return true;
 }
 void reviewImport(MidiScore.Song song)throws Exception{
  Plan p=MidiScore.toPlan(song);s.validateCandidatePlan(p);
  SeqDialog d=new SeqDialog(s,"MIDI · Proyecto nuevo",true);
  d.paragraph(song.bpm()+" BPM · "+song.lanes().size()+" pistas · "+p.usedBars()+" compases. Se asigna instrumento melódico inicial o kit al canal 10; pistas por encima de 4 quedan silenciadas. El proyecto actual se conserva mediante la protección de proyectos existente.");
  d.footer("Importar",()->s.importMidiProject(p));d.showWindow();
 }
 void template(boolean instrument)throws Exception{
  s.idle();Plan p=Plan.open(s.project.save(),s.sounds.keySet());
  if(instrument){Plan.Track t=p.tracks.get(s.lane);p.tracks.clear();p.tracks.add(t);}
  p.automation=List.of();p.arrangement=null;for(var t:p.tracks)t.notes.clear();
  String prefix=instrument?"Instrumento ":"Plantilla ";String defaultName=prefix+s.track().name.replaceAll("[^\\p{L}0-9 _-]","_");
  s.edit("Guardar "+(instrument?"instrumento":"plantilla")+" sin notas",defaultName.substring(0,Math.min(defaultName.length(),48)),v->{s.saveTemplate(p,v);});
 }
}
