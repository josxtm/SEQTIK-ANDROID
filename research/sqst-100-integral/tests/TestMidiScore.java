package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestMidiScore {
 static int pass;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++pass)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(IllegalArgumentException ex){return true;}}
 public static void main(String[] args)throws Exception{
  var notes=List.of(new Plan.Note(0,240,100,List.of(60,64,67)),new Plan.Note(240,480,80,List.of(60)),new Plan.Note(1001,199,70,List.of(61)));
  var source=new MidiScore.Song(137,List.of(new MidiScore.Lane("Test",0,notes),new MidiScore.Lane("Drums",9,List.of(new Plan.Note(100,50,90,List.of(36))))));
  byte[] b=MidiScore.write(source);
  var got=MidiScore.read(b);
  ok(got.bpm()==137&&got.lanes().equals(source.lanes()),"exact ticks/velocity/chord/tempo/channel roundtrip");
  ok(reject(()->MidiScore.read(Arrays.copyOf(b,b.length-1))),"truncated rejected");
  byte[] wrong=b.clone();wrong[0]=0;ok(reject(()->MidiScore.read(wrong)),"bad magic");
  ok(reject(()->MidiScore.write(new MidiScore.Song(120,List.of(new MidiScore.Lane("Bad",0,List.of(new Plan.Note(0,10,90,List.of(60)),new Plan.Note(5,20,90,List.of(60)))))))),"overlap rejected");
  ok(reject(()->MidiScore.write(new MidiScore.Song(120,List.of(new MidiScore.Lane("Bad",16,notes))))),"channel range");
  var imported=MidiScore.read(HexFormat.of().parseHex("4d546864000000060000000100604d54726b0000000c00903c6460803c0000ff2f00"));
  ok(imported.bpm()==120&&imported.lanes().get(0).notes().get(0).length()==960,"division96 exact rational conversion");
  byte[] nonexact=HexFormat.of().parseHex("4d546864000000060000000100614d54726b0000000c00903c6401803c0000ff2f00");
  ok(reject(()->MidiScore.read(nonexact)),"nonexact tick rejected, no silent rounding");
  byte[] sustain=HexFormat.of().parseHex("4d546864000000060000000100604d54726b0000001000903c6400b0407f60803c0000ff2f00");
  ok(reject(()->MidiScore.read(sustain)),"unsupported sustain rejected");
  byte[] running=HexFormat.of().parseHex("4d546864000000060000000100604d54726b0000000b00903c64603c0000ff2f00");
  ok(MidiScore.read(running).lanes().get(0).notes().get(0).length()==960,"running status, velocity zero off");
 }
}
