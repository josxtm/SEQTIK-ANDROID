package org.mwave.seqtik.soundlab;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.content.res.AssetManager;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.util.Arrays;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.MeterTelemetry.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestMixerR4 {
    static final class Fixture implements AutoCloseable{
        final org.robolectric.android.controller.ActivityController<Studio> controller;
        final Studio a;final Desk d;final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            controller=Robolectric.buildActivity(Studio.class);a=controller.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            controller.setup();d=a.screen;d.layout(0,0,1920,1200);d.roll.open(Roll.MIXER);draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void event(int action,float x,float y){
            MotionEvent e=MotionEvent.obtain(0,20,action,x*1.5f,y*1200/720,0);
            d.onTouchEvent(e);e.recycle();
        }
        void tap(float x,float y){event(0,x,y);event(1,x,y);draw();}
        void held(float x,float y){
            event(0,x,y);
            MotionEvent e=MotionEvent.obtain(0,600,MotionEvent.ACTION_UP,x*1.5f,y*1200/720,0);
            d.onTouchEvent(e);e.recycle();draw();
        }
        void drag(float x,float y,float nx,float ny){event(0,x,y);event(2,nx,ny);event(1,nx,ny);draw();}
        void shot(String name)throws Exception{
            draw();
            java.io.File f=new java.io.File("evidence/gui-r4/"+name+".png");f.getParentFile().mkdirs();
            try(var out=new java.io.FileOutputStream(f)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
        }
        @Override public void close(){a.output=null;controller.pause().stop().destroy();image.recycle();}
    }
    @Test public void verticalControlsPersistAndNoEdits()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.track().notes.add(new Note(0,240,96,java.util.List.of(36)));
            f.draw();f.drag(60,323,60,419);assertEquals(50,f.a.track().volume);
            f.drag(94,251,166,251);assertEquals(63,f.a.track().pan);
            f.tap(94,251);assertEquals(0,f.a.track().pan);
            f.drag(94,251,22,251);assertEquals(-64,f.a.track().pan);
            f.held(54,576);f.held(131,576);f.held(251,179);
            assertFalse(f.a.track().mute);assertFalse(f.a.track().solo);assertEquals(0,f.a.lane);
            f.tap(54,576);f.tap(131,576);assertTrue(f.a.track().mute&&f.a.track().solo);
            f.tap(54,576);assertFalse(f.a.track().mute);assertTrue(f.a.track().solo);
            f.drag(1091,323,1091,419);assertEquals(50,f.a.project.master);
            var p=open(f.a.project.save(),f.a.sounds.keySet());
            assertEquals(50,p.master);assertEquals(50,p.tracks.get(0).volume);assertEquals(-64,p.tracks.get(0).pan);
            assertEquals(1,p.tracks.get(0).notes.size());
        }
    }
    @Test public void horizontalScrollStationaryMasterAndBothThemes()throws Exception{
        try(Fixture f=new Fixture()){
            while(f.a.project.tracks.size()<12)f.a.project.tracks.add(new Track("Aux "+f.a.project.tracks.size(),0));
            f.draw();float initial=f.d.mixerPanel.offset;
            int[] masterBefore=new int[300*750];
            f.image.getPixels(masterBefore,0,300,1575,250,300,750);
            f.drag(900,185,400,185);assertTrue(f.d.mixerPanel.offset>initial);
            int[] masterAfter=new int[masterBefore.length];
            f.image.getPixels(masterAfter,0,300,1575,250,300,750);
            assertArrayEquals(masterBefore,masterAfter);
            float beforeHelp=f.d.mixerPanel.offset;f.held(1001,121);assertEquals(beforeHelp,f.d.mixerPanel.offset,0f);
            f.tap(1001,121);assertEquals(f.d.mixerPanel.maxOffset(),f.d.mixerPanel.offset,0.01f);
            f.d.mixerPanel.scrollTo(0);f.draw();f.shot("mixer-dark");
            f.a.light=true;f.shot("mixer-light");
            f.d.mixerPanel.scrollTo(f.d.mixerPanel.maxOffset());f.shot("mixer-scrolled-light");
            assertEquals(100,f.a.project.master);
        }
    }
    @Test public void safePlaybackMailboxAndCancelWithoutAudio()throws Exception{
        try(Fixture f=new Fixture()){
            // Neutral route admission only; no AudioTrack, no native call.
            Plan p=open(f.a.project.save(),f.a.sounds.keySet());
            Output o=new Output(f.a,p);Arrays.fill(p.parts,-1);p.parts[0]=0;
            o.readyForKeys=true;f.a.output=o;f.draw();
            f.drag(60,323,60,419);assertEquals(50,f.a.track().volume);
            assertEquals(50,o.pendingMix[0].volume());assertTrue(o.mixPending());
            f.drag(228,323,228,419);assertEquals(100,f.a.project.tracks.get(1).volume);
            f.tap(54,576);assertTrue(o.pendingMix[0].mute());
            f.tap(131,576);assertTrue(o.pendingMix[0].solo());
            int before=f.a.track().volume;
            f.event(MotionEvent.ACTION_DOWN,60,323);f.event(MotionEvent.ACTION_CANCEL,60,515);
            f.event(MotionEvent.ACTION_UP,60,515);assertEquals(before,f.a.track().volume);
            f.drag(1091,323,1091,419);assertEquals(50,f.a.project.master);
            assertTrue(o.mixPending());
        }
    }
    @Test public void meterStatesPeakAndFreshnessWithoutSignalGeneration(){
        Recorder recorder=new Recorder();float[] lane=Output.absentLevels();
        lane[0]=0;lane[1]=0.5f;lane[2]=1.01f;
        Frame f=recorder.capture(1000,lane,0,.25,false);
        assertEquals(State.SILENT,f.channel(0).state());
        assertEquals(State.ACTIVE,f.channel(1).state());assertEquals(State.UNAVAILABLE,f.channel(3).state());
        assertEquals(State.SILENT,f.channel(LEFT).state());assertEquals(State.ACTIVE,f.channel(RIGHT).state());
        assertFalse(f.clipped);assertTrue(f.fresh(2000));assertFalse(f.fresh(2001));
        lane[1]=0.1f;assertEquals(.5f,f.channel(1).peak(),0.001f);
        Frame q=recorder.capture(1500,lane,0,0,true);
        assertEquals(.5f,q.channel(1).peak(),0.001f);assertTrue(q.clipped);
        Frame r=recorder.capture(2001,lane,0,0,false);assertEquals(.1f,r.channel(1).peak(),0.001f);
        assertEquals("−∞",decibels(0));assertEquals("N/D",decibels(-1));
        assertEquals(0f,fraction(0),0f);assertEquals(1f,fraction(1),0f);
        assertTrue(dbFraction(-12)<dbFraction(-3));
        recorder.clear();lane[1]=-1;
        assertEquals(State.UNAVAILABLE,recorder.capture(3000,lane,0,0,false).channel(1).state());
    }
    @Test public void resourceAvailabilityAndStaleGate()throws Exception{
        try(Fixture f=new Fixture()){
            assertTrue(ResourcePanel.describe(f.a).contains("no hay una ventana real publicada"));
            Plan p=open(f.a.project.save(),f.a.sounds.keySet());
            Output o=new Output(f.a,p);Arrays.fill(p.parts,-1);p.parts[0]=0;o.readyForKeys=true;f.a.output=o;
            assertNull(o.meterNow());
            long now=SystemClock.elapsedRealtime();
            float[] values=Output.absentLevels();values[0]=0;
            // Direct metadata fixture, no samples/DSP/physical measurements.
            o.meterFrame=new Recorder().capture(now,values,0,0,false);
            o.resourceFrame=new Output.ResourceFrame(now,1,1,0,2,3,1024,0,0,10,.4,0,0);
            assertNotNull(o.meterNow());String report=ResourcePanel.describe(f.a);
            assertTrue(report.contains("MEDICIÓN ACTUAL"));assertTrue(report.contains("1/4"));
            assertTrue(report.contains("2/8"));assertTrue(report.contains("3/24"));
            assertTrue(report.contains("CPU/RAM por instrumento"));
            o.pause=true;assertNull(o.meterNow());
            assertTrue(ResourcePanel.describe(f.a).contains("no representa el estado actual"));
            o.pause=false;
            o.meterFrame=new Recorder().capture(now-FRESH_MS-1,values,0,0,false);
            assertNull(o.meterNow());
        }
    }
    @Test public void actualResourceDialogBothPalettes()throws Exception{
        try(Fixture f=new Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.draw();f.tap(736,121);
                var dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
                assertNotNull(dialog);assertTrue(dialog.isShowing());
                assertTrue(ResourcePanel.describe(f.a).contains("N/D"));
                var window=dialog.getWindow();assertNotNull(window);
                var decor=window.getDecorView();
                int w=1100,maxH=1080;
                decor.measure(android.view.View.MeasureSpec.makeMeasureSpec(w,android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(maxH,android.view.View.MeasureSpec.AT_MOST));
                int height=decor.getMeasuredHeight();assertTrue(height>100&&height<=maxH);
                decor.layout(0,0,w,height);
                // Actual Android dialog decor over the actual Desk drawing,
                // using the window's dim amount. Neutral virtual screenshot;
                // no audio, no physical signal or fabricated measurements.
                f.draw();Canvas c=new Canvas(f.image);
                int alpha=Math.round(window.getAttributes().dimAmount*255);
                c.drawColor(Color.argb(alpha,0,0,0));c.save();c.translate((1920-w)/2f,(1200-height)/2f);
                decor.draw(c);c.restore();
                java.io.File file=new java.io.File("evidence/gui-r4/resources-"+(light?"light":"dark")+".png");
                file.getParentFile().mkdirs();
                try(var out=new java.io.FileOutputStream(file)){assertTrue(f.image.compress(Bitmap.CompressFormat.PNG,100,out));}
                dialog.dismiss();
            }
        }
    }

}
