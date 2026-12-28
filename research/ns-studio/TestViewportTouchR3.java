// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.content.res.AssetManager;
import android.graphics.*;
import android.view.*;
import static org.junit.Assert.*;

/** Exercises actual Android MotionEvent pointer transitions through Desk, not audio. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestViewportTouchR3 {
    static final class Fixture implements AutoCloseable {
        final org.robolectric.android.controller.ActivityController<Studio> c;
        final Studio a;final Desk d;final Roll r;
        final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            c=Robolectric.buildActivity(Studio.class);a=c.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            c.setup();d=a.screen;r=d.roll;d.layout(0,0,1920,1200);r.listen=false;draw();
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
            d.onTouchEvent(e);e.recycle();
        }
        void tap(float x,float y){event(MotionEvent.ACTION_DOWN,new int[]{3},x,y);event(MotionEvent.ACTION_UP,new int[]{3},x,y);draw();}
        void begin(float y){
            event(MotionEvent.ACTION_DOWN,new int[]{3},350,y);
            event(MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},350,y,650,y);
        }
        void end(float y){
            event(MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},200,y,800,y);
            // Remaining finger deliberately leaves the grid, over a toolbar action.
            event(MotionEvent.ACTION_UP,new int[]{3},390,24);
            draw();
        }
        public void close(){c.pause().stop().destroy();image.recycle();}
    }
    @Test public void actualAndroidPinchAndPanAreNonDestructive()throws Exception{
        try(Fixture f=new Fixture()){
            for(int m:new int[]{Roll.ARRANGE,Roll.PIANO,Roll.DRUMS}){
                f.r.open(m);f.r.setPercent(200);f.r.setStart(15360);f.draw();
                String before=f.a.project.save();int expectedMode=f.r.mode,steps=f.r.steps;
                float y=m==Roll.ARRANGE?200:315;
                int originalSpan=f.r.span(),originalStart=f.r.viewStart();
                double oldAnchor=originalStart+originalSpan*f.r.fraction(500);
                f.begin(y);
                f.event(MotionEvent.ACTION_MOVE,new int[]{3,7},200,y,800,y);
                assertEquals(400,f.r.percent(),.05f);
                double newAnchor=f.r.viewStart()+f.r.span()*f.r.fraction(500);
                assertEquals(oldAnchor,newAnchor,2);
                int start=f.r.viewStart();
                f.event(MotionEvent.ACTION_MOVE,new int[]{3,7},240,y,840,y);
                assertTrue(f.r.viewStart()<start);assertEquals(400,f.r.percent(),.05f);
                f.end(y);
                assertEquals(before,f.a.project.save());assertEquals(expectedMode,f.r.mode);assertEquals(steps,f.r.steps);
                assertFalse(f.r.viewportBlockedUntilUp);
            }
        }
    }
    @Test public void pinchCancelAndIndependentScales()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.open(Roll.PIANO);f.r.setPercent(400);f.r.setStart(3840);
            f.r.open(Roll.DRUMS);f.r.setPercent(800);f.r.steps=32;f.draw();
            String before=f.a.project.save();
            f.begin(315);
            f.event(MotionEvent.ACTION_MOVE,new int[]{3,7},200,315,800,315);
            f.event(MotionEvent.ACTION_CANCEL,new int[]{3,7},200,315,800,315);
            assertFalse(f.r.viewportBlockedUntilUp);assertEquals(before,f.a.project.save());
            assertEquals(1600,f.r.percent(),.05f);assertEquals(32,f.r.steps);
            f.r.open(Roll.PIANO);assertEquals(400,f.r.percent(),.05f);assertEquals(3840,f.r.viewStart());
            f.r.open(Roll.DRUMS);assertEquals(1600,f.r.percent(),.05f);
            f.r.resetZoom();assertEquals(100,f.r.percent(),.05f);assertEquals(32,f.r.steps);
            f.r.fullView();assertEquals(25,f.r.percent(),.05f);assertEquals(0,f.r.viewStart());
        }
    }
    @Test public void actualToolbarZoomAndReset()throws Exception{
        try(Fixture f=new Fixture()){
            for(int m:new int[]{Roll.ARRANGE,Roll.PIANO,Roll.DRUMS}){
                f.r.open(m);f.r.setPercent(100);f.draw();
                int steps=f.r.steps;
                f.tap(830,73);assertEquals(200,f.r.percent(),.05f);
                f.tap(570,73);assertEquals(100,f.r.percent(),.05f);
                f.tap(608,73);assertEquals(25,f.r.percent(),.05f);
                f.tap(735,73);assertEquals(1600,f.r.percent(),.05f);
                f.tap(773,73);assertEquals(100,f.r.percent(),.05f);
                assertEquals(steps,f.r.steps);
            }
        }
    }

}
