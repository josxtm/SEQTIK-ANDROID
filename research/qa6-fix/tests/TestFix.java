package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
public final class TestFix{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static Note note(int at,int len,int... pitches){return new Note(at,len,96,Arrays.stream(pitches).boxed().toList());}
 static Sampler.Event edge(int id,int pitch,int v,long time){return new Sampler.Event(time,id,0,1,pitch,v,1);}
 public static void main(String[] args)throws Exception{
  // Actual live score adapter: a preview which overlaps a real score onset
  // should not prevent the score from owning a fresh attack.
  Live live=new Live(i->NoteOwnership.Kind.NATIVE);List<Sampler.Event> sent=new ArrayList<>();Live.Sink sink=sent::add;
  live.previewBlock(List.of(edge(99,60,90,0)),sink);
  live.scoreBlock(List.of(edge(1,60,96,128)),sink);
  ok(sent.size()==3&&sent.get(1).velocity()==0&&sent.get(2).velocity()==96,"preview cannot mask score onset");
  live.scoreBlock(List.of(edge(1,60,0,256)),sink);ok(live.routes()==0,"score off releases route");
  Plan p=new Plan();Track t=new Track("DRUMS",2560);p.tracks.add(t);t.notes.add(note(0,240,61));
  ok(p.timeline().stream().anyMatch(e->e.getOwner()>0&&e.getNote()==61),"Felucca GM aliases remain valid");
 }
}
