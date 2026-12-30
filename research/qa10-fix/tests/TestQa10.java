package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestQa10 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 public static void main(String[] args)throws Exception{
  // Exercise actual hit testing with 13 quantities, four viewport geometries,
  // three pixel densities. Impossible 48dp fit is reported, not claimed.
  for(int count=4;count<=16;count++)for(int[] size:new int[][]{{860,460},{520,330},{360,236},{320,180}})for(float density:new float[]{1,1.5f,2}){
   var f=PadLayout.fit(count,Math.round(size[0]*density),Math.round(size[1]*density),Math.round(48*density));
   boolean fit=true;for(int i=0;i<count;i++){float x=f.left(i)+f.cellW()/2,y=(i/f.columns()+.5f)*f.cellH();fit&=f.hit(x,y)==i&&f.left(i)>=0&&f.left(i)+f.cellW()<=f.columns()*f.cellW()+.01;}
   int last=(count-1)/f.columns();float offset=f.offset(last);
   if(offset>0)fit&=f.hit(offset/2,(last+.5f)*f.cellH())==-1&&f.hit(f.columns()*f.cellW()-offset/2,(last+.5f)*f.cellH())==-1;
   ok(fit,"centered equal cells "+count+" "+Arrays.toString(size)+" @"+density+" 48dp="+f.minimum());
  }
  var f=PadLayout.fit(7,400,200,48);ok(f.hit(10,150)==-1&&f.hit(390,150)==-1&&f.hit(51,150)==4,"RED 7 now centered");
  ok(ScrollCursor.shift(100,10,60)==6&&ScrollCursor.shift(-100,10,60)==-6,"60% vertical gain");
  ok(ScrollCursor.shift(8,10,60)==0&&ScrollCursor.shift(9,10,60)==1,"accumulated sub-row motion");
  ok(ScrollCursor.shift(100,10,20)==2&&ScrollCursor.shift(100,10,150)==15,"sensitivity boundaries");
  ok(ScrollCursor.value(-100,0,116,20,600)==0&&ScrollCursor.value(999,0,116,20,600)==116,"horizontal/absolute unchanged");
  ok(VelocityGesture.value(96,1000)==127&&VelocityGesture.value(96,-1000)==1&&VelocityGesture.value(96,10)==103,"relative velocity bounded");
  List<Plan.Note> notes=List.of(new Plan.Note(0,240,40,List.of(60)),new Plan.Note(480,240,80,List.of(64)),new Plan.Note(960,480,100,List.of(67)));
  var moved=VelocityGesture.relative(notes,Set.of(0,1),100);
  ok(moved.get(0).velocity()==87&&moved.get(1).velocity()==127&&moved.get(2).equals(notes.get(2)),"common bound preserves intervals and unselected");
  moved=VelocityGesture.relative(notes,Set.of(0,1),-100);
  ok(moved.get(0).velocity()==1&&moved.get(1).velocity()==41,"lower bound preserves relative velocity");
  ok(moved.get(0).start()==0&&moved.get(1).length()==240&&moved.get(1).pitches().equals(List.of(64))&&notes.get(1).velocity()==80,"time pitch duration original immutable");
  var p=new Plan();var drum=new Plan.Track("SLOOP",Dsp008Catalog.DRUM*256);p.tracks.add(drum);
  ok(PadConfig.soundName(drum,36).equals("Kick")&&PadConfig.soundName(drum,46).equals("Hat OP"),"real MIDI map 36→46");
  var bank=PadConfig.initial(p,7);ok(PadConfig.decode(PadConfig.encode(bank)).equals(bank)&&bank.pads().get(0).automatic(p),"legacy v1 roundtrip + auto inference");
  var custom=new PadConfig.Pad("Kick",0xffaabbcc,0,drum.id,"",60,36,96,false,false);
  var auto=new PadConfig.Pad("Hat OP",0xffaabbcc,0,drum.id,"",60,46,96,false,true);
  var newBank=new PadConfig.Bank("Banco",List.of(custom,auto,bank.pads().get(0),bank.pads().get(1)),240,true);
  var reread=PadConfig.decode(PadConfig.encode(newBank));
  ok(reread.equals(newBank)&&!reread.pads().get(0).automatic(p)&&reread.pads().get(1).automatic(p),"v2 explicit custom even common name; mixed legacy intact");
  try{PadConfig.decode(PadConfig.encode(newBank).replace("\"version\":2","\"version\":3"));throw new AssertionError();}catch(IllegalArgumentException expected){ok(true,"unknown version rejected");}
  System.out.println("TOTAL "+n+" host, no MotionEvent/ART/audio");
 }
}
