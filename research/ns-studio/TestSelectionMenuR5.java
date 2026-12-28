// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestSelectionMenuR5 {
    void openMenu(TestSelectionR5.Fixture f){
        f.tap(f.r.mode==Roll.DRUMS?821:790,122);
        assertEquals(9,TestMenusR5.dialog().choices.size());
    }
    void choice(int i){TestMenusR5.click(i);}
    void shot(TestSelectionR5.Fixture f,String name)throws Exception{
        SeqDialog box=TestMenusR5.dialog();View decor=box.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1350,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1100,View.MeasureSpec.AT_MOST));
        int height=decor.getMeasuredHeight();assertTrue(height>100&&height<=1100);
        decor.layout(0,0,1350,height);
        f.draw();Canvas c=new Canvas(f.image);
        c.drawColor(Color.argb(Math.round(box.getWindow().getAttributes().dimAmount*255),0,0,0));
        c.save();c.translate((1920-1350)/2f,(1200-height)/2f);decor.draw(c);c.restore();
        try(var os=new FileOutputStream("evidence/gui-r5/"+name+".png")){assertTrue(f.image.compress(Bitmap.CompressFormat.PNG,100,os));}
        box.dismiss();
    }
    @Test public void visibleGroupMenuRoutesEveryAction()throws Exception{
        try(TestSelectionR5.Fixture f=new TestSelectionR5.Fixture()){
            f.a.track().notes=new ArrayList<>(List.of(new Note(0,120,70,List.of(60)),new Note(480,240,90,List.of(64))));
            f.draw();openMenu(f);choice(0);assertEquals(Set.of(0,1),f.e.selected);
            openMenu(f);shot(f,"group-menu-dark");
            f.a.light=true;f.draw();openMenu(f);shot(f,"group-menu-light");
            openMenu(f);choice(2);assertEquals(2,f.e.clip.size());
            openMenu(f);choice(3);assertEquals(4,f.a.tool);
            f.tap(f.r.x(1000),f.rowY(60));assertEquals(4,f.e.notes().size());assertEquals(0,f.a.tool);
            assertEquals(960,f.e.notes().get(2).start());
            openMenu(f);choice(4);assertEquals(6,f.e.notes().size());assertEquals(Set.of(4,5),f.e.selected);
            f.a.step=120;f.draw();openMenu(f);choice(7);assertEquals(120,f.e.notes().get(5).length());
            openMenu(f);choice(8);
            SeqDialog slider=TestMenusR5.dialog();SeekBar seek=TestMenusR5.field(slider.getWindow().getDecorView(),SeekBar.class);
            assertNotNull(seek);seek.setProgress(106);assertTrue(slider.accept.performClick());
            assertEquals(107,f.e.notes().get(4).velocity());assertEquals(107,f.e.notes().get(5).velocity());
            openMenu(f);choice(5);assertEquals(4,f.e.notes().size());assertEquals(4,f.a.tool);
            f.tap(f.r.x(2700),f.rowY(60));assertEquals(6,f.e.notes().size());
            openMenu(f);choice(6);assertEquals(4,f.e.notes().size());
            openMenu(f);choice(0);assertEquals(4,f.e.selected.size());
            openMenu(f);choice(1);assertTrue(f.e.selected.isEmpty());
            assertEquals(0,f.a.project.tracks.get(0).notes.size());
        }
    }
}
