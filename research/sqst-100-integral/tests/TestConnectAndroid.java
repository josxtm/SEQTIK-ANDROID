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
public class TestConnectAndroid{
 @Test public void actualReadOnlyDiscoverAndLearnDraft()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);String before=f.a.project.save();f.a.screen.menu();choose("FM1 Connect");capture(dialog(),"f07-connect-dark");choose("MIDI Learn");assertTrue(dialog().accept.performClick());assertEquals(before,f.a.project.save());
   assertEquals("0:74:1:-1:2",f.a.getPreferences(0).getString("midi.learn.draft",""));assertNull(f.a.output);assertNull(f.a.audition);
   System.out.println("PASS real read-only Android discovery menu, local inactive draft, no port/audio");
  }
 }
}
