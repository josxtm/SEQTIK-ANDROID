package org.mwave.seqtik.soundlab;
import java.util.*;
import org.json.*;
public final class TestStylePalettes {
 static int n;
 static void ok(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+label);n++;}
 static void rejects(Runnable r,String label){try{r.run();throw new AssertionError(label);}catch(IllegalArgumentException ex){System.out.println("PASS "+label);n++;}}
 static SmartTheme original(int i){return HybridTheme.factory(i,null,null);}
 public static void main(String[] args)throws Exception{
  StylePalettes p=StylePalettes.initial();
  ok(p.style()==0&&!p.personalized()&&p.actual().equals(original(0)),"nuevo instalación original HYBRID");
  int[][] approved={{0xff10191e,0xff26353e,0xffff9b76,0xffdce9ec},{0xffd9dddf,0xffeef1f2,0xffff783c,0xff28333a},{0xff0f1013,0xff24272d,0xffbbff00,0xffe7e9ed},{0xff181710,0xff302b1d,0xffefb552,0xffe9d1a0},{0xffe5dfcf,0xffc5cabb,0xffc67760,0xff344d40},{0xff323638,0xff494e50,0xffeaa044,0xffe4e6e5},{0xffe7e7e7,0xffc7c7c7,0xff222222,0xff222222},{0xff091724,0xff162b40,0xff42d9ff,0xffc4ecfa},{0xffe4dfcd,0xffc4bfad,0xffc84535,0xff30322e}};
  for(int i=0;i<9;i++){
   SmartTheme o=original(i);
   ok(o.color("background")==approved[i][0]&&o.color("surface")==approved[i][1]&&o.color("accent")==HybridTheme.fit(approved[i][2],o.colors(),o.light())&&o.color("text")==HybridTheme.fit(approved[i][3],o.colors(),o.light()),"paleta aprobada "+i);
   for(int j=0;j<9;j++){StylePalettes src=StylePalettes.initial().select(i).personalize(HybridTheme.accent(original(i),0xff619bff).rename("Custom "+i));
    StylePalettes next=src.select(j);ok(!next.personalized()&&next.actual().colors().equals(original(j).colors())&&next.select(i).actual().colors().equals(original(i).colors()),"ida/vuelta original "+i+"→"+j+"→"+i);}
   p=p.select(i);ok(StylePalettes.decode(p.encode()).actual().equals(p.actual()),"reinicio original "+i);
  }
  SmartTheme a=SmartTheme.preset(false,"Rojo").rename("A completo").metrics(113,119,13);
  SmartTheme b=SmartTheme.preset(true,"Azul").rename("B completo");
  p=StylePalettes.initial().personalize(a).select(1).personalize(b).select(0);
  ok(!p.personalized()&&p.actual().colors().equals(original(0).colors()),"A original después de B");
  ok(p.recover().actual().equals(a),"recuperar A exacto, todos tokens");
  p=StylePalettes.decode(p.recover().encode());ok(p.personalized()&&p.actual().equals(a)&&p.overrides().get(1).equals(b),"reinicio personalizado A, B intacto");
  p=p.original();ok(!p.personalized()&&p.overrides().get(0).equals(a)&&p.recover().actual().equals(a),"restaurar no borra A");
  ok(p.select(1).recover().actual().equals(b),"B separado");
  ok(StylePalettes.decode(p.select(8).encode()).overrides().get(0).equals(a),"restauración permanece después reinicio");
  StylePalettes old=StylePalettes.migrate(6,a);
  ok(old.actual().colors().equals(original(6).colors())&&old.overrides().get(6).equals(a)&&old.recover().actual().equals(a),"migración R3 conserva tema exacto como override opt-in");
  ok(StylePalettes.migrate(3,original(3)).overrides().isEmpty(),"migración paleta idéntica no duplica");
  ok(StylePalettes.decode(old.encode()).equals(old),"estado persistido exacto");
  ok(SmartTheme.decode(a.encode()).equals(a),"compatibilidad seqtheme v1 personal");
  ok(StylePalettes.initial().personalize(SmartTheme.decode(b.encode())).actual().equals(b),"importado aplicado solo estilo actual");
  String before=old.encode();SmartTheme draft=HybridTheme.accent(old.actual(),0xff35c98b);ok(!draft.equals(old.actual())&&before.equals(old.encode()),"preview y cancelación no cambian estado");
  rejects(()->StylePalettes.initial().recover(),"recuperar sin personalización rechaza");
  rejects(()->StylePalettes.initial().select(9),"estilo fuera de rango");
  rejects(()->StylePalettes.decode(old.encode().replace("\"version\":1","\"version\":2")),"estado desconocido rechazado");
  // No global lock exists; 72 combinations preserve 4.5:1.
  for(int i=0;i<9;i++)for(int col:HybridTheme.ACCENTS){SmartTheme t=HybridTheme.factory(i,col,null);boolean good=true;for(String f:List.of("text","muted","accent","icons"))for(String bg:List.of("background","surface","card","button"))good&=SmartTheme.contrast(t.color(f),t.color(bg))>=4.5;ok(good,"contraste "+i+"/"+SmartTheme.hex(col));}
  Plan project=Plan.initial();String plan=project.save();StylePalettes s=StylePalettes.initial();for(int i=0;i<9;i++)s=s.select(i);ok(plan.equals(project.save()),"estado de proyecto ajeno a paleta");
  System.out.println("TOTAL "+n);
 }
}
