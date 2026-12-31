package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
public final class TestLivePadR7 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 interface Checked{void run()throws Exception;}
 static void bad(Checked c,String label)throws Exception{try{c.run();}catch(IllegalArgumentException|java.io.IOException|org.json.JSONException expected){ok(true,label);return;}throw new AssertionError(label);}
 static List<Sampler.Event> notes(int... a){var l=new ArrayList<Sampler.Event>();for(int i=0;i<a.length;i+=5){int owner=a[i],lane=a[i+1],pitch=a[i+2],start=a[i+3],end=a[i+4];l.add(new Sampler.Event(start,owner,lane,lane+1,pitch,96,1));l.add(new Sampler.Event(end,owner,lane,lane+1,pitch,0,1));}l.sort(Comparator.comparingLong(Sampler.Event::frame).thenComparingInt(Sampler.Event::velocity));return l;}
 static final class Run {
  final LiveScore.Builder builder=new LiveScore.Builder();final Live live=new Live(i->NoteOwnership.Kind.PCM);final List<Sampler.Event> sent=new ArrayList<>();final Live.Sink sink=sent::add;TransportCycle cycle;
  Run(List<Sampler.Event> es){var r=builder.prepare(es,1024,1);cycle=new TransportCycle(r.events(),r.period());cycle.adoptInitial(r);}
  void step(boolean loop,boolean rewind){cycle.beginGroup(loop,rewind,ev->live.scoreBlock(ev,sink),()->live.releaseAll(sink));cycle.blockWritten();}
  void swap(List<Sampler.Event> es){cycle.replace(builder.prepare(es,1024,1),ev->live.scoreBlock(ev,sink));}
  long ons(){return sent.stream().filter(e->e.velocity()>0).count();}long offs(){return sent.stream().filter(e->e.velocity()==0).count();}
 }
 public static void main(String[] args)throws Exception{
  Run a=new Run(notes(1,0,60,0,768));a.step(false,false);ok(a.ons()==1&&a.live.routes()==1,"initial gate");
  a.swap(notes(99,0,60,0,896,2,0,62,256,512));ok(a.offs()==0&&a.live.routes()==1,"stable onset survives owner renumber and duration change");
  a.step(false,false);a.step(false,false);ok(a.ons()==2,"future attack inserted");
  a.swap(notes(1,0,60,0,896));ok(a.offs()==1&&a.live.routes()==1,"delete sounding note releases exactly once");
  a.swap(notes(3,0,60,0,896,4,0,64,0,512));a.step(false,false);a.step(false,false);ok(a.ons()==2,"past inserted note does not replay");
  a.swap(notes(3,0,60,0,256));ok(a.offs()==2&&a.live.routes()==0,"shortened active note releases at boundary");
  a.step(false,true);ok(a.ons()==3&&a.live.routes()==1,"seek/restart permits new generation");
  a.live.finish(a.sink);ok(a.live.routes()==0,"finish releases all routes");
  Run b=new Run(notes(1,0,60,0,256));b.step(true,false);
  b.swap(notes(2,0,62,256,384));ok(b.offs()==1,"moved active onset releases old voice");
  b.step(true,false);b.step(true,false);ok(b.ons()==2,"moved future onset dispatched");
  for(int i=0;i<6;i++)b.step(true,false);ok(b.offs()==2,"loop without dangling old gate");
  b.step(true,false);b.step(true,false);ok(b.ons()==3,"next loop new score only");
  Run c=new Run(notes(1,0,60,0,512,1,1,67,0,512));c.step(false,false);ok(c.ons()==2,"independent lanes even reused producer event ID");
  c.swap(notes(2,0,60,0,512,3,1,67,0,512));ok(c.offs()==0,"stable lane identity");
  c.swap(List.of());ok(c.offs()==2&&c.live.routes()==0,"empty revision releases all");
  Live shared=new Live();List<Sampler.Event> edges=new ArrayList<>();Live.Sink sink=edges::add;
  int p1=shared.press(0,List.of(60),96,5200),p2=shared.press(0,List.of(60),90,5200);shared.pump(sink);
  ok(p1!=p2&&edges.size()==1&&shared.references(0,60)==2,"two pointer gates shared physical note");
  shared.up(p1);for(int i=0;i<36;i++)shared.pump(sink);ok(shared.references(0,60)==1&&edges.size()==1,"one pointer release preserves other");
  shared.up(p2);shared.pump(sink);ok(shared.references(0,60)==0&&edges.size()==2,"last pointer release");
  shared.scoreBlock(notes(1,0,64,0,512).subList(0,1),sink);shared.previewBlock(notes(1,0,64,0,512).subList(0,1),sink);
  ok(shared.references(0,64)==2,"score/preview same pitch ownership independent");shared.endPreview(sink);ok(shared.references(0,64)==1,"preview cancellation preserves score");shared.finish(sink);ok(shared.routes()==0,"STOP all owners");
  Plan plan=Plan.initial();var bank=PadConfig.initial(plan,8);String raw=PadConfig.encode(bank);
  ok(PadConfig.decode(raw).equals(bank),"seqpad strict roundtrip");ok(bank.pads().stream().allMatch(p->p.matches(plan)),"real route references");
  for(int k=4;k<=16;k++)ok(PadConfig.decode(PadConfig.encode(PadConfig.initial(plan,k))).pads().size()==k,"count "+k);
  bad(()->PadConfig.decode(raw.replace("\"version\":1","\"version\":2")),"unknown version");
  bad(()->PadConfig.decode(raw.replace("\"version\":1","\"version\":1,\"version\":1")),"duplicate field");
  bad(()->PadConfig.decode(raw.replace("\"velocity\":96","\"velocity\":128")),"invalid velocity");
  bad(()->PadConfig.decode(raw.replace("\"quant\":240","\"quant\":42")),"invalid quantization");
  bad(()->PadConfig.decode(raw.replace("\"lane\":0","\"lane\":128")),"invalid lane");
  ok(PadConfig.decode(raw.replace("\"lane\":0","\"lane\":99")).pads().get(0).lane()==99,"new valid logical lane 99");
  ok(PadConfig.decode(raw.replace("\"pitch\":36","\"pitch\":0")).pads().get(0).pitch()==0,"MIDI zero config supported; native route separately guarded");
  plan.tracks.get(0).id=0;ok(!bank.pads().get(0).matches(plan),"instrument changes invalidate assignment");
  var note=PadConfig.recorded(495,301,240,96,60);ok(note.start()==480&&note.length()==240&&note.velocity()==96,"record quantization");
  var exact=PadConfig.recorded(495,301,0,110,61);ok(exact.start()==495&&exact.length()==301,"record no quantization");
  var wrap=PadConfig.capture(3600,480,240,96,60,3840,true);ok(wrap.size()==2&&wrap.get(0).start()==3600&&wrap.get(0).length()==240&&wrap.get(1).start()==0&&wrap.get(1).length()==240,"record split across one loop");
  shared=new Live();edges.clear();int gate=shared.press(0,List.of(60),96,5200);shared.pump(sink);shared.scoreBlock(notes(2,0,60,0,512).subList(0,1),sink);shared.restartScore(sink);ok(shared.references(0,60)==1&&shared.hasContact(gate),"loop score restart keeps held contact");shared.finish(sink);
  ok(BackupTransfer.safeFile("Pad banco.seqpad")&&!BackupTransfer.safeFile("../bad.seqpad"),"local pad filename policy");
  bad(()->PadConfig.recorded(Edit.END-10,100,0,96,60),"record out of range");
  var model=new Plan();var track=new Track("synth",0);track.notes.add(new Note(0,960,90,List.of(60,64,67)));model.tracks.add(track);
  var events=new ArrayList<Sampler.Event>();for(var e:model.playbackTimeline())if(e.getOwner()>0)events.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));
  var snapshot=new LiveScore.Builder().prepare(events,model.period,model.usedBars());ok(snapshot.gates().size()==3&&snapshot.events().size()==6,"real Score v2 timeline chord to immutable revision");
  ok(snapshot.events().stream().allMatch(x->x.frame()%128==0),"real block geometry");
  Output o=new Output(null,model); // actual publishing entry point, no audio
  o.readyForKeys=true;o.revisions.prepare(events,model.period,model.usedBars());
  var changed=Plan.open(model.save(),Set.of(0,1));changed.tracks.get(0).notes.add(new Note(960,960,90,List.of(62)));
  o.publishScore(changed);ok(o.liveScore.inbox.get().gates().size()==4,"actual Output admission");
  changed.tracks.get(0).notes.remove(1);o.publishScore(changed);ok(o.liveScore.inbox.get().gates().size()==3,"latest revision coalesces");
  var previous=o.liveScore.inbox.get();changed.tracks.get(0).id=1;
  bad(()->o.publishScore(changed),"instrument replacement rejected live");ok(o.liveScore.inbox.get()==previous,"rejected edit keeps prior revision");
  changed.tracks.get(0).id=0;changed.bpm=123;bad(()->o.publishScore(changed),"tempo replacement rejected live");changed.bpm=120;
  changed.tracks.get(0).notes.clear();o.publishScore(changed);ok(o.liveScore.inbox.get().events().isEmpty(),"empty publication admitted");
  o.pause=true;bad(()->o.publishScore(changed),"pause cannot publish");
  System.out.println("TOTAL "+n+" host checks, no render or audio");
 }
}
