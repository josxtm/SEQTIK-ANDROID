package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestSmartGui {
 static int n;
 static void ok(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+(++n)+" "+label);}
 static void bad(Runnable r,String label){try{r.run();}catch(IllegalArgumentException e){ok(true,label);return;}throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  for(boolean light:new boolean[]{false,true})for(String preset:SmartTheme.PRESETS){
   SmartTheme t=SmartTheme.preset(light,preset);
   ok(SmartTheme.decode(t.encode()).equals(t),"roundtrip "+light+" "+preset);
   ok(SmartTheme.contrast(t.color("text"),t.color("background"))>=4.5,"contrast "+light+" "+preset);
  }
  var t=SmartTheme.preset(false,"Lima");
  bad(()->SmartTheme.decode("{}"),"missing schema");bad(()->SmartTheme.decode(t.encode().replace("\"version\":1","\"version\":2")),"unknown version");
  bad(()->SmartTheme.decode(t.encode().replace("#F4F4F7","#06070A")),"poor contrast");
  bad(()->SmartTheme.decode(t.encode().replace("\"version\":1","\"version\":1,\"script\":\"x\"")),"unexpected field");
  bad(()->SmartTheme.decode(t.encode().replace("#BCFF00","#AABBCCDD")),"reject alpha");
  bad(()->SmartTheme.decode(t.encode().replace("\"version\":1","\"version\":1,\"version\":1")),"duplicate field");
  bad(()->SmartTheme.decode(t.encode().replace("\"version\":1","\"version\":01")),"noncanonical integer");
  bad(()->SmartTheme.decode(t.encode()+"x"),"trailing bytes");
  for(int[] size:new int[][]{{1280,720},{720,1280},{360,640},{1920,1200}}){
   var b=PanelGeometry.clamp(new PanelGeometry.Bounds(-500,9999,5000,5000),size[0],size[1],80,200,160);
   ok(b.x()>=0&&b.y()>=80&&b.x()+b.w()<=size[0]&&b.y()+b.h()<=size[1],"clamp "+Arrays.toString(size));
  }
  var b=PanelGeometry.clamp(new PanelGeometry.Bounds(90,120,400,300),1280,720,80,200,160);
  ok(b.equals(new PanelGeometry.Bounds(90,120,400,300)),"preserve valid bounds");
  ok(PanelGeometry.dock("bottom",false,48)==48,"dock reserve");
  ok(PanelGeometry.dock("left",true,48)==24,"collapsed dock reserve");
  bad(()->PanelGeometry.dock("top",false,48),"invalid dock edge");
 }
}
