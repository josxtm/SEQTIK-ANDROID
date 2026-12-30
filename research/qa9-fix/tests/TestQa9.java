package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestQa9 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static int on(List<Sampler.Event> a){return (int)a.stream().filter(e->e.velocity()>0).count();}
 static int off(List<Sampler.Event> a){return (int)a.stream().filter(e->e.velocity()==0).count();}
 public static void main(String[] args) {
  Live l=new Live();List<Sampler.Event> ev=new ArrayList<>();Live.Sink sink=ev::add;
  int a=l.hit(0,36,100);l.pump(sink);ok(on(ev)==1,"golpe inmediato siguiente bloque");
  int b=l.hit(0,36,90);l.pump(sink);ok(on(ev)==2&&off(ev)==1&&l.references(0,36)==1&&!l.hasContact(a)&&l.hasContact(b),"retrig no enmascarado durante gate de 90 bloques");
  l.cancel(a);l.pump(sink);ok(l.hasContact(b)&&off(ev)==1,"cancelación obsoleta no libera nuevo golpe");
  for(int i=0;i<90;i++)l.pump(sink);ok(off(ev)==2&&l.routes()==0,"expiración automática nueva generación de golpe");
  ev.clear();for(int i=0;i<8;i++)ok(l.hit(0,36,90)>0,"admisión ráfaga "+i);for(int i=1;i<=8;i++){l.pump(sink);ok(on(ev)==i,"ráfaga mismo pitch bloque "+i);}
  l.finish(sink);ok(l.routes()==0&&l.closed,"STOP libera");
  l=new Live();ev.clear();a=l.hit(0,36,90);b=l.hit(0,38,96);l.pump(sink);ok(on(ev)==2,"dos pads distintos mismo bloque");l.cancel(a);l.pump(sink);ok(l.references(0,36)==0&&l.references(0,38)==1,"cancelación independiente");
  l.finish(sink);l=new Live();ev.clear();a=l.hit(0,36,90);l.cancel(a);l.pump(sink);ok(ev.isEmpty()&&!l.hasContact(a),"cancelar antes de despacho no ataca");
  a=l.press(0,List.of(36),100,5200);l.pump(sink);b=l.hit(0,36,90);l.pump(sink);ok(on(ev)==1&&off(ev)==0&&l.references(0,36)==1&&!l.hasContact(b)&&l.rejectedCount()>0,"golpe no corta tecla sostenida, rechazo explícito");
  l.up(a);l.pump(sink);ok(l.routes()==0,"mantener hasta soltar");
  ev.clear();l.scoreBlock(List.of(new Sampler.Event(0,1,0,1,36,100,1)),sink);a=l.hit(0,36,90);l.pump(sink);ok(on(ev)==1&&off(ev)==0&&!l.hasContact(a),"no corta SCORE");
  l.restartScore(sink);ok(off(ev)==1,"liberación SCORE");
  l.hit(0,36,90);l.requestPanic();try{l.pump(sink);throw new AssertionError("panic");}catch(IllegalStateException expected){ok(l.routes()==0&&l.closed,"panic sin contactos pendientes");}
  System.out.println("TOTAL "+n+" controles host sin audio");
 }
}
