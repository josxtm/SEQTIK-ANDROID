package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;
import static org.mwave.seqtik.soundlab.TestCompositionAndroidR13.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestConnectR2Android{
 @Test public void actualLocalLearnNoDeviceOrAudio()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);String before=f.a.project.save();f.a.screen.menu();choose("FM1 Connect");choose("MIDI Learn");assertTrue(dialog().accept.performClick());assertEquals(before,f.a.project.save());
   f.a.connect.menu();choose("Activar prueba local");assertTrue(f.a.connect.localActive());capture(dialog(),"r2-connect-local-dark");
   f.a.connect.applyTestCc(0);assertEquals(0,f.a.track().volume);assertNull(f.a.output);assertNull(f.a.audition);
   f.a.history(true);assertEquals(before,f.a.project.save());
   try{f.a.connect.applyTestCc(127);fail("obsolete context");}catch(IllegalArgumentException expected){}
   assertFalse(f.a.connect.localActive());assertEquals(before,f.a.project.save());System.out.println("PASS real menus, injected CC changes project, Undo, stale binding rejected; no port or audio");
  }
 }
}
