package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.view.MotionEvent;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestHelpR4 {
    private static void press(TestStudioR4.Fixture f,float x,float y,long elapsed,int end){
        var a=MotionEvent.obtain(100,100,MotionEvent.ACTION_DOWN,x*1.5f,y*1200/720,0);
        f.d.onTouchEvent(a);a.recycle();
        a=MotionEvent.obtain(100,100+elapsed,end,x*1.5f,y*1200/720,0);
        f.d.onTouchEvent(a);a.recycle();f.draw();
    }
    @Test public void longPressDestructiveActionsNeverMutate()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            f.r.lane(3);f.r.open(Roll.PIANO);f.draw();f.tap(200,551);
            assertEquals(1,f.a.track().notes.size());
            var before=f.a.project.save();int tool=f.a.tool,undo=f.a.undo.size();
            for(float x:new float[]{996,1044,1140,1188,1236}){
                press(f,x,73,650,MotionEvent.ACTION_UP);
                assertEquals(before,f.a.project.save());assertEquals(tool,f.a.tool);assertEquals(undo,f.a.undo.size());
            }
            press(f,1140,73,650,MotionEvent.ACTION_CANCEL);
            assertEquals(before,f.a.project.save());
            f.tap(1140,73);assertTrue(f.a.track().notes.isEmpty());assertEquals(tool,f.a.tool);
        }
    }
    @Test public void mixerSuppressesCompositionToolsButRetainsNavigation()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            int before=f.a.step;int tool=f.a.tool;f.r.open(Roll.PIANO);float zoom=f.r.percent();
            f.r.open(Roll.MIXER);f.draw();
            for(float x:new float[]{193,495,570,670,830,900,948,996,1044,1092,1140}){
                f.tap(x,73);assertEquals(before,f.a.step);assertEquals(tool,f.a.tool);assertEquals(Roll.MIXER,f.r.mode);
            }
            assertTrue(f.d.zones.stream().noneMatch(z->z.help()!=null&&z.help().startsWith("Duración musical")));
            assertTrue(f.d.zones.stream().anyMatch(z->z.help()!=null&&z.help().startsWith("Guardar")));
            assertTrue(f.d.zones.stream().anyMatch(z->z.help()!=null&&z.help().startsWith("Recursos")));
            f.tap(231,683);assertEquals(Roll.PIANO,f.r.mode);assertEquals(zoom,f.r.percent(),0.01f);
            f.tap(193,73);assertEquals(3840,f.a.step);
        }
    }
    @Test public void movedOrCancelledHelpDoesNotExecute()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            f.r.lane(3);f.r.open(Roll.PIANO);f.draw();f.tap(200,551);
            String before=f.a.project.save();f.event(MotionEvent.ACTION_DOWN,1140,73);
            f.event(MotionEvent.ACTION_MOVE,1165,73);f.event(MotionEvent.ACTION_MOVE,1140,73);f.event(MotionEvent.ACTION_UP,1140,73);
            assertEquals(before,f.a.project.save());
        }
    }
}
