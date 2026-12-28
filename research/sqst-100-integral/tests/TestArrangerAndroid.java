package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;
import static org.mwave.seqtik.soundlab.TestCompositionAndroidR13.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestArrangerAndroid {
 @Test public void actualArrangerReviewAndUndo()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,240,90,List.of(60)));String before=f.a.project.save();
   f.a.screen.menu();choose("Song Arranger");choose("Capturar patrón");assertTrue(dialog().accept.performClick());choose("Añadir escena");choose("Intro");
   choose("Añadir escena");choose("Intro");capture(dialog(),"f03-arranger-dark");assertTrue(dialog().accept.performClick());assertEquals(before,f.a.project.save());assertTrue(dialog().accept.performClick());
   assertEquals(2,f.a.track().notes.size());assertEquals(3840,f.a.track().notes.get(1).start());assertEquals(1,f.a.undo.size());f.a.history(true);assertEquals(before,f.a.project.save());
   System.out.println("PASS arranger actual menu capture/repeat/review/undo");
  }
 }
 @Test public void automationRoundTripBackupAndUi()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,1920,90,List.of(60)));String before=f.a.project.save();f.a.setLight(true);
   f.a.screen.menu();choose("Automatización");choose("Nuevo punto");f.a.automationUi.tick=960;f.a.automationUi.value=50;
   assertTrue(dialog().accept.performClick());capture(dialog(),"f03-automation-light");assertEquals(1,f.a.project.automation.size());
   String saved=f.a.project.save();assertEquals(saved,Plan.open(saved,f.a.sounds.keySet()).save());
   f.a.validateCandidatePlan(f.a.project);
   var p=f.a.project.automation.get(0);assertEquals(960,p.tick());assertEquals(50,p.value());assertEquals(100,f.a.track().volume);
   f.a.history(true);assertEquals(before,f.a.project.save());f.a.history(false);assertEquals(saved,f.a.project.save());
   System.out.println("PASS automation UI point, .seq exact roundtrip/backup validation, undo/redo");
  }
 }
 @Test public void actualTransportAutomationBeforeNotesAndReset()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,960,90,List.of(60)));
   var p=f.a.project;p.automation=List.of(new Automation.Point(0,1,f.a.track().id,Automation.VOL,70),new Automation.Point(480,1,f.a.track().id,Automation.PAN,-12));
   var r=new Automation.Runner(p.automation,120,k->k.param()==Automation.VOL?100:0);
   List<String> log=new ArrayList<>();var ev=List.of(new Sampler.Event(0,1,1,2,60,90,1),new Sampler.Event(128,1,1,2,60,0,1));
   var cycle=new TransportCycle(ev,256);for(int i=0;i<3;i++){cycle.beginGroup(true,false,group->log.add("note:"+group.get(0).velocity()),()->log.add("release"),frame->r.at(frame,(k,v)->log.add("auto:"+k.param()+":"+v)));cycle.blockWritten();}
   assertEquals(List.of("auto:-2:0","auto:-1:70","note:90","note:0","release","note:90"),log);
   assertEquals(100,f.a.track().volume);
   var bad=new Automation.Point(0,1,0,Automation.VOL,90);reject(()->Automation.validate(List.of(bad),p.tracks)); // actual lane 1 preset id2
   System.out.println("PASS TransportCycle callback before note dispatch, loop, no project mutation, wrong instrument rejection");
  }
 }
}
