package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
public final class TestFixExpanded{
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static Note note(int at,int len,int... pitches){return new Note(at,len,96,Arrays.stream(pitches).boxed().toList());}
 static Sampler.Event edge(int id,int pitch,int v,long time){return new Sampler.Event(time,id,0,1,pitch,v,1);}
 static List<Sampler.Event> events(Plan p){var all=new ArrayList<Sampler.Event>();for(var e:p.timeline(true))if(e.getOwner()>0)all.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));return all;}
 static void bad(Runnable r,String label){try{r.run();}catch(IllegalArgumentException ex){ok(true,label);return;}throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  Note chord=note(0,480,60,64),insert=note(240,480,60);var originals=List.of(chord);var proposed=List.of(chord,insert);
  bad(()->Overlap.resolve(originals,proposed,Overlap.Mode.BLOCK),"BLOCK no mutation");
  var trim=Overlap.resolve(originals,proposed,Overlap.Mode.TRIM);
  ok(trim.contains(note(0,240,60))&&trim.contains(note(0,480,64))&&trim.contains(insert),"TRIM preserves other chord pitches and new note");
  var merge=Overlap.resolve(originals,proposed,Overlap.Mode.MERGE);
  ok(merge.contains(note(0,720,60))&&merge.contains(note(0,480,64)),"MERGE union only shared pitch");
  var replace=Overlap.resolve(originals,proposed,Overlap.Mode.REPLACE);
  ok(replace.contains(note(0,480,64))&&replace.contains(insert)&&replace.size()==2,"REPLACE only same pitch");
  ok(Overlap.resolve(originals,List.of(chord,note(0,480,67)),Overlap.Mode.TRIM).size()==2,"different pitches simultaneous");
  ok(Overlap.resolve(originals,List.of(chord,note(0,240,60)),Overlap.Mode.TRIM).contains(note(0,240,60)),"equal onset no zero-length note");
  ok(originals.get(0).equals(chord),"original immutable");
  for(int count=4;count<=16;count++)for(int[] size:new int[][]{{900,460},{610,280},{360,204},{1200,650}}){
   var f=PadLayout.fit(count,size[0],size[1],48);
   ok(f.minimum()&&f.columns()*f.rows()>=count&&f.cellW()>=48&&f.cellH()>=48,"fit "+count+" "+Arrays.toString(size));
   for(int i=0;i<count;i++)if(f.hit((i%f.columns()+.5f)*f.cellW(),(i/f.columns()+.5f)*f.cellH())!=i)throw new AssertionError("hit "+i);
   if(f.hit(size[0],size[1])!=-1)throw new AssertionError("outside viewport");
  }
  ok(PadLayout.fit(16,900,460,48).columns()==4,"reference 4 by 4");
  var bank=PadConfig.initial(Plan.initial(),16);
  ok(bank.pads().stream().map(PadConfig.Pad::color).distinct().count()==8,"eight reference border colors");
  ok(bank.pads().get(0).name().equals("Kick")&&bank.pads().get(2).name().equals("Clap"),"known real drum assignments");
  ok(bank.pads().stream().allMatch(a->a.matches(Plan.initial())),"no invented assignment");
  ok(bank.pads().get(8).pitch()==64&&bank.pads().get(10).pitch()==51&&bank.pads().get(12).pitch()==48&&bank.pads().get(15).pitch()==60,"reference percussion/tonal bank actual pitches");
  ok(Edit.drumRow(Plan.initial().tracks.get(0),64)==5&&Edit.drumRow(Plan.initial().tracks.get(0),49)==7,"pinned Felucca GM aliases mapped to original grid lanes");
  Live live=new Live(i->NoteOwnership.Kind.PCM);List<Sampler.Event> sent=new ArrayList<>();Live.Sink sink=sent::add;
  int token=live.press(0,List.of(0),100,5200);ok(token>0,"MIDI0 PCM contact");live.pump(sink);live.up(token);live.pump(sink);
  ok(sent.size()==2&&sent.get(0).pitch()==0&&sent.get(1).velocity()==0,"MIDI0 on/off next safe block");
  int hit=live.press(0,List.of(36),100,90);live.pump(sink);live.cancel(hit);live.pump(sink);ok(!live.hasContact(hit)&&live.routes()==0,"cancel released one-shot before timeout");
  var nativeLive=new Live(i->NoteOwnership.Kind.NATIVE);int badZero=nativeLive.press(0,List.of(0),100,5200);nativeLive.pump(sink);ok(badZero>0&&nativeLive.routes()==0&&nativeLive.rejectedCount()>0,"MIDI0 native ledger fail closed");
  var track=new Track("synth",0);var model=new Plan();model.tracks.add(track);track.notes.add(note(0,240,60));
  var builder=new LiveScore.Builder();var initial=builder.prepare(events(model),model.period,model.usedBars());
  var cycle=new TransportCycle(initial.events(),initial.period());cycle.adoptInitial(initial);
  live=new Live(i->NoteOwnership.Kind.NATIVE);final Live l=live;sent.clear();
  java.util.function.Consumer<List<Sampler.Event>> send=es->l.scoreBlock(es,sink);Runnable release=()->l.restartScore(sink);
  cycle.beginGroup(true,false,send,release);cycle.blockWritten();
  // Coalesce a sequence of revisions; apply final one mid-loop. Past onset
  // must not replay now but must appear on the next full cycle.
  for(int k=0;k<32;k++){track.notes=List.of(note(0,240,60),note(0,240,61+k%6),note(480,240,67));builder.prepare(events(model),model.period,model.usedBars());}
  track.notes=List.of(note(0,240,60),note(0,240,64),note(480,240,67));
  var next=builder.prepare(events(model),model.period,model.usedBars());cycle.replace(next,send);
  while(cycle.frame<cycle.period){cycle.beginGroup(true,false,send,release);cycle.blockWritten();}
  sent.clear();cycle.beginGroup(true,false,send,release);cycle.blockWritten();
  ok(sent.stream().filter(e->e.velocity()>0).map(Sampler.Event::pitch).sorted().toList().equals(List.of(60,64)),"next loop contains all final valid downbeat pitches");
  while(cycle.frame<cycle.period){cycle.beginGroup(true,false,send,release);cycle.blockWritten();}
  ok(sent.stream().filter(e->e.velocity()>0).map(Sampler.Event::pitch).sorted().toList().equals(List.of(60,64,67)),"next loop exact final score incl future event");
  ok(l.routes()==0,"no loop dangling gate");
  // PCM limit uses actual ScoreInput block schedule, without rendering.
  var pcm=new Plan();for(int i=0;i<2;i++){var pt=new Track("PCM"+i,0);pt.file="a".repeat(64);pt.notes.add(note(0,960,java.util.stream.IntStream.range(40,56).toArray()));pcm.tracks.add(pt);}
  bad(()->pcm.timeline(),"PCM 32 simultaneous rejected before UI admission");
  var z=new Plan();var pt=new Track("PCM",0);pt.file="b".repeat(64);pt.notes.add(note(0,240,0));z.tracks.add(pt);
  ok(events(z).stream().anyMatch(e->e.pitch()==0&&e.velocity()>0),"real ScoreInput MIDI zero PCM");
  System.out.println("TOTAL "+n+" host checks; no audio");
 }
}
