// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Explicitly reviewed edit on selected events, or new scale proposal. */
final class RhythmUi {
 final Studio s;
 int grid=240,swing=60,timing=12,velocity=8,seed=1,root=0,scale=0,low=48,high=60,bars=1,density=70,gate=75;
 RhythmUi(Studio s){this.s=s;}
 void loadSettings(){var p=s.getSharedPreferences("smart-rhythm",0);grid=p.getInt("grid",240)==480?480:240;swing=Edit.clamp(p.getInt("swing",60),50,75);timing=Edit.clamp(p.getInt("timing",12),0,120);velocity=Edit.clamp(p.getInt("velocity",8),0,32);seed=p.getInt("seed",1);root=Edit.clamp(p.getInt("root",0),0,11);scale=Edit.clamp(p.getInt("scale",0),0,CompositionEngine.SCALE_NAMES.length-1);low=Edit.clamp(p.getInt("low",48),1,127);high=Edit.clamp(p.getInt("high",60),low,Math.min(127,low+36));bars=Edit.clamp(p.getInt("bars",1),1,8);density=Edit.clamp(p.getInt("density",70),1,100);gate=Edit.clamp(p.getInt("gate",75),1,100);}
 void saveSettings(){s.getSharedPreferences("smart-rhythm",0).edit().putInt("grid",grid).putInt("swing",swing).putInt("timing",timing).putInt("velocity",velocity).putInt("seed",seed).putInt("root",root).putInt("scale",scale).putInt("low",low).putInt("high",high).putInt("bars",bars).putInt("density",density).putInt("gate",gate).apply();}
 void menu(){
  s.editReady();SeqDialog d=new SeqDialog(s,"RITMO · "+s.track().name,true);d.floating("rhythm");d.help("rhythm");
  boolean selected=!s.screen.roll.e.selected.isEmpty();
  d.paragraph("Swing y Humanizer actúan solo sobre la selección. Generative propone notas nuevas; no modifica el original hasta confirmar.");
  d.grid(List.of(SeqDialog.optional("Swing","edit",selected,"Selecciona notas",()->settings(false)),
                 SeqDialog.optional("Humanizer","edit",selected,"Selecciona notas",()->settings(true)),
                 SeqDialog.optional("Generative","tracks",!s.screen.roll.drum(),"Pista melódica",this::generative)),3);
  d.showWindow();
 }
 private void numeric(String label,int value,java.util.function.IntConsumer done,Runnable back){
  s.edit(label,""+value,v->{done.accept(Integer.parseInt(v));back.run();});
 }
 void settings(boolean human){
  s.editReady();saveSettings();req(!s.screen.roll.e.selected.isEmpty(),"Selecciona notas");
  SeqDialog d=new SeqDialog(s,human?"HUMANIZER":"SWING",true);d.floating(human?"humanizer":"swing");d.help("rhythm");
  d.paragraph("Mantiene alturas, duraciones y ataques simultáneos. Si hay colisión, se rechaza la edición completa.");
  if(human)d.grid(List.of(
    SeqDialog.caption("Tiempo","±"+timing+" ticks","",false,()->numeric("Desviación 0–120 ticks",timing,v->{req(v>=0&&v<=120,"Tiempo fuera de rango");timing=v;},()->settings(true))),
    SeqDialog.caption("Velocidad","±"+velocity,"",false,()->numeric("Desviación 0–32",velocity,v->{req(v>=0&&v<=32,"Velocidad fuera de rango");velocity=v;},()->settings(true))),
    SeqDialog.caption("Semilla",""+seed,"",false,()->numeric("Semilla",seed,v->seed=v,()->settings(true)))),3);
  else d.grid(List.of(
    SeqDialog.caption("Subdivisión",grid==240?"1/16":"1/8","",false,()->s.choose("Subdivisión",new String[]{"1/16","1/8"},i->{grid=i==0?240:480;settings(false);})),
    SeqDialog.caption("Swing",swing+"%","",false,()->numeric("Swing 50–75%",swing,v->{req(v>=50&&v<=75,"Swing fuera de rango");swing=v;},()->settings(false)))),2);
  d.grid(List.of(SeqDialog.card("Ejemplo","play",()->{if(human){timing=12;velocity=6;seed=1;}else{grid=240;swing=60;}settings(human);})),1);d.footer("Revisar",()->review(human));d.showWindow();
 }
 record Draft(Context context,List<Integer> indices,List<Plan.Note> notes){}
 Draft draft(boolean human)throws Exception{
  s.editReady();List<Integer> ids=List.copyOf(s.screen.roll.e.selected);req(!ids.isEmpty(),"Selecciona notas");
  Context c=new Context(s.autosaveSnapshot().sha256(),s.lane,0,Edit.END,seed);
  Proposal p=new Proposal(c,ids.stream().map(i->s.track().notes.get(i)).toList());
  Proposal change=human?RhythmTools.humanize(p,seed,timing,velocity):RhythmTools.swing(p,grid,swing);
  return new Draft(c,ids,change.notes());
 }
 private ArrayList<Plan.Note> candidate(Draft p)throws Exception{
  s.editReady();req(p.context.lane()==s.lane&&p.context.projectRevision().equals(s.autosaveSnapshot().sha256())&&p.indices.equals(List.copyOf(s.screen.roll.e.selected)),"Proyecto o selección cambiados; revisa de nuevo");
  var notes=new ArrayList<>(s.track().notes);for(int i=0;i<p.indices.size();i++)notes.set(p.indices.get(i),p.notes.get(i));
  Edit.validate(notes);
  Plan copy=Plan.open(s.project.save(),s.sounds.keySet());copy.tracks.get(s.lane).notes=notes;
  s.validateCandidatePlan(copy);
  return notes;
 }
 void apply(Draft p)throws Exception{
  var notes=candidate(p);s.quiet();s.screen.roll.e.commit(notes);s.screen.roll.e.restore(p.indices);s.screen.invalidate();
 }
 void review(boolean human)throws Exception{
  Draft p=draft(human);candidate(p);
  SeqDialog d=new SeqDialog(s,human?"HUMANIZER · Revisión":"SWING · Revisión",true);
  StringBuilder t=new StringBuilder();for(int i=0;i<Math.min(16,p.indices.size());i++){var before=s.track().notes.get(p.indices.get(i));var after=p.notes.get(i);t.append(i+1).append(". Tick ").append(before.start()).append(" → ").append(after.start()).append(" · VEL ").append(before.velocity()).append(" → ").append(after.velocity()).append("\n");}
  d.paragraph(p.indices.size()+" eventos. Original intacto hasta Aplicar.\n"+t);
  d.footer("Aplicar",()->apply(p));d.showWindow();
 }
 void generative(){
  s.editReady();saveSettings();req(!s.screen.roll.drum(),"Selecciona una pista melódica");SeqDialog d=new SeqDialog(s,"GENERATIVE · Secuencia",true);d.floating("generative");d.help("generative");
  d.paragraph("Ejercicio diatónico original, determinista y editable. Usa el cursor como inicio.");
  d.grid(List.of(
   SeqDialog.caption("Tonalidad",Edit.NAMES[root],"",false,()->s.choose("Tonalidad",Edit.NAMES,i->{root=i;generative();})),
   SeqDialog.caption("Escala",CompositionEngine.SCALE_NAMES[scale],"",false,()->s.choose("Escala",CompositionEngine.SCALE_NAMES,i->{scale=i;generative();})),
   SeqDialog.caption("Grave",Edit.name(low),"",false,()->numeric("MIDI grave 1–127",low,v->{req(v>=1&&v<=high&&high-v<=36,"Registro inválido");low=v;},this::generative)),
   SeqDialog.caption("Agudo",Edit.name(high),"",false,()->numeric("MIDI agudo 1–127",high,v->{req(v>=low&&v<=127&&v-low<=36,"Registro inválido");high=v;},this::generative)),
   SeqDialog.caption("Compases",""+bars,"",false,()->numeric("Compases 1–8",bars,v->{req(v>=1&&v<=8,"Compases inválidos");bars=v;},this::generative)),
   SeqDialog.caption("Densidad",density+"%","",false,()->numeric("Densidad 1–100%",density,v->{req(v>=1&&v<=100,"Densidad inválida");density=v;},this::generative)),
   SeqDialog.caption("Gate",gate+"%","",false,()->numeric("Gate 1–100%",gate,v->{req(v>=1&&v<=100,"Gate inválido");gate=v;},this::generative)),
   SeqDialog.caption("Semilla",""+seed,"",false,()->numeric("Semilla",seed,v->seed=v,this::generative))
  ),4);
  d.footer("Generar",()->{int start=s.screen.roll.pasteTick(Math.max(0,s.screen.roll.cursor)),end=start+bars*3840;req(end<=Edit.END,"No cabe en el proyecto");Context c=s.compositionContext(start,end,seed);s.composition.showResult("GENERATIVE",RhythmTools.generate(c,root,scale,low,high,240,gate,density,s.screen.roll.vel,seed));});
  d.showWindow();
 }
}
