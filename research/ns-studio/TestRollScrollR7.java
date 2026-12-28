// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.content.res.AssetManager;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import java.util.*;
import java.time.Duration;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestRollScrollR7 {
    /** Audition call receipt only, never generates/render audio. */
    public static class QuietStudio extends Studio{
        final List<List<Integer>> requestedKeys=new ArrayList<>();
        final List<Integer> released=new ArrayList<>();
        @Override int preview(List<Integer> notes,int v,boolean held){requestedKeys.add(List.copyOf(notes));return requestedKeys.size();}
        @Override void up(int token){released.add(token);}
    }
    static final class Fixture implements AutoCloseable{
        final org.robolectric.android.controller.ActivityController<QuietStudio> c;
        final QuietStudio a;final Desk d;final Roll r;
        final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            c=Robolectric.buildActivity(QuietStudio.class);a=c.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            c.setup();d=a.screen;r=d.roll;d.layout(0,0,1920,1200);
            r.lane(1);r.open(Roll.PIANO);r.listen=false;draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void event(int action,int[] ids,float... xy){
            MotionEvent.PointerProperties[] pp=new MotionEvent.PointerProperties[ids.length];
            MotionEvent.PointerCoords[] pc=new MotionEvent.PointerCoords[ids.length];
            for(int i=0;i<ids.length;i++){
                pp[i]=new MotionEvent.PointerProperties();pp[i].id=ids[i];pp[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
                pc[i]=new MotionEvent.PointerCoords();pc[i].x=xy[i*2]*1.5f;pc[i].y=xy[i*2+1]*(1200f/720);
                pc[i].pressure=pc[i].size=1;
            }
            MotionEvent e=MotionEvent.obtain(0,10,action,ids.length,pp,pc,0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
            d.onTouchEvent(e);e.recycle();draw();
        }
        void one(int action,float x,float y){event(action,new int[]{3},x,y);}
        void tap(float x,float y){one(0,x,y);one(1,x,y);}
        void begin(float x1,float x2,float y){
            one(0,x1,y);
            event(MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},x1,y,x2,y);
        }
        void moving(float x1,float x2,float y){event(MotionEvent.ACTION_MOVE,new int[]{3,7},x1,y,x2,y);}
        void finish(float x1,float x2,float y){
            event(MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},x1,y,x2,y);
            // Residual finger deliberately releases over another tab button.
            one(1,684,683);
        }
        void idle(long ms){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));draw();}
        float rowY(int pitch){return Roll.GRID_TOP+(r.row(pitch)+.5f)*r.h();}
        void shot(String file)throws Exception{
            draw();new java.io.File("evidence/gui-r7").mkdirs();
            try(var out=new java.io.FileOutputStream("evidence/gui-r7/"+file+".png")){
                assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));
            }
        }
        @Override public void close(){c.pause().stop().destroy();image.recycle();}
    }

    @Test public void actualTwoFingerVerticalSemitonesAreIndependent()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.setLow(60);f.r.setStart(15360);f.r.setPercent(800);f.r.manualNavigation=false;f.draw();
            f.a.track().notes.add(new Note(15360,960,90,List.of(65)));
            String project=f.a.project.save();int start=f.r.viewStart();float zoom=f.r.percent();int history=f.a.undo.size();
            float h=f.r.h();
            f.begin(400,800,300);f.moving(403,803,300+2*h);
            assertEquals(62,f.r.low);assertEquals(Roll.GESTURE_VERTICAL,f.r.viewportGesture);
            assertEquals(start,f.r.viewStart());assertEquals(zoom,f.r.percent(),.001f);
            // Lock axis even if the fingers later separate while translating.
            f.moving(360,840,300+3*h);assertEquals(63,f.r.low);assertEquals(zoom,f.r.percent(),.001f);
            assertEquals(65,f.r.noteAt(f.rowY(65)));
            f.finish(360,840,300+3*h);assertEquals(Roll.PIANO,f.r.mode);assertFalse(f.r.manualNavigation);
            assertEquals(project,f.a.project.save());assertEquals(history,f.a.undo.size());
            f.r.setLow(f.r.maxLow()-1);f.begin(400,800,300);f.moving(400,800,300+3*h);
            assertEquals(f.r.maxLow(),f.r.low);assertEquals(127,f.r.low+f.r.rows-1);
            f.finish(400,800,300+3*h);
            f.r.setLow(2);f.begin(400,800,300);f.moving(400,800,300-3*h);
            assertEquals(1,f.r.low);f.finish(400,800,300-3*h);
        }
    }

    @Test public void horizontalAndPinchRemainIndependentOfPitch()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.setLow(49);f.r.setPercent(400);f.r.setStart(15360);f.draw();
            String project=f.a.project.save();int initial=f.r.viewStart();float p=f.r.percent();
            f.begin(350,650,300);f.moving(450,750,305);
            assertEquals(Roll.GESTURE_HORIZONTAL,f.r.viewportGesture);
            assertTrue(f.r.viewStart()<initial);assertEquals(p,f.r.percent(),.01f);assertEquals(49,f.r.low);
            f.moving(450,750,405);assertEquals(49,f.r.low);
            f.finish(450,750,405);
            f.begin(350,650,300);f.moving(200,800,300);
            assertEquals(Roll.GESTURE_PINCH,f.r.viewportGesture);assertEquals(800,f.r.percent(),.05f);
            assertEquals(49,f.r.low);f.finish(200,800,300);
            assertEquals(project,f.a.project.save());
        }
    }

    @Test public void scrollbarRangeCancelOctaveAndLateralAudition()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.listen=true;f.r.setLow(60);f.draw();
            String project=f.a.project.save();float zoom=f.r.percent();int initial=f.r.viewStart();
            float offset=f.r.pitchThumbHeight()/2;
            f.one(0,125,f.r.pitchThumbTop()+offset);assertTrue(f.r.pitchScroll);
            f.one(2,125,Roll.GRID_TOP+offset);f.one(1,125,Roll.GRID_TOP+offset);
            assertEquals(f.r.maxLow(),f.r.low);assertEquals(127,f.r.noteAt(Roll.GRID_TOP+.5f));
            assertFalse(f.r.pitchScroll);assertTrue(f.a.requestedKeys.isEmpty());assertTrue(f.r.held.isEmpty());
            f.one(0,125,f.r.pitchThumbTop()+offset);f.one(2,125,f.r.gridBottom()-offset);
            assertEquals(1,f.r.low);f.one(3,125,f.r.gridBottom()-offset);
            assertEquals(f.r.maxLow(),f.r.low);
            f.one(0,125,f.r.pitchThumbTop()+offset);f.one(2,125,f.r.gridBottom()-offset);f.one(1,125,f.r.gridBottom()-offset);
            assertEquals(1,f.r.low);
            f.tap(366,122);assertEquals(13,f.r.low);f.tap(265,122);assertEquals(1,f.r.low);
            float yy=f.rowY(1);f.one(0,40,yy);assertEquals(List.of(1),f.a.requestedKeys.get(0));
            f.one(1,40,yy);assertEquals(List.of(1),f.a.released);
            assertEquals(zoom,f.r.percent(),.001f);assertEquals(initial,f.r.viewStart());
            assertEquals(project,f.a.project.save());
        }
    }

    @Test public void timedGroupEdgeAutoScrollAndSafeCancelCommit()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.setLow(60);f.r.setStart(0);f.r.setPercent(800);
            f.a.track().notes.add(new Note(960,480,88,List.of(64)));
            f.a.track().notes.add(new Note(1440,480,71,List.of(67)));
            f.r.e.select(0,false);f.r.e.select(1,true);f.a.tool=0;f.draw();
            String project=f.a.project.save();
            float x=f.r.x(1200),y=f.rowY(64);
            f.one(0,x,y);f.one(2,1255,Roll.GRID_TOP+6);assertTrue(f.r.edgePosted);
            f.idle(135);assertTrue(f.r.low>60);assertTrue(f.r.viewStart()>0);
            assertEquals(project,f.a.project.save());
            f.one(3,1255,Roll.GRID_TOP+6);int cancelledLow=f.r.low,cancelledStart=f.r.viewStart();
            f.idle(270);assertFalse(f.r.edgePosted);assertEquals(cancelledLow,f.r.low);assertEquals(cancelledStart,f.r.viewStart());
            assertEquals(project,f.a.project.save());
            f.r.setLow(60);f.r.setStart(0);f.r.e.select(0,false);f.r.e.select(1,true);f.draw();
            int history=f.a.undo.size();
            f.one(0,x,y);f.one(2,x,Roll.GRID_TOP+6);f.idle(135);
            f.one(1,x,Roll.GRID_TOP+6);assertFalse(f.r.edgePosted);
            Note a=f.a.track().notes.get(0),b=f.a.track().notes.get(1);
            assertTrue(a.pitches().get(0)>64);assertEquals(3,b.pitches().get(0)-a.pitches().get(0));
            assertEquals(480,a.length());assertEquals(480,b.length());assertEquals(960,a.start());assertEquals(1440,b.start());
            assertEquals(88,a.velocity());assertEquals(71,b.velocity());assertEquals(history+1,f.a.undo.size());
            int finalLow=f.r.low;f.idle(270);assertEquals(finalLow,f.r.low);
        }
    }

    @Test public void captures()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.setLow(60);f.r.setStart(0);
            for(int i=0;i<8;i++)f.a.track().notes.add(new Note(i*480,240,40+i*10,List.of(60+i)));
            f.shot("piano-octave-default-dark");
            f.a.light=true;f.shot("piano-octave-default-light");
            f.r.setLow(116);f.r.rows=12;f.r.setLow(116);
            f.a.track().notes.add(new Note(960,480,100,List.of(120,124,127)));
            f.shot("piano-octave-upper-light");
            f.a.light=false;f.shot("piano-octave-upper-dark");
            f.r.setLow(1);f.a.track().notes.add(new Note(0,960,88,List.of(1,4,8)));
            f.shot("piano-octave-lower-dark");
            f.a.light=true;f.shot("piano-octave-lower-light");
        }
    }
}
