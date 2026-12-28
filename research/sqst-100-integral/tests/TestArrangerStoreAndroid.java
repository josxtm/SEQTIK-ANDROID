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
public class TestArrangerStoreAndroid{
 @Test public void actualPersistentBankAndRevisionIsolation()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,240,90,List.of(60)));
   f.a.arranger.menu();choose("Capturar patrón");assertTrue(dialog().accept.performClick());choose("Añadir escena");choose("Intro");
   String revision=f.a.autosaveSnapshot().sha256();var store=f.a.getPreferences(0);
   var saved=ArrangerStore.load(store,revision,f.a.project.tracks.size());assertEquals(1,saved.patterns().size());assertEquals(1,saved.scenes().size());
   dialog().dismiss();var reopened=new ArrangerUi(f.a);reopened.menu();assertEquals(saved.patterns(),reopened.patterns);assertEquals(saved.scenes(),reopened.scenes);
   dialog().dismiss();f.a.project.bpm=135;reopened.menu();assertTrue(reopened.patterns.isEmpty());assertEquals(1,ArrangerStore.load(store,revision,f.a.project.tracks.size()).patterns().size());
   var raw=store.getString(ArrangerStore.key(revision),"");
   reject(()->ArrangerStore.decode(revision,raw.substring(0,raw.length()-1)+"!",f.a.project.tracks.size()));
   System.out.println("PASS persisted scene draft reloaded, revision isolation, SHA rejection");
  }
 }
}
