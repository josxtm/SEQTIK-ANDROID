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
import java.io.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestSelectionR5 {
    static Note note(int at,int len,int v,Integer... keys){return new Note(at,len,v,List.of(keys));}
    static class Fixture implements AutoCloseable {
        final org.robolectric.android.controller.ActivityController<Studio> c;
        final Studio a;final Desk d;final Roll r;final Edit e;
        final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            c=Robolectric.buildActivity(Studio.class);a=c.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new File("out/ui.zip").getAbsolutePath());
            c.setup();d=a.screen;r=d.roll;e=r.e;d.layout(0,0,1920,1200);
            r.lane(1);r.open(Roll.PIANO);r.listen=false;a.tool=0;a.step=240;draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void shot(String name)throws Exception{
            draw();new File("evidence/gui-r5").mkdirs();
            try(var out=new FileOutputStream("evidence/gui-r5/"+name+".png")){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
        }
        void event(int action,int[] ids,float... xy){
            MotionEvent.PointerProperties[] pp=new MotionEvent.PointerProperties[ids.length];
            MotionEvent.PointerCoords[] pc=new MotionEvent.PointerCoords[ids.length];
            for(int i=0;i<ids.length;i++){
                pp[i]=new MotionEvent.PointerProperties();pp[i].id=ids[i];pp[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
                pc[i]=new MotionEvent.PointerCoords();pc[i].x=xy[i*2]*1.5f;pc[i].y=xy[i*2+1]*(1200f/720);
                pc[i].pressure=pc[i].size=1;
            }
            MotionEvent ev=MotionEvent.obtain(0,10,action,ids.length,pp,pc,0,0,1,1,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0);
            d.onTouchEvent(ev);ev.recycle();
        }
        void event(int action,float x,float y){event(action,new int[]{3},x,y);}
        void tap(float x,float y){event(0,x,y);event(1,x,y);draw();}
        void drag(float x,float y,float nx,float ny){event(0,x,y);event(2,nx,ny);event(1,nx,ny);draw();}
        float rowY(int pitch){return Roll.GRID_TOP+(r.row(pitch)+.5f)*r.h();}
        void example(){
            a.track().notes=new ArrayList<>(List.of(note(100,180,70,60),note(520,300,91,64),note(1800,240,83,67)));
            e.clear();draw();
        }
        public void close(){c.pause().stop().destroy();image.recycle();}
    }
    @Test public void actualRectangleAndRelativeSnap()throws Exception {
        try(Fixture f=new Fixture()){
            f.example();
            String original=f.a.project.save();int history=f.a.undo.size();
            f.event(0,f.r.x(20),f.rowY(65));f.event(2,f.r.x(900),f.rowY(60)+4);
            assertTrue(f.r.rectSelecting);assertEquals(Set.of(0,1),f.r.rectangleHits());
            assertEquals(original,f.a.project.save());assertTrue(f.e.selected.isEmpty());
            f.shot("selection-rectangle-dark");
            f.event(1,f.r.x(900),f.rowY(60)+4);assertEquals(Set.of(0,1),f.e.selected);
            f.shot("selection-group-dark");f.a.light=true;f.shot("selection-group-light");
            f.drag(f.r.x(190),f.rowY(60),f.r.x(670),f.rowY(62));
            assertEquals(note(480,180,70,62),f.e.notes().get(0));
            assertEquals(note(900,300,91,66),f.e.notes().get(1));
            assertEquals(note(1800,240,83,67),f.e.notes().get(2));
            assertEquals(history+1,f.a.undo.size());
            assertEquals(Set.of(0,1),f.e.selected);
            String edited=f.a.project.save();
            f.a.history(true);assertEquals(original,f.a.project.save());
            f.a.history(false);assertEquals(edited,f.a.project.save());
            assertEquals(edited,open(edited,f.a.sounds.keySet()).save());
        }
    }
    @Test public void addToggleAndEraseSelection()throws Exception{
        try(Fixture f=new Fixture()){
            f.example();f.tap(f.r.x(190),f.rowY(60));assertEquals(Set.of(0),f.e.selected);
            f.tap(642,122);assertTrue(f.r.multi);f.tap(f.r.x(650),f.rowY(64));
            assertEquals(Set.of(0,1),f.e.selected);
            f.tap(f.r.x(190),f.rowY(60));assertEquals(Set.of(1),f.e.selected);
            f.e.selectAll();assertEquals(Set.of(0,1,2),f.e.selected);
            f.e.clear();assertTrue(f.e.selected.isEmpty());assertEquals(-1,f.a.index);
        }
    }
    @Test public void allOperationsOneTransaction()throws Exception{
        try(Fixture f=new Fixture()){
            f.example();f.e.restore(Set.of(0,1));int undo=f.a.undo.size();
            String original=f.a.project.save();
            f.e.copy();assertEquals(undo,f.a.undo.size());
            f.e.paste(2400);assertEquals(undo+1,f.a.undo.size());
            assertEquals(note(2400,180,70,60),f.e.notes().get(3));
            assertEquals(note(2820,300,91,64),f.e.notes().get(4));
            f.e.duplicate(240);
            assertEquals(undo+2,f.a.undo.size());
            assertEquals(note(3120,180,70,60),f.e.notes().get(5));
            assertEquals(note(3540,300,91,64),f.e.notes().get(6));
            f.e.duration(120);assertEquals(undo+3,f.a.undo.size());
            assertEquals(note(3120,120,70,60),f.e.notes().get(5));
            assertEquals(note(3540,120,91,64),f.e.notes().get(6));
            f.e.velocity(100);assertEquals(undo+4,f.a.undo.size());
            assertEquals(note(3120,120,100,60),f.e.notes().get(5));
            assertEquals(note(3540,120,100,64),f.e.notes().get(6));
            f.e.cut();assertEquals(undo+5,f.a.undo.size());assertEquals(5,f.e.notes().size());assertEquals(2,f.e.clip.size());
            f.e.paste(4800);assertEquals(undo+6,f.a.undo.size());assertEquals(7,f.e.notes().size());
            f.e.remove();assertEquals(undo+7,f.a.undo.size());assertEquals(5,f.e.notes().size());
            String finalData=f.a.project.save();
            for(int i=0;i<7;i++)f.a.history(true);assertEquals(original,f.a.project.save());
            for(int i=0;i<7;i++)f.a.history(false);assertEquals(finalData,f.a.project.save());
        }
    }
    @Test public void collisionRejectAndBoundsKeepWholeCohort()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.track().notes=new ArrayList<>(List.of(note(0,120,60,1),note(Edit.END-120,120,110,127)));
            f.e.selectAll();
            assertEquals(new Edit.Delta(0,0),f.e.boundedDelta(240,3,0,0,240));
            assertEquals(new Edit.Delta(0,0),f.e.boundedDelta(-240,-3,0,0,240));
            String before=f.a.project.save();int undo=f.a.undo.size();
            assertThrows(IllegalArgumentException.class,()->f.e.duration(240));
            assertEquals(before,f.a.project.save());assertEquals(undo,f.a.undo.size());
            f.a.track().notes=new ArrayList<>(List.of(note(0,120,75,60),note(480,120,80,62),note(960,240,90,60)));
            f.e.restore(Set.of(0,1));before=f.a.project.save();
            f.event(0,f.r.x(60),f.rowY(60));f.event(2,f.r.x(1020),f.rowY(60));
            assertNull(f.r.groupPreview);assertNotNull(f.r.groupError);
            f.event(1,f.r.x(1020),f.rowY(60));
            assertEquals(before,f.a.project.save());assertEquals(undo,f.a.undo.size());assertEquals(Set.of(0,1),f.e.selected);
            f.e.copy();f.r.lane(2);String destination=f.a.project.save();
            assertThrows(IllegalArgumentException.class,()->f.e.paste(0));
            assertEquals(destination,f.a.project.save());
            f.e.paste(0,true);assertEquals(2,f.e.notes().size());assertEquals(3,f.a.project.tracks.get(1).notes.size());
        }
    }
    @Test public void pinchAndCancelRestoreSelection()throws Exception{
        try(Fixture f=new Fixture()){
            f.example();f.e.restore(Set.of(0,1));
            String before=f.a.project.save();int undo=f.a.undo.size();
            float x=f.r.x(190),y=f.rowY(60);
            f.event(0,x,y);f.event(2,x+143,y);assertNotNull(f.r.groupPreview);
            f.event(MotionEvent.ACTION_CANCEL,x+143,y);
            assertEquals(before,f.a.project.save());assertEquals(Set.of(0,1),f.e.selected);
            f.event(0,x,y);f.event(2,x+143,y);
            f.event(MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},x+143,y,x+350,y);
            assertTrue(f.r.pinch);
            f.event(MotionEvent.ACTION_MOVE,new int[]{3,7},x+80,y,x+450,y);
            f.event(MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},x+80,y,x+450,y);
            f.event(MotionEvent.ACTION_UP,x+80,y);
            assertEquals(before,f.a.project.save());assertEquals(Set.of(0,1),f.e.selected);assertEquals(undo,f.a.undo.size());
            f.r.resetZoom();f.r.setPercent(800);
            f.event(0,f.r.x(10),f.rowY(65));f.event(2,f.r.x(400),f.rowY(60));
            f.event(MotionEvent.ACTION_CANCEL,f.r.x(400),f.rowY(60));
            assertEquals(Set.of(0,1),f.e.selected);assertEquals(before,f.a.project.save());
        }
    }
    @Test public void drumGroupMovesOnlyInTimeAndVelEdits()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(0);f.r.open(Roll.DRUMS);f.a.step=960;f.r.steps=16;f.a.tool=0;
            f.a.track().notes=new ArrayList<>(List.of(note(0,120,63,36),note(240,120,81,38),note(720,100,93,42)));
            f.draw();f.e.restore(Set.of(0,1));int undo=f.a.undo.size();
            f.shot("drum-group-dark");f.a.light=true;f.shot("drum-group-light");
            f.drag(f.r.x(60),f.rowY(36),f.r.x(300),f.rowY(46));
            assertEquals(note(240,120,63,36),f.e.notes().get(0));
            assertEquals(note(480,120,81,38),f.e.notes().get(1));
            assertEquals(note(720,100,93,42),f.e.notes().get(2));
            assertEquals(undo+1,f.a.undo.size());
            Roll.VelBar chosen=f.r.velocityBars().get(0);float w=(chosen.left()+chosen.right())/2;
            f.drag(w,f.r.velocityY(70),w,f.r.velocityY(110));
            assertEquals(110,f.e.notes().get(0).velocity());assertEquals(110,f.e.notes().get(1).velocity());
            assertEquals(93,f.e.notes().get(2).velocity());assertEquals(undo+2,f.a.undo.size());
        }
    }
}
