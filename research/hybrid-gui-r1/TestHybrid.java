package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestHybrid {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);n++;}
 public static void main(String[] args){
  ok(HybridTheme.STYLES.length==9,"9 estilos");
  for(int s=0;s<9;s++){
   SmartTheme factory=HybridTheme.factory(s,null,null);
   ok(factory.name().equals(HybridTheme.STYLES[s])&&SmartTheme.decode(factory.encode()).equals(factory),"factory + round trip "+factory.name());
   for(int a=0;a<8;a++){
    SmartTheme t=HybridTheme.factory(s,HybridTheme.ACCENTS[a],factory);
    for(String bg:List.of("background","surface","card","button"))for(String fg:List.of("accent","text","muted","icons"))if(SmartTheme.contrast(t.color(bg),t.color(fg))<4.5)throw new AssertionError("contraste "+s+"/"+a);
    ok(SmartTheme.decode(t.encode()).equals(t)&&SmartTheme.contrast(t.color("accent"),t.onAccent())>=4.5,"9x8 contraste y esquema "+s+"/"+a);
    SmartTheme changed=HybridTheme.accent(factory,HybridTheme.ACCENTS[a]);var roles=new HashSet<>(SmartTheme.ROLES.length);for(String role:SmartTheme.ROLES)if(!role.equals("accent")&&changed.color(role)!=factory.color(role))roles.add(role);
    ok(roles.isEmpty(),"Acento independiente "+s+"/"+a);
   }
  }
  for(boolean light:new boolean[]{false,true})for(String a:SmartTheme.PRESETS){var t=SmartTheme.preset(light,a);ok(SmartTheme.decode(t.encode()).equals(t),"Migración legacy "+light+"/"+a);}
  for(int w:new int[]{1280,1920,2560,1024})for(float x:new float[]{-30,0,10,134,248,512,1268,1280}){
   float px=HybridLayout.canvasX(x)*w/1280f;ok(Math.abs(HybridLayout.logicalX(px,w)-x)<.001f,"inversión coordenadas "+w+" / "+x);
  }
  ok(HybridLayout.FX_HEIGHT/134f<.41f,"reducción franja FX >=59%");
  ok(HybridLayout.FX_TOP+HybridLayout.FX_HEIGHT<HybridLayout.TRANSPORT_TOP,"FX no invade transporte");
  for(int h:new int[]{800,1200,1600})ok(h-HybridLayout.bottomInset(h)<=h*HybridLayout.TRANSPORT_TOP/720+1,"reserva transporte "+h);
  ok(HybridLayout.time(960,120).equals("00:00.5")&&HybridLayout.time(115200,120).equals("01:00.0"),"contador tiempo musical real");
  int[] hues={0xffff0000,0xffffff00,0xff00ff00,0xff00ffff,0xff0000ff,0xffff00ff};
  for(int k=0;k<6;k++)ok(HybridTheme.hsv(k*60,1,1)==hues[k],"HSV primario/secundario "+k);
  ok(HybridTheme.hsv(190,0,1)==0xffffffff&&HybridTheme.hsv(33,1,0)==0xff000000,"HSV blanco negro");
  ok(HybridTheme.hsv(360,1,1)==hues[0]&&HybridTheme.hsv(-60,1,1)==hues[5],"HSV circular");
  ok(Math.abs(HybridTheme.hue(0,1)-90)<.001&&Math.abs(HybridTheme.hue(0,-1)-270)<.001,"matiz por posición táctil");
  ok(HybridColorPicker.updated("#FF0000,#FFFFFF",0xffff0000).equals("#FF0000,#FFFFFF"),"recientes sin duplicados");
  ok(HybridColorPicker.updated("x,#FFFFFF,#111111,#222222,#333333,#444444,#555555,#666666,#777777",0xff000000).split(",").length==8,"recientes acotados");
  System.out.println("TOTAL "+n);
 }
}
