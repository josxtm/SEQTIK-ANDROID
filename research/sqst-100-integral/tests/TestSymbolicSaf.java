package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectAndroidR10.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestSymbolicSaf{
 @Test public void actualLocalProviderStageRenameReadbackAndCollision()throws Exception{
  try(Fixture f=new Fixture()){
   f.a.project.tracks.get(0).volume=100;
   var saf=new ProjectBackupUi.Saf(f.a.getContentResolver(),TREE_A);
   byte[] midi=MidiScore.write(MidiScore.fromPlan(f.a.project)),score=UniverseScore.write(f.a.project);
   saf.publishMidi("Test local.mid",midi);assertArrayEquals(midi,ProjectBackup.read(saf.read("Test local.mid"),MidiScore.LIMIT));
   saf.publishScore("Test local.score.json",score);assertArrayEquals(score,ProjectBackup.read(saf.read("Test local.score.json"),UniverseScore.LIMIT));
   assertTrue(MidiScore.read(midi).lanes().size()>0);assertEquals(f.a.project.save(),UniverseScore.read(score,f.a.sounds.keySet()).save());
   int writes=f.p.writes;try{saf.publishMidi("Test local.mid",midi);fail("overwrite");}catch(java.io.IOException expected){}assertEquals(writes,f.p.writes);
   f.p.renameNext=true;try{saf.publishScore("Fail.score.json",score);fail("provider rename");}catch(Exception expected){}assertFalse(saf.contains("Fail.score.json"));assertArrayEquals(score,ProjectBackup.read(saf.read("Test local.score.json"),UniverseScore.LIMIT));
   System.out.println("PASS real Saf staging, local mock provider rename/readback, collision and unauthorized name failure");
  }
 }
}
