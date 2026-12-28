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
public class TestUniverseAndroid{
 @Test public void actualScoreRoundtripAndRejectedForeignPin()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);var n=new Plan.Note(120,240,90,List.of(60,64,67));f.a.track().notes.add(n);String before=f.a.project.save();
   byte[] score=UniverseScore.write(f.a.project);Plan p=UniverseScore.read(score,f.a.sounds.keySet());
   assertEquals(before,p.save());byte[] foreign=new String(score,"UTF-8").replace(Plan.DSP,"a".repeat(64)).getBytes("UTF-8");
   reject(()->UniverseScore.read(foreign,f.a.sounds.keySet()));
   byte[] fractional=new String(score,"UTF-8").replace("\"start\":\"120\"","\"start\":\"241/2\"").getBytes("UTF-8");
   reject(()->UniverseScore.read(fractional,f.a.sounds.keySet()));f.a.project.tracks.get(1).volume=80;reject(()->UniverseScore.write(f.a.project));
   System.out.println("PASS ScoreInput/Multi exact roundtrip and fail-closed pin/fraction/mix checks");
  }
 }
 @Test public void actualUniverseAndLiveControlsNoAudio()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,240,88,List.of(60)));String before=f.a.project.save();
   f.a.screen.menu();choose("Universe Connect");capture(dialog(),"f08-universe-dark");choose("Estado módulos");dialog().dismiss();
   f.a.universe.review(UniverseScore.read(UniverseScore.write(f.a.project),f.a.sounds.keySet()));
   assertEquals(before,f.a.project.save());dialog().dismiss();
   f.a.setLight(true);f.a.universe.live();capture(dialog(),"f08-performance-light");
   choose("Bucle");assertTrue(f.a.loop);choose("Bass · Mute");assertTrue(f.a.project.tracks.get(1).mute);assertTrue(f.a.undo.size()>0);
   assertNull(f.a.output);assertNull(f.a.audition);
   System.out.println("PASS actual Universe review and Live mute/loop using existing state, no audio");
  }
 }
}
