package org.mwave.seqtik.soundlab;
import android.app.*;
import android.content.res.AssetManager;
import android.os.*;
import android.view.View;
import java.io.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestProjectManagerAndroidR12 {
 static java.util.concurrent.ThreadPoolExecutor worker(Studio a)throws Exception{
  var f=ProjectManager.class.getDeclaredField("io");f.setAccessible(true);return (java.util.concurrent.ThreadPoolExecutor)f.get(a.projects);
 }
 static DraftStore store(Studio a)throws Exception{
  var f=ProjectManager.class.getDeclaredField("store");f.setAccessible(true);return (DraftStore)f.get(a.projects);
 }
 static void drain(Studio a)throws Exception{worker(a).submit(()->{}).get(15,TimeUnit.SECONDS);Shadows.shadowOf(Looper.getMainLooper()).idle();}
 static class Fixture implements AutoCloseable{
  final org.robolectric.android.controller.ActivityController<Studio> c;final Studio a;
  Fixture()throws Exception{
   c=Robolectric.buildActivity(Studio.class);a=c.get();AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new File("out/ui.zip").getAbsolutePath());c.setup();assertEquals(62,a.sounds.size());
   drain(a);
  }
  void change(int bpm){a.project.bpm=bpm;a.project.tracks.get(0).notes.add(new Plan.Note(120,240,64,List.of(60)));}
  public void close()throws Exception{Dialog d=ShadowDialog.getLatestDialog();if(d!=null&&d.isShowing())d.dismiss();c.pause();drain(a);c.stop().destroy();}
 }
 static SeqDialog dialog(){Dialog d=ShadowDialog.getLatestDialog();assertTrue(d instanceof SeqDialog);assertTrue(d.isShowing());return (SeqDialog)d;}
 static void choice(int i){assertTrue(dialog().choices.get(i).performClick());}
 @Test public void actualHandlerDebounceAndDirtyStateNoAudio()throws Exception{
  try(Fixture f=new Fixture()){
   assertTrue(f.a.projects.enabled());assertEquals(30000,f.a.projects.interval());
   f.change(132);
   // The actual Handler observes after one second; no draft before 30s.
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30));drain(f.a);
   assertTrue(f.a.projects.dirty());assertTrue(store(f.a).scan().drafts().isEmpty());
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));drain(f.a);
   var drafts=store(f.a).scan().drafts();assertEquals(1,drafts.size());
   assertEquals(f.a.autosaveSnapshot().sha256(),drafts.get(0).snapshot().sha256());
   assertTrue(f.a.projects.state().contains("borrador guardado"));
   long seq=drafts.get(0).sequence();Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(35));drain(f.a);
   assertEquals(seq,store(f.a).scan().drafts().get(0).sequence());
   assertEquals(0,Arrays.stream(f.a.getFilesDir().list()).filter(s->s.endsWith(".seq")).count());
   System.out.println("PASS actual Handler 30s dirty/debounce, no duplicate, no external/manual file");
  }
 }
 @Test public void switchCheckpointsAndRecoveryNeverOverwrites()throws Exception{
  try(Fixture f=new Fixture()){
   // Saved original is intentionally independent of the outgoing dirty project.
   Path original=f.a.getFilesDir().toPath().resolve("Original.seq");byte[] orig=f.a.project.save().getBytes();Files.write(original,orig);
   f.change(141);byte[] dirty=f.a.project.save().getBytes();f.a.newProject();
   assertEquals(141,f.a.project.bpm);drain(f.a);assertEquals(120,f.a.project.bpm);assertTrue(f.a.undo.isEmpty());
   var draft=store(f.a).scan().drafts().get(0);assertArrayEquals(dirty,draft.snapshot().project());
   f.a.projects.recover(draft,"Original");drain(f.a);drain(f.a);
   assertArrayEquals(orig,Files.readAllBytes(original));assertEquals(120,f.a.project.bpm);
   f.a.projects.recover(draft,"Recuperado");drain(f.a);drain(f.a);
   Path saved=f.a.getFilesDir().toPath().resolve("Recuperado.seq");assertArrayEquals(dirty,Files.readAllBytes(saved));assertEquals(141,f.a.project.bpm);assertFalse(f.a.projects.dirty());
   assertArrayEquals(orig,Files.readAllBytes(original));
   assertTrue(f.a.projects.recents().stream().anyMatch(x->x.file().equals("Recuperado.seq")));
   System.out.println("PASS outgoing dirty checkpoint before switch, explicit recovery, collision rejected, new file and recent");
  }
 }
 @Test public void manualSaveRecentsAndDisabledSwitch()throws Exception{
  try(Fixture f=new Fixture()){
   f.change(144);byte[] p=f.a.project.save().getBytes();
   f.a.saveInternal("Mi prueba",p);drain(f.a);assertFalse(f.a.projects.dirty());assertEquals("Guardado",f.a.projects.state());
   assertEquals("Mi prueba.seq",f.a.projects.recents().get(0).file());
   f.a.newProject();assertEquals(120,f.a.project.bpm);f.a.projects.recentMenu();choice(0);assertEquals(144,f.a.project.bpm);
   f.a.projects.configure(false,15000);f.a.project.bpm=155;f.a.newProject();assertEquals(155,f.a.project.bpm);
   assertEquals("Cambios sin guardar",dialog().heading.getText().toString());dialog().dismiss();assertEquals(155,f.a.project.bpm);
   assertEquals(15000,f.a.projects.interval());assertFalse(f.a.projects.enabled());assertEquals("Modificado · Autosave desactivado",f.a.projects.statusNow());
   System.out.println("PASS manual verified save, recent open, disabled autosave, explicit discard required");
  }
 }
 @Test public void switchRaceAndManualSaveRetiresDraft()throws Exception{
  try(Fixture f=new Fixture()){
   f.change(138);f.a.newProject();f.a.project.bpm=139;drain(f.a);
   assertEquals(139,f.a.project.bpm); // cannot replace newer edits by delayed switch
   assertTrue(f.a.projects.statusNow().contains("Modificado"));
   byte[] snapshot=f.a.project.save().getBytes();
   f.a.saveInternal("Conservado",snapshot);drain(f.a);drain(f.a);
   assertArrayEquals(snapshot,Files.readAllBytes(f.a.getFilesDir().toPath().resolve("Conservado.seq")));
   assertTrue(store(f.a).scan().drafts().isEmpty());assertFalse(f.a.projects.dirty());
   System.out.println("PASS concurrent edit prevents stale switch, confirmed manual save retires only its draft");
  }
 }
 @Test public void pauseCheckpointAndActivityReopenPreferences()throws Exception{
  var first=new Fixture();Studio a=first.a;
  a.projects.configure(true,15000);a.saveInternal("Antes",a.project.save().getBytes());drain(a);first.change(133);
  // R11 Output instance created, never run; snapshot must remain UI-only during logical PLAY.
  a.output=new Output(a,Plan.open(a.project.save(),a.sounds.keySet()));a.output.readyForKeys=true;
  assertNotNull(a.autosaveSnapshot());var ex=Executors.newSingleThreadExecutor();
  assertTrue(ex.submit(()->{try{a.autosaveSnapshot();return false;}catch(Exception expected){return true;}}).get());ex.shutdown();
  first.c.pause();drain(a);var drafts=store(a).scan().drafts();assertEquals(1,drafts.size());
  assertEquals(133,new org.json.JSONObject(new String(drafts.get(0).snapshot().project())).getInt("bpm"));
  a.output=null;first.c.stop().destroy();
  try(Fixture second=new Fixture()){
   assertEquals(15000,second.a.projects.interval());assertTrue(second.a.projects.recents().stream().anyMatch(r->r.file().equals("Antes.seq")));
   assertEquals(120,second.a.project.bpm); // no silent recovery
   assertFalse(store(second.a).scan().drafts().isEmpty());
   assertTrue(dialog().heading.getText().toString().contains("borradores"));
   dialog().dismiss();System.out.println("PASS pause checkpoint, UI-only snapshot, new Activity recovery offer, preferences preserved");
  }
 }
}
