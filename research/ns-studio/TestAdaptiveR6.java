// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.Rect;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestAdaptiveR6 {
    @Test public void menuCanReachLastActionOnSmallerSurface()throws Exception{
        try(TestMenusR6.Fixture f=new TestMenusR6.Fixture()){
            f.d.layout(0,0,800,550);
            f.d.menu();
            SeqDialog box=TestMenusR6.dialog();
            assertTrue(box.columns(4)<4);
            View decor=box.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(box.windowWidth(),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(520,View.MeasureSpec.AT_MOST));
            decor.layout(0,0,box.windowWidth(),decor.getMeasuredHeight());
            assertEquals(12,box.choices.size());
            assertTrue(box.close.getHeight()>0);
            View last=box.choices.get(11);
            Rect r=new Rect(0,0,last.getWidth(),last.getHeight());box.body.offsetDescendantRectToMyCoords(last,r);
            box.scroll.scrollTo(0,Math.max(0,box.body.getHeight()-box.scroll.getHeight()));
            assertTrue("Ajustes reachable by scroll",r.bottom<=box.scroll.getScrollY()+box.scroll.getHeight());
            assertTrue(last.performClick());assertEquals("Ajustes",TestMenusR6.dialog().heading.getText().toString());
        }
    }
}
