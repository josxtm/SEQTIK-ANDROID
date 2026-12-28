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
public class TestClipR2Android {
 @Test public void actualMenuPersistClipsUndoAndStepMigration()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);var n=new Plan.Note(120,240,90,List.of(60));f.a.track().notes.add(n);
   String before=f.a.project.save();f.a.arranger.menu();choose("Capturar patrón");assertTrue(dialog().accept.performClick());choose("Añadir escena");choose("Intro");choose("Añadir escena");choose("Intro");choose("Guardar clips");assertTrue(dialog().accept.performClick());
   assertEquals(List.of(n),f.a.track().notes);assertTrue(f.a.project.arrangement.enabled);assertEquals(2,f.a.project.effectiveNotes().get(1).size());assertEquals(2,f.a.project.usedBars());
   String saved=f.a.project.save();f.a.validateCandidatePlan(f.a.project);assertEquals(saved,Plan.open(saved,f.a.sounds.keySet()).save());
   var edges=f.a.project.playbackTimeline();assertEquals(4,edges.stream().filter(e->e.getOwner()>0).count());dialog().dismiss();
   f.a.history(true);assertEquals(before,f.a.project.save());f.a.history(false);assertEquals(saved,f.a.project.save());
   f.a.arranger.menu();choose("Reproducir notas base");assertFalse(f.a.project.arrangement.enabled);assertEquals(List.of(n),f.a.project.effectiveNotes().get(1));
   System.out.println("PASS actual clip menu save, project backup validation, playback projection, Undo/Redo and bypass");
  }
 }
 @Test public void interpolationLegacyRoundTrip()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,480,88,List.of(60)));
   var a=new Automation.Point(0,1,f.a.track().id,Automation.VOL,20,true);var b=new Automation.Point(960,1,f.a.track().id,Automation.VOL,80);
   f.a.automationUi.commit(List.of(a,b));String saved=f.a.project.save();f.a.validateCandidatePlan(f.a.project);
   assertEquals(List.of(a,b),Plan.open(saved,f.a.sounds.keySet()).automation);
   f.a.history(true);assertTrue(f.a.project.automation.isEmpty());f.a.history(false);assertEquals(saved,f.a.project.save());
   System.out.println("PASS actual interpolation JSON backup validation, Undo/Redo");
  }
 }
}
