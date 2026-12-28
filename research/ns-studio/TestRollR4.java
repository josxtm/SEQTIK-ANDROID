// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.content.res.AssetManager;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestRollR4 {
    /** Test observation only: counts audition requests without a DSP or output. */
    public static class QuietStudio extends Studio{
        final List<List<Integer>> requestedKeys=new ArrayList<>();
        final List<Integer> released=new ArrayList<>();
        @Override int preview(List<Integer> notes,int v,boolean held){
            requestedKeys.add(List.copyOf(notes));return requestedKeys.size();
        }
        @Override void up(int token){released.add(token);}
    }
    static final class Fixture implements AutoCloseable{
        final org.robolectric.android.controller.ActivityController<QuietStudio> c;
        final QuietStudio a;final Desk d;final Roll r;
        final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            c=Robolectric.buildActivity(QuietStudio.class);a=c.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            c.setup();d=a.screen;r=d.roll;d.layout(0,0,1920,1200);draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void event(int action,float x,float y){
            MotionEvent e=MotionEvent.obtain(0,10,action,x*1.5f,y*1200/720,0);
            d.onTouchEvent(e);e.recycle();draw();
        }
        void tap(float x,float y){event(MotionEvent.ACTION_DOWN,x,y);event(MotionEvent.ACTION_UP,x,y);}
        void drag(float x,float y,float nx,float ny){event(0,x,y);event(2,nx,ny);event(1,nx,ny);}
        float rowY(int pitch){return Roll.GRID_TOP+(r.row(pitch)+.5f)*r.h();}
        int pixel(float x,float y){return image.getPixel(Math.round(x*1.5f),Math.round(y*1200/720));}
        void shot(String file)throws Exception{
            draw();
            new java.io.File("evidence/gui-r4").mkdirs();
            try(var out=new java.io.FileOutputStream("evidence/gui-r4/"+file+".png")){
                assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));
            }
        }
        @Override public void close(){c.pause().stop().destroy();image.recycle();}
    }
    @Test public void lateralChromaticTouchAndAuditionGate()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(1);f.r.open(Roll.PIANO);f.draw();
            assertTrue(f.r.keyWidth(61)<f.r.keyWidth(60));
            assertEquals(61,f.r.noteAt(f.rowY(61)));assertEquals(60,f.r.noteAt(f.rowY(60)));
            String project=f.a.project.save();
            f.r.listen=false;
            f.event(0,40,f.rowY(61));assertEquals(Integer.valueOf(61),f.r.held.get(-1));
            f.event(1,40,f.rowY(61));assertTrue(f.r.held.isEmpty());assertTrue(f.a.requestedKeys.isEmpty());
            f.r.listen=true;
            f.event(0,40,f.rowY(61));assertEquals(List.of(61),f.a.requestedKeys.get(0));
            int active=f.pixel(20,f.rowY(61));assertEquals(f.d.accent,active);
            f.event(2,40,f.rowY(60));assertEquals(List.of(60),f.a.requestedKeys.get(1));assertEquals(List.of(1),f.a.released);
            f.event(3,40,f.rowY(60));assertEquals(List.of(1,2),f.a.released);assertTrue(f.r.held.isEmpty());
            f.tap(117,f.rowY(61));assertEquals(2,f.a.requestedKeys.size()); // outside short black key
            assertEquals(project,f.a.project.save());
            // Preview even with REC armed never inserts an event with the side key.
            f.a.record=true;f.tap(40,f.rowY(60));assertEquals(project,f.a.project.save());
        }
    }
    @Test public void adaptiveGridHierarchy(){
        for(boolean light:new boolean[]{false,true}){
            assertNotEquals(Roll.gridColor(0,light),Roll.gridColor(960,light));
            assertNotEquals(Roll.gridColor(960,light),Roll.gridColor(240,light));
        }
        assertTrue(Roll.gridWidth(0)>Roll.gridWidth(960));assertTrue(Roll.gridWidth(960)>Roll.gridWidth(240));
        assertEquals(3840,Roll.gridStep(122880,120,1134));
        assertEquals(960,Roll.gridStep(30720,120,1134));
        assertEquals(240,Roll.gridStep(3840,240,1134));
        assertEquals(120,Roll.gridStep(3840,120,1134));
    }
    @Test public void foldResizeAndCancelDoNotMutateProject()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(1);f.r.open(Roll.PIANO);f.draw();
            String project=f.a.project.save();int history=f.a.undo.size();
            float normal=f.r.gridBottom();
            f.tap(69,f.r.velTop()+30);assertFalse(f.r.velExpanded);assertTrue(f.r.gridBottom()>normal);
            f.tap(69,f.r.velTop()+13);assertTrue(f.r.velExpanded);assertEquals(normal,f.r.gridBottom(),.001f);
            float grip=f.r.gridBottom()+4;
            f.drag(600,grip,600,grip-45);
            assertEquals(117,f.r.velHeight);assertTrue(f.r.gridBottom()<normal);
            grip=f.r.gridBottom()+4;
            f.event(0,600,grip);f.event(2,600,grip+25);assertEquals(92,f.r.velHeight);
            f.event(3,600,grip+25);assertEquals(117,f.r.velHeight);
            assertEquals(project,f.a.project.save());assertEquals(history,f.a.undo.size());
        }
    }
    @Test public void velocityPerEventAndTransactionHistory()throws Exception{
        try(Fixture f=new Fixture()){
            for(int mode:new int[]{Roll.PIANO,Roll.DRUMS}){
                f.r.lane(mode==Roll.DRUMS?0:1);f.r.open(mode);f.r.listen=false;
                int a=mode==Roll.DRUMS?36:60,b=mode==Roll.DRUMS?38:64;
                f.a.track().notes.clear();f.a.track().notes.add(new Note(0,120,95,List.of(a)));
                f.a.track().notes.add(new Note(0,120,85,List.of(b)));
                f.a.track().notes.add(new Note(960,120,75,List.of(a)));f.r.e.clear();f.draw();
                List<Roll.VelBar> bars=f.r.velocityBars();assertEquals(3,bars.size());
                Roll.VelBar target=bars.get(1);assertEquals(1,target.index());assertTrue(target.left()>=bars.get(0).right());
                float x=(target.left()+target.right())/2;
                String before=f.a.project.save();int undo=f.a.undo.size();
                f.event(0,x,f.r.velocityY(70));f.event(2,x,f.r.velocityY(45));
                assertEquals(before,f.a.project.save());assertEquals(45,f.r.dragVel);
                f.event(1,x,f.r.velocityY(45));
                assertEquals(95,f.a.track().notes.get(0).velocity());assertEquals(45,f.a.track().notes.get(1).velocity());
                assertEquals(75,f.a.track().notes.get(2).velocity());assertEquals(Set.of(1),f.r.e.selected);
                assertEquals(undo+1,f.a.undo.size());
                String after=f.a.project.save();
                f.a.history(true);assertEquals(before,f.a.project.save());f.a.history(false);assertEquals(after,f.a.project.save());
                f.r.e.select(0,false);int selected=f.a.index;
                f.event(0,x,f.r.velocityY(30));f.event(2,x,f.r.velocityY(60));f.event(3,x,f.r.velocityY(60));
                assertEquals(after,f.a.project.save());assertEquals(selected,f.a.index);
            }
        }
    }
    @Test public void captures()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(1);f.r.open(Roll.PIANO);f.r.listen=false;
            for(int i=0;i<8;i++)f.a.track().notes.add(new Note(i*480,240,30+i*12,List.of(60+i)));
            f.r.e.select(2,false);f.shot("piano-keyboard-vel-dark");
            f.a.light=true;f.shot("piano-keyboard-vel-light");
            f.r.velExpanded=false;f.shot("piano-vel-folded-light");
            f.r.velExpanded=true;f.r.velHeight=148;f.a.light=false;f.shot("piano-vel-resized-dark");
            f.r.lane(0);f.r.open(Roll.DRUMS);f.r.velHeight=100;
            for(int i=0;i<8;i++)f.a.track().notes.add(new Note(i*240,120,35+i*12,List.of(Edit.DRUM[i])));
            f.r.e.select(3,false);f.shot("drum-vel-dark");
            f.a.light=true;f.shot("drum-vel-light");
        }
    }
}
