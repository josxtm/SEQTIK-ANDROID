// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

final class UniverseUi{
 static final int SCORE_IMPORT=83,SCORE_EXPORT=84;
 final Studio s;private byte[] pending;private String revision;
 UniverseUi(Studio s){this.s=s;}
 void menu(){
  SeqDialog d=new SeqDialog(s,"UNIVERSE CONNECT",true);d.floating("universe");d.paragraph(SmartHelp.example("universe"));
  d.paragraph("Intercambio local Score v2/TIK960, usando ScoreInput/Multi originales. No servicio externo, sin audio ni datos privados en nube. Solo perfil nativo exacto Felucca admitido; no importe observaciones de MUSIC ANALIZER como eventos certificados.");
  d.grid(List.of(SeqDialog.optional("Importar Score","open",s.output==null,"Detén PLAY",this::importPicker),
    SeqDialog.optional("Exportar Score","save",s.output==null,"Detén PLAY",this::exportPicker),
    SeqDialog.card("Live Performance","play",this::live),SeqDialog.card("Estado módulos","resources",this::status)),2);d.showWindow();
 }
 void status(){
  SeqDialog d=new SeqDialog(s,"UNIVERSE · Capacidades",true);
  d.paragraph("TRACK STUDIO / Score v2: intercambio local del subconjunto admitido.\nFM1 CHORDS / MUSIC THEORY: progresiones y teoría R13; no servicio remoto.\nMUSIC ANALIZER: RP05 real y selección automática bloqueadas; no se promueven observaciones.\nSTUDIO LAB: guías y LCD solo evidencias admitidas.\nOPTIMIZATION / EMULATOR: H06 bloqueado; firmware no ejecutado.\nSYNOPTIK: contrato BIG SCREEN V2 candidato, sin sesión paralela.\nUSB STORAGE / TRANSFER: proyectos locales y .seq; sin escritura de firmware o flash.");
  d.showWindow();
 }
 void importPicker(){
  s.idle();s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),SCORE_IMPORT);
 }
 void exportPicker()throws Exception{
  s.idle();pending=UniverseScore.write(s.project.materialized(s.sounds.keySet()));revision=s.autosaveSnapshot().sha256();
  s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),SCORE_EXPORT);
 }
 boolean handle(int request,int result,Intent data){
  if(request!=SCORE_IMPORT&&request!=SCORE_EXPORT)return false;
  byte[] copy=pending;String rev=revision;pending=null;revision=null;
  if(result!=android.app.Activity.RESULT_OK||data==null||data.getData()==null)return true;
  Uri uri=data.getData();s.safe(()->{s.idle();
   if(request==SCORE_IMPORT){
    req("content".equals(uri.getScheme())&&ProjectBackupUi.AUTH.equals(uri.getAuthority())&&BackupTransfer.localTreeId(DocumentsContract.getDocumentId(uri))&&DocumentsContract.getDocumentId(uri).endsWith(".json"),"Solo Score JSON local");
    review(UniverseScore.read(Plan.read(s.getContentResolver().openInputStream(uri),UniverseScore.LIMIT),s.sounds.keySet()));
   }else{
    req(copy!=null&&rev!=null&&rev.equals(s.autosaveSnapshot().sha256()),"Proyecto cambiado; vuelve a exportar");
    var store=new ProjectBackupUi.Saf(s.getContentResolver(),uri);
    s.edit("Nombre Score local",BackupTransfer.projectName(s.slot)?s.slot:"Proyecto",v->{req(BackupTransfer.projectName(v)&&rev.equals(s.autosaveSnapshot().sha256()),"Nombre o revisión inválida");store.publishScore(v+".score.json",copy);s.msg("Score local releído");});
   }
  });return true;
 }
 void review(Plan p)throws Exception{
  s.validateCandidatePlan(p);SeqDialog d=new SeqDialog(s,"SCORE V2 · Proyecto nuevo",true);
  d.paragraph(p.tracks.size()+" pistas · "+p.bpm+" BPM · "+p.usedBars()+" compases. Felucca exacta o DSP-LAB-008 INIT identificado; DSP sin admisión sonora, sin sustitución de instrumentos. Más de 4 pistas con contenido se conservan silenciadas. El proyecto saliente se protege.");
  d.footer("Importar",()->s.importSymbolicProject(p,"Score importado"));d.showWindow();
 }
 void live(){
  SeqDialog d=new SeqDialog(s,"LIVE PERFORMANCE",true);d.floating("live");d.paragraph(SmartHelp.example("live"));
  d.paragraph(s.output==null?"Reposo":s.output.pause?"Pausa":"Reproducción · mismo Output.owner");
  d.grid(List.of(
   SeqDialog.optional(s.output==null?"Play":s.output.pause?"Continuar":"Pause",s.output!=null&&!s.output.pause?"pause":"play",s.tablet(),"Tablet autorizada",()->{s.play();live();}),
   SeqDialog.card("Stop","stop",()->{s.stop();live();}),SeqDialog.caption("Bucle",s.loop?"Activo":"Inactivo","loop",s.loop,()->{s.loop=!s.loop;if(s.output!=null)s.output.loop=s.loop;live();}),
   SeqDialog.card("Panic","stop",()->{s.panic();live();})),4);
  List<SeqDialog.Card> cards=new ArrayList<>();
  for(int i=0;i<s.project.tracks.size();i++){final int ix=i;var track=s.project.tracks.get(i);boolean available=s.output==null||s.output.readyForKeys&&!s.output.pause&&!s.output.stop&&s.output.mixAvailable(ix);
   cards.add(available?SeqDialog.caption(track.name+" · Mute "+(track.mute?"ON":"OFF"),"","mute",track.mute,()->{s.toggleMix(ix,true);live();}):SeqDialog.optional(track.name+" · Mute","mute",false,"Ruta no preparada",()->{}));
   cards.add(available?SeqDialog.caption(track.name+" · Solo "+(track.solo?"ON":"OFF"),"","solo",track.solo,()->{s.toggleMix(ix,false);live();}):SeqDialog.optional(track.name+" · Solo","solo",false,"Ruta no preparada",()->{}));
  }
  d.grid(cards,4);d.paragraph("Cambio de escenas en directo y reloj físico quedan pendientes; controles existentes unidos al transporte, sin motor adicional.");d.showWindow();
 }
}
