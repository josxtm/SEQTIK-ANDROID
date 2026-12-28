// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.graphics.*;
import android.view.*;
import java.util.*;
import java.io.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestToolbarR6 {
    void tap(TestSelectionR5.Fixture f,int i){f.tap(Desk.editX(i),73);}
    void shot(TestSelectionR5.Fixture f,String name)throws Exception{
        f.draw();File file=new File("evidence/gui-r6/toolbar-"+name+".png");file.getParentFile().mkdirs();
        try(var out=new FileOutputStream(file)){assertTrue(f.image.compress(Bitmap.CompressFormat.PNG,100,out));}
    }
    void notes(TestSelectionR5.Fixture f,Note... ns){f.a.track().notes=new ArrayList<>(List.of(ns));f.e.clear();f.draw();}
    static Note note(int at,int len,int v,Integer... keys){return new Note(at,len,v,List.of(keys));}
    @Test public void toolbarOrderAndDisabledControls()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            String[] names={"Selección","Lápiz","Borrar nota","Dividir nota","Copiar","Pegar","Duplicar","Eliminar selección","Deshacer","Rehacer"};
            assertArrayEquals(new String[]{"icon:select","icon:draw","icon:trash","icon:cut","icon:copy","icon:paste","icon:duplicate","icon:delete","icon:undo","icon:redo"},Desk.EDIT_ICONS);
            for(int mode:new int[]{Roll.ARRANGE,Roll.PIANO,Roll.DRUMS}){
                if(mode==Roll.DRUMS)f.r.lane(0);f.r.open(mode);f.draw();
                String before=f.a.project.save();int tool=f.a.tool;int history=f.a.undo.size();
                var zones=f.d.zones.stream().filter(z->z.r().top>=53&&z.r().bottom<=93&&z.r().centerX()>=856).toList();
                assertEquals(10,zones.size());
                for(int i=0;i<names.length;i++){
                    assertEquals(Desk.editX(i),zones.get(i).r().centerX(),.01f);
                    assertTrue(zones.get(i).help().startsWith(names[i]));
                    assertEquals(i<4,f.d.editEnabled(i));
                    if(i>=4)tap(f,i);
                }
                assertEquals(before,f.a.project.save());assertEquals(tool,f.a.tool);assertEquals(history,f.a.undo.size());
                assertTrue(f.d.zones.stream().noneMatch(z->z.help()!=null&&z.help().startsWith("Pegar")&&z.r().top<48));
            }
            f.r.open(Roll.MIXER);f.draw();
            assertTrue(f.d.zones.stream().noneMatch(z->z.help()!=null&&z.help().startsWith("Pegar")));
        }
    }
    @Test public void pasteWaitingPrecisePianoDuplicateAndUndo()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            Note a=note(100,180,69,60),b=note(520,300,91,64);
            notes(f,a,b);f.e.selectAll();f.draw();
            String original=f.a.project.save();int history=f.a.undo.size();
            shot(f,"piano-empty-clipboard-dark");
            tap(f,4);assertEquals(2,f.e.clip.size());assertEquals(original,f.a.project.save());
            assertFalse(f.d.editActive(4));assertTrue(f.d.editEnabled(5));
            tap(f,5);assertTrue(f.d.editActive(5));assertEquals(4,f.a.tool);
            shot(f,"piano-paste-wait-dark");f.a.light=true;shot(f,"piano-paste-wait-light");
            // Neither the VEL panel nor side keys accept a paste destination.
            f.tap(f.r.x(100)+4,f.r.velocityY(20));f.tap(50,f.rowY(60));
            assertEquals(original,f.a.project.save());assertEquals(4,f.a.tool);
            // A second tap cancels waiting without creating a transaction.
            tap(f,5);assertEquals(0,f.a.tool);assertFalse(f.d.editActive(5));assertEquals(history,f.a.undo.size());
            // Choosing a persistent editing mode cancels an armed paste;
            // it does not discard the copied group or mutate the project.
            tap(f,5);tap(f,1);assertEquals(1,f.a.tool);assertTrue(f.d.editActive(1));
            assertFalse(f.d.editActive(5));assertEquals(2,f.e.clip.size());assertEquals(original,f.a.project.save());
            tap(f,5);
            // Pinch changes visual zoom. No residual pointer commits a paste.
            float y=f.rowY(63);
            f.event(MotionEvent.ACTION_DOWN,350,y);
            f.event(MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},350,y,650,y);
            f.event(MotionEvent.ACTION_MOVE,new int[]{3,7},250,y,750,y);
            f.event(MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{3,7},250,y,750,y);
            f.event(MotionEvent.ACTION_UP,250,y);
            assertEquals(original,f.a.project.save());assertTrue(f.d.editActive(5));
            f.r.setPercent(800);f.r.setStart(0);f.draw();
            f.tap(f.r.x(2430),f.rowY(60));
            assertEquals(note(2400,180,69,60),f.e.notes().get(2));
            assertEquals(note(2820,300,91,64),f.e.notes().get(3));
            assertEquals(history+1,f.a.undo.size());assertFalse(f.d.editActive(5));assertEquals(0,f.a.tool);
            assertEquals(List.of(a,b),f.e.notes().subList(0,2));
            tap(f,6);assertFalse(f.d.editActive(6));
            assertEquals(note(3120,180,69,60),f.e.notes().get(4));
            assertEquals(note(3540,300,91,64),f.e.notes().get(5));
            assertEquals(List.of(a,b),f.e.notes().subList(0,2));assertEquals(history+2,f.a.undo.size());
            String duplicate=f.a.project.save();
            tap(f,8);assertEquals(4,f.e.notes().size());assertFalse(f.d.editEnabled(6)); // undo clears selection
            tap(f,9);assertEquals(duplicate,f.a.project.save());
        }
    }
    @Test public void drumGroupPasteAndDuplicatePreserveInstruments()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.r.lane(0);f.r.open(Roll.DRUMS);f.r.steps=16;f.a.step=960;
            Note a=note(0,120,67,36),b=note(240,120,98,38);
            notes(f,a,b);f.e.selectAll();f.draw();
            tap(f,4);tap(f,5);shot(f,"drum-paste-wait-dark");
            f.tap(f.r.x(750),f.rowY(46)); // chosen row is irrelevant to the copied kit
            assertEquals(note(720,120,67,36),f.e.notes().get(2));
            assertEquals(note(960,120,98,38),f.e.notes().get(3));
            tap(f,6);assertEquals(note(1200,120,67,36),f.e.notes().get(4));
            assertEquals(note(1440,120,98,38),f.e.notes().get(5));
            assertEquals(List.of(a,b),f.e.notes().subList(0,2));assertEquals(2,f.a.undo.size());
            f.a.light=true;shot(f,"drum-duplicate-light");
            tap(f,7);assertEquals(4,f.e.notes().size());assertEquals(3,f.a.undo.size());
            assertFalse(f.d.editEnabled(4));assertTrue(f.d.editEnabled(5));
        }
    }
    @Test public void arrangementPasteUsesExplicitRowAndTime()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            Note a=note(0,180,65,60),b=note(420,300,88,64);
            notes(f,a,b);f.e.selectAll();f.r.open(Roll.ARRANGE);f.draw();
            tap(f,4);assertEquals(Roll.ARRANGE,f.r.mode);
            tap(f,5);assertEquals(Roll.ARRANGE,f.r.mode);shot(f,"tracks-paste-wait-dark");
            float y=f.d.laneTop()+(f.a.lane-f.a.first+.5f)*f.d.laneHeight();
            f.tap(248+1020f*3890/f.r.span(),y);
            assertEquals(Roll.ARRANGE,f.r.mode);
            assertEquals(note(3840,180,65,60),f.e.notes().get(2));
            assertEquals(note(4260,300,88,64),f.e.notes().get(3));
            tap(f,6);assertEquals(6,f.e.notes().size());
            assertEquals(List.of(a,b),f.e.notes().subList(0,2));
            int target=2;String before=f.a.project.save();tap(f,5);
            float otherY=f.d.laneTop()+(target-f.a.first+.5f)*f.d.laneHeight();
            f.tap(248+1020f*1970/f.r.span(),otherY);
            assertEquals(target,f.a.lane);assertEquals(before,f.a.project.save());
            var confirm=(SeqDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertTrue(confirm.isShowing());assertTrue(confirm.heading.getText().toString().contains("→"));
            confirm.choices.get(1).performClick(); // explicit cancellation, no mutation
            assertEquals(before,f.a.project.save());assertTrue(f.d.editActive(5));
            f.d.layout(0,0,1920,1200);f.draw();f.tap(248+1020f*1970/f.r.span(),otherY);
            confirm=(SeqDialog)org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertTrue(confirm.isShowing());confirm.choices.get(0).performClick();
            assertEquals(Roll.ARRANGE,f.r.mode);assertEquals(note(1920,180,65,60),f.e.notes().get(0));
            assertEquals(note(2340,300,88,64),f.e.notes().get(1));
            assertEquals(6,f.a.project.tracks.get(1).notes.size());
            assertFalse(f.d.editActive(5));
            f.a.light=true;shot(f,"tracks-paste-light");
        }
    }
}
