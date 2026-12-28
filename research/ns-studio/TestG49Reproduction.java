// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.graphics.*;
import java.util.*;
import java.io.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

/** Same actual MotionEvent regression on exact R6 baseline and R7. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestG49Reproduction {
    static void shot(TestSelectionR5.Fixture f,String name)throws Exception{
        f.draw();File file=new File("evidence/gui-r7/"+System.getProperty("seqtik.g49.prefix","r7")+"-g49-"+name+".png");
        file.getParentFile().mkdirs();
        try(var out=new FileOutputStream(file)){assertTrue(f.image.compress(Bitmap.CompressFormat.PNG,100,out));}
    }
    @Test public void pastedGroupEdgeDragMustMoveNotResize()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            Note a=new Note(100,240,70,List.of(60)),b=new Note(520,360,90,List.of(64));
            f.a.track().notes=new ArrayList<>(List.of(a,b));f.e.selectAll();f.draw();
            f.tap(Desk.editX(4),73);f.tap(Desk.editX(5),73);
            f.tap(f.r.x(990),f.rowY(60));
            assertEquals(Set.of(2,3),f.e.selected);
            List<Note> before=new ArrayList<>(f.e.notes());int undo=f.a.undo.size();
            assertEquals(960,before.get(2).start());assertEquals(1380,before.get(3).start());
            shot(f,"before");
            // Start ten TIK before the right edge, inside its old 22%/17px
            // resize zone; moving 480 TIK and +2 semitones is a GROUP move.
            float x=f.r.x(1190),y=f.rowY(60),nx=f.r.x(1670),ny=f.rowY(62);
            f.event(0,x,y);f.event(2,nx,ny);
            assertEquals(before,f.e.notes());assertEquals(undo,f.a.undo.size());
            shot(f,"preview");
            f.event(1,nx,ny);shot(f,"after");
            System.out.println("G49_EDGE actual="+f.e.notes()+" original_group="+before.subList(2,4));
            assertEquals("selected group: first duration must remain unchanged",240,f.e.notes().get(2).length());
            assertEquals(new Note(1440,240,70,List.of(62)),f.e.notes().get(2));
            assertEquals(new Note(1860,360,90,List.of(66)),f.e.notes().get(3));
            assertEquals(List.of(a,b),f.e.notes().subList(0,2));assertEquals(undo+1,f.a.undo.size());
            assertEquals(Set.of(2,3),f.e.selected);
        }
    }
}
