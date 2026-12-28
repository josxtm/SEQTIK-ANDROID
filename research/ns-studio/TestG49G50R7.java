// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestG49G50R7 {
    static Note note(int at,int len,int vel,Integer... p){return new Note(at,len,vel,List.of(p));}
    static void notes(TestSelectionR5.Fixture f,Note... ns){
        f.a.track().notes=new ArrayList<>(List.of(ns));f.e.selectAll();f.draw();
    }
    static void pinch(TestSelectionR5.Fixture f,float xx,float yy){
        f.event(MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},xx,yy,xx+200,yy);
        f.event(MotionEvent.ACTION_MOVE,new int[]{3,7},xx-50,yy,xx+250,yy);
        f.event(MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},xx-50,yy,xx+250,yy);
        f.event(MotionEvent.ACTION_UP,xx-50,yy);
    }
    @Test public void tinyPaintedGroupMoveAtFourZooms()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.a.step=120;
            for(float percent:new float[]{25,100,800,1600}){
                f.r.setPercent(percent);f.r.setStart(0);
                int start=(f.r.span()/4/120)*120,dt=percent==1600?360:960;
                Note a=note(start,30,73,60),b=note(start+360,90,94,64);
                notes(f,a,b);int undo=f.a.undo.size();
                float xx=f.r.x(start)+1.5f,y=f.rowY(60);
                // At 25% the entire true note is under one logical pixel;
                // this finger is outside its TIK span but inside its drawn body.
                f.drag(xx,y,xx+(f.r.x(start+dt)-f.r.x(start)),f.rowY(61));
                assertEquals("zoom "+percent,note(start+dt,30,73,61),f.e.notes().get(0));
                assertEquals(note(start+360+dt,90,94,65),f.e.notes().get(1));
                assertEquals(undo+1,f.a.undo.size());assertEquals(Set.of(0,1),f.e.selected);
            }
        }
    }
    @Test public void individualClearlySeparatedEdgesAndCenter()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.a.step=120;f.r.setPercent(800);f.r.setStart(0);
            notes(f,note(480,480,80,62));f.a.light=true;
            TestG49Reproduction.shot(f,"individual-handles-light");
            float xx=f.r.x(480)+4,y=f.rowY(62),dx=f.r.x(600)-f.r.x(480);
            f.drag(xx,y,xx+dx,y);
            assertEquals(note(600,360,80,62),f.e.notes().get(0));
            xx=f.r.x(960)-4;f.drag(xx,y,xx+dx,y);
            assertEquals(note(600,480,80,62),f.e.notes().get(0));
            xx=f.r.x(840);f.drag(xx,y,xx+dx*2,f.rowY(63));
            assertEquals(note(840,480,80,63),f.e.notes().get(0));
            assertEquals(3,f.a.undo.size());
            // A clipped edge is not a resize handle: visible body moves.
            f.r.setStart(240);notes(f,note(0,480,85,62));
            xx=138;f.drag(xx,y,xx+dx*2,y);assertEquals(note(240,480,85,62),f.e.notes().get(0));
            // A narrow individual event also prioritizes move at overview.
            f.r.setPercent(25);f.r.setStart(0);notes(f,note(19200,30,81,62));
            xx=f.r.x(19200)+1.5f;float wideDx=f.r.x(20160)-f.r.x(19200);
            f.drag(xx,y,xx+wideDx,y);
            assertEquals(note(20160,30,81,62),f.e.notes().get(0));assertEquals(5,f.a.undo.size());
        }
    }
    @Test public void hiddenHandleCannotResizeAtDenseVerticalScale()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.r.rows=24;f.r.velHeight=176;f.r.setLow(60);f.r.setPercent(800);f.r.setStart(0);f.a.step=120;
            Note a=note(480,480,88,62);notes(f,a);
            assertTrue(f.r.h()<14);assertFalse(f.r.resizeAvailable(a));
            float xx=f.r.x(960)-4,y=f.rowY(62),dx=f.r.x(600)-f.r.x(480);
            f.drag(xx,y,xx+dx,y);
            assertEquals(note(600,480,88,62),f.e.notes().get(0));
            assertEquals(1,f.a.undo.size());
        }
    }
    @Test public void groupBoundsClampAndExplicitDurationOnly()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.a.step=120;f.r.low=116;f.r.setPercent(800);f.r.setStart(Edit.END-3840);
            Note a=note(Edit.END-960,120,73,125),b=note(Edit.END-360,240,94,127);
            notes(f,a,b);
            float xx=f.r.x(a.start()+40),y=f.rowY(125);
            f.drag(xx,y,xx+(f.r.x(a.start()+480)-f.r.x(a.start())),f.rowY(127));
            assertEquals(note(Edit.END-840,120,73,125),f.e.notes().get(0));
            assertEquals(note(Edit.END-240,240,94,127),f.e.notes().get(1));
            String snapshot=f.a.project.save();int undo=f.a.undo.size();
            assertThrows(IllegalArgumentException.class,()->f.e.boundedDelta(120,0,1,Edit.END,120));
            assertThrows(IllegalArgumentException.class,()->f.e.shifted(new Edit.Delta(120,0),1));
            assertEquals(snapshot,f.a.project.save());assertEquals(undo,f.a.undo.size());
            f.e.duration(60);assertEquals(60,f.e.notes().get(0).length());assertEquals(60,f.e.notes().get(1).length());
            assertEquals(undo+1,f.a.undo.size());
        }
    }
    @Test public void edgeSelectedGroupCancelAndSecondPointerNeverCommit()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            notes(f,note(240,240,75,60),note(660,240,85,64));
            String before=f.a.project.save();int undo=f.a.undo.size();
            float x=f.r.x(470),y=f.rowY(60),nx=f.r.x(950),ny=f.rowY(62);
            f.event(0,x,y);f.event(2,nx,ny);assertNotNull(f.r.groupPreview);
            assertEquals(240,f.r.groupPreview.get(0).length());
            assertEquals(f.r.x(f.r.groupPreview.get(0).start()),f.r.velocityBars().stream().filter(bar->bar.index()==0).findFirst().orElseThrow().left(),.02f);
            f.event(MotionEvent.ACTION_CANCEL,nx,ny);
            assertEquals(before,f.a.project.save());assertEquals(Set.of(0,1),f.e.selected);assertEquals(undo,f.a.undo.size());
            f.event(0,x,y);f.event(2,nx,ny);assertNotNull(f.r.groupPreview);pinch(f,nx,ny);
            assertEquals(before,f.a.project.save());assertEquals(Set.of(0,1),f.e.selected);assertEquals(undo,f.a.undo.size());
        }
    }
    @Test public void arrangementPastedGroupPreviewCancelAndTemporalOnly()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.a.step=120;
            Note a=note(0,180,66,60),b=note(360,120,87,64);
            Note untouched=note(300,120,88,60);f.a.project.tracks.get(2).notes.add(untouched);
            notes(f,a,b);f.r.open(Roll.ARRANGE);f.r.setPercent(800);f.r.setStart(0);f.draw();
            f.tap(Desk.editX(4),73);f.tap(Desk.editX(5),73);
            float h=f.d.laneHeight(),center=f.d.laneTop()+(f.a.lane-f.a.first+.5f)*h;
            f.tap(248+1020f*990/f.r.span(),center);assertEquals(Set.of(2,3),f.e.selected);
            assertEquals(note(960,180,66,60),f.e.notes().get(2));assertEquals(note(1320,120,87,64),f.e.notes().get(3));
            String before=f.a.project.save();int undo=f.a.undo.size();
            RectF box=f.d.arrangeNoteBox(f.e.notes().get(2),60,center,h);
            float xx=box.centerX(),nx=xx+1020f*480/f.r.span(),ny=center+h; // deliberately over next lane
            TestG49Reproduction.shot(f,"pistas-before-dark");
            f.event(0,xx,center);f.event(2,nx,ny);
            assertNotNull(f.r.groupPreview);assertEquals(note(1440,180,66,60),f.r.groupPreview.get(2));
            assertEquals(before,f.a.project.save());assertEquals(1,f.a.lane);
            TestG49Reproduction.shot(f,"pistas-preview-dark");
            f.event(MotionEvent.ACTION_CANCEL,nx,ny);assertEquals(before,f.a.project.save());assertEquals(undo,f.a.undo.size());
            f.event(0,xx,center);f.event(2,nx,ny);pinch(f,nx,ny);
            assertEquals(before,f.a.project.save());assertEquals(undo,f.a.undo.size());assertEquals(Set.of(2,3),f.e.selected);
            f.r.setPercent(800);f.r.setStart(0);f.draw();
            f.event(0,xx,center);f.event(2,nx,ny);f.event(1,nx,ny);
            assertEquals(Roll.ARRANGE,f.r.mode);assertEquals(1,f.a.lane);
            assertEquals(note(1440,180,66,60),f.e.notes().get(2));assertEquals(note(1800,120,87,64),f.e.notes().get(3));
            assertEquals(List.of(a,b),f.e.notes().subList(0,2));assertEquals(List.of(untouched),f.a.project.tracks.get(2).notes);
            assertEquals(undo+1,f.a.undo.size());assertEquals(Set.of(2,3),f.e.selected);
            f.a.light=true;TestG49Reproduction.shot(f,"pistas-after-light");
            // Ordinary tap still opens the corresponding editor and retains selected group.
            box=f.d.arrangeNoteBox(f.e.notes().get(2),60,center,h);f.tap(box.centerX(),box.centerY());
            assertEquals(Roll.PIANO,f.r.mode);assertEquals(Set.of(2,3),f.e.selected);
        }
    }
    @Test public void groupDragWinsOverDestructiveToolsButTapsKeepTheirMeaning()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.a.step=120;
            for(int tool:new int[]{2,3}){
                notes(f,note(240,240,73,60),note(660,240,84,64));
                f.a.tool=tool;f.draw();int undo=f.a.undo.size();
                f.drag(f.r.x(470),f.rowY(60),f.r.x(710),f.rowY(61));
                assertEquals(note(480,240,73,61),f.e.notes().get(0));
                assertEquals(note(900,240,84,65),f.e.notes().get(1));
                assertEquals(Set.of(0,1),f.e.selected);assertEquals(undo+1,f.a.undo.size());
                // A plain trash tap remains an explicit destructive command.
                if(tool==2){
                    f.tap(f.r.x(500),f.rowY(61));assertEquals(1,f.e.notes().size());
                }else{
                    // A plain split tap remains a division, not a drag.
                    f.tap(f.r.x(600),f.rowY(61));assertEquals(3,f.e.notes().size());
                }
            }
        }
    }
    @Test public void drumPencilCannotResizeVelocityOfSelectedCohort()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.r.lane(0);f.r.open(Roll.DRUMS);f.a.tool=1;f.r.steps=16;f.a.step=960;
            Note a=note(0,120,63,36),b=note(240,90,81,38);
            notes(f,a,b);f.a.light=true;TestG49Reproduction.shot(f,"drum-group-before-light");
            f.drag(f.r.x(16),f.rowY(36),f.r.x(256),f.rowY(46));
            assertEquals(note(240,120,63,36),f.e.notes().get(0));
            assertEquals(note(480,90,81,38),f.e.notes().get(1));
            assertEquals(1,f.a.undo.size());assertEquals(Set.of(0,1),f.e.selected);
            TestG49Reproduction.shot(f,"drum-group-after-light");
            // Individual pencil velocity gesture remains available.
            f.e.select(0,false);int v=f.e.notes().get(0).velocity();
            f.drag(f.r.x(260),f.rowY(36),f.r.x(260),f.rowY(36)+20);
            assertEquals(v-20,f.e.notes().get(0).velocity());assertEquals(240,f.e.notes().get(0).start());
        }
    }
}
