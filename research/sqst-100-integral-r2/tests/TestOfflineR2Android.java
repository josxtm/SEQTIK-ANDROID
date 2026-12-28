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
public class TestOfflineR2Android{
 @Test public void actualProductionGateAndMetadataNoAudio()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);String before=f.a.project.save();f.a.production.menu();var d=dialog();boolean found=false;
   for(var v:d.choices)if(v.getContentDescription().toString().startsWith("Exportar WAV local")){found=true;assertFalse(v.isEnabled());}
   assertTrue(found);assertNull(f.a.output);assertEquals(before,f.a.project.save());dialog().dismiss();
   // Only metadata, never a WAV payload. A foreign missing sample is rejected at project storage admission.
   Plan copy=Plan.open(before,f.a.sounds.keySet());copy.tracks.get(1).file="a".repeat(64);copy.tracks.get(1).trim=new SampleRange(1,10);
   String encoded=copy.save();assertEquals(new SampleRange(1,10),Plan.open(encoded,f.a.sounds.keySet()).tracks.get(1).trim);
   try{f.a.validateCandidatePlan(copy);fail("missing source");}catch(java.io.IOException expected){}
   assertEquals(before,f.a.project.save());System.out.println("PASS tablet gate, source trim metadata and missing source rejection, no audio");
  }
 }
}
