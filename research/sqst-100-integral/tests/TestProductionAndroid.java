package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.net.Uri;
import java.util.*;
import java.nio.file.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;
import static org.mwave.seqtik.soundlab.TestCompositionAndroidR13.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestProductionAndroid {
 @Test public void actualMenuMidiImportPreservesOutgoing()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.project.tracks.get(1).notes.add(new Plan.Note(120,240,90,List.of(60)));
   byte[] original=f.a.project.save().getBytes("UTF-8");
   var song=new MidiScore.Song(130,List.of(new MidiScore.Lane("Test",0,List.of(new Plan.Note(0,480,88,List.of(61))))));
   f.a.screen.menu();choose("Producción local");capture(dialog(),"f06-production-dark");f.a.production.reviewImport(MidiScore.read(MidiScore.write(song)));
   assertArrayEquals(original,f.a.project.save().getBytes("UTF-8"));assertTrue(dialog().accept.performClick());drain(f.a);
   assertEquals(130,f.a.project.bpm);assertEquals(1,f.a.project.tracks.size());assertEquals(List.of(61),f.a.track().notes.get(0).pitches());
   assertArrayEquals(original,store(f.a).scan().drafts().get(0).snapshot().project());
   assertTrue(f.a.projects.statusNow().contains("Modificado"));
   System.out.println("PASS MIDI import reviewed -> protected outgoing draft -> unsaved editable new project");
  }
 }
 @Test public void templatePrivateNoOverwriteAndLocalScheme()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.track().notes.add(new Plan.Note(0,480,88,List.of(61)));String before=f.a.project.save();
   Plan clone=Plan.open(before,f.a.sounds.keySet());for(var t:clone.tracks)t.notes.clear();
   f.a.saveTemplate(clone,"Plantilla prueba");assertEquals(before,f.a.project.save());Path p=f.a.getFilesDir().toPath().resolve("Plantilla prueba.seq");byte[] exact=Files.readAllBytes(p);
   f.a.saveTemplate(clone,"Plantilla prueba");assertArrayEquals(exact,Files.readAllBytes(p));clone.bpm=135;
   try{f.a.saveTemplate(clone,"Plantilla prueba");fail("overwrite");}catch(Exception good){}assertArrayEquals(exact,Files.readAllBytes(p));assertEquals(before,f.a.project.save());
   assertTrue(ProductionUi.localMidi(Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments%2Ftest.mid")));
   assertFalse(ProductionUi.localMidi(Uri.parse("content://com.google.android.apps.docs.storage/document/primary%3Atest.mid")));
   assertFalse(ProductionUi.localMidi(Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments%2F..%2Ftest.mid")));
   System.out.println("PASS private template readback/no overwrite/current model intact; remote and traversal denied");
  }
 }
 @Test public void candidateCatalogUiNoSelection()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.instrument();choose("Biblioteca / DOCK");assertEquals(39,dialog().choices.size());choose("SCINTILLA");assertEquals("SCINTILLA · Investigación",dialog().heading.getText().toString());assertNull(dialog().accept);
   System.out.println("PASS catalog research view read-only, no candidate instrument assignment");
  }
 }
}
