package org.mwave.seqtik.soundlab;

import android.content.res.AssetManager;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestCoreAndroidR11 {
 // Admit only the UI adapter in QA. Never schedule Output.play, render or load JNI.
 public static class ProbeStudio extends Studio { @Override boolean tablet(){return true;} }
 static class Fixture implements AutoCloseable{
  final org.robolectric.android.controller.ActivityController<ProbeStudio> c;
  final ProbeStudio a;final Bitmap bitmap=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
  Fixture()throws Exception{
   c=Robolectric.buildActivity(ProbeStudio.class);a=c.get();
   AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());c.setup();
   assertEquals(62,a.sounds.size());a.screen.layout(0,0,1920,1200);a.screen.roll.lane(1);a.screen.roll.open(Roll.KEYS);a.screen.roll.listen=true;a.screen.roll.insert=false;draw();
  }
  void draw(){a.screen.draw(new Canvas(bitmap));}
  Output session()throws Exception{
   Plan p=Plan.open(a.project.save(),a.sounds.keySet());Arrays.fill(p.parts,-1);p.parts[1]=0;
   Output o=new Output(a,p);o.readyForKeys=true;a.output=o;return o;
  }
  void touch(int action,float x,float y){MotionEvent e=MotionEvent.obtain(0,10,action,x*1.5f,y*1200/720,0);a.screen.onTouchEvent(e);e.recycle();}
  public void close(){android.app.Dialog d=ShadowDialog.getLatestDialog();if(d!=null&&d.isShowing())d.dismiss();a.output=null;c.pause().stop().destroy();bitmap.recycle();}
 }
 @Test public void actualKeyboardMotionEventReleaseBelongsToOriginalOutput()throws Exception{
  try(Fixture f=new Fixture()){
   Output old=f.session();List<Sampler.Event> a=new ArrayList<>(),b=new ArrayList<>();f.draw();
   f.touch(MotionEvent.ACTION_DOWN,55,580);old.live.pump(a::add);assertEquals(1,a.size());assertEquals(1,old.live.routes());
   int pitch=a.get(0).pitch();Output next=f.session();int tok=f.a.preview(List.of(pitch),96,true);assertTrue(tok>0);next.live.pump(b::add);
   f.touch(MotionEvent.ACTION_UP,55,580);
   for(int i=0;i<38;i++){old.live.pump(a::add);next.live.pump(b::add);}
   assertEquals(2,a.size());assertEquals(0,a.get(1).velocity());assertEquals(1,b.size());assertEquals(1,next.live.routes());
   f.a.up(tok);for(int i=0;i<38;i++)next.live.pump(b::add);assertEquals(2,b.size());
   System.out.println("PASS real MotionEvent -> Studio captured Output -> Live; stale release cannot affect next session");
  }
 }
 static View find(View v,String label){
  if(v instanceof TextView t&&label.contentEquals(t.getText()))return t;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),label);if(r!=null)return r;}
  return null;
 }
 @Test public void panicMenuAndAutosaveSnapshot()throws Exception{
  try(Fixture f=new Fixture()){
   var snapshot=f.a.autosaveSnapshot();byte[] before=snapshot.project();byte[] changed=snapshot.project();changed[0]^=1;assertArrayEquals(before,snapshot.project());assertEquals(Plan.sha(before),snapshot.sha256());
   Output o=f.session();List<Sampler.Event> events=new ArrayList<>();int tok=f.a.preview(List.of(60,64),80,true);assertTrue(tok>0);o.live.pump(events::add);assertEquals(2,events.size());
   f.a.screen.menu();SeqDialog d=(SeqDialog)ShadowDialog.getLatestDialog();View label=find(d.getWindow().getDecorView(),"Panic");assertNotNull(label);
   View button=label;while(button!=null&&!button.isClickable())button=button.getParent() instanceof View v?v:null;assertNotNull(button);assertTrue(button.performClick());
   assertTrue(o.stop);final int[] panic={0};Live.Sink s=new Live.Sink(){public void send(Sampler.Event e){events.add(e);}public void panic(){panic[0]++;}};
   try{o.live.checkPanic(s);fail("panic not latched");}catch(IllegalStateException expected){}
   assertEquals(1,panic[0]);assertEquals(0,o.live.routes());assertEquals(0,o.live.press(1,List.of(70),80,90));
   System.out.println("PASS actual Panic menu, owner latch, immutable Autosave snapshot without writing");
  }
 }
}
