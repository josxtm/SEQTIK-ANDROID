package org.mwave.seqtik.soundlab;
import java.util.*;
import java.nio.file.*;
/** Same five views per profile; pure geometry/contrast/model, not Android rendering. */
public class TestR3Geometry {
 static int n;
 static void ok(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+label);n++;}
 public static void main(String[] args)throws Exception {
  Plan plan=Plan.initial();String original=plan.save();
  String[] views={"PISTAS","PIANO","DRUM","TECLADO","MIXER"};
  StringBuilder csv=new StringBuilder("style,view,side,x,width,nav_y,nav_h,tools_y,tools_h,body_y,body_h,play_y,play_h,rail_y,rail_h,lane,corner,note,background,surface,text,accent\n");
  for(int mode=0;mode<5;mode++){
   Set<String> seen=new HashSet<>();
   for(int i=0;i<9;i++){
    StyleGeometry g=StyleGeometry.of(i);SmartTheme theme=HybridTheme.factory(i,HybridTheme.ACCENTS[4],null);
    ok(seen.add(g.signature()),views[mode]+" perfil estructural propio "+i);
    boolean covered=true;float center=g.contentX+g.contentW/2;
    for(int y=0;y<720;y++){int r=g.region(center,y+.5f);if(r<0||r>4)covered=false;}
    ok(covered,views[mode]+" regiones completas "+i);
    int railCount=mode==4?4:11;
    boolean rail=true;for(int k=0;k<railCount;k++){var r=g.railButton(k,railCount);rail&=r.x()>=0&&r.y()>=0&&r.x()+r.w()<=1280&&r.y()+r.h()<=720&&r.w()>=48&&r.h()>=48&&g.region(r.x()+r.w()/2,r.y()+r.h()/2)==StyleGeometry.RAIL;}
    ok(rail,views[mode]+" rail "+railCount+" destinos disjuntos "+i);
    for(int[] res:new int[][]{{1920,1200},{1280,800},{960,600}}){
      boolean round=true;
      for(int part=0;part<4;part++){for(float x:new float[]{30,302,640,985,1250}){float ly=(StyleGeometry.FIRST[part]+StyleGeometry.LAST[part])/2f;float sx=g.x(x)*res[0]/1280,sy=g.y(part,ly)*res[1]/720;float px=sx*1280/res[0],py=sy*720/res[1];round&=Math.abs(g.invX(px)-x)<.01&&Math.abs(g.invY(part,py)-ly)<.01&&g.region(px,py)==part;}}
      ok(round,views[mode]+" ida/vuelta 4 secciones "+i+" "+res[0]+"×"+res[1]);
    }
    boolean contrast=true;for(int a:HybridTheme.ACCENTS){SmartTheme t=HybridTheme.factory(i,a,null);for(String fg:List.of("text","muted","accent","icons"))for(String bg:List.of("background","surface","card","button"))contrast&=SmartTheme.contrast(t.color(fg),t.color(bg))>=4.5;contrast&=SmartTheme.decode(t.encode()).equals(t);}
    ok(contrast,views[mode]+" todos acentos (se reusan 72 combinaciones) "+i);
    csv.append(i+","+views[mode]+","+g.side+","+g.contentX+","+g.contentW);
    for(int part=0;part<5;part++){var b=g.bands[part];csv.append(","+(b==null?-1:b.y())+","+(b==null?0:b.height()));}
    csv.append(","+g.laneLeft()+","+g.controlRadius()+","+g.noteRadius()+","+SmartTheme.hex(theme.color("background"))+","+SmartTheme.hex(theme.color("surface"))+","+SmartTheme.hex(theme.color("text"))+","+SmartTheme.hex(theme.color("accent"))+"\n");
   }
  }
  for(int i=0;i<9;i++){
   for(int count=4;count<=16;count++)for(int[] size:new int[][]{{640,320},{400,260},{720,380}}){var f=PadLayout.fitStyle(count,size[0],size[1],48,i);boolean good=f.minimum();for(int k=0;k<count;k++){float x=f.left(k)+f.cellW()/2,y=(k/f.columns()+.5f)*f.cellH();good&=f.hit(x,y)==k&&x>=0&&x<size[0]&&y>=0&&y<size[1];}ok(good,"Pad "+i+"/"+count+"/"+size[0]);}
   StyleGeometry g=StyleGeometry.of(i);ok(g.panelWidth("tempo")>=300&&g.panelWidth("performance-pad")==820&&g.panelWidth("color-wheel")==390,"panel "+i+" contratos"); 
  }
  ok(plan.save().equals(original),"perfil no modifica modelo de proyecto");
  Files.writeString(Path.of(args[0]),csv.toString());System.out.println("TOTAL "+n);
 }
}
