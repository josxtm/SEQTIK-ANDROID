package org.mwave.seqtik.soundlab;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
public class TestCoreExpansion {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+m);n++;}
 static Plan.Note note(int tick,int len,int pitch){return new Plan.Note(tick,len,90,List.of(pitch));}
 static Plan plan(int lanes){Plan p=new Plan();for(int i=0;i<lanes;i++)p.tracks.add(new Plan.Track("Pista "+(i+1),0));return p;}
 static List<String> edges(List<Edge7> a){return a.stream().filter(x->x.getOwner()>0&&x.getLane()==0).map(e->e.getFrame()+":"+e.getNote()+":"+e.getVelocity()).toList();}
 static void reject(Runnable action,String m){boolean rejected=false;try{action.run();}catch(IllegalArgumentException ex){rejected=true;}ok(rejected,m);}
 static void exact()throws Exception{
  Plan old=plan(1);old.bpm=126;old.tracks.get(0).notes.addAll(List.of(note(0,240,60),note(240,360,60),note(1200,480,63),note(122000,500,65)));
  var expected=edges(old.timeline());long period=old.period;String legacy=old.save();
  ok(legacy.contains("\"version\":2")&&Plan.open(legacy,Set.of(0)).save().equals(legacy),"v2 exact round trip");
  for(int bpm:new int[]{30,31,96,120,126,137,299,300}){
    old.bpm=bpm;var reference=edges(old.timeline());long p=old.period;
    Plan extended=plan(17);extended.bpm=bpm;extended.tracks.get(0).notes=new ArrayList<>(old.tracks.get(0).notes);
    ok(edges(extended.timeline()).equals(reference)&&extended.period==p,"TIK/128 diferencial contra ScoreInput "+bpm+" BPM");
  }
  Plan longOne=plan(128);longOne.tracks.get(127).notes.add(note(167*3840,960,60));
  var a=longOne.timeline();ok(a.stream().anyMatch(e->e.getLane()==127&&e.getVelocity()>0&&e.getChannel()==128),"ruta interna 128 sin alias MIDI");
  ok(longOne.usedBars()==168&&longOne.parts[127]==0,"168 compases y parte física en pista 128");
  var events=a.stream().filter(e->e.getOwner()>0).map(e->new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1)).toList();
  LiveScore.Builder builder=new LiveScore.Builder();var prepared=builder.prepare(events,longOne.period,168);ok(prepared.gates().size()==1,"gate índice alto sin colisión");
  Live live=new Live(i->NoteOwnership.Kind.NATIVE);int[] sent={0};Live.Sink sink=e->sent[0]++;
  live.scoreBlock(List.of(events.get(0)),sink);live.scoreBlock(List.of(events.get(1)),sink);ok(sent[0]==2&&live.routes()==0,"ownership pista 128 ON/OFF");
  var viewport=new Viewport(100);viewport.start(167*3840);ok(viewport.start()==167*3840,"navegación más allá de 32 compases");viewport.percent(Viewport.MIN_PERCENT);ok(viewport.span()==CoreLimits.END,"vista 2048 compases");viewport.percent(25);ok(viewport.span()==32*3840,"25% histórico sigue 32 compases");
 }
 static void longTransport() {
  Plan p=plan(12);p.bpm=126;
  for(int i=0;i<12;i++){var t=p.tracks.get(i);if(i>=4&&i<8)t.id=Dsp008Catalog.ENGINES.get(i-4).id();for(int bar=0;bar<168;bar++)t.notes.add(note(bar*3840,240,60+i));}
  reject(()->p.playbackTimeline(),"12 rutas activas exceden stock; rechazo sin silenciar");
  for(int i=8;i<12;i++)p.tracks.get(i).mute=true; // explicit test fixture, never automatic in actual program
  var edges=p.playbackTimeline().stream().filter(e->e.getOwner()>0).map(e->new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1f)).toList();
  ok(p.usedBars()==168&&edges.size()==168*8*2&&p.period/44100.0>300,"12 lógicas, 8 audibles por selección explícita; periodo >5 min");
  var snap=new LiveScore.Builder().prepare(edges,p.period,p.usedBars());var cycle=new TransportCycle(snap.events(),snap.period());cycle.adoptInitial(snap);
  var live=new Live(i->p.dspReserved(i)?NoteOwnership.Kind.DSP008:NoteOwnership.Kind.NATIVE,i->Dsp008Catalog.candidate(p.tracks.get(i).id)?Dsp008Catalog.get(p.tracks.get(i).id).voices():8);
  int[] on={0},off={0};Live.Sink sink=e->{if(e.velocity()>0)on[0]++;else off[0]++;};long begin=System.nanoTime();long blocks=0;
  while(cycle.beginGroup(false,false,g->live.scoreBlock(g,sink),()->live.restartScore(sink))){cycle.blockWritten();blocks++;}
  ok(on[0]==168*8&&off[0]==on[0]&&live.routes()==0&&!live.faulted(),"recorrido owner completo, ON/OFF balanceados (sin DSP ni audio)");
  System.out.printf(Locale.ROOT,"METRIC transport %.3f s musical, %d bloques, %.3f ms host%n",p.period/44100.0,blocks,(System.nanoTime()-begin)/1e6);
  int[] loop={0};var looped=new TransportCycle(snap.events(),snap.period());looped.adoptInitial(snap);
  while(looped.written<snap.period()+128){looped.beginGroup(true,false,g->{for(var e:g)if(e.velocity()>0)loop[0]++;},()->{});looped.blockWritten();}
  ok(loop[0]==168*8+8,"reinicio LOOP en frontera de 168 compases");
 }
 static void packed()throws Exception{
  Plan p=plan(128);long start=System.nanoTime();int total=0;
  for(int lane=0;lane<128;lane++){int count=7812+(lane<64?1:0);for(int i=0;i<count;i++)p.tracks.get(lane).notes.add(note(i*960,120,60));total+=count;}
  // force exactly last bar without changing total
  p.tracks.get(127).notes.set(p.tracks.get(127).notes.size()-1,note(CoreLimits.END-120,120,60));
  ok(total==CoreLimits.PITCHES&&p.usedBars()==2048,"128 pistas / 2048 compases / 1.000.000 alturas");
  for(var t:p.tracks)Edit.validate(t.notes);
  String s=p.save();byte[] bytes=s.getBytes(StandardCharsets.UTF_8);ok(s.contains("\"version\":3")&&bytes.length<=CoreLimits.PROJECT_BYTES,"v3 chunks acotados");
  var q=Plan.open(s,Set.of(0));int count=q.tracks.stream().mapToInt(t->t.notes.size()).sum();ok(count==total&&q.tracks.size()==128&&q.usedBars()==2048&&q.tracks.get(127).notes.equals(p.tracks.get(127).notes),"reapertura millón de notas sin pérdida");
  ok(q.save().equals(s),"re-serialización exacta v3");
  Path root=Files.createTempDirectory("seq-core-no-audio");var backup=new ProjectBackup(Set.of(Plan.DSP),Set.of(0),b->{throw new AssertionError("no WAV");});
  backup.validateProject(root,bytes);Path zip=root.resolve("control.zip");backup.export(root,bytes,"Control 1M","org.mwave.seqtik.studio.coreqa1",zip);
  var verified=backup.inspect(zip);ok(Arrays.equals(verified.project(),bytes),"ZIP v3 SHA/lectura real");
  Path restored=backup.restore(root,verified,"Restaurado",ProjectBackup.NO_FAULT);ok(Arrays.equals(Files.readAllBytes(restored),bytes),"restauración original byte exacta");
  var w=new NoteWindow();var lane=q.tracks.get(0).notes;ok(w.exact(lane,960,1080).equals(List.of(1)),"índice ventana puntual");
  ok(w.draw(lane,0,CoreLimits.END).size()<=NoteWindow.DRAW_LIMIT+128,"overview cota dibujo");
  System.out.printf(Locale.ROOT,"METRIC 1M size %d B, ZIP %d B, elapsed %.3f s%n",bytes.length,Files.size(zip),(System.nanoTime()-start)/1e9);
  try(var stream=Files.walk(root)){for(Path f:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);}
  reject(()->PackedNotes.unpack(List.of("AAA="),false,100),"truncado v3 rechazado");
  reject(()->PackedNotes.pack(List.of(note(CoreLimits.END-1,2,60)),false),"límite temporal v3");
  reject(()->PackedNotes.pack(List.of(new Plan.Note(0,1,90,List.of(60,60))),false),"pitch duplicado");
 }
 static void patterns() {
  List<Arranger.Pattern> patterns=new ArrayList<>();for(int i=0;i<1024;i++)patterns.add(new Arranger.Pattern("Patrón "+i,3840,List.of(List.of(note(0,120,60)))));
  List<Arranger.Scene> scenes=new ArrayList<>();for(int i=0;i<512;i++)scenes.add(new Arranger.Scene(patterns.get(i),1));
  var c=ClipArrangement.create(1,true,patterns,scenes);ok(c.patterns.size()==1024&&c.scenes.size()==512&&c.project().bars()==512,"1024 patrones / 512 escenas");
  try{var d=ClipArrangement.decode(BackupJson.parse(c.encode().getBytes(StandardCharsets.UTF_8)),1);ok(d.patterns.equals(c.patterns)&&d.scenes.equals(c.scenes),"clips v2 round trip");}catch(Exception e){throw new AssertionError(e);}
  var repeats=Arranger.flatten(1,List.of(new Arranger.Scene(patterns.get(0),256)));ok(repeats.bars()==256&&repeats.notes().get(0).size()==256,"256 repeticiones exactas");
 }
 public static void main(String[] args)throws Exception{exact();longTransport();patterns();packed();System.out.println("TOTAL "+n);}
}
