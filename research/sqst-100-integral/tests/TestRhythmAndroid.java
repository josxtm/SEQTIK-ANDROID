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
public class TestRhythmAndroid {
 @Test public void actualMenuSwingSelectionUndo()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.addAll(List.of(new Plan.Note(0,120,90,List.of(60)),new Plan.Note(240,120,90,List.of(62))));
   f.a.screen.roll.e.selectAll();String before=f.a.project.save();f.a.screen.menu();choose("Ritmo / Generative");choose("Swing");
   assertEquals("SWING",dialog().heading.getText().toString());capture(dialog(),"f02b-swing-dark");
   assertTrue(dialog().accept.performClick());assertEquals(before,f.a.project.save());assertTrue(dialog().accept.performClick());
   assertEquals(288,f.a.track().notes.get(1).start());assertEquals(120,f.a.track().notes.get(1).length());assertEquals(1,f.a.undo.size());f.a.history(true);assertEquals(before,f.a.project.save());
   System.out.println("PASS SWING actual menu, selection review, atomic edit, undo");
  }
 }
 @Test public void humanizerStaleAndGenerative()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(240,120,90,List.of(60)));f.a.screen.roll.e.selectAll();
   var draft=f.a.rhythm.draft(true);f.a.project.bpm=132;String before=f.a.project.save();reject(()->f.a.rhythm.apply(draft));assertEquals(before,f.a.project.save());
   f.a.screen.roll.cursor=3840;f.a.setLight(true);f.a.rhythm.generative();capture(dialog(),"f02b-generative-light");assertTrue(dialog().accept.performClick());assertEquals(before,f.a.project.save());
   assertTrue(dialog().accept.performClick());assertTrue(f.a.track().notes.size()>1);assertEquals(1,f.a.undo.size());f.a.history(true);assertEquals(before,f.a.project.save());
   System.out.println("PASS stale selection rejection, Generative preview/insert/undo");
  }
 }
}
