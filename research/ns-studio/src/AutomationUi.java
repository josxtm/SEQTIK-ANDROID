// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
final class AutomationUi {
 final Studio s;
 String nameFor(int p){var dp=Dsp008Catalog.param(s.track().id,p);return dp==null?name(p):dp.name();}
 int param=Automation.VOL,value=100,tick=0;boolean linear;
 AutomationUi(Studio s){this.s=s;}
 static String name(int p){return switch(p){case -2->"PAN";case -1->"Volumen";case 9->"Decay";case 12->"Drive";case 13->"Chorus";case 14->"Delay";case 15->"Reverb";default->"Parámetro E"+(p+1);};}
 void menu()throws Exception{
  s.idle();SeqDialog d=new SeqDialog(s,"AUTOMATIZACIÓN · "+s.track().name,true);d.floating("automation");d.paragraph(SmartHelp.example("automation"));
  d.paragraph("Puntos escalonados o curvas lineales hacia el punto siguiente en TIK960. Se aplican al inicio de bloque de audio, antes de notas, sin modificar los valores guardados. FX son envíos de pista a buses compartidos.");
  ArrayList<SeqDialog.Card> cards=new ArrayList<>();
  cards.add(SeqDialog.card("Nuevo punto","new",()->{tick=Math.max(0,Math.min(Edit.END-1,s.screen.roll.cursor));param=Automation.VOL;value=s.track().volume;linear=false;edit();}));
  cards.add(SeqDialog.optional("Borrar puntos de pista","erase",s.project.automation.stream().anyMatch(x->x.lane()==s.lane),"Sin puntos",()->{
   SeqDialog confirm=new SeqDialog(s,"Eliminar automatización",true);confirm.paragraph("Solo los puntos de la pista actual. Undo disponible.");confirm.footer("Eliminar",()->{ArrayList<Automation.Point> next=new ArrayList<>(s.project.automation);next.removeIf(x->x.lane()==s.lane);commit(next);menu();});confirm.showWindow();
  }));
  d.grid(cards,2);ArrayList<SeqDialog.Card> points=new ArrayList<>();
  for(var p:s.project.automation)if(p.lane()==s.lane)points.add(SeqDialog.caption(nameFor(p.param()),"tick "+p.tick()+" · "+p.value()+(p.linear()?" · lineal":" · paso"),"edit",false,()->{tick=p.tick();param=p.param();value=p.value();linear=p.linear();edit();}));
  if(!points.isEmpty())d.grid(points,3);d.showWindow();
 }
 void commit(List<Automation.Point> points)throws Exception{
  s.idle();var next=Automation.validate(points,s.project.tracks);Plan copy=Plan.open(s.project.save(),s.sounds.keySet());copy.automation=next;s.validateCandidatePlan(copy);
  if(!s.project.automation.equals(next)){s.quiet();s.remember();s.project.automation=next;s.screen.invalidate();}
 }
 void put()throws Exception{
  var next=new ArrayList<>(s.project.automation);next.removeIf(p->p.lane()==s.lane&&p.param()==param&&p.tick()==tick);
  next.add(new Automation.Point(tick,s.lane,s.track().id,param,value,linear));commit(next);
 }
 void edit()throws Exception{
  s.idle();SeqDialog d=new SeqDialog(s,"AUTOMATIZACIÓN · Punto",true);d.floating("automation-point");d.paragraph(SmartHelp.example("automation"));
  d.grid(List.of(
   SeqDialog.caption("Parámetro",nameFor(param),"",false,()->{var params=new ArrayList<Integer>(List.of(Automation.VOL,Automation.PAN));if(!s.track().pcm())for(int p=0;p<16;p++)if(LiveParams.supports(s.track().id>>8,p))params.add(p);s.choose("Parámetro",params.stream().map(this::nameFor).toArray(String[]::new),i->{param=params.get(i);value=param==Automation.VOL?s.track().volume:param==Automation.PAN?s.track().pan:s.directValue(s.lane,param);s.safe(this::edit);});}),
   SeqDialog.caption("Tick",""+tick,"",false,()->s.edit("Tick 0–122879",""+tick,v->{int a=Integer.parseInt(v);req(a>=0&&a<Edit.END,"Tick inválido");tick=a;edit();})),
   SeqDialog.caption("Valor",""+value,"",false,()->s.edit("Valor",Integer.toString(value),v->{value=Integer.parseInt(v);edit();})),
   SeqDialog.optional(linear?"Curva lineal":"Paso", "edit",Automation.linearAllowed(param)&&(!Dsp008Catalog.candidate(s.track().id)||param<0),"Parámetro discreto",()->{linear=!linear;edit();})),4);
  d.footer("Guardar punto",()->{put();menu();});d.showWindow();
 }
}
