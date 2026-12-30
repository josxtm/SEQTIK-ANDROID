package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestLayoutR2{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);n++;}
 public static void main(String[] args){
  ok(HybridLayout.LANE_LEFT==212&&HybridLayout.LANE_WIDTH==1056,"cabecera 248→212; timeline 1020→1056");
  ok(HybridLayout.TRANSPORT_WIDTH==690&&HybridLayout.TRANSPORT_LEFT==295&&HybridLayout.TRANSPORT_RIGHT==985,"transporte 977→690, centrado");
  for(int k:new int[]{4,11}){float top=HybridLayout.railTop(k),h=HybridLayout.railHeight(k);ok(top>48&&top+h<664&&Math.abs(top+h/2-360)<.001,"rail centrado "+k);for(int i=1;i<k;i++)ok(HybridLayout.railCenter(i,k)-HybridLayout.railCenter(i-1,k)>=48,"rail separación "+k+"/"+i);}
  for(int d:new int[]{80,100,120})for(boolean labels:new boolean[]{false,true}){ok(HybridLayout.dockReserveDp(0,labels,d)==0,"Dock vacío sin margen "+d+" "+labels);ok(HybridLayout.dockReserveDp(8,labels,d)>=56&&HybridLayout.dockReserveDp(8,labels,d)<=78,"Dock reserva una sola celda "+d+" "+labels);}
  for(String panel:new String[]{"tempo","spectrum","track-picker","instrument","presets","parameters","performance-pad","pad-assign","color-wheel","menu","chords","arp","swing","humanizer","arranger","automation","catalog","connect","universe","live"})ok(HybridLayout.panelWidthDp(panel)>=300&&HybridLayout.panelWidthDp(panel)<=820,"perfil "+panel);
  ok(HybridLayout.panelWidthDp("tempo")==340&&HybridLayout.panelWidthDp("spectrum")==396,"Tempo y espectro compactos");
  ok(HybridLayout.clampPanelHeight(146,82,700,150)==228,"espectro contenido + chrome");
  ok(HybridLayout.clampPanelHeight(700,104,240,150)==240,"altura limitada en IME; scroll requerido");
  ok(TempoPanel.parse("120")==120&&TempoPanel.parse("30")==30&&TempoPanel.parse("300")==300,"BPM exacto límites");
  for(String invalid:new String[]{"29","301","1","120.5","", "-50","999"}){boolean rejected=false;try{TempoPanel.parse(invalid);}catch(IllegalArgumentException e){rejected=true;}ok(rejected,"tempo rechaza "+invalid);}
  ok(TempoPanel.drag(120,100,2)==153&&TempoPanel.drag(30,-100,1)==30&&TempoPanel.drag(300,100,1)==300,"drag relativo DP limitado, sin tocar Plan");
  ok(!HybridTheme.padNoteLabel("Kick","Kick",36).contains("Kick"),"pad no repite Kick");
  ok(HybridTheme.padNoteLabel("Bajo","Kick",36).contains("Kick")&&HybridTheme.padNoteLabel("Kick","Kick",36).contains("MIDI 36"),"pad conserva MIDI y sonido cuando distinto");
  Set<Integer> radii=new HashSet<>();Set<String> fonts=new HashSet<>();for(int i=0;i<9;i++){SmartTheme t=HybridTheme.factory(i,null,null);radii.add(t.radius());fonts.add(HybridTheme.displayTypeface(t));ok(SmartTheme.contrast(HybridTheme.hardwarePad(t),t.color("text"))>=4.5,"pad contraste "+t.name());}
  ok(radii.size()>=8&&fonts.size()>=3,"perfiles de material distintos");
  for(int i=0;i<9;i++)for(int a=0;a<8;a++){
    SmartTheme t=HybridTheme.factory(i,HybridTheme.ACCENTS[a],null);
    int top=HybridTheme.bevel(t,t.color("card"),t.color("text"),HybridTheme.relief(t)),bottom=HybridTheme.bevel(t,t.color("card"),t.color("background"),.22f);
    boolean contrast=true;for(String role:List.of("text","muted","accent","icons"))contrast&=SmartTheme.contrast(top,t.color(role))>=4.5&&SmartTheme.contrast(bottom,t.color(role))>=4.5;
    ok(contrast,"contraste material 9×8 "+i+"/"+a);
  }
  System.out.println("TOTAL "+n);
 }
}
