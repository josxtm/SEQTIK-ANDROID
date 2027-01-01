package org.mwave.seqtik.soundlab;
import java.nio.file.*;
import java.util.*;
import org.json.*;
public final class TestPilot002 {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 interface T{void run()throws Exception;}
 static void reject(T t,String m)throws Exception{try{t.run();throw new AssertionError(m);}catch(IllegalArgumentException|java.io.IOException expected){ok(true,m);}}
 public static void main(String[] args)throws Exception{
  ok(FmxPilot.ID==6144&&FmxPilot.KEY==6&&FmxPilot.GATES==4&&Dsp008Catalog.ENGINES.size()==4,"historical SYNTH and stock identities");
  for(int kit=0;kit<5;kit++){int id=6400+kit;var e=Dsp008Catalog.get(id);var t=new Plan.Track("DRUM",id);
   ok(e.id()==id&&e.key()==7&&e.voices()==8&&e.params().size()==35&&t.params.length==35,"kit "+kit+" identity & controls");
   ok(t.params[0]==-180&&FmxManifest.values(id,false)[0]!=-180,"explicit QA override; original not changed");
   for(int i=0;i<35;i++)ok(e.params().get(i).valid(t.params[i])&&LiveParams.supports(25,i),"kit parameter "+kit+"/"+i);
   for(int k=0;k<8;k++)ok(Edit.drumPitch(t,k)==FmxManifest.MIDI[k]&&Edit.drumRow(t,FmxManifest.MIDI[k])==k,"eight exact MIDI routes "+k);
   ok(Edit.drumRow(t,60)==-1&&!FmxManifest.note(id,60)&&Dsp008Catalog.drum(id),"no aliases");
  }
  Plan p=new Plan();Plan.Track s=new Plan.Track("SYNTH",6144),d=new Plan.Track("DRUM",6400),f=new Plan.Track("Felucca",0);
  p.tracks.add(s);p.tracks.add(d);p.tracks.add(f);
  s.notes=List.of(new Plan.Note(0,480,100,List.of(48,55,60,67)));
  d.notes=List.of(new Plan.Note(0,6,127,Arrays.stream(FmxManifest.MIDI).boxed().toList()),new Plan.Note(12,6,95,List.of(36)));
  f.notes=List.of(new Plan.Note(0,480,90,List.of(72)));
  d.params[3]=-999;d.params[34]=777;
  p.automation=List.of(new Automation.Point(0,1,6400,34,777),new Automation.Point(120,1,6400,34,900),new Automation.Point(0,0,6144,10,18000));
  var edges=p.playbackTimeline();ok(p.dspCount()==2&&p.dspReserved(0)&&p.dspReserved(1)&&p.parts[2]>=0,"SYNTH + DRUM + Felucca on same clock");
  ok(edges.stream().filter(e->e.getLane()==1&&e.getVelocity()>0).count()==9,"all eight attacks plus subnative retrigger");
  String raw=p.save();var q=Plan.open(raw,Set.of(0));
  ok(q.save().equals(raw)&&q.tracks.get(1).params[3]==-999&&q.tracks.get(1).params[34]==777&&q.tracks.get(0).params.length==16,"E35 and sentinel collision preserved; E16 unchanged");
  Path root=Files.createTempDirectory("pilot002");var backup=new ProjectBackup(Set.of(Plan.DSP),Set.of(0,6144,6400),wav->{throw new AssertionError("WAV not allowed");});
  byte[] bytes=raw.getBytes(java.nio.charset.StandardCharsets.UTF_8);backup.validateProject(root,bytes);Path zip=root.resolve("control.zip");backup.export(root,bytes,"Pilot control","org.mwave.seqtik.studio.fmxpilot002",zip);
  ok(Arrays.equals(backup.inspect(zip).project(),bytes),"new project backup and recovery exact");
  var a=new Automation.Runner(q.automation,120,k->k.param()==34?777:18000);var rec=new ArrayList<Integer>();a.at(0,(k,v)->{if(k.param()==34)rec.add(v);});a.at(Automation.frame(120,120),(k,v)->{if(k.param()==34)rec.add(v);});a.at(0,(k,v)->{if(k.param()==34)rec.add(v);});ok(rec.equals(List.of(777,900,777)),"automation 35th parameter including loop restart");
  LiveParams livep=new LiveParams();ok(livep.offer(1,34,1000,6400)!=null&&livep.offer(2,2,99,0)!=null,"coalescing has distinct lane/parameter");
  var drain=new ArrayList<LiveParams.Change>();livep.drain(c->{drain.add(c);return true;},(c,o)->{});ok(drain.size()==2&&drain.get(0).param()==34,"no key collision");ok(livep.offer(1,35,0,6400)==null&&livep.offer(0,16,0,6144)==null,"range rejects");
  var dup=new Plan.Track("duplicate DRUM",6404);dup.notes=List.of(new Plan.Note(0,120,100,List.of(36)));p.tracks.add(dup);reject(p::playbackTimeline,"duplicate DRUM motor rejected");p.tracks.remove(3);
  d.notes=List.of(new Plan.Note(0,6,100,List.of(60)));reject(p::playbackTimeline,"foreign note rejected");d.notes=List.of(new Plan.Note(0,6,100,List.of(36)));
  reject(()->new Automation.Point(0,1,6400,35,0),"unknown parameter rejected");
  reject(()->Dsp008Catalog.validateTrack(6400,"",new int[16]),"DRUM truncated E16 rejected");
  reject(()->Dsp008Catalog.validateTrack(6400,"fake",d.params),"sample substitution rejected");
  var oldJson=new JSONObject(Files.readString(Path.of(args[0])));var t=oldJson.getJSONArray("tracks").getJSONObject(0);t.put("E",new JSONArray(Arrays.copyOf(new int[16],8))); // SYNTH explicit zeros not valid for all controls; use defaults
  JSONArray ar=new JSONArray();for(int i=0;i<8;i++)ar.put(Plan.Track.DEFAULT);t.put("E",ar);
  var old=Plan.open(oldJson.toString(),Set.of(0));ok(old.tracks.get(0).id==6144&&old.tracks.get(0).params.length==16,"legacy E8 read");
  var dBank=PadConfig.initial(q,16); // first synth track; exercise dedicated drum project
  Plan drumOnly=new Plan();drumOnly.tracks.add(d);var bank=PadConfig.initial(drumOnly,16);
  ok(bank.pads().stream().allMatch(k->FmxManifest.note(k.instrument(),k.pitch()))&&PadConfig.decode(PadConfig.encode(bank)).pads().equals(bank.pads()),"DRUM banks use eight valid notes, 16 controls");
  var ledger=new NoteOwnership(i->NoteOwnership.Kind.DSP008,i->8,i->true);var sent=new ArrayList<Sampler.Event>();Live.Sink sink=sent::add;
  var on1=ledger.admission(1,NoteOwnership.Source.SCORE,new Sampler.Event(0,1,0,1,36,100,1));var on2=ledger.admission(1,NoteOwnership.Source.CONTACT,new Sampler.Event(128,2,0,1,36,100,1));
  ok(ledger.onGroup(List.of(on1),sink)&&ledger.onGroup(List.of(on2),sink)&&sent.size()==2,"one-shot shared owner triggers again");
  ledger.off(on1.key(),0,1,128,sink);ok(sent.size()==2,"no premature release");ledger.off(on2.key(),0,1,256,sink);ok(sent.size()==3&&sent.get(2).velocity()==0,"last owner releases");
  FmxPilot.verifyOriginal(Files.readAllBytes(Path.of(args[1])),FmxPilot.SYNTH);FmxPilot.verifyOriginal(Files.readAllBytes(Path.of(args[2])),FmxPilot.DRUM);ok(true,"both original hashes and inner WASM");
  reject(()->FmxPilot.verifyOriginal(Files.readAllBytes(Path.of(args[1])),FmxPilot.DRUM),"cross FMX rejected");
  byte[] drumAot=Files.readAllBytes(Path.of(args[3])),synthAot=Files.readAllBytes(Path.of(args[4]));FmxPilot.verifyAot(drumAot,FmxPilot.DRUM);FmxPilot.verifyAot(synthAot,FmxPilot.SYNTH);ok(true,"both AOT pins");
  reject(()->FmxPilot.verifyAot(synthAot,FmxPilot.DRUM),"cross AOT rejected");drumAot[12]^=1;reject(()->FmxPilot.verifyAot(drumAot,FmxPilot.DRUM),"tampering rejected");
  ok(ParameterPanel.dsp(6400,FmxManifest.values(6400,true)).size()==35,"GUI parameter model lists 35");
  Plan expanded=Plan.open(raw,Set.of(0));while(expanded.tracks.size()<=CoreLimits.LEGACY_TRACKS)expanded.tracks.add(new Plan.Track("Empty "+expanded.tracks.size(),0));String packed=expanded.save();
  ok(new JSONObject(packed).getInt("version")==3&&Plan.open(packed,Set.of(0)).save().equals(packed),"packed E35 roundtrip");backup.validateProject(root,packed.getBytes(java.nio.charset.StandardCharsets.UTF_8));ok(true,"packed backup validates");
  d.notes=List.of(new Plan.Note(0,1,100,List.of(36)));reject(p::playbackTimeline,"below one DAW block rejected explicitly");
  // Neutral 24-second test project; no protected melody, no rendered audio.
  Plan demo=new Plan();Plan.Track ds=new Plan.Track("SYNTH FMX",6144),dd=new Plan.Track("DRUM FMX",6400),ff=new Plan.Track("Felucca",0);demo.tracks.addAll(List.of(ds,dd,ff));demo.bpm=120;demo.master=65;ds.volume=55;dd.volume=75;ff.volume=35;
  for(int bar=0;bar<12;bar++){int t0=bar*3840;for(int beat=0;beat<4;beat++){int bt=t0+beat*960;dd.notes.add(new Plan.Note(bt,120,100,List.of(36)));dd.notes.add(new Plan.Note(bt+480,120,78,List.of(42)));if(beat==1||beat==3)dd.notes.add(new Plan.Note(bt+240,120,92,List.of(38,39)));}dd.notes.add(new Plan.Note(t0+3360,120,90,List.of(46)));dd.notes.add(new Plan.Note(t0+3600,120,80,List.of(45,37,56)));ds.notes.add(new Plan.Note(t0,480,88,List.of(48)));ds.notes.add(new Plan.Note(t0+1920,480,82,List.of(55)));ff.notes.add(new Plan.Note(t0+960,360,70,List.of(72)));ff.notes.add(new Plan.Note(t0+2880,360,70,List.of(72)));}
  demo.automation=List.of(new Automation.Point(0,0,6144,10,18000),new Automation.Point(7680,0,6144,10,32000),new Automation.Point(0,1,6400,34,680),new Automation.Point(15360,1,6400,34,740));
  demo.playbackTimeline();ok(demo.usedBars()==12&&demo.dspCount()==2,"24s neutral demo on common transport");String music=demo.save();ok(Plan.open(music,Set.of(0)).save().equals(music),"demo reopens exact");Files.writeString(Path.of(args[5]),music);
  System.out.println("TOTAL "+n);
 }
}
