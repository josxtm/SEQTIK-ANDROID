package org.mwave.seqtik.soundlab;
import java.util.*;
import java.nio.file.*;
public class TestFmxPilot {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static void reject(Runnable r,String m){try{r.run();throw new AssertionError(m);}catch(IllegalArgumentException ex){ok(true,m);}}
 public static void main(String[] args)throws Exception{
  var e=Dsp008Catalog.get(FmxPilot.ID);ok(e!=null&&e.params().size()==16&&e.voices()==4,"pilot ID and logical gates");
  ok(Dsp008Catalog.ENGINES.size()==4&&Dsp008Catalog.ids(Set.of(0)).contains(FmxPilot.ID),"legacy diagnostic catalog unchanged");
  for(int i=0;i<16;i++){var p=e.params().get(i);ok(p.valid(p.def())&&!p.valid(p.min()-1)&&!p.valid(p.max()+1)&&LiveParams.supports(FmxPilot.ENGINE,i),"parameter bounds "+i);}
  Plan p=new Plan();Plan.Track f=new Plan.Track("FMX",FmxPilot.ID),s=new Plan.Track("Felucca",0);p.tracks.add(f);p.tracks.add(s);
  f.notes.add(new Plan.Note(0,480,88,List.of(48,55)));f.notes.add(new Plan.Note(960,480,100,List.of(53)));s.notes.add(new Plan.Note(0,960,90,List.of(60)));
  f.params[10]=18000;f.volume=65;f.pan=-20;
  p.automation=List.of(new Automation.Point(0,0,FmxPilot.ID,10,18000),new Automation.Point(960,0,FmxPilot.ID,10,32000));
  var edges=p.playbackTimeline();ok(p.dspReserved(0)&&p.parts[1]==0&&p.dspCount()==1,"same score clock with Felucca");
  ok(edges.stream().filter(x->x.getOwner()>0).count()==8,"all note edges");
  String raw=p.save();var q=Plan.open(raw,Set.of(0));ok(q.save().equals(raw)&&q.tracks.get(0).params[10]==18000,"exact reopen including FMX IDs/params/automation");
  Path root=Files.createTempDirectory("fmx-project");var backup=new ProjectBackup(Set.of(Plan.DSP),Set.of(0),wav->{throw new AssertionError("WAV not allowed");});
  byte[] bytes=raw.getBytes(java.nio.charset.StandardCharsets.UTF_8);backup.validateProject(root,bytes);
  Path zip=root.resolve("control.zip");backup.export(root,bytes,"FMX control","org.mwave.seqtik.studio.fmxpilot001",zip);
  ok(Arrays.equals(backup.inspect(zip).project(),bytes),"protected backup roundtrip no WAV");
  var r=new Automation.Runner(q.automation,120,k->18000);var values=new ArrayList<Integer>();r.at(0,(k,v)->values.add(v));r.at(Automation.frame(960,120),(k,v)->values.add(v));ok(values.equals(List.of(18000,32000)),"automation same clock");
  var duplicate=new Plan.Track("Other FMX",FmxPilot.ID);duplicate.notes.add(new Plan.Note(0,960,90,List.of(65)));p.tracks.add(duplicate);reject(p::playbackTimeline,"second context refused");p.tracks.remove(2);
  f.notes=List.of(new Plan.Note(0,2,80,List.of(48)));reject(p::playbackTimeline,"sub-block note rejected explicitly");
  f.notes=List.of(new Plan.Note(0,480,80,List.of(48,50,53,55,57)));reject(p::playbackTimeline,"five gates refused");
  f.notes=List.of(new Plan.Note(0,480,80,List.of(48,50,53,55)));p.playbackTimeline();ok(p.dspReserved(0),"four gates logically admitted");
  reject(()->Dsp008Catalog.validateTrack(FmxPilot.ID,"fake",f.params),"no sample substitution");
  var live=new NoteOwnership(i->NoteOwnership.Kind.DSP008,i->FmxPilot.GATES);ArrayList<Sampler.Event> sent=new ArrayList<>();Live.Sink sink=sent::add;
  var a=live.admission(1,NoteOwnership.Source.SCORE,new Sampler.Event(0,1,0,1,48,100,1));
  var b=live.admission(1,NoteOwnership.Source.CONTACT,new Sampler.Event(0,2,0,1,48,100,1));
  ok(live.onGroup(List.of(a,b),sink)&&sent.size()==1,"same pitch ownership shared");
  live.off(a.key(),0,1,0,sink);ok(sent.size()==1,"no early release");live.off(b.key(),0,1,0,sink);ok(sent.size()==2&&sent.get(1).velocity()==0,"last owner releases");
  Path pin=root.resolve("invalid");Files.write(pin,new byte[64276]);try{FmxPilot.pinned(pin,64276,FmxPilot.AOT);throw new AssertionError("bad pin");}catch(IllegalArgumentException expected){ok(true,"AOT wrong hash rejected");}
  FmxPilot.atomic(root.resolve("receipt"),new byte[]{1,2,3});ok(Arrays.equals(Files.readAllBytes(root.resolve("receipt")),new byte[]{1,2,3}),"transactional local receipt");
  Files.writeString(Path.of(args[0]),raw);
  System.out.println("TOTAL "+n);
 }
}
