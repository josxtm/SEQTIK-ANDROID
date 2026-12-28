// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
final class ArrangerUi {
 final Studio s; String revision=""; final ArrayList<Arranger.Pattern> patterns=new ArrayList<>();final ArrayList<Arranger.Scene> scenes=new ArrayList<>();
 int from=1,bars=1,repeat=1;String name="Intro";
 ArrangerUi(Studio s){this.s=s;}
 void clear(){patterns.clear();scenes.clear();revision="";}
 private String current()throws Exception{return s.autosaveSnapshot().sha256();}
 void menu()throws Exception{
  s.idle();String now=current();
  if(!revision.equals(now)){clear();revision=now;}
  SeqDialog d=new SeqDialog(s,"SONG ARRANGER",true);
  d.paragraph("Captura patrones del proyecto actual y construye escenas reutilizables. La propuesta sustituye la secuencia completa solo al confirmar; Undo restaura el original. El arreglo aplicado se guarda como notas editables Score v2.");
  d.grid(List.of(SeqDialog.card("Capturar patrón","copy",this::captureMenu),SeqDialog.optional("Añadir escena","duplicate",!patterns.isEmpty(),"Captura un patrón",this::sceneMenu),
   SeqDialog.optional("Quitar última escena","erase",!scenes.isEmpty(),"Lista vacía",()->{scenes.remove(scenes.size()-1);menu();}),
   SeqDialog.card("Vaciar borrador","new",()->{clear();menu();})),4);
  StringBuilder t=new StringBuilder();for(int i=0;i<scenes.size();i++){var x=scenes.get(i);t.append(i+1).append(". ").append(x.pattern().name()).append(" ×").append(x.repetitions()).append(" (").append(x.pattern().ticks()/3840*x.repetitions()).append(" compases)\n");}
  d.paragraph(patterns.size()+" patrones · "+scenes.size()+" escenas\n"+t);if(!scenes.isEmpty())d.footer("Revisar",this::review);d.showWindow();
 }
 private void pinned()throws Exception{s.idle();req(revision.equals(current()),"Proyecto cambiado; vuelve a capturar patrones");}
 void captureMenu()throws Exception{
  pinned();SeqDialog d=new SeqDialog(s,"ARRANGER · Patrón",true);
  d.grid(List.of(
    SeqDialog.caption("Nombre",name,"",false,()->s.edit("Nombre de patrón",name,v->{req(!v.isBlank()&&v.length()<=64,"Nombre inválido");name=v;captureMenu();})),
    SeqDialog.caption("Compás inicial",""+from,"",false,()->s.edit("Compás 1–32",""+from,v->{int a=Integer.parseInt(v);req(a>=1&&a<=32,"Compás inválido");from=a;captureMenu();})),
    SeqDialog.caption("Longitud",""+bars,"",false,()->s.edit("Compases 1–32",""+bars,v->{int a=Integer.parseInt(v);req(a>=1&&a<=32,"Longitud inválida");bars=a;captureMenu();}))),3);
  d.footer("Capturar",()->{pinned();req(patterns.size()<32,"Máximo 32 patrones");
   patterns.add(Arranger.capture(name,s.project.tracks.stream().map(t->t.notes).toList(),(from-1)*3840,bars*3840));menu();});d.showWindow();
 }
 void sceneMenu()throws Exception{
  pinned();SeqDialog d=new SeqDialog(s,"ARRANGER · Escena",true);
  d.grid(List.of(SeqDialog.caption("Repeticiones",""+repeat,"",false,()->s.edit("Repeticiones 1–16",""+repeat,v->{int x=Integer.parseInt(v);req(x>=1&&x<=16,"Repeticiones inválidas");repeat=x;sceneMenu();}))),2);
  ArrayList<SeqDialog.Card> cards=new ArrayList<>();for(var p:patterns)cards.add(SeqDialog.caption(p.name(),p.ticks()/3840+" compases","tracks",false,()->{pinned();req(scenes.size()<32,"Máximo 32 escenas");var draft=new ArrayList<>(scenes);draft.add(new Arranger.Scene(p,repeat));Arranger.flatten(s.project.tracks.size(),draft);scenes.add(draft.get(draft.size()-1));menu();}));d.grid(cards,3);d.showWindow();
 }
 Plan candidate()throws Exception{
  pinned();req(s.project.automation.isEmpty(),"Retira o conserva por separado la automatización antes de cambiar la estructura");var result=Arranger.flatten(s.project.tracks.size(),scenes);Plan copy=Plan.open(s.project.save(),s.sounds.keySet());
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
