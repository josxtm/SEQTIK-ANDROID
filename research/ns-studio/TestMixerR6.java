package org.mwave.seqtik.soundlab;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import android.content.res.AssetManager;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.util.Arrays;
import java.time.Duration;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestMixerR6 {
    static final class Fixture implements AutoCloseable{
        final org.robolectric.android.controller.ActivityController<Studio> controller;
        final Studio a;final Desk d;final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        long next=1000,down;
        Fixture()throws Exception{
            controller=Robolectric.buildActivity(Studio.class);a=controller.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            controller.setup();d=a.screen;d.layout(0,0,1920,1200);d.roll.open(Roll.MIXER);draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void event(int action,float x,float y){
            if(action==MotionEvent.ACTION_DOWN)down=next;
            MotionEvent e=MotionEvent.obtain(down,next,action,x*1.5f,y*1200/720,0);
            d.onTouchEvent(e);e.recycle();next+=20;
        }
        void tap(float x,float y){event(0,x,y);event(1,x,y);draw();}
        void drag(float x,float y,float nx,float ny){event(0,x,y);event(2,nx,ny);event(1,nx,ny);draw();}
        void waitTap(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getDoubleTapTimeout()+20));next+=ViewConfiguration.getDoubleTapTimeout()+20;draw();}
        void shot(String name)throws Exception{
            draw();
            java.io.File f=new java.io.File("evidence/gui-r6/"+name+".png");f.getParentFile().mkdirs();
            try(var out=new java.io.FileOutputStream(f)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
        }
        void dialogShot(String name)throws Exception{
            SeqDialog box=dialog();
            var w=box.getWindow();assertNotNull(w);View decor=w.getDecorView();int width=1180;
            decor.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.AT_MOST));
            int height=decor.getMeasuredHeight();assertTrue(height>100&&height<=1080);decor.layout(0,0,width,height);
            draw();Canvas c=new Canvas(image);c.drawColor(Color.argb(Math.round(w.getAttributes().dimAmount*255),0,0,0));
            c.save();c.translate((1920-width)/2f,(1200-height)/2f);decor.draw(c);c.restore();
            java.io.File f=new java.io.File("evidence/gui-r6/"+name+".png");f.getParentFile().mkdirs();
            try(var out=new java.io.FileOutputStream(f)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
            box.dismiss();
        }
        @Override public void close(){
            var dialog=ShadowDialog.getLatestDialog();if(dialog!=null&&dialog.isShowing())dialog.dismiss();
            a.output=null;controller.pause().stop().destroy();image.recycle();
        }
    }
    static SeqDialog dialog(){
        var v=ShadowDialog.getLatestDialog();assertTrue(v instanceof SeqDialog);assertTrue(v.isShowing());return (SeqDialog)v;
    }
    static <T> T field(View view,Class<T> cls){
        if(cls.isInstance(view))return cls.cast(view);
        if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){T t=field(g.getChildAt(i),cls);if(t!=null)return t;}
        return null;
    }
    @Test public void actualScaleAndProportionalScrollingMasterFixed()throws Exception{
        for(int i=0;i<5;i++)assertEquals(323+i*48,MixerPanel.faderY(100-i*25),0.001f);
        for(int db:new int[]{0,-6,-12,-24,-48}){
            float normalized=(float)Math.pow(10,db/20.0);
            assertEquals(515-MeterTelemetry.fraction(normalized)*192,MixerPanel.meterY(db),0.001f);
        }
        assertEquals(0,MixerPanel.panPercent(0));assertEquals(100,MixerPanel.panPercent(-64));
        assertEquals(100,MixerPanel.panPercent(63));assertEquals(50,MixerPanel.panPercent(-32));
        assertEquals("C · 0%",MixerPanel.panLabel(0));assertEquals("L 64 · 100%",MixerPanel.panLabel(-64));
        assertEquals("R 63 · 100%",MixerPanel.panLabel(63));
        try(Fixture f=new Fixture()){
            assertNull(f.d.mixerPanel.scrollMark());f.shot("mixer-no-overflow-dark");
            while(f.a.project.tracks.size()<12)f.a.project.tracks.add(new Track("Aux "+f.a.project.tracks.size(),0));
            f.draw();var start=f.d.mixerPanel.scrollMark();assertNotNull(start);
            float viewport=MixerPanel.RIGHT-MixerPanel.LEFT,total=f.a.project.tracks.size()*MixerPanel.STRIDE;
            assertEquals(MixerPanel.LEFT,start.x(),0.001f);assertEquals(viewport*viewport/total,start.width(),0.001f);
            int[] masterBefore=new int[300*750];f.image.getPixels(masterBefore,0,300,1575,250,300,750);
            f.drag(900,185,400,185);assertTrue(f.d.mixerPanel.offset>0);
            int[] masterAfter=new int[masterBefore.length];f.image.getPixels(masterAfter,0,300,1575,250,300,750);
            assertArrayEquals(masterBefore,masterAfter);
            f.tap(1001,121);assertEquals(f.d.mixerPanel.maxOffset(),f.d.mixerPanel.offset,.001f);
            var end=f.d.mixerPanel.scrollMark();assertEquals(MixerPanel.RIGHT,end.x()+end.width(),.001f);
            f.shot("mixer-overflow-dark");f.a.light=true;f.shot("mixer-overflow-light");
            assertEquals(100,f.a.project.master);
        }
    }
    @Test public void volumePanMasterPrecisionApplyCancelAndRanges()throws Exception{
        try(Fixture f=new Fixture()){
            f.tap(60,309);SeqDialog d=dialog();EditText input=field(d.body,EditText.class);assertNotNull(input);
            assertEquals("100",input.getText().toString());input.setText("37");
            assertEquals(37,field(d.body,SeekBar.class).getProgress());assertEquals(100,f.a.track().volume);
            d.accept.performClick();assertEquals(37,f.a.track().volume);
            f.tap(60,309);d=dialog();input=field(d.body,EditText.class);input.setText("101");assertFalse(d.accept.isEnabled());
            input.setText("25");assertTrue(d.accept.isEnabled());d.close.performClick();assertEquals(37,f.a.track().volume);
            f.tap(94,287);d=dialog();input=field(d.body,EditText.class);input.setText("-17");
            assertEquals(47,field(d.body,SeekBar.class).getProgress());assertEquals(0,f.a.track().pan);
            d.accept.performClick();assertEquals(-17,f.a.track().pan);
            f.tap(1091,309);d=dialog();input=field(d.body,EditText.class);input.setText("81");d.accept.performClick();assertEquals(81,f.a.project.master);
            var restored=open(f.a.project.save(),f.a.sounds.keySet());
            assertEquals(37,restored.tracks.get(0).volume);assertEquals(-17,restored.tracks.get(0).pan);assertEquals(81,restored.master);
            f.a.light=false;f.tap(60,309);f.dialogShot("mixer-precise-volume-dark");
            f.a.light=true;f.tap(94,287);f.dialogShot("mixer-precise-pan-light");
        }
    }
    @Test public void doubleTapResetNoTransientAndDragWins()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.track().volume=41;f.a.track().pan=-35;f.a.project.master=62;f.draw();
            int history=f.a.undo.size();
            f.tap(60,435);assertEquals(41,f.a.track().volume); // no first-tap jump
            f.tap(60,435);assertEquals(100,f.a.track().volume);assertEquals(history+1,f.a.undo.size());
            f.tap(94,251);assertEquals(-35,f.a.track().pan);
            f.tap(94,251);assertEquals(0,f.a.track().pan);
            f.tap(1091,435);assertEquals(62,f.a.project.master);
            f.tap(1091,435);assertEquals(100,f.a.project.master);
            f.a.track().volume=42;f.draw();f.tap(60,420);assertEquals(42,f.a.track().volume);
            f.drag(60,420,60,470);assertEquals(23,f.a.track().volume); // drag, not reset
            f.a.track().pan=-25;f.draw();f.tap(94,251);
            f.drag(94,251,124,251);assertEquals(2,f.a.track().pan);
            while(f.a.project.tracks.size()<12)f.a.project.tracks.add(new Track("Aux "+f.a.project.tracks.size(),0));
            f.draw();int preserved=f.a.track().volume;
            f.drag(60,420,20,420);assertTrue(f.d.mixerPanel.offset>0);assertEquals(preserved,f.a.track().volume);
        }
    }
    @Test public void singleFaderStillWorksCancelAndPauseNoPendingMutation()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.track().volume=41;f.draw();f.tap(60,419);assertEquals(41,f.a.track().volume);
            f.waitTap();assertEquals(50,f.a.track().volume);
            f.tap(60,460);f.event(MotionEvent.ACTION_CANCEL,60,460);f.waitTap();assertEquals(50,f.a.track().volume);
            f.a.track().pan=-20;f.draw();f.tap(94,251);f.waitTap();assertEquals(-20,f.a.track().pan);
            Plan p=open(f.a.project.save(),f.a.sounds.keySet());Output o=new Output(f.a,p);
            Arrays.fill(p.parts,-1);p.parts[0]=0;o.readyForKeys=true;f.a.output=o;f.draw();
            f.tap(60,470);o.pause=true;f.waitTap();assertEquals(50,f.a.track().volume);assertNull(o.pendingMix[0]);
        }
    }
    @Test public void precisionPlaybackUsesOnlyExistingMailbox()throws Exception{
        try(Fixture f=new Fixture()){
            Plan p=open(f.a.project.save(),f.a.sounds.keySet());Output o=new Output(f.a,p);
            Arrays.fill(p.parts,-1);p.parts[0]=0;o.readyForKeys=true;f.a.output=o;f.draw();
            f.tap(60,309);SeqDialog d=dialog();field(d.body,EditText.class).setText("63");
            assertNull(o.pendingMix[0]);assertEquals(100,f.a.track().volume);
            d.accept.performClick();assertEquals(63,f.a.track().volume);assertEquals(63,o.pendingMix[0].volume());
            f.tap(94,287);d=dialog();field(d.body,EditText.class).setText("22");d.accept.performClick();
            assertEquals(22,o.pendingMix[0].pan());assertEquals(63,o.pendingMix[0].volume());
            f.tap(228,309);assertFalse(ShadowDialog.getLatestDialog().isShowing());assertEquals(100,f.a.project.tracks.get(1).volume);
            f.tap(1091,309);d=dialog();field(d.body,EditText.class).setText("55");d.accept.performClick();
            assertEquals(55,f.a.project.master);assertTrue(o.mixPending());
        }
    }
}
