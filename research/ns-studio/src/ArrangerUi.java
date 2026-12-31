// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
final class ArrangerUi {
 final Studio s; String revision=""; final ArrayList<Arranger.Pattern> patterns=new ArrayList<>();final ArrayList<Arranger.Scene> scenes=new ArrayList<>();
 int from=1,bars=1,repeat=1;String name="Intro";
 ArrangerUi(Studio s){this.s=s;}
 void clear(){patterns.clear();scenes.clear();revision="";}
 private android.content.SharedPreferences prefs(){return s.getPreferences(android.app.Activity.MODE_PRIVATE);}
 private void replace(List<Arranger.Pattern> p,List<Arranger.Scene> sc)throws Exception{
  ArrangerStore.save(prefs(),revision,new ArrangerStore.Bank(p,sc));patterns.clear();patterns.addAll(p);scenes.clear();scenes.addAll(sc);
 }
 private String current()throws Exception{return s.autosaveSnapshot().sha256();}
 void menu()throws Exception{
  s.idle();String now=current();
  if(!revision.equals(now)){var stored=ArrangerStore.load(prefs(),now,s.project.tracks.size());clear();revision=now;patterns.addAll(stored.patterns());scenes.addAll(stored.scenes());if(patterns.isEmpty()&&s.project.arrangement!=null){patterns.addAll(s.project.arrangement.patterns);scenes.addAll(s.project.arrangement.scenes);}}
  SeqDialog d=new SeqDialog(s,"SONG ARRANGER",true);d.floating("arranger");d.help("arranger");
  d.paragraph("Captura patrones de las notas base. Guarda los clips dentro de .seq sin sobrescribir las notas; activa o desactiva la reproducción de clips. Undo/Redo conserva ambos estados. La materialización de R1 sigue disponible como operación explícita.");
  d.grid(List.of(SeqDialog.card("Capturar patrón","copy",this::captureMenu),SeqDialog.optional("Añadir escena","duplicate",!patterns.isEmpty(),"Captura un patrón",this::sceneMenu),
   SeqDialog.optional("Quitar última escena","erase",!scenes.isEmpty(),"Lista vacía",()->{var next=new ArrayList<>(scenes);next.remove(next.size()-1);replace(List.copyOf(patterns),next);menu();}),
   SeqDialog.card("Vaciar borrador","new",()->{SeqDialog confirm=new SeqDialog(s,"Vaciar banco de escenas",true);confirm.paragraph("Elimina solo el borrador de patrones de esta revisión. Las notas del proyecto no cambian.");confirm.footer("Vaciar",()->{pinned();ArrangerStore.remove(prefs(),revision);clear();menu();});confirm.showWindow();}),
   SeqDialog.card("Bancos guardados","open",this::banks),
   SeqDialog.optional("Guardar clips", "save",!scenes.isEmpty(),"Construye escenas",this::reviewClips),
   SeqDialog.optional(s.project.arrangement!=null&&s.project.arrangement.enabled?"Reproducir notas base":"Activar clips","play",s.project.arrangement!=null,"Sin clips guardados",this::toggleClips),
   SeqDialog.optional("Eliminar clips guardados","erase",s.project.arrangement!=null,"Sin clips guardados",this::deleteClips)),4);
  StringBuilder t=new StringBuilder();for(int i=0;i<scenes.size();i++){var x=scenes.get(i);t.append(i+1).append(". ").append(x.pattern().name()).append(" ×").append(x.repetitions()).append(" (").append(x.pattern().ticks()/3840*x.repetitions()).append(" compases)\n");}
  d.paragraph(patterns.size()+" patrones · "+scenes.size()+" escenas\n"+t);if(!scenes.isEmpty())d.footer("Materializar",this::review);d.showWindow();
 }
 void banks(){
  SeqDialog d=new SeqDialog(s,"ARRANGER · Bancos locales",true);
  d.paragraph("Los bancos están ligados a la revisión exacta del proyecto. Abre esa revisión para reutilizar sus patrones. No se eliminan automáticamente.");
  ArrayList<SeqDialog.Card> cards=new ArrayList<>();
  for(String k:new TreeSet<>(prefs().getAll().keySet()))if(k.startsWith(ArrangerStore.PREFIX)){
   String rev=k.substring(ArrangerStore.PREFIX.length());
   if(!rev.matches("[0-9a-f]{64}"))continue;
   cards.add(SeqDialog.caption(rev.substring(0,12),rev.equals(revision)?"Proyecto actual":"Otra revisión guardada","",rev.equals(revision),()->{
    SeqDialog confirm=new SeqDialog(s,"Eliminar banco local",true);confirm.paragraph("Solo el banco de escenas "+rev.substring(0,12)+". No se borra ningún proyecto .seq, nota ni archivo original.");
    confirm.footer("Eliminar",()->{ArrangerStore.remove(prefs(),rev);if(rev.equals(revision))clear();menu();});confirm.showWindow();
   }));
  }
  if(cards.isEmpty())d.paragraph("Sin bancos guardados.");else d.grid(cards,2);d.showWindow();
 }
 private void pinned()throws Exception{s.idle();req(revision.equals(current()),"Proyecto cambiado; vuelve a capturar patrones");}
 void captureMenu()throws Exception{
  pinned();SeqDialog d=new SeqDialog(s,"ARRANGER · Patrón",true);
  d.grid(List.of(
    SeqDialog.caption("Nombre",name,"",false,()->s.edit("Nombre de patrón",name,v->{req(!v.isBlank()&&v.length()<=64,"Nombre inválido");name=v;captureMenu();})),
    SeqDialog.caption("Compás inicial",""+from,"",false,()->s.edit("Compás 1–2048",""+from,v->{int a=Integer.parseInt(v);req(a>=1&&a<=CoreLimits.BARS,"Compás inválido");from=a;captureMenu();})),
    SeqDialog.caption("Longitud",""+bars,"",false,()->s.edit("Compases 1–2048",""+bars,v->{int a=Integer.parseInt(v);req(a>=1&&a<=CoreLimits.BARS,"Longitud inválida");bars=a;captureMenu();}))),3);
  d.footer("Capturar",()->{pinned();req(patterns.size()<CoreLimits.PATTERNS,"Máximo 1024 patrones");
   var next=new ArrayList<>(patterns);next.add(Arranger.capture(name,s.project.tracks.stream().map(t->t.notes).toList(),(from-1)*3840,bars*3840));replace(next,List.copyOf(scenes));menu();});d.showWindow();
 }
 void sceneMenu()throws Exception{
  pinned();SeqDialog d=new SeqDialog(s,"ARRANGER · Escena",true);
  d.grid(List.of(SeqDialog.caption("Repeticiones",""+repeat,"",false,()->s.edit("Repeticiones 1–256",""+repeat,v->{int x=Integer.parseInt(v);req(x>=1&&x<=CoreLimits.REPEATS,"Repeticiones inválidas");repeat=x;sceneMenu();}))),2);
  ArrayList<SeqDialog.Card> cards=new ArrayList<>();for(var p:patterns)cards.add(SeqDialog.caption(p.name(),p.ticks()/3840+" compases","tracks",false,()->{pinned();req(scenes.size()<CoreLimits.SCENES,"Máximo 512 escenas");var draft=new ArrayList<>(scenes);draft.add(new Arranger.Scene(p,repeat));Arranger.flatten(s.project.tracks.size(),draft);replace(List.copyOf(patterns),draft);menu();}));d.grid(cards,3);d.showWindow();
 }
 void reviewClips()throws Exception{
  pinned();var clips=ClipArrangement.create(s.project.tracks.size(),true,patterns,scenes);String rev=revision;Plan copy=Plan.open(s.project.save(),s.sounds.keySet());copy.arrangement=clips;s.validateCandidatePlan(copy);
  SeqDialog d=new SeqDialog(s,"ARRANGER · Guardar clips",true);d.paragraph(clips.project().bars()+" compases. Las notas base no cambian. Clips activos para PLAY; la cuadrícula sigue editando las notas base. Undo restaura toda la revisión.");
  d.footer("Guardar clips",()->{pinned();req(rev.equals(revision),"Revisión cambiada");s.quiet();s.remember();s.project.arrangement=clips;s.record=false;s.screen.invalidate();clear();menu();});d.showWindow();
 }
 void toggleClips()throws Exception{
  pinned();req(s.project.arrangement!=null,"Sin clips");Plan copy=Plan.open(s.project.save(),s.sounds.keySet());copy.arrangement=copy.arrangement.active(!copy.arrangement.enabled);s.validateCandidatePlan(copy);s.quiet();s.remember();s.project.arrangement=copy.arrangement;s.record=false;s.screen.invalidate();clear();menu();
 }
 void deleteClips()throws Exception{
  pinned();SeqDialog d=new SeqDialog(s,"Eliminar clips guardados",true);d.paragraph("Solo elimina patrones/escenas de este proyecto; las notas base siguen intactas. Undo disponible.");d.footer("Eliminar",()->{pinned();s.quiet();s.remember();s.project.arrangement=null;s.screen.invalidate();clear();menu();});d.showWindow();
 }
 Plan candidate()throws Exception{
  pinned();req(s.project.automation.isEmpty(),"Retira o conserva por separado la automatización antes de cambiar la estructura");var result=Arranger.flatten(s.project.tracks.size(),scenes);Plan copy=Plan.open(s.project.save(),s.sounds.keySet());copy.arrangement=null;
  for(int i=0;i<copy.tracks.size();i++)copy.tracks.get(i).notes=new ArrayList<>(result.notes().get(i));
  s.validateCandidatePlan(copy);return copy;
 }
 void apply(Plan proposed,String pinnedRevision)throws Exception{
  pinned();req(pinnedRevision.equals(revision)&&proposed.save().equals(candidate().save()),"Arreglo cambiado; revisa de nuevo");s.quiet();s.remember();s.project=proposed;s.screen.roll.e.clear();s.screen.roll.setStart(0);s.screen.roll.cursor=0;s.screen.invalidate();clear();
 }
 void review()throws Exception{
  Plan p=candidate();String rev=revision;SeqDialog d=new SeqDialog(s,"ARRANGER · Confirmar sustitución",true);
  d.paragraph("Se reemplazarán las notas de las pistas por "+p.usedBars()+" compases de escenas. Instrumentos y mezcla conservados. Undo recupera las notas originales. Guarda como otro proyecto si quieres conservar ambas versiones.");
  d.footer("Aplicar",()->apply(p,rev));d.showWindow();
 }
}
