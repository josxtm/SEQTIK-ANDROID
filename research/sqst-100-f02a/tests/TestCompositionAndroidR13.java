package org.mwave.seqtik.soundlab;
import android.app.Dialog;
import android.os.Looper;
import android.graphics.*;
import android.view.View;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestCompositionAndroidR13 {
 static void lane(Fixture f){f.a.screen.roll.lane(1);f.a.screen.roll.open(Roll.PIANO);f.a.screen.layout(0,0,1920,1200);}
 static Proposal pattern(Studio a,int start)throws Exception{return CompositionEngine.arp(new ArpRequest(a.compositionContext(start,start+960,17),List.of(60,64,67),ArpMode.UP,1,240,50),96);}
 static void reject(Studio.Action a)throws Exception{try{a.run();fail("expected rejection");}catch(IllegalArgumentException e){}}
 static void choose(String label){for(View v:dialog().choices){if(v.getContentDescription()!=null&&v.getContentDescription().toString().startsWith(label)){assertTrue(v.performClick());return;}}fail("missing "+label);}
 static void waitResult(String title)throws Exception{long end=System.nanoTime()+15_000_000_000L;while(System.nanoTime()<end){Shadows.shadowOf(Looper.getMainLooper()).idle();Dialog d=ShadowDialog.getLatestDialog();if(d instanceof SeqDialog x&&d.isShowing()&&x.heading.getText().toString().equals(title))return;Thread.sleep(10);}fail("result dialog not found");}
 static void capture(SeqDialog d,String name)throws Exception{
  View v=d.getWindow().getDecorView();int w=1920,h=1200;
  // Render the actual measured dialog on the full reference canvas, no fake UI.
  int dw=Math.min(w,Math.max(1,d.windowWidth()));v.measure(View.MeasureSpec.makeMeasureSpec(dw,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.AT_MOST));v.layout(0,0,v.getMeasuredWidth(),v.getMeasuredHeight());
  assertTrue(v.getHeight()>0&&v.getHeight()<=h);Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.save();d.s.screen.draw(c);c.restore();c.drawColor(0x94000000);c.translate((w-v.getWidth())/2f,(h-v.getHeight())/2f);v.draw(c);
  Files.createDirectories(java.nio.file.Path.of("evidence","captures"));try(var out=Files.newOutputStream(java.nio.file.Path.of("evidence","captures",name+".png"))){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}b.recycle();
 }
 @Test public void actualXChordMenuGenerateAndInsertUndo()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);String before=f.a.project.save();f.a.screen.menu();choose("XCHORD");
   assertEquals("XCHORD · Progresiones",dialog().heading.getText().toString());capture(dialog(),"xchord-dark");
   assertTrue(dialog().accept.performClick());waitResult("XCHORD · Propuesta");capture(dialog(),"xchord-proposal-dark");
   assertEquals(before,f.a.project.save());assertTrue(dialog().accept.performClick());
   assertEquals(4,f.a.track().notes.size());assertEquals(4,f.a.screen.roll.e.selected.size());assertEquals(Roll.PIANO,f.a.screen.roll.mode);
   int min=f.a.track().notes.stream().flatMap(n->n.pitches().stream()).min(Integer::compare).orElseThrow(),max=f.a.track().notes.stream().flatMap(n->n.pitches().stream()).max(Integer::compare).orElseThrow();
   assertTrue("inserted notes are revealed",min>=f.a.screen.roll.low&&max<f.a.screen.roll.low+f.a.screen.roll.rows);
   Bitmap piano=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);f.a.screen.draw(new Canvas(piano));
   try(var image=Files.newOutputStream(java.nio.file.Path.of("evidence","captures","inserted-piano.png"))){assertTrue(piano.compress(Bitmap.CompressFormat.PNG,100,image));}piano.recycle();
   assertEquals(1,f.a.undo.size());f.a.history(true);assertEquals(before,f.a.project.save());f.a.history(false);assertEquals(4,f.a.track().notes.size());
   System.out.println("PASS real XCHORD dialog -> bounded generation -> editable insertion -> atomic undo/redo");
  }
 }
 @Test public void actualPlayMenuModesAndInsertLight()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.setLight(true);String before=f.a.project.save();f.a.screen.menu();choose("PLAY · Arpegiador");capture(dialog(),"play-light");choose("Modo");choose("DOWN");choose("Rate");choose("1/8T");choose("Gate");choose("50%");
   assertTrue(dialog().accept.performClick());waitResult("PLAY · Propuesta");capture(dialog(),"play-proposal-light");
   assertEquals(before,f.a.project.save());assertTrue(dialog().accept.performClick());
   assertEquals(12,f.a.track().notes.size());assertEquals(List.of(67),f.a.track().notes.get(0).pitches());assertEquals(160,f.a.track().notes.get(0).length());
   assertEquals(1,f.a.undo.size());assertTrue(f.a.projects.statusNow().contains("Modificado"));
   System.out.println("PASS real PLAY controls DOWN/1/8T/50% and TIK960 insertion");
  }
 }
 @Test public void staleAndCollisionNoPartialChange()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);var stale=pattern(f.a,0);f.a.project.bpm=135;String changed=f.a.project.save();reject(()->f.a.insertComposition(stale));assertEquals(changed,f.a.project.save());assertTrue(f.a.undo.isEmpty());
   f.a.track().notes.add(new Plan.Note(0,240,80,List.of(60)));var overlap=pattern(f.a,0);String prev=f.a.project.save();reject(()->f.a.insertComposition(overlap));assertEquals(prev,f.a.project.save());assertTrue(f.a.undo.isEmpty());
   var p=pattern(f.a,1920);f.a.insertComposition(p);assertEquals(5,f.a.track().notes.size());assertEquals(1,f.a.undo.size());
   System.out.println("PASS stale and overlapping proposals rejected without history/partial edits");
  }
 }
 @Test public void isolatedPreviewUsesExistingTransportOwnershipWithoutAudio()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);f.a.project.tracks.get(2).notes.add(new Plan.Note(0,960,90,List.of(61)));var p=pattern(f.a,3840);String before=f.a.project.save();
   Plan model=f.a.compositionPreviewPlan(p);assertEquals(0,model.tracks.get(1).notes.get(0).start());assertTrue(model.tracks.get(2).notes.isEmpty());assertEquals(before,f.a.project.save());
   var edges=model.playbackTimeline();Output out=new Output(f.a,model); // NO owner execution, no JNI or AudioTrack
   var events=new ArrayList<Sampler.Event>();for(var e:edges)if(e.getOwner()>0)events.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));
   var sent=new ArrayList<Sampler.Event>();Live.Sink sink=sent::add;TransportCycle cycle=new TransportCycle(events,model.period);out.core.internalStart();
   for(int i=0;i<1000&&cycle.beginGroup(false,false,es->out.live.scoreBlock(es,sink),()->out.core.internalRestart(sink));i++)cycle.blockWritten();
   out.core.internalStop(sink);assertEquals(4,sent.stream().filter(e->e.velocity()>0).count());assertEquals(4,sent.stream().filter(e->e.velocity()==0).count());assertEquals(0,out.live.routes());
   // Cancel is the existing audition/STOP boundary, without running audio.
   f.a.audition=out;f.a.quiet();assertTrue(out.stop);assertNull(f.a.audition);
   reject(()->f.a.previewComposition(p));assertEquals(before,f.a.project.save());
   System.out.println("PASS isolated preview score, real TransportCycle/Note Ownership route/off and cancellation; tablet audio not executed");
  }
 }
 @Test public void cancelDialogNoGenerationOrProjectMutation()throws Exception{
  try(Fixture f=new Fixture()){
   lane(f);String before=f.a.project.save();f.a.composition.chords();assertTrue(dialog().accept.performClick());f.a.composition.cancelSearch();
   Shadows.shadowOf(Looper.getMainLooper()).idle();assertEquals(before,f.a.project.save());assertTrue(f.a.undo.isEmpty());
   System.out.println("PASS cancellation does not mutate project");
  }
 }
}
