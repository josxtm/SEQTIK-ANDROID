package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
final class TestQa8 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static void bad(Runnable r,String m){try{r.run();}catch(IllegalArgumentException ex){ok(true,m+" · "+ex.getMessage());return;}throw new AssertionError(m);}
 static Note note(int at,int len,int... pitches){return new Note(at,len,96,Arrays.stream(pitches).boxed().toList());}
 static Set<Integer> ids=Set.of(0,1,2,1280,2560);
 static Plan copy(Plan p)throws Exception{return Plan.open(p.save(),ids);}
 static List<Sampler.Event> events(Plan p){var all=new ArrayList<Sampler.Event>();for(var e:p.timeline(true))if(e.getOwner()>0)all.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));return all;}
 public static void main(String[] args)throws Exception{
  Plan p=Plan.initial();ok(!p.nativeReserved(0)&&!p.nativeReserved(1)&&!p.nativeReserved(-1)&&!p.nativeReserved(16),"no false parts on fresh model");
  Output idle=new Output(null,p);ok(!idle.mixAvailable(1)&&!idle.modelIdle(),"new owner not falsely prepared");
  idle.stop=true;ok(idle.modelIdle()&&ResourcePanel.transportState(idle).equals("REPOSO"),"explicit STOP detaches model without second STOP");
  idle.offline=new Output.OfflineRequest(null,"test");ok(!idle.modelIdle()&&ResourcePanel.transportState(idle).equals("FINALIZANDO"),"export cancellation stays attached for receipt");idle.offline=null;
  var q=new Output(null,p);q.readyForKeys=true;ok(q.liveEditable(),"running score editable");q.pause=true;ok(!q.liveEditable()&&ResourcePanel.transportState(q).equals("PAUSA"),"pause preserves guard");q.pause=false;q.accepting=false;ok(!q.liveEditable()&&ResourcePanel.transportState(q).equals("FINALIZANDO"),"finalizing not preparing");q.stop=true;ok(q.modelIdle(),"stopped regular owner fenced");
  Note original=note(0,240,36);
  p.replaceNotes(0,List.of(original));var initial=events(p);int dr=p.parts[0];ok(dr==0,"score owns native route zero");
  var out=new Output(null,p);out.padRoutes.add(3);out.padRoutes.add(1);
  ok(p.editorOrder(out.padRoutes,true).equals(List.of(3,1,0,2,4,5)),"selected first, pad second, remaining without duplicates");
  out.reserveOptionalRoutes(true,i->{throw new AssertionError("unexpected PCM load");});
  ok(p.parts[0]==dr&&p.parts[3]==1&&p.parts[1]==2&&p.parts[2]==3,"empty lanes reserve remaining native parts without stealing score");
  ok(!p.nativeReserved(4)&&!p.nativeReserved(5),"fifth/sixth native track not silently admitted");
  out.readyForKeys=true;out.revisions.prepare(initial,p.period,p.usedBars());
  bad(()->out.reserveOptionalRoutes(true,i->{}),"no route mutation during PLAY");
  String before=p.save();Plan candidate=copy(p);candidate.replaceNotes(1,List.of(note(3840,240,48)));
  ok(p.tracks.get(1).notes.isEmpty()&&candidate.tracks.get(0).notes.equals(List.of(original)),"candidate first draw preserves existing score before publication");
  out.publishScore(candidate);
  var added=out.liveScore.inbox.get();ok(added.gates().size()==2&&added.events().stream().anyMatch(e->e.lane()==1&&e.pitch()==48&&e.velocity()>0),"actual first draw on previously empty Bass accepted");
  ok(added.bars()==2&&candidate.tracks.size()==6,"second bar resolved in original track, no duplicate pattern");
  Plan reopened=copy(candidate);ok(reopened.tracks.get(1).notes.equals(List.of(note(3840,240,48)))&&reopened.tracks.size()==6,"save/reopen first note preserves exact geometry");
  Plan undo=Plan.open(before,ids);ok(undo.tracks.get(1).notes.isEmpty()&&undo.tracks.get(0).notes.equals(List.of(original)),"Undo snapshot restores only first draw");
  out.publishScore(undo);ok(out.liveScore.inbox.get().gates().size()==1,"undo actual live publication");
  out.publishScore(reopened);ok(out.liveScore.inbox.get().gates().size()==2,"redo actual live publication");
  reopened.replaceNotes(1,List.of());out.publishScore(reopened);ok(out.liveScore.inbox.get().gates().size()==1,"delete final note leaves lane reserved");
  reopened.replaceNotes(1,List.of(note(960,240,50)));out.publishScore(reopened);ok(out.liveScore.inbox.get().events().stream().anyMatch(e->e.lane()==1&&e.pitch()==50&&e.velocity()>0),"redraw after deleting final note");
  var last=out.liveScore.inbox.get();reopened.replaceNotes(4,List.of(note(960,240,52)));
  bad(()->out.publishScore(reopened),"unprepared fifth lane refused atomically");ok(out.liveScore.inbox.get()==last,"no partial revision on rejection");
  reopened.replaceNotes(4,List.of());reopened.tracks.get(1).id=1;
  bad(()->out.publishScore(reopened),"instrument changes not hot-swapped");ok(out.liveScore.inbox.get()==last,"no partial instrument change");
  reopened.tracks.get(1).id=2;
  bad(()->reopened.replaceNotes(1,List.of(note(0,240,0))),"native MIDI zero refused");
  bad(()->reopened.replaceNotes(1,List.of(note(Edit.END-10,240,60))),"end-of-project geometry refused");
  // Mixed setup without opening a native backend or rendering any sample.
  Plan mixed=Plan.initial();mixed.tracks.get(0).notes=List.of(original);
  mixed.tracks.get(1).id=Dsp008Catalog.ENGINES.get(1).id();mixed.tracks.get(2).file="a".repeat(64);mixed.tracks.get(3).id=Dsp008Catalog.ENGINES.get(0).id();
  var initialMixed=events(mixed);Output m=new Output(null,mixed);m.padRoutes.add(2);m.padRoutes.add(1);ArrayList<Integer> pcmAsked=new ArrayList<>();
  m.reserveOptionalRoutes(true,pcmAsked::add);
  ok(pcmAsked.equals(List.of(2))&&!m.mixAvailable(2),"missing PCM requested but never pretended available");
  ok(mixed.dspCount()==2&&mixed.dspReserved(1)&&mixed.dspReserved(3)&&mixed.parts[1]<0&&mixed.parts[3]<0,"DSP plans separate from Felucca parts");
  long[] handle={0};Dsp008Bus fake=new Dsp008Bus(new Dsp008Bus.Backend(){
   public long open(int k){return ++handle[0];}public int command(long h,int k,int op,int a,int b){return 0;}
   public int renderMono(long h,int k,java.nio.ByteBuffer t,int f){throw new AssertionError("no render allowed");}
  });
  fake.prepare(1,mixed.tracks.get(1));fake.prepare(3,mixed.tracks.get(3));
  var field=Output.class.getDeclaredField("dsp");field.setAccessible(true);field.set(m,fake);
  m.readyForKeys=true;m.revisions.prepare(initialMixed,mixed.period,mixed.usedBars());
  Plan c=copy(mixed);c.replaceNotes(1,List.of(note(240,240,36,38)));m.publishScore(c);
  ok(m.liveScore.inbox.get().gates().size()==3&&m.mixAvailable(1),"first DSP drum chord actual admission with control-only test backend");
  c.replaceNotes(3,List.of(note(960,240,48,52)));var good=m.liveScore.inbox.get();bad(()->m.publishScore(c),"BASS303 polyphony quota kept");ok(m.liveScore.inbox.get()==good,"DSP refusal atomic");
  c.replaceNotes(3,List.of(note(960,240,48)));m.publishScore(c);ok(m.liveScore.inbox.get().gates().size()==4,"single DSP bass accepted");
  c.replaceNotes(2,List.of(note(960,240,0)));ok(c.tracks.get(2).notes.get(0).pitches().equals(List.of(0)),"logical PCM first note MIDI0 supported");
  good=m.liveScore.inbox.get();bad(()->m.publishScore(c),"unverified PCM not admitted to live output");ok(m.liveScore.inbox.get()==good,"PCM rejection atomic");fake.close();
  // Exact help examples executed by actual overlap contract.
  Note a=note(0,960,60,64,67),b=note(480,960,60);
  bad(()->Overlap.resolve(List.of(a),List.of(a,b),Overlap.Mode.BLOCK),"BLOCK example");
  var trim=Overlap.resolve(List.of(a),List.of(a,b),Overlap.Mode.TRIM);
  ok(trim.contains(note(0,480,60))&&trim.contains(b)&&trim.contains(note(0,960,64,67)),"TRIM example and original chord");
  var merge=Overlap.resolve(List.of(a),List.of(a,b),Overlap.Mode.MERGE);
  ok(merge.contains(note(0,1440,60))&&merge.contains(note(0,960,64,67)),"MERGE example, chord untouched");
  var replace=Overlap.resolve(List.of(a),List.of(a,b),Overlap.Mode.REPLACE);
  ok(replace.contains(b)&&replace.contains(note(0,960,64,67))&&replace.size()==2,"REPLACE example, chord untouched");
  ok(SmartHelp.example("overlap").contains("0–480")&&SmartHelp.parameter("Recortar","").contains("predeterminado"),"context help actual example");
  for(boolean light:new boolean[]{false,true})for(String preset:SmartTheme.PRESETS){
   SmartTheme theme=SmartTheme.preset(light,preset);var t=theme.noticeColors();
   ok(t.border()==theme.color("accent")&&t.text()==theme.color("text")&&t.surface()==theme.color("surface")&&(t.ripple()&0xffffff)==(theme.color("accent")&0xffffff)&&SmartTheme.contrast(t.text(),t.surface())>=4.5,"themed notice "+theme.name());
  }
  SmartTheme custom=SmartTheme.preset(false,"Cian").withColor("accent",0xffffd66b);
  ok(custom.noticeColors().border()==0xffffd66b&&(custom.noticeColors().ripple()&0xffffff)==0xffd66b,"custom accent reaches notice and ripple");
  System.out.println("TOTAL "+n+" host checks; no audio/ART");
 }
}
