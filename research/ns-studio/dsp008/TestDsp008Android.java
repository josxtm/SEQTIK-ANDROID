// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestDsp008Android {
 static void select(String starts){var d=dialog();for(var v:d.choices)if(v.getContentDescription().toString().startsWith(starts)){assertTrue(v.performClick());return;}fail("Missing "+starts);}
 @Test public void actualSelectorAndPersistenceGate()throws Exception{
  try(Fixture f=new Fixture()){
   Studio a=f.a;String original=a.project.save();assertEquals(10,a.engines.size());assertEquals(62,a.sounds.size());
   a.lane=1;a.instrument();select("BASS303");
   assertEquals(Dsp008Catalog.BASS*256,a.track().id);assertTrue(a.track().file.isEmpty());assertNull(a.output);assertNull(a.audition);
   a.direct(1,5,1,true);assertEquals(1,a.track().params[5]);a.instrument();select("BASS303");assertEquals(1,a.track().params[5]);
   a.lane=2;a.instrument();select("SLOOP DRUM SYNTH");assertTrue(a.screen.roll.drum());a.direct(2,0,-384,true);assertEquals(-384,a.track().params[0]);
   a.lane=3;a.instrument();select("PROPHET INIT");a.direct(3,2,-24,true);
   a.lane=4;a.instrument();select("CZ-1 INIT");assertEquals(Dsp008Catalog.CZ*256,a.track().id);
   String edited=a.project.save();assertEquals(edited,Plan.open(edited,a.sounds.keySet()).save());
   a.saveInternal("DSP008 disposable",edited.getBytes(java.nio.charset.StandardCharsets.UTF_8));drain(a);
   assertArrayEquals(edited.getBytes(java.nio.charset.StandardCharsets.UTF_8),java.nio.file.Files.readAllBytes(a.getFilesDir().toPath().resolve("DSP008 disposable.seq")));
   assertNull(a.output);assertNull(a.audition);assertEquals(10,a.engines.size());assertEquals(62,a.sounds.size());assertEquals(original,Plan.open(original,a.sounds.keySet()).save());
   System.out.println("PASS existing instrument selector, four offline assignments, signed edits, repeat selection, project save and unchanged legacy catalog");
  }
 }
}
